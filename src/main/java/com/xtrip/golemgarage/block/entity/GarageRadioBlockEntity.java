package com.xtrip.golemgarage.block.entity;

import com.xtrip.golemgarage.block.GarageRadioBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Plays the jukebox songs on shuffle and moves on to the next one when a song ends. It only says what's on: each
 * client keeps the sound going itself ({@code client/RadioSounds}), so walking off and coming back doesn't lose it.
 */
public class GarageRadioBlockEntity extends BlockEntity {
    private int song = -1;
    private long endsAt;
    private int serial;

    public GarageRadioBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GARAGE_RADIO.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, GarageRadioBlockEntity radio) {
        if (state.getValue(GarageRadioBlock.PLAYING) && level.getGameTime() >= radio.endsAt && level.getGameTime() % 20 == 0) {
            radio.next(null);
        }
    }

    /** Starts a random song other than the one playing now. */
    public void next(@Nullable Player who) {
        if (level == null) {
            return;
        }
        var registry = level.registryAccess().registryOrThrow(Registries.JUKEBOX_SONG);
        int n = registry.size();
        if (n == 0) {
            return;
        }
        int pick = level.random.nextInt(n);
        if (pick == song && n > 1) {
            pick = (pick + 1) % n;
        }
        // Half the time it's one of the garage's own tapes, or they'd rarely come up among all the discs.
        if (level.random.nextBoolean()) {
            int last = song;
            var tapes = registry.holders().filter(h -> h.key().location().getNamespace().equals(com.xtrip.golemgarage.GolemGarage.MOD_ID))
                    .map(h -> registry.getId(h.value())).filter(i -> i != last).toList();
            if (!tapes.isEmpty()) {
                pick = tapes.get(level.random.nextInt(tapes.size()));
            }
        }
        JukeboxSong s = registry.byId(pick);
        if (s == null) {
            return;
        }
        song = pick;
        endsAt = level.getGameTime() + s.lengthInTicks() + 40;
        serial++;
        level.setBlock(worldPosition, getBlockState().setValue(GarageRadioBlock.PLAYING, true), 3);
        if (who != null) {
            who.displayClientMessage(Component.translatable("golemgarage.radio.now_playing", s.description()), true);
        }
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    public int song() {
        return song;
    }

    /** Goes up with every song, so a client can tell the same song played again. */
    public int serial() {
        return serial;
    }

    /** Ticks until the next song. */
    public long left() {
        return level == null ? 0 : endsAt - level.getGameTime();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null && level.isClientSide) {
            com.xtrip.golemgarage.client.RadioSounds.stop(worldPosition);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    public void stop() {
        if (level == null) {
            return;
        }
        level.setBlock(worldPosition, getBlockState().setValue(GarageRadioBlock.PLAYING, false), 3);
        song = -1;
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Song", song);
        tag.putLong("EndsAt", endsAt);
        tag.putInt("Serial", serial);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        song = tag.getInt("Song");
        endsAt = tag.getLong("EndsAt");
        serial = tag.getInt("Serial");
    }
}
