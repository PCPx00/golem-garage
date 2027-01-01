package com.xtrip.golemgarage.companion;

import com.xtrip.golemgarage.GolemGarage;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.storage.RegionFileVersion;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntConsumer;

/** Finds cubs left in unloaded chunks by reading the world's entity files. It only reads, and off the server thread. */
public final class LostCubs {
    private static final String CUB = GolemGarage.MOD_ID + ":cub";
    private static volatile boolean busy;

    private LostCubs() {
    }

    /** Starts a search; {@code done} gets the number of cubs added to the list, on the server thread. False if one is running. */
    public static boolean search(MinecraftServer server, IntConsumer done) {
        if (busy) {
            return false;
        }
        busy = true;
        Path root = server.getWorldPath(LevelResource.ROOT);
        Map<ResourceKey<Level>, Path> folders = new LinkedHashMap<>();
        for (ServerLevel l : server.getAllLevels()) {
            folders.put(l.dimension(), DimensionType.getStorageFolder(l.dimension(), root).resolve("entities"));
        }
        Util.ioPool().execute(() -> {
            List<CubRegistry.Entry> found = new ArrayList<>();
            try {
                folders.forEach((dim, dir) -> folder(dim, dir, found));
            } finally {
                busy = false;
            }
            server.execute(() -> {
                CubRegistry list = CubRegistry.get(server);
                int n = 0;
                for (CubRegistry.Entry e : found) {
                    // Known cubs, and ones walking about right now, are where the list says, not where an old file does.
                    if (!list.has(e.cub()) && Companions.find(server, e.cub()) == null) {
                        list.put(e.cub(), e.owner(), e.dimension(), e.pos(), e.staying());
                        n++;
                    }
                }
                done.accept(n);
            });
        });
        return true;
    }

    private static void folder(ResourceKey<Level> dim, Path dir, List<CubRegistry.Entry> out) {
        if (!Files.isDirectory(dir)) {
            return;
        }
        try (DirectoryStream<Path> files = Files.newDirectoryStream(dir, "*.mca")) {
            for (Path f : files) {
                try {
                    region(dim, f, out);
                } catch (IOException | RuntimeException e) {
                    GolemGarage.LOGGER.warn("Couldn't look for cubs in {}: {}", f, e.toString());
                }
            }
        } catch (IOException e) {
            GolemGarage.LOGGER.warn("Couldn't look for cubs in {}: {}", dir, e.toString());
        }
    }

    /** A region file: 1024 chunk offsets, then each chunk as a length, a compression type and its data. */
    private static void region(ResourceKey<Level> dim, Path file, List<CubRegistry.Entry> out) throws IOException {
        try (RandomAccessFile f = new RandomAccessFile(file.toFile(), "r")) {
            if (f.length() < 8192) {
                return;
            }
            byte[] head = new byte[4096];
            f.readFully(head);
            for (int i = 0; i < 1024; i++) {
                int sector = (head[i * 4] & 255) << 16 | (head[i * 4 + 1] & 255) << 8 | head[i * 4 + 2] & 255;
                if (sector < 2 || sector * 4096L + 5 > f.length()) {
                    continue;
                }
                f.seek(sector * 4096L);
                int length = f.readInt() - 1;
                RegionFileVersion how = RegionFileVersion.fromId(f.readByte());
                if (how == null || length <= 0 || f.getFilePointer() + length > f.length()) {
                    continue;
                }
                byte[] data = new byte[length];
                f.readFully(data);
                try (DataInputStream in = new DataInputStream(how.wrap(new ByteArrayInputStream(data)))) {
                    entities(dim, NbtIo.read(in).getList("Entities", Tag.TAG_COMPOUND), out);
                } catch (IOException | RuntimeException e) {
                    // One chunk being written this moment, or damaged: the rest still count.
                    GolemGarage.LOGGER.debug("Skipped a chunk in {}: {}", file, e.toString());
                }
            }
        }
    }

    private static void entities(ResourceKey<Level> dim, ListTag list, List<CubRegistry.Entry> out) {
        for (Tag t : list) {
            CompoundTag e = (CompoundTag) t;
            if (CUB.equals(e.getString("id")) && e.hasUUID("Owner") && e.hasUUID("UUID")) {
                ListTag p = e.getList("Pos", Tag.TAG_DOUBLE);
                UUID id = e.getUUID("UUID");
                out.add(new CubRegistry.Entry(id, e.getUUID("Owner"), dim, BlockPos.containing(p.getDouble(0), p.getDouble(1), p.getDouble(2)),
                        e.getBoolean("Staying")));
            }
            entities(dim, e.getList("Passengers", Tag.TAG_COMPOUND), out);
        }
    }
}
