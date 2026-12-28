package com.xtrip.golemgarage.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.xtrip.golemgarage.GolemGarage;
import com.xtrip.golemgarage.entity.CubEntity;
import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.network.PickUpPayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** Key bindings. "Pick up golem" (G by default) puts the golem or cub you're looking at in your inventory. */
public final class ModKeys {
    public static final String CATEGORY = "key.categories.golemgarage";
    public static final KeyMapping PICK_UP = new KeyMapping("key.golemgarage.pick_up", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, CATEGORY);
    /** Look at a golem and press it, then point at what it should do. */
    public static final KeyMapping ORDER = new KeyMapping("key.golemgarage.order", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_O, CATEGORY);
    /** Rig gadgets, only while riding a rig: harpoon, smoke, spike strips, headlights and the roof rack. */
    public static final KeyMapping RIG_HARPOON = rigKey("harpoon", GLFW.GLFW_KEY_Z);
    public static final KeyMapping RIG_SMOKE = rigKey("smoke", GLFW.GLFW_KEY_V);
    public static final KeyMapping RIG_SPIKES = rigKey("spikes", GLFW.GLFW_KEY_B);
    public static final KeyMapping RIG_LIGHTS = rigKey("lights", GLFW.GLFW_KEY_H);
    public static final KeyMapping RIG_RACK = rigKey("rack", GLFW.GLFW_KEY_R);
    private static final KeyMapping[] RIG_KEYS = {RIG_HARPOON, RIG_SMOKE, RIG_SPIKES, RIG_LIGHTS, RIG_RACK};

    private static KeyMapping rigKey(String name, int key) {
        return new KeyMapping("key.golemgarage.rig_" + name, KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, key, CATEGORY);
    }

    @EventBusSubscriber(modid = GolemGarage.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void register(RegisterKeyMappingsEvent event) {
            event.register(PICK_UP);
            event.register(ORDER);
            for (KeyMapping k : RIG_KEYS) {
                event.register(k);
            }
        }
    }

    @EventBusSubscriber(modid = GolemGarage.MOD_ID, value = Dist.CLIENT)
    public static final class Handler {
        /** Shift + scroll with a Golem Linker in Group mode picks the group number instead of the hotbar slot. */
        @SubscribeEvent
        public static void onScroll(net.neoforged.neoforge.client.event.InputEvent.MouseScrollingEvent event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.screen != null || !mc.player.isShiftKeyDown() || event.getScrollDeltaY() == 0) {
                return;
            }
            for (var hand : net.minecraft.world.InteractionHand.values()) {
                var stack = mc.player.getItemInHand(hand);
                if (stack.getItem() instanceof com.xtrip.golemgarage.item.GolemLinkerItem
                        && com.xtrip.golemgarage.item.GolemLinkerItem.mode(stack)
                        == com.xtrip.golemgarage.item.GolemLinkerItem.Mode.GROUP) {
                    PacketDistributor.sendToServer(new com.xtrip.golemgarage.network.LinkerScrollPayload(
                            hand == net.minecraft.world.InteractionHand.OFF_HAND, event.getScrollDeltaY() > 0 ? 1 : -1));
                    event.setCanceled(true);
                    return;
                }
            }
        }

        /** Driving a Colossus, the mouse buttons punch and stomp. */
        @SubscribeEvent
        public static void onClick(net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.player.getVehicle() instanceof com.xtrip.golemgarage.colossus.ColossusEntity && !event.isPickBlock()) {
                if (event.isAttack() || event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND) {
                    PacketDistributor.sendToServer(new com.xtrip.golemgarage.network.ColossusPayload(event.isAttack()
                            ? com.xtrip.golemgarage.colossus.ColossusEntity.PUNCH : com.xtrip.golemgarage.colossus.ColossusEntity.STOMP));
                }
                event.setSwingHand(false);
                event.setCanceled(true);
            }
        }

        @SubscribeEvent
        public static void onTick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            for (int i = 0; i < RIG_KEYS.length; i++) {
                while (RIG_KEYS[i].consumeClick()) {
                    if (i == 0 && mc.player != null && mc.screen == null
                            && mc.player.getVehicle() instanceof com.xtrip.golemgarage.colossus.ColossusEntity) {
                        PacketDistributor.sendToServer(new com.xtrip.golemgarage.network.ColossusPayload(com.xtrip.golemgarage.colossus.ColossusEntity.BEAM));
                    }
                    if (mc.player != null && mc.screen == null
                            && mc.player.getVehicle() instanceof com.xtrip.golemgarage.entity.RigEntity) {
                        PacketDistributor.sendToServer(new com.xtrip.golemgarage.network.RigActionPayload(i));
                    }
                }
            }
            while (ORDER.consumeClick()) {
                if (mc.player == null || mc.screen != null) {
                    continue;
                }
                if (lookedAt(mc, 24.0) instanceof GolemEntity g && g.canEdit(mc.player) && g.derelict() == 0 && !g.isRogue()) {
                    PointMode.start(g, com.xtrip.golemgarage.golem.JobPoint.Kind.ANY, false);
                } else {
                    mc.player.displayClientMessage(Component.translatable("golemgarage.point.look"), true);
                }
            }
            while (PICK_UP.consumeClick()) {
                if (mc.player == null || mc.screen != null) {
                    continue;
                }
                Entity target = lookedAt(mc, 6.0);
                if (target instanceof GolemEntity || target instanceof CubEntity) {
                    PacketDistributor.sendToServer(new PickUpPayload(target.getId()));
                } else {
                    mc.player.displayClientMessage(Component.translatable("golemgarage.msg.look_at_golem"), true);
                }
            }
        }
    }

    /** The golem or cub under the crosshair, up to {@code reach} blocks away (a little further than normal reach). */
    static Entity lookedAt(Minecraft mc, double reach) {
        if (mc.hitResult instanceof EntityHitResult hit
                && (hit.getEntity() instanceof GolemEntity || hit.getEntity() instanceof CubEntity)) {
            return hit.getEntity();
        }
        Entity cam = mc.getCameraEntity();
        if (cam == null) {
            return null;
        }
        Vec3 eye = cam.getEyePosition(1f);
        Vec3 look = cam.getViewVector(1f);
        Vec3 end = eye.add(look.scale(reach));
        double blockDist = reach * reach;
        if (mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK) {
            blockDist = mc.hitResult.getLocation().distanceToSqr(eye);
        }
        AABB box = cam.getBoundingBox().expandTowards(look.scale(reach)).inflate(1.0);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(cam, eye, end, box,
                e -> e instanceof GolemEntity || e instanceof CubEntity, blockDist);
        return hit == null ? null : hit.getEntity();
    }

    private ModKeys() {
    }
}
