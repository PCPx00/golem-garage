package com.xtrip.golemgarage.client;

import com.xtrip.golemgarage.GolemGarage;
import com.xtrip.golemgarage.entity.RigEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.jetbrains.annotations.Nullable;

/** What it's like to sit in a rig: the camera, your hands, and how you're sat. */
@EventBusSubscriber(modid = GolemGarage.MOD_ID, value = Dist.CLIENT)
public final class DrivingView {
    private DrivingView() {
    }

    @Nullable
    private static RigEntity mine() {
        LocalPlayer p = Minecraft.getInstance().player;
        return p != null && p.getVehicle() instanceof RigEntity r ? r : null;
    }

    /** Whether you're looking out from this rig's driver's seat. */
    static boolean atTheWheel(RigEntity rig) {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.options.getCameraType().isFirstPerson() && mc.getCameraEntity() == mc.player && rig.getControllingPassenger() == mc.player;
    }

    /** Both hands are on the wheel. */
    @SubscribeEvent
    public static void onHand(RenderHandEvent event) {
        RigEntity r = mine();
        if (r != null && atTheWheel(r)) {
            event.setCanceled(true);
        }
    }

    /** From outside, far enough back to see the whole car. */
    @SubscribeEvent
    public static void onDistance(CalculateDetachedCameraDistanceEvent event) {
        if (mine() != null) {
            event.setDistance(event.getDistance() * 1.75f);
        }
    }

    /** The view opens up a touch with speed, by as much as the FOV Effects setting allows. */
    @SubscribeEvent
    public static void onFov(ComputeFovModifierEvent event) {
        RigEntity r = mine();
        if (r != null) {
            float wide = 1f + Mth.clamp(Math.abs(r.paceView(1f)) / 1.1f, 0, 1.3f) * 0.12f;
            event.setNewFovModifier((float) Mth.lerp(Minecraft.getInstance().options.fovEffectScale().get(), 1.0, event.getNewFovModifier() * wide));
        }
    }

    /** Inside, your head leans a little with the car. The Distortion Effects setting turns it down or off. */
    @SubscribeEvent
    public static void onAngles(ViewportEvent.ComputeCameraAngles event) {
        RigEntity r = mine();
        Minecraft mc = Minecraft.getInstance();
        if (r != null && mc.options.getCameraType().isFirstPerson()) {
            float partial = (float) event.getPartialTick(), look = Mth.wrapDegrees(event.getYaw() - Mth.rotLerp(partial, r.yRotO, r.getYRot())) * Mth.DEG_TO_RAD;
            float k = mc.options.screenEffectScale().get().floatValue() * 0.5f;
            event.setRoll(event.getRoll() + (r.leanView(partial) * Mth.cos(look) - r.dipView(partial) * Mth.sin(look)) * k);
            event.setPitch(event.getPitch() - (r.dipView(partial) * Mth.cos(look) + r.leanView(partial) * Mth.sin(look)) * k);
        }
    }

    /** Sits people in a rig properly: knees under the dash, and the driver's hands on the wheel. */
    public static void seat(HumanoidModel<?> model, LivingEntity who) {
        if (!(who instanceof Player) || !(who.getVehicle() instanceof RigEntity rig)) {
            return;
        }
        boolean driver = rig.getControllingPassenger() == who;
        float s = driver ? rig.steerView(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false)) : 0;
        model.rightLeg.xRot = -1.36f + (driver && rig.brakeLights() ? 0.06f : 0);
        model.leftLeg.xRot = -1.36f;
        model.rightLeg.yRot = 0.07f;
        model.leftLeg.yRot = -0.07f;
        model.rightLeg.zRot = model.leftLeg.zRot = 0;
        if (driver) {
            model.rightArm.xRot = -1.3f + s * 0.3f;
            model.leftArm.xRot = -1.3f - s * 0.3f;
            model.rightArm.yRot = -0.24f + s * 0.12f;
            model.leftArm.yRot = 0.24f + s * 0.12f;
        } else {
            // Hands in the lap.
            model.rightArm.xRot = -0.72f;
            model.leftArm.xRot = -0.72f;
            model.rightArm.yRot = -0.22f;
            model.leftArm.yRot = 0.22f;
        }
        model.rightArm.zRot = model.leftArm.zRot = 0;
    }
}
