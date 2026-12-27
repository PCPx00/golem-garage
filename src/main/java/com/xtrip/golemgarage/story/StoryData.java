package com.xtrip.golemgarage.story;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** How far each player is through the Foundry story, and where their next site is. */
public class StoryData extends SavedData {
    /** The chapter after the last: the story is over. */
    public static final int DONE = 6;

    public static final class Entry {
        /** 0: find the buried golem. 1 to 5: follow signal n. */
        public int chapter;
        public BlockPos site;
        public boolean built;
        public int tries;
    }

    private final Map<UUID, Entry> players = new HashMap<>();

    public static StoryData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(StoryData::new, StoryData::load, null), "golemgarage_story");
    }

    @Nullable
    public Entry of(UUID player) {
        return players.get(player);
    }

    public void set(UUID player, int chapter, BlockPos site) {
        Entry e = new Entry();
        e.chapter = chapter;
        e.site = site;
        players.put(player, e);
        setDirty();
    }

    public void forget(UUID player) {
        players.remove(player);
        setDirty();
    }

    private static StoryData load(CompoundTag tag, HolderLookup.Provider registries) {
        StoryData d = new StoryData();
        for (String k : tag.getAllKeys()) {
            CompoundTag t = tag.getCompound(k);
            Entry e = new Entry();
            e.chapter = t.getInt("Chapter");
            e.site = BlockPos.of(t.getLong("Site"));
            e.built = t.getBoolean("Built");
            e.tries = t.getInt("Tries");
            d.players.put(UUID.fromString(k), e);
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        players.forEach((id, e) -> {
            CompoundTag t = new CompoundTag();
            t.putInt("Chapter", e.chapter);
            t.putLong("Site", e.site.asLong());
            t.putBoolean("Built", e.built);
            t.putInt("Tries", e.tries);
            tag.put(id.toString(), t);
        });
        return tag;
    }
}
