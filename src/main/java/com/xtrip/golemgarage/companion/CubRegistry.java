package com.xtrip.golemgarage.companion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Where every cub was last seen, so it can be fetched when its owner has gone and its chunk isn't loaded. */
public class CubRegistry extends SavedData {
    public record Entry(UUID cub, UUID owner, ResourceKey<Level> dimension, BlockPos pos, boolean staying) {
    }

    private final Map<UUID, Entry> cubs = new HashMap<>();
    /** Whether the world's files have been searched for cubs lost before this list existed. */
    private boolean searched;

    public static CubRegistry get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(CubRegistry::new, CubRegistry::load, null), "golemgarage_cubs");
    }

    public void put(UUID cub, UUID owner, ResourceKey<Level> dimension, BlockPos pos, boolean staying) {
        Entry e = new Entry(cub, owner, dimension, pos.immutable(), staying);
        if (!e.equals(cubs.put(cub, e))) {
            setDirty();
        }
    }

    public void remove(UUID cub) {
        if (cubs.remove(cub) != null) {
            setDirty();
        }
    }

    public boolean has(UUID cub) {
        return cubs.containsKey(cub);
    }

    public List<Entry> of(UUID owner) {
        List<Entry> out = new ArrayList<>();
        for (Entry e : cubs.values()) {
            if (e.owner().equals(owner)) {
                out.add(e);
            }
        }
        return out;
    }

    public boolean searched() {
        return searched;
    }

    public void setSearched() {
        searched = true;
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Entry e : cubs.values()) {
            CompoundTag t = new CompoundTag();
            t.putUUID("Id", e.cub());
            t.putUUID("Owner", e.owner());
            t.putString("Dim", e.dimension().location().toString());
            t.putLong("Pos", e.pos().asLong());
            t.putBoolean("Stay", e.staying());
            list.add(t);
        }
        tag.put("Cubs", list);
        tag.putBoolean("Searched", searched);
        return tag;
    }

    private static CubRegistry load(CompoundTag tag, HolderLookup.Provider registries) {
        CubRegistry r = new CubRegistry();
        for (Tag raw : tag.getList("Cubs", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            r.cubs.put(t.getUUID("Id"), new Entry(t.getUUID("Id"), t.getUUID("Owner"),
                    ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(t.getString("Dim"))), BlockPos.of(t.getLong("Pos")), t.getBoolean("Stay")));
        }
        r.searched = tag.getBoolean("Searched");
        return r;
    }
}
