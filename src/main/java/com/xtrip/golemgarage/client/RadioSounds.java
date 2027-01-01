package com.xtrip.golemgarage.client;

import com.xtrip.golemgarage.block.GarageRadioBlock;
import com.xtrip.golemgarage.block.entity.GarageRadioBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/** Keeps each Garage Radio in earshot playing what it says is on, and starts it again if the sound got lost. */
public final class RadioSounds {
    private static final double RANGE = 64;

    private record Playing(SoundInstance sound, int serial) {
    }

    private static final Map<BlockPos, Playing> ON = new HashMap<>();

    private RadioSounds() {
    }

    public static void tick(GarageRadioBlockEntity radio) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || radio.getLevel() == null || radio.getLevel().getGameTime() % 10 != 0) {
            return;
        }
        BlockPos pos = radio.getBlockPos();
        Playing now = ON.get(pos);
        Vec3 c = Vec3.atCenterOf(pos);
        if (!radio.getBlockState().getValue(GarageRadioBlock.PLAYING) || radio.song() < 0 || mc.player.distanceToSqr(c) > RANGE * RANGE) {
            stop(pos);
            return;
        }
        if (now != null && now.serial == radio.serial() && (mc.getSoundManager().isActive(now.sound) || radio.left() < 100)) {
            return;
        }
        stop(pos);
        var song = radio.getLevel().registryAccess().registryOrThrow(Registries.JUKEBOX_SONG).byId(radio.song());
        if (song != null) {
            SoundInstance s = SimpleSoundInstance.forJukeboxSong(song.soundEvent().value(), c);
            ON.put(pos.immutable(), new Playing(s, radio.serial()));
            mc.getSoundManager().play(s);
        }
    }

    public static void stop(BlockPos pos) {
        Playing p = ON.remove(pos);
        if (p != null) {
            Minecraft.getInstance().getSoundManager().stop(p.sound);
        }
    }
}
