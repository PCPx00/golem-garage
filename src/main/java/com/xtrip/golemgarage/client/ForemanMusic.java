package com.xtrip.golemgarage.client;

import com.xtrip.golemgarage.GolemGarage;
import com.xtrip.golemgarage.ModSounds;
import com.xtrip.golemgarage.entity.GolemEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.Music;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.SelectMusicEvent;

/** The Foreman's theme plays for as long as you're in the fight. */
@EventBusSubscriber(modid = GolemGarage.MOD_ID, value = Dist.CLIENT)
public final class ForemanMusic {
    private static Music theme;
    private static boolean near;
    private static int tick;

    private ForemanMusic() {
    }

    @SubscribeEvent
    public static void onMusic(SelectMusicEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            near = false;
            return;
        }
        if (tick++ % 20 == 0) {
            near = !mc.level.getEntitiesOfClass(GolemEntity.class, mc.player.getBoundingBox().inflate(40), g -> g.isForeman() && g.isAlive()).isEmpty();
        }
        if (near) {
            if (theme == null) {
                theme = new Music(ModSounds.MUSIC_END_OF_SHIFT, 0, 0, true);
            }
            event.overrideMusic(theme);
        }
    }
}
