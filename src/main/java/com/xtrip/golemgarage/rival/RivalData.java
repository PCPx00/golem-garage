package com.xtrip.golemgarage.rival;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** What each rival garage thinks of each player, from -100 (they raid you) to 100 (they fight for you). */
public class RivalData extends SavedData {
    public static final int FOE = -30, FRIEND = 40;
    private final Map<UUID, int[]> rep = new HashMap<>();

    public static RivalData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(RivalData::new, RivalData::load, null), "golemgarage_rivals");
    }

    public int rep(UUID player, RivalCrew crew) {
        int[] r = rep.get(player);
        return r == null ? 0 : r[crew.ordinal()];
    }

    public int change(UUID player, RivalCrew crew, int by) {
        int[] r = rep.computeIfAbsent(player, k -> new int[RivalCrew.values().length]);
        r[crew.ordinal()] = Math.max(-100, Math.min(100, r[crew.ordinal()] + by));
        setDirty();
        return r[crew.ordinal()];
    }

    private static RivalData load(CompoundTag tag, HolderLookup.Provider registries) {
        RivalData d = new RivalData();
        for (String k : tag.getAllKeys()) {
            int[] r = tag.getIntArray(k);
            if (r.length == RivalCrew.values().length) {
                d.rep.put(UUID.fromString(k), r);
            }
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        rep.forEach((k, r) -> tag.putIntArray(k.toString(), r));
        return tag;
    }
}
