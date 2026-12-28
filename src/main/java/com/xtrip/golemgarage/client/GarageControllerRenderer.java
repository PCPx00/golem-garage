package com.xtrip.golemgarage.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.xtrip.golemgarage.block.ModBlocks;
import com.xtrip.golemgarage.block.entity.GarageControllerBlockEntity;
import com.xtrip.golemgarage.entity.GolemEntity;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;

/**
 * The Garage repair show: the golem rides a lift platform to the middle of the bay and turns
 * slowly while every ceiling emitter fires a pulsing beam that sweeps up and down it, and a
 * scanning ring climbs its body.
 */
public class GarageControllerRenderer implements BlockEntityRenderer<GarageControllerBlockEntity> {
    private final EntityRenderDispatcher entities;
    private final BlockRenderDispatcher blocks;
    private final net.minecraft.client.gui.Font font;

    public GarageControllerRenderer(BlockEntityRendererProvider.Context context) {
        this.entities = context.getEntityRenderer();
        this.blocks = context.getBlockRenderDispatcher();
        this.font = context.getFont();
    }

    @Override
    public void render(GarageControllerBlockEntity garage, float partial, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        Level level = garage.getLevel();
        if (level == null) {
            return;
        }
        BlockPos origin = garage.getBlockPos();
        float time = level.getGameTime() + partial;
        if (garage.isFormed()) {
            renderFormed(garage, time, pose, buffers);
            renderShowcase(garage, time, partial, pose, buffers);
        }
        BlockPos center = garage.padCenter();
        if (center == null || (!garage.isBusy() && !garage.isFormed())) {
            return;
        }
        float lift = garage.isBusy() ? garage.liftHeight(partial) : 0f;
        double cx = center.getX() + 0.5 - origin.getX();
        double cy = center.getY() - origin.getY();
        double cz = center.getZ() + 0.5 - origin.getZ();
        int lightAt = LevelRenderer.getLightColor(level, center.above());

        // Lift platform with a hazard-striped ring around it.
        pose.pushPose();
        pose.translate(cx - 0.8, cy + lift - 0.0625, cz - 0.8);
        pose.scale(1.6f, 0.1875f, 1.6f);
        blocks.renderSingleBlock(Blocks.POLISHED_DEEPSLATE.defaultBlockState(), pose, buffers, lightAt, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        pose.pushPose();
        pose.translate(cx - 0.3, cy + lift + 0.125, cz - 0.3);
        pose.scale(0.6f, 0.01f, 0.6f);
        blocks.renderSingleBlock(ModBlocks.SIGNAL_PLATE.get().defaultBlockState(), pose, buffers, lightAt, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        hazardRing(pose, buffers, cx, cy, cz, lightAt);

        if (!garage.isBusy()) {
            return;
        }
        // The golem itself, slowly turning on the platform.
        GolemEntity golem = garage.displayGolem();
        if (golem != null) {
            float yaw = (time * 0.6f) % 360f;
            golem.setPos(center.getX() + 0.5, center.getY() + lift + 0.125, center.getZ() + 0.5);
            golem.tickCount = (int) level.getGameTime();
            golem.setYRot(yaw);
            golem.yRotO = yaw;
            golem.yBodyRot = yaw;
            golem.yBodyRotO = yaw;
            golem.yHeadRot = yaw;
            golem.yHeadRotO = yaw;
            golem.setXRot(0);
            // It shudders while a bolt is hitting it.
            float hitBy = 0f;
            for (int i = 0; i < garage.getEmitters().size(); i++) {
                hitBy = Math.max(hitBy, garage.firePower(i, time));
            }
            double jx = hitBy * 0.025 * Mth.sin(time * 9.1f);
            double jz = hitBy * 0.025 * Mth.cos(time * 7.3f);
            entities.render(golem, cx + jx, cy + lift + 0.125, cz + jz, yaw, partial, pose, buffers, lightAt);
            // Hoist chains from the roof hold it up on the lift.
            BlockPos max = garage.getBayMax();
            if (max != null) {
                double top = max.getY() + 1 - origin.getY();
                double hook = cy + lift + 0.125 + golem.getBbHeight() * 0.8;
                for (int side = -1; side <= 1; side += 2) {
                    double a = Math.toRadians(yaw);
                    double ox = Math.cos(a) * 0.42 * side;
                    double oz = Math.sin(a) * 0.42 * side;
                    chain(pose, buffers, cx + ox, hook, cz + oz, top, lightAt);
                }
            }
        }

        // Crackling laser bolts, fired in bursts, with a flash where each one hits.
        float fade = Mth.clamp(lift / 0.6f, 0f, 1f);
        if (fade <= 0.01f) {
            return;
        }
        List<BlockPos> emitters = garage.getEmitters();
        for (int i = 0; i < emitters.size(); i++) {
            float power = garage.firePower(i, time) * fade;
            BlockPos e = emitters.get(i);
            Vec3 from = new Vec3(e.getX() + 0.5 - origin.getX(), e.getY() + 0.47 - origin.getY(), e.getZ() + 0.5 - origin.getZ());
            boolean steel = level.getBlockState(e).is(ModBlocks.STEEL_EMITTER.get());
            float[] col = GarageControllerBlockEntity.BOLT_COLORS[i % GarageControllerBlockEntity.BOLT_COLORS.length];
            VertexConsumer vc = buffers.getBuffer(GlowRenderType.GLOW);
            Matrix4f m = pose.last().pose();
            // The lens charges up and glows between shots.
            float charge = 0.25f + 0.75f * power;
            flash(vc, m, from.add(0, -0.05, 0), 0.12f + 0.1f * power, col, 0.5f * charge * fade);
            if (power <= 0.01f) {
                continue;
            }
            Vec3 hit = garage.beamTarget(i, time);
            Vec3 to = new Vec3(hit.x - origin.getX(), hit.y - origin.getY(), hit.z - origin.getZ());
            long seed = (long) (time / 2) * 7919L + i * 104729L;
            // Steel emitters fire a fatter, wilder bolt.
            bolt(vc, m, from, to, seed, steel ? 0.28f : 0.2f, col, power * (steel ? 1.25f : 1f));
            flash(vc, m, to, 0.28f + 0.08f * Mth.sin(time * 2.3f + i), col, 0.55f * power);
            flash(vc, m, to, 0.12f, new float[]{1f, 1f, 1f}, 0.8f * power);
        }
    }

    /** A jagged electric bolt from a to b: a coloured glow round a white-hot core, with a couple of forks. */
    private static void bolt(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, long seed, float jag, float[] col, float power) {
        java.util.Random rnd = new java.util.Random(seed);
        int n = 9;
        Vec3 dir = b.subtract(a);
        Vec3 side = dir.cross(new Vec3(0, 1, 0));
        if (side.lengthSqr() < 1e-6) {
            side = new Vec3(1, 0, 0);
        }
        side = side.normalize();
        Vec3 up = dir.cross(side).normalize();
        Vec3[] pts = new Vec3[n + 1];
        for (int k = 0; k <= n; k++) {
            double t = (double) k / n;
            double amp = jag * Math.sin(Math.PI * t);
            pts[k] = a.add(dir.scale(t)).add(side.scale((rnd.nextDouble() - 0.5) * 2 * amp))
                    .add(up.scale((rnd.nextDouble() - 0.5) * 2 * amp));
        }
        for (int k = 0; k < n; k++) {
            beam(vc, m, pts[k], pts[k + 1], 0.34f, col[0], col[1], col[2], Math.min(1f, 0.12f * power));
            beam(vc, m, pts[k], pts[k + 1], 0.18f, col[0], col[1], col[2], Math.min(1f, 0.45f * power));
            beam(vc, m, pts[k], pts[k + 1], 0.06f, 0.75f + col[0] * 0.25f, 0.75f + col[1] * 0.25f,
                    0.75f + col[2] * 0.25f, Math.min(1f, 0.9f * power));
        }
        // Forks that spit off the main bolt.
        for (int f = 0; f < 2; f++) {
            int k = 2 + rnd.nextInt(n - 3);
            Vec3 p = pts[k];
            Vec3 fdir = dir.normalize().scale(0.15).add(side.scale((rnd.nextDouble() - 0.5) * 0.7))
                    .add(up.scale((rnd.nextDouble() - 0.5) * 0.7));
            for (int s = 0; s < 3; s++) {
                Vec3 q = p.add(fdir).add((rnd.nextDouble() - 0.5) * 0.1, (rnd.nextDouble() - 0.5) * 0.1, (rnd.nextDouble() - 0.5) * 0.1);
                beam(vc, m, p, q, 0.035f, col[0], col[1], col[2], 0.7f * power * (1 - s / 3f));
                p = q;
            }
        }
    }

    /** A soft star of light: three crossed glowing squares. */
    private static void flash(VertexConsumer vc, Matrix4f m, Vec3 c, float r, float[] col, float a) {
        if (a <= 0.01f) {
            return;
        }
        quad(vc, m, c.add(-r, 0, 0), c.add(r, 0, 0), new Vector3f(0, r, 0), col[0], col[1], col[2], a);
        quad(vc, m, c.add(0, 0, -r), c.add(0, 0, r), new Vector3f(0, r, 0), col[0], col[1], col[2], a);
        quad(vc, m, c.add(-r, 0, 0), c.add(r, 0, 0), new Vector3f(0, 0, r), col[0], col[1], col[2], a);
    }

    /** A round glow that fades to nothing at its edge: three crossed discs, bright in the middle. */
    static void softGlow(VertexConsumer vc, Matrix4f m, Vec3 c, float r, float[] col, float a) {
        int seg = 10;
        float cx = (float) c.x, cy = (float) c.y, cz = (float) c.z;
        for (int plane = 0; plane < 3; plane++) {
            for (int i = 0; i < seg; i++) {
                double a0 = Math.PI * 2 * i / seg;
                double a1 = Math.PI * 2 * (i + 1) / seg;
                float[] p0 = disc(plane, (float) Math.cos(a0) * r, (float) Math.sin(a0) * r);
                float[] p1 = disc(plane, (float) Math.cos(a1) * r, (float) Math.sin(a1) * r);
                // Each slice is a quad with a doubled centre point, drawn from both sides.
                for (int side = 0; side < 2; side++) {
                    float[] q0 = side == 0 ? p0 : p1;
                    float[] q1 = side == 0 ? p1 : p0;
                    vc.addVertex(m, cx, cy, cz).setColor(col[0], col[1], col[2], a);
                    vc.addVertex(m, cx + q0[0], cy + q0[1], cz + q0[2]).setColor(col[0], col[1], col[2], 0f);
                    vc.addVertex(m, cx + q1[0], cy + q1[1], cz + q1[2]).setColor(col[0], col[1], col[2], 0f);
                    vc.addVertex(m, cx, cy, cz).setColor(col[0], col[1], col[2], a);
                }
            }
        }
    }

    private static float[] disc(int plane, float u, float v) {
        return switch (plane) {
            case 0 -> new float[]{u, v, 0};
            case 1 -> new float[]{0, v, u};
            default -> new float[]{u, 0, v};
        };
    }

    /** A vertical run of chain from y0 up to y1, centred on (x, z). */
    private void chain(PoseStack pose, MultiBufferSource buffers, double x, double y0, double z, double y1, int light) {
        BlockState chain = Blocks.CHAIN.defaultBlockState();
        double y = y1;
        while (y > y0 + 0.01) {
            double len = Math.min(1.0, y - y0);
            pose.pushPose();
            pose.translate(x - 0.5, y - len, z - 0.5);
            pose.scale(1f, (float) len, 1f);
            blocks.renderSingleBlock(chain, pose, buffers, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
            y -= len;
        }
    }

    // =================================================================== the finished Garage
    private static final int FULL_BRIGHT = 0xF000F0;

    /** Floor markings, the neon sign outside, the status panel inside and, during a repair, warning lights. */
    /**
     * The showcase: trophy shelves down the side walls, each holding one of your golems in miniature under a warm
     * spotlight, turning gently, with its name on the shelf edge.
     */
    private void renderShowcase(GarageControllerBlockEntity garage, float time, float partial, PoseStack pose,
                                MultiBufferSource buffers) {
        Level level = garage.getLevel();
        BlockPos min = garage.getBayMin();
        BlockPos max = garage.getBayMax();
        if (level == null || min == null || max == null) {
            return;
        }
        int cap = garage.showcaseSlots();
        BlockPos origin = garage.getBlockPos();
        Direction f = garage.getBlockState().getValue(com.xtrip.golemgarage.block.GarageControllerBlock.FACING);
        boolean depthIsZ = f.getAxis() == Direction.Axis.Z;
        float shelfY = min.getY() + Math.min(1.6f, (max.getY() - min.getY()) * 0.45f) - origin.getY();
        float room = max.getY() + 1 - origin.getY() - shelfY - 0.2f;
        int perWall = (cap + 1) / 2;
        float a0 = depthIsZ ? min.getZ() : min.getX();
        float len = (depthIsZ ? max.getZ() : max.getX()) + 1 - a0;
        for (int i = 0; i < cap; i++) {
            GolemEntity golem = garage.showcaseGolem(i);
            if (golem == null) {
                continue;
            }
            int side = i % 2;
            int k = i / 2;
            int onWall = side == 0 ? perWall : cap / 2;
            float along = a0 + (k + 1) * len / (onWall + 1);
            // Wall position across the room, and which way is "into the room".
            float across = side == 0 ? (depthIsZ ? min.getX() : min.getZ()) + 0.34f
                    : (depthIsZ ? max.getX() : max.getZ()) + 1 - 0.34f;
            float inward = side == 0 ? 1 : -1;
            float wx = (depthIsZ ? across : along) - origin.getX();
            float wz = (depthIsZ ? along : across) - origin.getZ();
            BlockPos at = BlockPos.containing(wx + origin.getX(), shelfY + origin.getY() + 0.5, wz + origin.getZ());
            int light = LevelRenderer.getLightColor(level, at);
            // The shelf and its brackets.
            var vc = buffers.getBuffer(RenderType.entityCutoutNoCull(GarageSkin.TEX));
            float sw = 0.42f, sd = 0.32f;
            float bx0 = depthIsZ ? wx - sd : wx - sw, bx1 = depthIsZ ? wx + sd : wx + sw;
            float bz0 = depthIsZ ? wz - sw : wz - sd, bz1 = depthIsZ ? wz + sw : wz + sd;
            GarageSkin.box(vc, pose.last(), bx0, shelfY - 0.07f, bz0, bx1, shelfY, bz1, GarageSkin.RUST, GarageSkin.BEAM_PLANKS, light);
            for (int b = -1; b <= 1; b += 2) {
                float o = b * sw * 0.7f;
                float cx = depthIsZ ? wx - inward * 0.18f : wx + o, cz = depthIsZ ? wz + o : wz - inward * 0.18f;
                GarageSkin.box(vc, pose.last(), cx - 0.03f, shelfY - 0.4f, cz - 0.03f, cx + 0.03f, shelfY - 0.07f, cz + 0.03f,
                        GarageSkin.SOOT, GarageSkin.SOOT, light);
            }
            // The golem, small enough to fit under the roof, swinging gently to and fro.
            float scale = Math.min(0.32f, room / Math.max(1f, golem.getBbHeight()));
            float face = depthIsZ ? (inward > 0 ? -90f : 90f) : (inward > 0 ? 0f : 180f);
            float yaw = face + 25f * Mth.sin((time + i * 40) * 0.02f);
            golem.tickCount = (int) level.getGameTime();
            golem.setYRot(yaw);
            golem.yRotO = yaw;
            golem.yBodyRot = yaw;
            golem.yBodyRotO = yaw;
            golem.yHeadRot = yaw;
            golem.yHeadRotO = yaw;
            golem.setXRot(0);
            ShowcaseLook.add(new net.minecraft.world.phys.AABB(wx + origin.getX() - 0.35, shelfY + origin.getY(),
                    wz + origin.getZ() - 0.35, wx + origin.getX() + 0.35, shelfY + origin.getY() + golem.getBbHeight() * scale + 0.1,
                    wz + origin.getZ() + 0.35), golem);
            pose.pushPose();
            pose.translate(wx, shelfY, wz);
            pose.scale(scale, scale, scale);
            entities.render(golem, 0, 0, 0, yaw, partial, pose, buffers, trophyLight(light));
            pose.popPose();
            // Spotlight from above.
            var glow = buffers.getBuffer(GlowRenderType.GLOW);
            softGlow(glow, pose.last().pose(), new Vec3(wx, shelfY + golem.getBbHeight() * scale + 0.15, wz), 0.35f,
                    new float[]{1f, 0.85f, 0.55f}, 0.35f);
            softGlow(glow, pose.last().pose(), new Vec3(wx, shelfY + 0.02, wz), 0.5f, new float[]{1f, 0.8f, 0.5f}, 0.22f);
            // Name plate on the shelf edge.
            Component name = golem.hasCustomName() && golem.getCustomName() != null ? golem.getCustomName()
                    : Component.translatable("entity.golemgarage.golem");
            String rank = golem.rank() > 0 ? " " + "^".repeat(golem.rank()) : "";
            String label = font.plainSubstrByWidth(name.getString(), 70) + rank;
            pose.pushPose();
            float ex = depthIsZ ? wx + inward * (sd + 0.005f) : wx, ez = depthIsZ ? wz : wz + inward * (sd + 0.005f);
            pose.translate(ex, shelfY - 0.035f, ez);
            pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(depthIsZ ? (inward > 0 ? 90f : -90f) : (inward > 0 ? 0f : 180f)));
            pose.scale(0.0075f, -0.0075f, 0.0075f);
            font.drawInBatch(label, -font.width(label) / 2f, -4, golem.rank() > 0 ? 0xFFFFC14A : 0xFFF0E6D0, false,
                    pose.last().pose(), buffers, net.minecraft.client.gui.Font.DisplayMode.NORMAL, 0, 0xF000F0);
            pose.popPose();
        }
    }

    /** Statues get a little extra light so they read as lit trophies. */
    private static int trophyLight(int light) {
        int block = Math.max(12, (light >> 4) & 0xF);
        int sky = (light >> 20) & 0xF;
        return net.minecraft.client.renderer.LightTexture.pack(block, sky);
    }

    private void renderFormed(GarageControllerBlockEntity garage, float time, PoseStack pose, MultiBufferSource buffers) {
        Level level = garage.getLevel();
        BlockPos origin = garage.getBlockPos();
        BlockPos min = garage.getBayMin();
        BlockPos max = garage.getBayMax();
        GarageSkin.render(garage, blocks, time, pose, buffers);
        if (min != null && max != null) {
            int floorLight = LevelRenderer.getLightColor(level, min);
            float y = min.getY() - origin.getY();
            float x0 = min.getX() - origin.getX() + 0.18f, x1 = max.getX() + 1 - origin.getX() - 0.18f;
            float z0 = min.getZ() - origin.getZ() + 0.18f, z1 = max.getZ() + 1 - origin.getZ() - 0.18f;
            float w = 0.09f;
            BlockState yellow = Blocks.YELLOW_CONCRETE.defaultBlockState();
            slab(pose, buffers, yellow, x0, y, z0, x1, z0 + w, floorLight);
            slab(pose, buffers, yellow, x0, y, z1 - w, x1, z1, floorLight);
            slab(pose, buffers, yellow, x0, y, z0, x0 + w, z1, floorLight);
            slab(pose, buffers, yellow, x1 - w, y, z0, x1, z1, floorLight);

            // Workshop lanterns hanging on chains near the corners, swaying a little.
            float roof = max.getY() + 1 - origin.getY();
            BlockState lantern = Blocks.LANTERN.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true);
            float[][] spots = {{x0 + 0.55f, z0 + 0.55f}, {x1 - 0.55f, z0 + 0.55f}, {x0 + 0.55f, z1 - 0.55f}, {x1 - 0.55f, z1 - 0.55f}};
            for (int k = 0; k < spots.length; k++) {
                pose.pushPose();
                pose.translate(spots[k][0], roof, spots[k][1]);
                pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(3f * Mth.sin(time * 0.05f + k * 1.7f)));
                pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(2f * Mth.cos(time * 0.043f + k)));
                chain(pose, buffers, 0, -0.6, 0, 0, FULL_BRIGHT - 0x500000);
                pose.translate(-0.5, -1.6, -0.5);
                blocks.renderSingleBlock(lantern, pose, buffers, FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
                // A warm, gently flickering glow round the flame.
                float flick = 0.85f + 0.1f * Mth.sin(time * 0.37f + k * 2f) + 0.05f * Mth.sin(time * 1.3f + k);
                VertexConsumer glow = buffers.getBuffer(GlowRenderType.GLOW);
                Matrix4f lm = pose.last().pose();
                Vec3 flame = new Vec3(0.5, 0.3, 0.5);
                softGlow(glow, lm, flame, 0.75f, new float[]{1f, 0.6f, 0.22f}, 0.35f * flick);
                softGlow(glow, lm, flame, 0.3f, new float[]{1f, 0.82f, 0.5f}, 0.5f * flick);
                pose.popPose();
            }
        }

        Direction out = garage.outside();
        Direction in = out.getOpposite();
        long formedFor = garage.formedFor((long) time);
        boolean flickerOn = formedFor > 40 || ((formedFor * 7919L) >> 2) % 5 < 2;
        boolean busy = garage.isBusy();
        int pct = Math.round(100f * garage.getProgress() / Math.max(1, garage.getRequired()));

        // Outside: a neon sign on the wall above the controller.
        pose.pushPose();
        faceWall(pose, out, 2.05f);
        // A board that suits the building, with flickering neon.
        SignLook look = SignLook.of(garage.style());
        GarageSkin.box(buffers.getBuffer(RenderType.entityCutoutNoCull(GarageSkin.TEX)), pose.last(),
                -1.5f, -0.52f, 0.004f, 1.5f, 0.52f, 0.055f, look.board, look.edge, 0xD000D0);
        float neon = flickerOn ? 0.8f + 0.2f * Mth.sin(time * 0.9f) * Mth.sin(time * 0.31f) : 0.12f;
        frame(buffers.getBuffer(GlowRenderType.GLOW), pose.last().pose(), -1.4f, -0.45f, 1.4f, 0.45f, 0.06f, 0.035f,
                (look.lit >> 16 & 255) / 255f * neon, (look.lit >> 8 & 255) / 255f * neon, (look.lit & 255) / 255f * neon, 0.9f);
        text(pose, buffers, Component.translatable("golemgarage.sign.title"), 0f, 0.1f, 2.5f, 0.06f,
                flickerOn ? look.lit : 0x3A3436, flickerOn ? look.halo : 0x120E10);
        Component status = busy ? Component.translatable("golemgarage.sign.repairing", pct)
                : Component.translatable("golemgarage.sign.open_tier", Component.translatable("golemgarage.tier." + garage.tier()));
        boolean blink = !busy || ((int) (time / 10)) % 2 == 0;
        text(pose, buffers, status, 0f, -0.25f, 1.2f, 0.06f,
                busy ? (blink ? 0xFFC04A : 0xA0701C) : 0x7CFF8A, busy ? 0x6A3A00 : 0x0E5A1A);
        if (busy) {
            beacon(pose, buffers, 0f, 0.62f, 0.12f, time);
        }
        pose.popPose();

        // Inside: a status panel above the controller, readable through the windows too.
        pose.pushPose();
        faceWall(pose, in, 1.55f);
        slabXY(pose, buffers, Blocks.BLACK_CONCRETE.defaultBlockState(), -0.7f, -0.28f, 0.7f, 0.28f, 0.04f);
        Matrix4f m = pose.last().pose();
        VertexConsumer glow2 = buffers.getBuffer(GlowRenderType.GLOW);
        frame(glow2, m, -0.66f, -0.24f, 0.66f, 0.24f, 0.05f, 0.025f, 0.35f, 0.9f, 1f, 0.7f);
        float fill = busy ? Mth.clamp(pct / 100f, 0f, 1f) : 1f;
        float r = busy ? 1f : 0.3f, g = busy ? 0.7f : 1f, b = busy ? 0.2f : 0.45f;
        rect(glow2, m, -0.58f, -0.16f, -0.58f + 1.16f * fill, -0.04f, 0.052f, r, g, b, busy ? 0.75f : 0.35f);
        text(pose, buffers, busy ? Component.literal(pct + "%") : Component.translatable("golemgarage.sign.ready"),
                0f, 0.12f, 0.5f, 0.055f, busy ? 0xFFC04A : 0x7CFF8A, 0x10202A);
        if (busy) {
            beacon(pose, buffers, 0f, 1.05f, 0.12f, time + 20);
        }
        pose.popPose();
    }

    /** The sign's board and the colour of its neon, by style. */
    private record SignLook(int board, int edge, int lit, int halo) {
        static SignLook of(com.xtrip.golemgarage.block.GarageStyle s) {
            return switch (s) {
                case SHOWROOM -> new SignLook(GarageShell.DARK, GarageShell.GRAPHITE, 0x7FE4FF, 0x0A3A5C);
                case BUNKER -> new SignLook(GarageShell.DARK, GarageShell.CONCRETE, 0xFFC93C, 0x4A3000);
                case BARN -> new SignLook(GarageSkin.BEAM_PLANKS, GarageShell.WHITE, 0xFFF0CC, 0x5A1E14);
                default -> new SignLook(GarageSkin.SIGN, GarageSkin.RUST, 0xFF8A2A, 0x5A1400);
            };
        }
    }

    /** Moves the pose onto the outer face of the wall block above the controller, looking out along dir. */
    private static void faceWall(PoseStack pose, Direction dir, float height) {
        pose.translate(0.5, height, 0.5);
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-dir.toYRot()));
        pose.translate(0, 0, 0.5);
    }

    /** Neon text centred at (x, y), scaled to the given width, lying just off the wall. */
    private void text(PoseStack pose, MultiBufferSource buffers, Component text, float x, float y, float width, float z,
                      int color, int outline) {
        FormattedCharSequence seq = text.getVisualOrderText();
        int px = Math.max(1, font.width(seq));
        float scale = Math.min(width / px, 0.035f);
        pose.pushPose();
        pose.translate(x, y, z);
        pose.scale(scale, -scale, scale);
        font.drawInBatch8xOutline(seq, -px / 2f, -4f, color, outline, pose.last().pose(), buffers, FULL_BRIGHT);
        pose.popPose();
    }

    /** A spinning amber warning light on a small housing at (x, y) on the wall. */
    private void beacon(PoseStack pose, MultiBufferSource buffers, float x, float y, float z, float time) {
        pose.pushPose();
        pose.translate(x - 0.1, y - 0.1, 0);
        pose.scale(0.2f, 0.2f, 0.2f);
        blocks.renderSingleBlock(Blocks.ORANGE_STAINED_GLASS.defaultBlockState(), pose, buffers, FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        Matrix4f m = pose.last().pose();
        VertexConsumer glow = buffers.getBuffer(GlowRenderType.GLOW);
        Vec3 c = new Vec3(x, y, z);
        float a = time * 0.22f;
        for (int i = 0; i < 2; i++) {
            double ang = a + i * Math.PI;
            Vec3 tip = c.add(Math.cos(ang) * 1.3, 0, Math.sin(ang) * 1.3);
            beam(glow, m, c, tip, 0.09f, 1f, 0.55f, 0.1f, 0.35f);
        }
        rect(glow, m, x - 0.16f, y - 0.16f, x + 0.16f, y + 0.16f, z + 0.11f, 1f, 0.6f, 0.15f,
                0.25f + 0.2f * Mth.sin(time * 0.5f));
    }

    /** A thin flat slab of a block on the floor, from (x0, z0) to (x1, z1). */
    private void slab(PoseStack pose, MultiBufferSource buffers, BlockState state, float x0, float y, float z0,
                      float x1, float z1, int light) {
        pose.pushPose();
        pose.translate(x0, y + 0.002f, z0);
        pose.scale(x1 - x0, 0.012f, z1 - z0);
        blocks.renderSingleBlock(state, pose, buffers, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    /** A thin board of a block lying flat against the wall (in the wall's own x/y), depth d. */
    private void slabXY(PoseStack pose, MultiBufferSource buffers, BlockState state, float x0, float y0, float x1, float y1, float d) {
        pose.pushPose();
        pose.translate(x0, y0, 0.002f);
        pose.scale(x1 - x0, y1 - y0, d);
        blocks.renderSingleBlock(state, pose, buffers, FULL_BRIGHT - 0x500000, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    private void hazardRing(PoseStack pose, MultiBufferSource buffers, double cx, double cy, double cz, int light) {
        BlockState yellow = Blocks.YELLOW_CONCRETE.defaultBlockState();
        BlockState black = Blocks.BLACK_CONCRETE.defaultBlockState();
        float in = 0.84f, outer = 1.04f, seg = 0.26f;
        int n = Math.round(2 * outer / seg);
        float y = (float) cy;
        for (int i = 0; i < n; i++) {
            float a = (float) (-outer + i * seg);
            float b = a + seg;
            BlockState s = i % 2 == 0 ? yellow : black;
            slab(pose, buffers, s, (float) cx + a, y, (float) cz - outer, (float) cx + b, (float) cz - in, light);
            slab(pose, buffers, s, (float) cx + a, y, (float) cz + in, (float) cx + b, (float) cz + outer, light);
            slab(pose, buffers, s, (float) cx - outer, y, (float) cz + a, (float) cx - in, (float) cz + b, light);
            slab(pose, buffers, s, (float) cx + in, y, (float) cz + a, (float) cx + outer, (float) cz + b, light);
        }
    }

    /** A glowing rectangle in the wall plane at depth z. */
    private static void rect(VertexConsumer vc, Matrix4f m, float x0, float y0, float x1, float y1, float z,
                             float r, float g, float b, float a) {
        vc.addVertex(m, x0, y0, z).setColor(r, g, b, a);
        vc.addVertex(m, x1, y0, z).setColor(r, g, b, a);
        vc.addVertex(m, x1, y1, z).setColor(r, g, b, a);
        vc.addVertex(m, x0, y1, z).setColor(r, g, b, a);
        vc.addVertex(m, x0, y1, z).setColor(r, g, b, a);
        vc.addVertex(m, x1, y1, z).setColor(r, g, b, a);
        vc.addVertex(m, x1, y0, z).setColor(r, g, b, a);
        vc.addVertex(m, x0, y0, z).setColor(r, g, b, a);
    }

    /** A glowing outline in the wall plane. */
    private static void frame(VertexConsumer vc, Matrix4f m, float x0, float y0, float x1, float y1, float z, float t,
                              float r, float g, float b, float a) {
        rect(vc, m, x0, y0, x1, y0 + t, z, r, g, b, a);
        rect(vc, m, x0, y1 - t, x1, y1, z, r, g, b, a);
        rect(vc, m, x0, y0 + t, x0 + t, y1 - t, z, r, g, b, a);
        rect(vc, m, x1 - t, y0 + t, x1, y1 - t, z, r, g, b, a);
    }

    /** A beam made of two crossed quads, drawn from both sides. */
    private static void beam(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, float width,
                             float r, float g, float bl, float alpha) {
        Vector3f dir = new Vector3f((float) (b.x - a.x), (float) (b.y - a.y), (float) (b.z - a.z));
        if (dir.lengthSquared() < 1e-6) {
            return;
        }
        Vector3f side = new Vector3f(dir).cross(0, 1, 0);
        if (side.lengthSquared() < 1e-6) {
            side.set(1, 0, 0);
        }
        side.normalize(width);
        Vector3f up = new Vector3f(dir).cross(side).normalize(width);
        quad(vc, m, a, b, side, r, g, bl, alpha);
        quad(vc, m, a, b, up, r, g, bl, alpha);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, Vector3f off,
                             float r, float g, float bl, float alpha) {
        float ax = (float) a.x, ay = (float) a.y, az = (float) a.z;
        float bx = (float) b.x, by = (float) b.y, bz = (float) b.z;
        // Front face.
        vc.addVertex(m, ax - off.x, ay - off.y, az - off.z).setColor(r, g, bl, alpha);
        vc.addVertex(m, ax + off.x, ay + off.y, az + off.z).setColor(r, g, bl, alpha);
        vc.addVertex(m, bx + off.x, by + off.y, bz + off.z).setColor(r, g, bl, alpha);
        vc.addVertex(m, bx - off.x, by - off.y, bz - off.z).setColor(r, g, bl, alpha);
        // Back face.
        vc.addVertex(m, bx - off.x, by - off.y, bz - off.z).setColor(r, g, bl, alpha);
        vc.addVertex(m, bx + off.x, by + off.y, bz + off.z).setColor(r, g, bl, alpha);
        vc.addVertex(m, ax + off.x, ay + off.y, az + off.z).setColor(r, g, bl, alpha);
        vc.addVertex(m, ax - off.x, ay - off.y, az - off.z).setColor(r, g, bl, alpha);
    }

    /** A thin square ring around the golem at height y. */
    private static void ring(VertexConsumer vc, Matrix4f m, double cx, double y, double cz, double half,
                             float r, float g, float b, float alpha) {
        float t = 0.05f;
        float x0 = (float) (cx - half), x1 = (float) (cx + half);
        float z0 = (float) (cz - half), z1 = (float) (cz + half);
        float yy = (float) y;
        band(vc, m, x0, z0, x1, z0 + t, yy, r, g, b, alpha);
        band(vc, m, x0, z1 - t, x1, z1, yy, r, g, b, alpha);
        band(vc, m, x0, z0, x0 + t, z1, yy, r, g, b, alpha);
        band(vc, m, x1 - t, z0, x1, z1, yy, r, g, b, alpha);
    }

    private static void band(VertexConsumer vc, Matrix4f m, float x0, float z0, float x1, float z1, float y,
                             float r, float g, float b, float a) {
        vc.addVertex(m, x0, y, z0).setColor(r, g, b, a);
        vc.addVertex(m, x0, y, z1).setColor(r, g, b, a);
        vc.addVertex(m, x1, y, z1).setColor(r, g, b, a);
        vc.addVertex(m, x1, y, z0).setColor(r, g, b, a);
        vc.addVertex(m, x1, y, z0).setColor(r, g, b, a);
        vc.addVertex(m, x1, y, z1).setColor(r, g, b, a);
        vc.addVertex(m, x0, y, z1).setColor(r, g, b, a);
        vc.addVertex(m, x0, y, z0).setColor(r, g, b, a);
    }

    @Override
    public boolean shouldRenderOffScreen(GarageControllerBlockEntity garage) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 96;
    }

    @Override
    public AABB getRenderBoundingBox(GarageControllerBlockEntity garage) {
        if (garage.getBayMin() != null && garage.getBayMax() != null) {
            return new AABB(Vec3.atLowerCornerOf(garage.getBayMin()), Vec3.atLowerCornerOf(garage.getBayMax()).add(1, 1, 1))
                    .minmax(new AABB(garage.getBlockPos())).inflate(3).expandTowards(0, 6, 0);
        }
        return new AABB(garage.getBlockPos()).inflate(10);
    }
}
