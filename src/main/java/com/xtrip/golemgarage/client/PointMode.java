package com.xtrip.golemgarage.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.xtrip.golemgarage.GolemGarage;
import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.golem.GolemMemory;
import com.xtrip.golemgarage.golem.JobPoint;
import com.xtrip.golemgarage.network.JobPointPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Showing a golem something: aim at a block and right-click it. The words by the crosshair say what the golem will do
 * there. Left-click cancels; sneak + right-click means "follow me".
 */
@EventBusSubscriber(modid = GolemGarage.MOD_ID, value = Dist.CLIENT)
public final class PointMode {
    private static final double REACH = 32;
    private static GolemEntity golem;
    private static JobPoint.Kind kind;
    private static boolean reopen;
    private static int ticks;

    static void start(GolemEntity g, JobPoint.Kind k, boolean back) {
        golem = g;
        kind = k;
        reopen = back;
        ticks = 0;
        Minecraft.getInstance().setScreen(null);
    }

    private static void stop() {
        golem = null;
    }

    private static BlockHitResult aim(Minecraft mc) {
        Vec3 eye = mc.player.getEyePosition(1f);
        BlockHitResult hit = mc.level.clip(new ClipContext(eye, eye.add(mc.player.getViewVector(1f).scale(REACH)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, mc.player));
        return hit.getType() == HitResult.Type.BLOCK ? hit : null;
    }

    private static JobPoint.Meaning meaning(Minecraft mc, BlockHitResult hit) {
        if (kind == JobPoint.Kind.ANY && mc.player.isShiftKeyDown()) {
            return JobPoint.Meaning.FOLLOW;
        }
        return hit == null ? JobPoint.Meaning.NOTHING : JobPoint.of(mc.level, hit.getBlockPos(), kind, golem.jobOrder().job());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (golem == null || mc.player == null || mc.level == null) {
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(false);
        if (event.isAttack()) {
            mc.player.displayClientMessage(Component.translatable("golemgarage.point.cancelled"), true);
            stop();
            return;
        }
        if (event.isPickBlock() || event.getHand() != InteractionHand.MAIN_HAND || ticks < 3) {
            return;
        }
        BlockHitResult hit = aim(mc);
        JobPoint.Meaning m = meaning(mc, hit);
        if (!m.works()) {
            return; // the words on screen say why; keep aiming
        }
        boolean me = m == JobPoint.Meaning.FOLLOW;
        PacketDistributor.sendToServer(new JobPointPayload(golem.getId(), kind.ordinal(), me ? BlockPos.ZERO : hit.getBlockPos(),
                me ? Direction.UP : hit.getDirection(), me));
        mc.player.swing(InteractionHand.MAIN_HAND);
        GolemEntity g = golem;
        stop();
        if (reopen && kind != JobPoint.Kind.ANY && g.distanceTo(mc.player) < 16) {
            mc.setScreen(new GolemScreen(g)); // back to the job, to show it the next place
        }
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (golem == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level != golem.level() || !golem.isAlive() || mc.screen != null || ++ticks > 20 * 60
                || golem.distanceTo(mc.player) > 46) {
            stop();
        }
    }

    @SubscribeEvent
    public static void onGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (golem == null || mc.player == null || mc.level == null || mc.options.hideGui) {
            return;
        }
        var g = event.getGuiGraphics();
        var font = mc.font;
        JobPoint.Meaning m = meaning(mc, aim(mc));
        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
        String what = m.title().getString();
        int w = font.width(what);
        g.fill(cx - w / 2 - 5, cy + 12, cx + w / 2 + 5, cy + 26, 0xB0101318);
        g.renderOutline(cx - w / 2 - 5, cy + 12, w + 10, 14, 0xFF000000 | m.color);
        g.drawString(font, what, cx - w / 2, cy + 15, 0xFF000000 | m.color);
        String name = GolemMemory.nameOf(golem);
        Component head = Component.translatable("golemgarage.point.head." + kind.name().toLowerCase(java.util.Locale.ROOT), name);
        Component keys = Component.translatable(kind == JobPoint.Kind.ANY ? "golemgarage.point.keys_any" : "golemgarage.point.keys");
        int tw = Math.max(font.width(head), font.width(keys));
        g.fill(cx - tw / 2 - 6, 8, cx + tw / 2 + 6, 34, 0xB0101318);
        g.drawCenteredString(font, head, cx, 12, 0xFF6FD3FF);
        g.drawCenteredString(font, keys, cx, 23, 0xFFB8C0CC);
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (golem == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || mc.player == null || mc.level == null) {
            return;
        }
        BlockHitResult hit = aim(mc);
        JobPoint.Meaning m = meaning(mc, hit);
        Vec3 cam = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        var buffers = mc.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        box(pose, lines, golem.getBoundingBox(), 0x6FD3FF, 0.8f);
        if (hit != null && m != JobPoint.Meaning.FOLLOW) {
            BlockPos p = hit.getBlockPos();
            box(pose, lines, new AABB(p).inflate(0.03), m.color, 1f);
            if (m == JobPoint.Meaning.GUARD || m == JobPoint.Meaning.FARM || m == JobPoint.Meaning.FISH || m == JobPoint.Meaning.BEES
                    || m == JobPoint.Meaning.SPOT && golem.jobOrder().job().sized()) {
                int r = golem.jobOrder().reach();
                box(pose, lines, new AABB(p.getX() - r, p.getY(), p.getZ() - r, p.getX() + r + 1, p.getY() + 1.1, p.getZ() + r + 1), m.color, 0.6f);
            }
        }
        buffers.endBatch(RenderType.lines());
        pose.popPose();
    }

    private static void box(PoseStack pose, VertexConsumer c, AABB b, int col, float a) {
        LevelRenderer.renderLineBox(pose, c, b, (col >> 16 & 255) / 255f, (col >> 8 & 255) / 255f, (col & 255) / 255f, a);
    }

    private PointMode() {
    }
}
