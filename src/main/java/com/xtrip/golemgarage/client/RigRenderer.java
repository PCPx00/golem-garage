package com.xtrip.golemgarage.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.xtrip.golemgarage.GolemGarage;
import com.xtrip.golemgarage.entity.RigEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.PlayerModelPart;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Draws a rig as it drives, and from the driver's seat, your own hands on its wheel. */
public class RigRenderer extends EntityRenderer<RigEntity> {
    public RigRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 1.7f;
    }

    @Override
    public void render(RigEntity rig, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        float bodyYaw = Mth.rotLerp(partial, rig.yRotO, rig.getYRot());
        pose.mulPose(Axis.YP.rotationDegrees(-(bodyYaw + 90)));
        // Tip over a little when hurt.
        if (rig.hurtTime > 0) {
            pose.mulPose(Axis.XP.rotationDegrees(Mth.sin(rig.hurtTime * 1.3f) * rig.hurtTime * 0.4f));
        }
        pose.scale(RigEntity.SCALE, RigEntity.SCALE, RigEntity.SCALE);
        float time = rig.tickCount + partial;
        float wheels = Mth.lerp(partial, rig.wheelAngleO, rig.wheelAngle);
        var cam = entityRenderDispatcher.camera.getPosition();
        boolean close = cam.distanceToSqr(rig.position()) < 40 * 40;
        CarModel.Drive drive = new CarModel.Drive(Math.abs(rig.paceView(partial)) / 1.25f, rig.getFuel() / (float) RigEntity.MAX_FUEL,
                rig.steerView(partial), rig.leanView(partial), rig.dipView(partial), rig.brakeLights());
        CarModel.driven(drive, close, () -> CarModel.with(rig.engine(), rig.wheels(), null, () -> CarModel.render(Minecraft.getInstance().getBlockRenderer(), pose, buffers, light, time,
                new CarModel.Options(rig.variant(), rig.has(RigEntity.RAM), rig.has(RigEntity.TURRET),
                        rig.has(RigEntity.PLATING), wheels, rig.turretYaw(), rig.engineOn(), false, rig.boosting(),
                        rig.flash(partial)), CarModel.finishTile(rig.finish()), rig.upgrades(), rig.lightsOn())));
        if (DrivingView.atTheWheel(rig)) {
            hands(rig, partial, pose, buffers, light);
        }
        pose.popPose();
        OwnerTag.render(rig, rig.ownerName(), rig.getBbHeight() + 0.5, pose, buffers, light, false);
        super.render(rig, yaw, partial, pose, buffers, light);
    }

    /** First person: both arms reach from where your shoulders are to the rim of the wheel, and follow it round. */
    private void hands(RigEntity rig, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        AbstractClientPlayer me = Minecraft.getInstance().player;
        if (me == null || me.isInvisible() || !(entityRenderDispatcher.getRenderer(me) instanceof PlayerRenderer renderer)) {
            return;
        }
        CarShapes.Plan p = CarShapes.plan(rig.variant());
        PlayerModel<AbstractClientPlayer> model = renderer.getModel();
        ResourceLocation skin = me.getSkin().texture();
        float steer = rig.steerView(partial), tilt = CarShapes.STEER_TILT * Mth.DEG_TO_RAD;
        for (int side = -1; side <= 1; side += 2) {
            // Hands at quarter to three, moving round with the wheel.
            float a = (side * 82 + steer * 46) * Mth.DEG_TO_RAD, r = CarShapes.STEER_R + 0.008f;
            float up = Mth.cos(a) * r;
            Vector3f hand = new Vector3f(p.wheelX() + up * Mth.sin(tilt) - 0.012f, p.wheelY() + up * Mth.cos(tilt) + 0.012f, -CarShapes.SEAT_Z + Mth.sin(a) * r);
            Vector3f shoulder = new Vector3f(p.seatX() + 0.02f, p.seatY() + 0.2f, -CarShapes.SEAT_Z + side * 0.2f);
            Vector3f dir = new Vector3f(hand).sub(shoulder).normalize();
            ModelPart arm = side < 0 ? model.leftArm : model.rightArm, sleeve = side < 0 ? model.leftSleeve : model.rightSleeve;
            pose.pushPose();
            pose.translate(hand.x, hand.y, hand.z);
            // The arm hangs along +y in the model; point that from the shoulder to the hand, knuckles up.
            Quaternionf q = new Quaternionf().rotationTo(new Vector3f(0, 1, 0), dir);
            pose.mulPose(q);
            float k = 0.9f * 0.9375f / RigEntity.SCALE;
            pose.scale(k * 0.66f, k, k * 0.66f);
            pose.translate(0, -9.6f / 16f, 0);
            for (int layer = 0; layer < 2; layer++) {
                if (layer == 1 && !me.isModelPartShown(side < 0 ? PlayerModelPart.LEFT_SLEEVE : PlayerModelPart.RIGHT_SLEEVE)) {
                    continue;
                }
                ModelPart part = layer == 0 ? arm : sleeve;
                part.setPos(side < 0 ? -1 : 1, 0, 0);
                part.setRotation(0, 0, 0);
                part.visible = true;
                part.render(pose, buffers.getBuffer(layer == 0 ? RenderType.entityCutoutNoCull(skin) : RenderType.entityTranslucent(skin)), light, OverlayTexture.NO_OVERLAY);
            }
            pose.popPose();
        }
    }

    @Override
    public ResourceLocation getTextureLocation(RigEntity rig) {
        return ResourceLocation.fromNamespaceAndPath(GolemGarage.MOD_ID, "textures/entity/car.png");
    }
}
