package com.xtrip.golemgarage.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;

/** The owner's name, in small letters over a golem, cub or rig you're looking at. */
final class OwnerTag {
    private OwnerTag() {
    }

    static void render(Entity e, String owner, double y, PoseStack pose, MultiBufferSource buffers, int light, boolean crowded) {
        Minecraft mc = Minecraft.getInstance();
        if (owner.isEmpty() || GuiPreview.active || e.isInvisible() || mc.options.hideGui || mc.crosshairPickEntity != e
                || mc.player != null && mc.player.getRootVehicle() == e) {
            return;
        }
        // Over the name tag if there is one, and over a status icon.
        double up = y + (e.hasCustomName() ? 0.5 : 0) + (crowded ? 0.55 : 0);
        pose.pushPose();
        pose.translate(0, up, 0);
        pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        pose.scale(0.018f, -0.018f, 0.018f);
        Component text = Component.translatable("golemgarage.owner", owner);
        float x = -mc.font.width(text) / 2f;
        int back = (int) (mc.options.getBackgroundOpacity(0.25f) * 255) << 24;
        mc.font.drawInBatch(text, x, 0, 0x50B8C4D6, false, pose.last().pose(), buffers, Font.DisplayMode.SEE_THROUGH, back, 0xF000F0);
        mc.font.drawInBatch(text, x, 0, 0xFFE4ECF6, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, 0xF000F0);
        pose.popPose();
    }
}
