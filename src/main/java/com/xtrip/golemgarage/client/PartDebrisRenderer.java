package com.xtrip.golemgarage.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.xtrip.golemgarage.combat.PartDebris;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;

/** Draws a flying golem part as its item, tumbling. */
public class PartDebrisRenderer extends EntityRenderer<PartDebris> {
    private final ItemRenderer items;

    public PartDebrisRenderer(EntityRendererProvider.Context context) {
        super(context);
        items = context.getItemRenderer();
        shadowRadius = 0.3f;
    }

    @Override
    public void render(PartDebris d, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(0, 0.25, 0);
        float spin = Mth.lerp(partial, d.spinO, d.spin);
        pose.mulPose(Axis.YP.rotationDegrees(d.getId() * 47 % 360));
        pose.mulPose(Axis.XP.rotationDegrees(spin));
        pose.mulPose(Axis.ZP.rotationDegrees(spin * 0.6f));
        pose.scale(1.1f, 1.1f, 1.1f);
        items.renderStatic(d.item(), ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, d.level(), d.getId());
        pose.popPose();
        super.render(d, yaw, partial, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(PartDebris d) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
