package com.xtrip.golemgarage.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.xtrip.golemgarage.GolemGarage;
import com.xtrip.golemgarage.entity.CarEngine;
import com.xtrip.golemgarage.entity.CarWheels;
import com.xtrip.golemgarage.entity.RigEntity;
import com.xtrip.golemgarage.entity.RigVariant;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Draws the rigs: the car idling in a finished Garage, the one on its lift, the ones you drive and their items. The
 * shapes come from {@link CarShapes}; this adds what moves: wheels, steering, gauges, engine shake, lights and guns.
 */
public final class CarModel {
    static final ResourceLocation TEX = ResourceLocation.fromNamespaceAndPath(GolemGarage.MOD_ID, "textures/entity/car.png");
    /** Garage skin tiles other machines borrow. */
    static final int GEAR = 25, CHROME = 27, BLADE = 36;

    /**
     * What to draw: which rig, the upgrades fitted, how far the wheels have turned, where the turret points, whether
     * the engine runs, a backfire or nitro flame, and a cannon flash (0 to 1).
     */
    public record Options(RigVariant variant, boolean ram, boolean turret, boolean plating, float wheelAngle,
                          float turretYaw, boolean engine, boolean backfire, boolean boost, float flash) {
        public Options(boolean ram, boolean turret, boolean plating, float wheelAngle, float turretYaw, boolean engine,
                       boolean backfire) {
            this(RigVariant.WAR_RIG, ram, turret, plating, wheelAngle, turretYaw, engine, backfire, false, 0f);
        }
    }

    /**
     * How it's being driven: speed and fuel from 0 to 1 for the gauges, steering from -1 (left) to 1, the body's lean
     * and pitch in degrees, and whether it's braking.
     */
    public record Drive(float speed, float fuel, float steer, float roll, float pitch, boolean brake) {
        static final Drive PARKED = new Drive(0, 0.6f, 0, 0, 0, false);
    }

    private CarModel() {
    }

    // Set around one render call.
    private static int paint = -1;
    private static int gadgets = 0;
    private static boolean lights = true, near = true;
    private static Drive drive = Drive.PARKED;

    /** How much of a rig has been built, for one on the car lift. A null stage draws all of it. */
    public record Stage(CarEngine engine, int wheels, boolean body) {
    }

    private static Stage stage;
    private static CarWheels wheelKind = CarWheels.STOCK;
    private static CarEngine engineKind = CarEngine.STOCK;
    private static int wheelsDrawn;

    /** Draws a rig with these wheels and this engine; on the lift, only as far as it's built. */
    public static void with(CarEngine engine, CarWheels wheels, Stage built, Runnable draw) {
        stage = built;
        engineKind = engine;
        wheelKind = wheels;
        wheelsDrawn = 0;
        try {
            draw.run();
        } finally {
            stage = null;
            wheelKind = CarWheels.STOCK;
            engineKind = CarEngine.STOCK;
        }
    }

    /** Draws a rig as it's being driven; from far off, without what's inside it. */
    public static void driven(Drive d, boolean close, Runnable draw) {
        drive = d;
        near = close;
        try {
            draw.run();
        } finally {
            drive = Drive.PARKED;
            near = true;
        }
    }

    /** Whether the next wheel, track or skirt is fitted yet. */
    private static boolean nextWheel() {
        return stage == null || wheelsDrawn++ < stage.wheels();
    }

    /** The paint for a spray-can finish id ("flames", ...), or -1. */
    public static int finishTile(String finish) {
        return switch (finish) {
            case "flames" -> CarMesh.FINISH;
            case "hazard" -> CarMesh.FINISH + 1;
            case "rust" -> CarMesh.FINISH + 2;
            case "camo" -> CarMesh.FINISH + 3;
            case "chrome" -> CarMesh.FINISH + 4;
            case "tiger" -> CarMesh.FINISH + 5;
            default -> tint(finish);
        };
    }

    /** Marks a paint number as a color rather than a pattern. */
    public static final int COLOR = 0x1000000;

    /** "#rrggbb" from the car lift's paint shop, or -1 for factory paint. */
    private static int tint(String finish) {
        if (finish.length() == 7 && finish.charAt(0) == '#') {
            try {
                return COLOR | Integer.parseInt(finish.substring(1), 16) & 0xFFFFFF;
            } catch (NumberFormatException e) {
                return -1;
            }
        }
        return -1;
    }

    public static void render(BlockRenderDispatcher blocks, PoseStack pose, MultiBufferSource buffers, int light,
                              float time, Options o) {
        render(blocks, pose, buffers, light, time, o, -1);
    }

    public static void render(BlockRenderDispatcher blocks, PoseStack pose, MultiBufferSource buffers, int light,
                              float time, Options o, int paintTile) {
        render(blocks, pose, buffers, light, time, o, paintTile, 0, true);
    }

    public static void render(BlockRenderDispatcher blocks, PoseStack pose, MultiBufferSource buffers, int light,
                              float time, Options o, int paintTile, int gadgetBits, boolean lightsOn) {
        paint = paintTile;
        gadgets = gadgetBits;
        lights = lightsOn;
        try {
            draw(pose, buffers, light, time, o);
        } finally {
            paint = -1;
            gadgets = 0;
            lights = true;
        }
    }

    // =================================================================== quads to the screen
    private static void put(CarMesh m, PoseStack pose, MultiBufferSource buffers, int light, int lit) {
        put(m.quads, buffers.getBuffer(RenderType.entityCutoutNoCull(TEX)), pose.last(), light, lit);
    }

    /** lit: a bit for each kind of lamp that's on. */
    private static void put(List<CarMesh.Quad> quads, VertexConsumer vc, PoseStack.Pose p, int light, int lit) {
        for (int n = 0; n < quads.size(); n++) {
            CarMesh.Quad q = quads.get(n);
            int l = q.glow() != 0 && (lit >> q.glow() & 1) != 0 ? 0xF000F0 : light;
            if (q.mat() < 8 && paint >= COLOR) {
                // Bare, rusty metal first, then the color over it wherever the paint has held.
                quad(q, CarMesh.METAL + (q.mat() & 1), 0xFFFFFF, vc, p, l);
                quad(q, CarMesh.COAT + (q.mat() & 1), paint, vc, p, l);
            } else {
                quad(q, q.mat() < 8 && paint >= 0 ? paint : q.mat(), 0xFFFFFF, vc, p, l);
            }
        }
    }

    private static void quad(CarMesh.Quad q, int mat, int color, VertexConsumer vc, PoseStack.Pose p, int light) {
        boolean big = mat < 100;
        float size = big ? 0.125f : 0.0625f;
        float u0 = big ? mat % 8 * size : (mat - 100) % 16 * size, v0 = big ? mat / 8 * size : 0.5f + (mat - 100) / 16 * size;
        int c = 0xFF000000 | Math.round((color >> 16 & 255) * q.shade()) << 16 | Math.round((color >> 8 & 255) * q.shade()) << 8 | Math.round((color & 255) * q.shade());
        float[] x = q.p(), t = q.uv();
        for (int i = 0; i < 4; i++) {
            float u = Mth.clamp(t[i * 2], 0.002f, 0.998f), v = Mth.clamp(t[i * 2 + 1], 0.002f, 0.998f);
            vc.addVertex(p, x[i * 3], x[i * 3 + 1], x[i * 3 + 2]).setColor(c).setUv(u0 + u * size, v0 + v * size)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, q.nx(), q.ny(), q.nz());
        }
    }

    // =================================================================== a whole rig
    private static void draw(PoseStack pose, MultiBufferSource buffers, int light, float time, Options o) {
        RigVariant v = o.variant();
        CarShapes.Plan p = CarShapes.plan(v);
        boolean body = stage == null || stage.body(), on = o.engine();
        // The Skimmer rides on a cushion of air; the others stand on their wheels.
        pose.pushPose();
        if (v == RigVariant.SKIMMER && on) {
            pose.translate(0, 0.05f + 0.02f * Mth.sin(time * 0.35f), 0);
        }
        running(pose, buffers, light, o);

        // The body leans and dips on its springs, about the seats so the driver stays put.
        pose.pushPose();
        pose.translate(p.seatX(), p.floor(), 0);
        float idle = on ? v == RigVariant.WAR_RIG ? 1f : 0.55f : 0f;
        pose.translate(0, idle * (0.0035f * Mth.sin(time * 2.7f) + 0.002f * Mth.sin(time * 5.3f)), 0);
        pose.mulPose(Axis.XP.rotationDegrees(drive.roll() + idle * 0.16f * Mth.sin(time * 2.1f)));
        pose.mulPose(Axis.ZP.rotationDegrees(drive.pitch()));
        pose.translate(-p.seatX(), -p.floor(), 0);
        int lit = (lights && on ? 1 << CarMesh.HEAD | 1 << CarMesh.REAR : 0) | (drive.brake() ? 1 << CarMesh.REAR : 0) | (on ? 1 << CarMesh.DASH : 0);
        if (!body) {
            put(CarShapes.frame(v), pose, buffers, light, lit);
            steering(pose, buffers, light, p, v);
            if (stage.engine() != null) {
                pose.pushPose();
                boolean back = v == RigVariant.JUGGERNAUT || v == RigVariant.SKIMMER;
                pose.translate(back ? -0.8f : 0.86f, p.floor() - 0.02f, 0);
                put(CarShapes.engine(stage.engine()), pose, buffers, light, lit);
                pose.popPose();
            }
            pose.popPose();
            pose.popPose();
            return;
        }
        put(CarShapes.body(v, engineKind), pose, buffers, light, lit);
        if (near) {
            put(CarShapes.cabin(v), pose, buffers, light, lit);
            steering(pose, buffers, light, p, v);
            dials(pose, buffers, light, lit, p, time, on);
        }
        if (v == RigVariant.INTERCEPTOR || v == RigVariant.WAR_RIG && engineKind != CarEngine.STOCK) {
            pose.pushPose();
            pose.translate(v == RigVariant.INTERCEPTOR ? 1.02f : 1.04f, v == RigVariant.INTERCEPTOR ? 0.69f : 0.9f, 0);
            pose.mulPose(Axis.XP.rotationDegrees(on ? time * (26f + 40f * drive.speed()) % 360 : 0));
            put(CarShapes.pulley(), pose, buffers, light, lit);
            pose.popPose();
        }
        if (v == RigVariant.JUGGERNAUT) {
            pose.pushPose();
            pose.translate(-0.4f, 0.94f, 0);
            pose.mulPose(Axis.YP.rotationDegrees(o.turretYaw()));
            put(CarShapes.turretTop(), pose, buffers, light, lit);
            pose.translate(-0.16f * o.flash(), 0, 0);
            put(CarShapes.gun(), pose, buffers, light, lit);
            if (o.flash() > 0) {
                GarageControllerRenderer.softGlow(buffers.getBuffer(GlowRenderType.GLOW), pose.last().pose(), new Vec3(1.95, 0.445, 0), 0.6f * o.flash() + 0.2f,
                        new float[]{1f, 0.75f, 0.3f}, o.flash());
            }
            pose.popPose();
        } else if (o.turret()) {
            float[] at = CarShapes.turretAt(v);
            pose.pushPose();
            pose.translate(at[0], at[1], 0);
            pose.mulPose(Axis.YP.rotationDegrees(o.turretYaw()));
            put(CarShapes.gunTurret(), pose, buffers, light, lit);
            pose.popPose();
        }
        if (v == RigVariant.SKIMMER) {
            pose.pushPose();
            pose.translate(-1.12f, 1.0f, 0);
            pose.mulPose(Axis.XP.rotationDegrees((on ? time * 55f : time * 2f) % 360));
            put(CarShapes.fan(), pose, buffers, light, lit);
            pose.popPose();
        }
        if (o.ram()) {
            put(CarShapes.ram(v), pose, buffers, light, lit);
        }
        if (o.plating()) {
            put(CarShapes.plating(v), pose, buffers, light, lit);
        }
        if ((gadgets & RigEntity.HARPOON) != 0) {
            put(CarShapes.harpoon(v), pose, buffers, light, lit);
        }
        if ((gadgets & RigEntity.SMOKE) != 0) {
            put(CarShapes.smoke(v), pose, buffers, light, lit);
        }
        if ((gadgets & RigEntity.SPIKES) != 0) {
            put(CarShapes.spikes(v), pose, buffers, light, lit);
        }
        if ((gadgets & RigEntity.RACK) != 0) {
            put(CarShapes.rack(v), pose, buffers, light, lit);
        }
        // Glass last, so everything behind it shows.
        VertexConsumer glass = buffers.getBuffer(RenderType.entityTranslucent(TEX));
        put(CarShapes.body(v, engineKind).glass, glass, pose.last(), light, 0);
        glow(pose, buffers, time, o, v);
        pose.popPose();
        pose.popPose();
    }

    private static void running(PoseStack pose, MultiBufferSource buffers, int light, Options o) {
        RigVariant v = o.variant();
        CarShapes.Plan p = CarShapes.plan(v);
        float spin = o.wheelAngle();
        if (v == RigVariant.SKIMMER) {
            if (nextWheel()) {
                put(CarShapes.skirt(), pose, buffers, light, 0);
            }
            return;
        }
        if (v == RigVariant.JUGGERNAUT) {
            for (int side = -1; side <= 1; side += 2) {
                if (!nextWheel()) {
                    continue;
                }
                pose.pushPose();
                if (side < 0) {
                    pose.mulPose(Axis.YP.rotationDegrees(180));
                }
                put(CarShapes.track(), pose, buffers, light, 0);
                for (int k = 0; k < 5; k++) {
                    pose.pushPose();
                    pose.translate(-0.96f + k * 0.48f, 0.2f, 0.8f);
                    pose.mulPose(Axis.ZP.rotationDegrees(-spin * side * 1.6f % 360));
                    put(CarShapes.roadWheel(wheelKind == CarWheels.SPIKED), pose, buffers, light, 0);
                    pose.popPose();
                }
                pose.popPose();
            }
            return;
        }
        for (int axle = 0; axle < 2; axle++) {
            float[] a = axle == 0 ? p.front() : p.rear();
            CarMesh m = CarShapes.wheel(a[1], a[3], wheelKind);
            for (int side = 1; side >= -1; side -= 2) {
                if (!nextWheel()) {
                    continue;
                }
                pose.pushPose();
                pose.translate(a[0], a[1], a[2] * side);
                pose.mulPose(Axis.YP.rotationDegrees((side < 0 ? 180 : 0) - (axle == 0 ? drive.steer() * 26f : 0)));
                pose.mulPose(Axis.ZP.rotationDegrees(-spin * side * 0.2f / a[1] % 360));
                put(m, pose, buffers, light, 0);
                pose.popPose();
            }
        }
    }

    /** Moves the pose to the steering wheel: x back to front along the column, turned as far as it's steered. */
    static void toWheel(PoseStack pose, CarShapes.Plan p) {
        pose.translate(p.wheelX(), p.wheelY(), -CarShapes.SEAT_Z);
        pose.mulPose(Axis.ZP.rotationDegrees(-CarShapes.STEER_TILT));
        pose.mulPose(Axis.XP.rotationDegrees(drive.steer() * 105f));
    }

    private static void steering(PoseStack pose, MultiBufferSource buffers, int light, CarShapes.Plan p, RigVariant v) {
        pose.pushPose();
        toWheel(pose, p);
        put(CarShapes.steering(v), pose, buffers, light, 0);
        pose.popPose();
    }

    private static void dials(PoseStack pose, MultiBufferSource buffers, int light, int lit, CarShapes.Plan p, float time, boolean on) {
        float x = p.dash() - 0.051f, y = p.seatY() + 0.41f;
        for (int k = 0; k < 2; k++) {
            float t = k == 0 ? Mth.clamp(drive.speed() + (on ? 0.02f * Mth.sin(time * 1.9f) * drive.speed() : 0), 0, 1) : on ? Mth.clamp(drive.fuel(), 0, 1) : 0;
            pose.pushPose();
            pose.translate(x, y, -CarShapes.SEAT_Z + (k == 0 ? -0.062f : 0.062f));
            pose.mulPose(Axis.XP.rotationDegrees(-130 + 260 * t));
            put(CarShapes.needle(), pose, buffers, light, lit);
            pose.popPose();
        }
        // The little golem on the dash nods along with the bumps and leans out of the corners.
        pose.pushPose();
        pose.translate(p.dash() + 0.06f, p.seatY() + 0.384f, 0.02f);
        put(CarShapes.bobbleBody(), pose, buffers, light, lit);
        pose.translate(0, 0.044f, 0);
        pose.mulPose(Axis.ZP.rotationDegrees((on ? 5f + 9f * drive.speed() : 0) * Mth.sin(time * 0.55f) - drive.pitch() * 3));
        pose.mulPose(Axis.XP.rotationDegrees((on ? 4f : 0) * Mth.sin(time * 0.37f) + drive.steer() * 16f));
        put(CarShapes.bobble(), pose, buffers, light, lit);
        pose.popPose();
    }

    // =================================================================== lights and fire
    private static void glow(PoseStack pose, MultiBufferSource buffers, float time, Options o, RigVariant v) {
        boolean on = o.engine();
        if (!on && !drive.brake()) {
            return;
        }
        VertexConsumer g = buffers.getBuffer(GlowRenderType.GLOW);
        var m = pose.last().pose();
        float flick = on && lights ? 0.9f + 0.06f * Mth.sin(time * 1.7f) : 0f;
        float[][] l = CarShapes.lamps(v);
        float[] white = {1f, 0.94f, 0.72f}, red = {1f, 0.16f, 0.1f};
        for (int side = -1; side <= 1; side += 2) {
            if (flick > 0) {
                GarageControllerRenderer.softGlow(g, m, new Vec3(l[0][0] + 0.03, l[0][1], l[0][2] * side), 0.22f, white, 0.42f * flick);
                // Beams reaching out ahead.
                for (int k = 1; k <= 5; k++) {
                    GarageControllerRenderer.softGlow(g, m, new Vec3(l[0][0] + k * 0.55, l[0][1] - k * 0.03, l[0][2] * side * (1 + k * 0.12)),
                            0.2f + k * 0.12f, white, (0.1f - k * 0.016f) * flick);
                }
            }
            float back = drive.brake() ? 0.6f : 0.3f * flick;
            if (back > 0) {
                GarageControllerRenderer.softGlow(g, m, new Vec3(l[1][0] - 0.02, l[1][1], l[1][2] * side), drive.brake() ? 0.3f : 0.18f, red, back);
            }
        }
        if (o.boost() || o.backfire()) {
            float[] col = o.boost() ? new float[]{0.4f, 0.6f, 1f} : new float[]{1f, 0.5f, 0.1f};
            float pulse = 0.7f + 0.3f * Mth.sin(time * 3f);
            for (int side = -1; side <= 1; side += 2) {
                Vec3 at = switch (v) {
                    case INTERCEPTOR -> new Vec3(-0.64, 0.19, 0.6 * side);
                    case WAR_RIG -> new Vec3(-0.62, 1.58, 0.43 * side);
                    case JUGGERNAUT -> new Vec3(-1.34, 1.3, 0.4 * side);
                    case SKIMMER -> new Vec3(-0.82, 1.14, 0.216 * side);
                };
                GarageControllerRenderer.softGlow(g, m, at, 0.26f, col, 0.9f * pulse);
                GarageControllerRenderer.softGlow(g, m, at.add(-0.16, 0, 0), 0.18f, col, 0.6f * pulse);
            }
            if (o.boost()) {
                GarageControllerRenderer.softGlow(g, m, new Vec3(-1.6, 0.34, 0), 0.7f, new float[]{0.45f, 0.7f, 1f}, 0.6f * pulse);
            }
        }
    }
}
