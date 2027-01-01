package com.xtrip.golemgarage.client;

import com.xtrip.golemgarage.entity.CarEngine;
import com.xtrip.golemgarage.entity.CarWheels;
import com.xtrip.golemgarage.entity.RigVariant;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

import static com.xtrip.golemgarage.client.CarMesh.*;

/** The shapes of the four rigs: bodies, cabins you sit inside, wheels and engines. See {@link CarMesh} for the axes. */
final class CarShapes {
    /**
     * Where things sit in a rig. The driver's hips, cushion and floor; the window line, the windscreen's foot and the
     * cab's back; the roof; where the crew stands; and each axle: {x, radius, z, width}.
     */
    record Plan(float seatX, float seatY, float floor, float waist, float cowl, float back, float roof, float roofFront,
                float[] front, float[] rear) {
        float wheelX() {
            return seatX + 0.33f;
        }

        float wheelY() {
            return seatY + 0.34f;
        }

        float dash() {
            return seatX + 0.43f;
        }
    }

    /** How far each seat is from the middle. */
    static final float SEAT_Z = RigVariant.SEAT_Z;
    static final float STEER_R = 0.1f, STEER_TILT = 24f;

    static final Plan WAR_PLAN = new Plan(RigVariant.WAR_RIG.seatX, RigVariant.WAR_RIG.seatY, 0.36f, 0.82f, 0.44f, -0.48f, 1.27f, 0.14f,
            new float[]{0.92f, 0.3f, 0.57f, 0.2f}, new float[]{-0.93f, 0.33f, 0.59f, 0.24f});
    static final Plan RED_PLAN = new Plan(RigVariant.INTERCEPTOR.seatX, RigVariant.INTERCEPTOR.seatY, 0.17f, 0.57f, 0.42f, -0.52f, 1.04f, 0.02f,
            new float[]{0.92f, 0.25f, 0.56f, 0.17f}, new float[]{-0.9f, 0.31f, 0.57f, 0.28f});
    static final Plan JUG_PLAN = new Plan(RigVariant.JUGGERNAUT.seatX, RigVariant.JUGGERNAUT.seatY, 0.4f, 0.86f, 1.04f, 0.16f, 1.3f, 0.86f, null, null);
    static final Plan SKI_PLAN = new Plan(RigVariant.SKIMMER.seatX, RigVariant.SKIMMER.seatY, 0.44f, 0.66f, 0.76f, -0.2f, 1.34f, 0.5f, null, null);

    static Plan plan(RigVariant v) {
        return switch (v) {
            case INTERCEPTOR -> RED_PLAN;
            case JUGGERNAUT -> JUG_PLAN;
            case SKIMMER -> SKI_PLAN;
            default -> WAR_PLAN;
        };
    }

    private static final Map<String, CarMesh> MADE = new HashMap<>();

    private CarShapes() {
    }

    private static CarMesh once(String key, Supplier<CarMesh> make) {
        CarMesh m = MADE.get(key);
        if (m == null) {
            MADE.put(key, m = make.get());
        }
        return m;
    }

    static CarMesh body(RigVariant v, CarEngine e) {
        return once("body" + v + e, () -> switch (v) {
            case INTERCEPTOR -> interceptor(e);
            case JUGGERNAUT -> juggernaut();
            case SKIMMER -> skimmer();
            default -> warRig(e);
        });
    }

    static CarMesh cabin(RigVariant v) {
        return once("cabin" + v, () -> cabin(new CarMesh(), v));
    }

    // =================================================================== inside
    /** Seats, dash, doors and everything you see from the driver's seat, but for what moves. */
    private static CarMesh cabin(CarMesh m, RigVariant v) {
        Plan p = plan(v);
        float sx = p.seatX, cy = p.seatY, fl = p.floor, dx = p.dash();
        boolean open = v == RigVariant.SKIMMER, red = v == RigVariant.INTERCEPTOR, tank = v == RigVariant.JUGGERNAUT;
        int hide = red ? LEATHER2 : LEATHER, trim = tank || open ? STEEL : PLASTIC;
        float hw = open ? 0.5f : 0.488f;
        // Floor, mats and the firewall.
        m.shade(0.8f);
        m.box(red ? CARPET : DIAMOND, p.back, fl - 0.03f, -hw, dx + 0.16f, fl, hw);
        m.shade(0.72f).both(() -> m.box(RUBBER, sx + 0.1f, fl, 0.13f, dx + 0.1f, fl + 0.012f, 0.42f));
        // Two bucket seats.
        m.both(() -> seat(m, sx, cy, fl, SEAT_Z, hide, red || tank));
        // The tunnel between them, with the gear lever, a handbrake and two cups.
        if (!open) {
            m.box(red ? CARPET : trim, LEATHER2, sx - 0.16f, fl, -0.052f, dx + 0.04f, cy - 0.04f, 0.052f);
            m.cone(LEATHER2, LEATHER2, 1, cy - 0.04f, cy + 0.015f, sx + 0.2f, 0, 0.04f, 0.016f, 8);
            m.slab(CHROME, sx + 0.2f, cy, sx + 0.18f, cy + 0.13f, 0.012f, -0.006f, 0.006f);
            m.box(RUBBER, sx + 0.158f, cy + 0.12f, -0.021f, sx + 0.2f, cy + 0.16f, 0.021f);
            m.slab(STEEL, sx - 0.02f, cy - 0.01f, sx + 0.1f, cy + 0.04f, 0.018f, -0.045f, -0.027f);
            m.tube(CHROME, RUBBER, 1, cy - 0.04f, cy - 0.032f, sx - 0.05f, 0.024f, 0.024f, 8);
            m.tube(CHROME, RUBBER, 1, cy - 0.04f, cy - 0.032f, sx - 0.11f, 0.024f, 0.024f, 8);
            m.tube(CANVAS, LEATHER, 1, cy - 0.036f, cy + 0.022f, sx - 0.05f, 0.024f, 0.019f, 8);
        } else {
            m.slab(CHROME, sx + 0.24f, fl, sx + 0.2f, cy + 0.2f, 0.018f, -0.01f, 0.01f);
            m.tube(RUBBER, RUBBER, 2, -0.02f, 0.02f, sx + 0.2f, cy + 0.2f, 0.026f, 8);
        }
        // Dash: a padded top rolling over a flat face.
        float far = open ? 0.37f : Math.min(0.39f, p.waist - cy - 0.015f);
        m.prism(trim, LEATHER2, -hw, hw, dx, cy + 0.17f, dx - 0.012f, cy + 0.34f, dx + 0.02f, cy + 0.388f, dx + 0.155f, cy + far, dx + 0.155f, cy + 0.17f);
        m.shade(0.7f).box(trim, dx + 0.125f, fl, -hw, dx + 0.14f, cy + Math.min(far, 0.32f), hw).shade(1f);
        m.box(CHROME, dx - 0.016f, cy + 0.272f, -hw, dx - 0.006f, cy + 0.282f, hw);
        // The driver's instruments under a hood.
        float dz = -SEAT_Z, gx = dx - 0.014f;
        m.prism(LEATHER2, LEATHER2, dz - 0.14f, dz + 0.14f, gx, cy + 0.35f, gx - 0.035f, cy + 0.48f, gx + 0.09f, cy + 0.45f, gx + 0.11f, cy + 0.37f);
        m.glow(DASH);
        m.faceX(SPEEDO, gx - 0.0345f, -1, cy + 0.36f, cy + 0.46f, dz - 0.112f, dz - 0.012f);
        m.faceX(CarMesh.FUEL, gx - 0.0345f, -1, cy + 0.36f, cy + 0.46f, dz + 0.012f, dz + 0.112f);
        m.glow(0);
        // Radio, vents, switches and a photo tucked into the trim.
        m.faceX(RADIO, dx - 0.014f, -1, cy + 0.285f, cy + 0.335f, -0.075f, 0.075f);
        m.faceX(SWITCHES, dx - 0.008f, -1, cy + 0.195f, cy + 0.262f, -0.075f, 0.075f);
        m.both(() -> {
            m.faceX(VENT, dx - 0.014f, -1, cy + 0.29f, cy + 0.335f, 0.1f, 0.18f);
            m.faceX(VENT, dx - 0.014f, -1, cy + 0.29f, cy + 0.335f, 0.4f, 0.475f);
        });
        m.box(PLASTIC, dx - 0.012f, cy + 0.19f, 0.14f, dx, cy + 0.262f, 0.42f);
        m.box(CHROME, dx - 0.02f, cy + 0.24f, 0.25f, dx - 0.01f, cy + 0.252f, 0.31f);
        m.quad(PHOTO, new float[]{dx - 0.022f, cy + 0.295f, 0.34f, dx - 0.022f, cy + 0.295f, 0.27f, dx - 0.006f, cy + 0.375f, 0.27f, dx - 0.006f, cy + 0.375f, 0.34f},
                new float[]{1, 1, 0, 1, 0, 0, 1, 0}, -1, 0.1f, 0);
        // Steering column and pedals.
        m.slab(STEEL, dx + 0.02f, cy + 0.25f, p.wheelX() + 0.02f, p.wheelY() - 0.01f, 0.035f, dz - 0.018f, dz + 0.018f);
        m.slab(CHROME, p.wheelX() + 0.05f, p.wheelY() - 0.015f, p.wheelX() + 0.045f, p.wheelY() + 0.03f, 0.008f, dz - 0.09f, dz - 0.02f);
        for (float z : new float[]{-0.09f, -0.01f, 0.07f}) {
            m.slab(STEEL, dx + 0.1f, cy + 0.14f, dx + 0.06f, fl + 0.07f, 0.01f, dz + z - 0.006f, dz + z + 0.006f);
            m.slab(RUBBER, dx + 0.075f, fl + 0.045f, dx + 0.045f, fl + 0.105f, 0.014f, dz + z - 0.024f, dz + z + 0.024f);
        }
        if (open) {
            return m;
        }
        // Door cards: a leather panel, an armrest, a winder, a speaker and a pocket.
        m.both(() -> {
            float z = hw - 0.012f;
            m.box(trim, p.back + 0.04f, fl, z, dx + 0.14f, p.waist - 0.005f, hw);
            m.box(hide, sx - 0.16f, cy + 0.06f, z - 0.008f, dx - 0.05f, p.waist - 0.05f, z);
            m.box(LEATHER2, sx - 0.1f, cy + 0.12f, z - 0.05f, sx + 0.2f, cy + 0.15f, z);
            m.box(CHROME, sx + 0.24f, cy + 0.2f, z - 0.016f, sx + 0.32f, cy + 0.22f, z - 0.006f);
            m.tube(CHROME, CHROME, 2, z - 0.02f, z, sx + 0.06f, cy + 0.06f, 0.02f, 8);
            m.box(CHROME, sx + 0.05f, cy, z - 0.02f, sx + 0.066f, cy + 0.06f, z - 0.012f);
            m.faceZ(SPEAKER, z - 0.001f, -1, dx - 0.13f, dx - 0.03f, fl + 0.02f, fl + 0.12f);
            m.box(trim, sx - 0.1f, fl + 0.02f, z - 0.03f, sx + 0.18f, fl + 0.075f, z);
        });
        // Headlining, sun visors and the mirror.
        float r = p.roof, rf = p.roofFront;
        m.shade(0.85f).box(CANVAS, p.back + 0.02f, r - 0.015f, -hw, rf - 0.01f, r - 0.004f, hw).shade(1f);
        m.both(() -> m.slab(LEATHER, rf - 0.02f, r - 0.02f, rf - 0.1f, r - 0.035f, 0.01f, 0.14f, 0.42f));
        m.box(STEEL, rf - 0.01f, r - 0.05f, -0.006f, rf, r - 0.01f, 0.006f);
        m.box(PLASTIC, rf - 0.025f, r - 0.085f, -0.085f, rf - 0.005f, r - 0.04f, 0.085f);
        m.faceX(MIRROR, rf - 0.026f, -1, r - 0.08f, r - 0.045f, -0.08f, 0.08f);
        // The bulkhead behind the seats.
        m.shade(0.85f).box(red ? CARPET : trim, p.back, fl, -hw, p.back + 0.03f, p.waist, hw).shade(1f);
        if (!red) {
            m.box(HAZARD, p.back + 0.03f, cy + 0.2f, -0.05f, p.back + 0.05f, cy + 0.3f, 0.05f);
        }
        return m;
    }

    private static void seat(CarMesh m, float sx, float cy, float fl, float z, int hide, boolean racing) {
        // Runners and base.
        m.box(STEEL, sx - 0.13f, fl, z - 0.14f, sx + 0.16f, cy - 0.08f, z + 0.14f);
        // Cushion, its front edge rolled up a little, with side bolsters.
        m.prism(hide, hide, z - 0.14f, z + 0.14f, sx - 0.13f, cy - 0.09f, sx - 0.13f, cy - 0.015f, sx + 0.1f, cy - 0.005f, sx + 0.18f, cy - 0.015f, sx + 0.2f, cy - 0.06f, sx + 0.17f, cy - 0.09f);
        for (int k = -1; k <= 1; k += 2) {
            float b = z + k * 0.16f;
            m.prism(LEATHER2, LEATHER2, b - 0.026f, b + 0.026f, sx - 0.13f, cy - 0.09f, sx - 0.13f, cy + 0.02f, sx + 0.12f, cy + 0.025f, sx + 0.18f, cy - 0.03f, sx + 0.17f, cy - 0.09f);
            m.slab(LEATHER2, sx - 0.12f, cy, sx - 0.21f, cy + 0.42f, 0.11f, b - 0.022f, b + 0.022f);
        }
        // Backrest in three padded rolls, and a headrest.
        for (int k = 0; k < 3; k++) {
            float a = k * 0.15f, x0 = sx - 0.125f - a * 0.2f, x1 = x0 - 0.028f;
            m.slab(hide, x0, cy - 0.01f + a, x1, cy + 0.135f + a, 0.075f, z - 0.14f, z + 0.14f);
        }
        m.shade(0.8f).slab(LEATHER2, sx - 0.15f, cy - 0.02f, sx - 0.235f, cy + 0.44f, 0.05f, z - 0.145f, z + 0.145f).shade(1f);
        if (racing) {
            m.slab(hide, sx - 0.215f, cy + 0.435f, sx - 0.235f, cy + 0.56f, 0.07f, z - 0.1f, z + 0.1f);
        } else {
            m.both0(z, () -> m.box(CHROME, sx - 0.225f, cy + 0.42f, z - 0.05f, sx - 0.212f, cy + 0.48f, z - 0.038f));
            m.slab(hide, sx - 0.212f, cy + 0.47f, sx - 0.226f, cy + 0.58f, 0.06f, z - 0.09f, z + 0.09f);
        }
        // Belt: a strap down from the shoulder to the buckle.
        m.slab(AMBER, sx - 0.155f, cy + 0.43f, sx - 0.07f, cy + 0.01f, 0.004f, z + 0.12f, z + 0.135f);
    }

    /** The steering wheel, facing the driver round (0, 0, 0); turned and tilted when it's drawn. */
    static CarMesh steering(RigVariant v) {
        return once("steer" + (v == RigVariant.INTERCEPTOR), () -> {
            CarMesh m = new CarMesh();
            int n = 14, rim = v == RigVariant.INTERCEPTOR ? WOOD : LEATHER2;
            for (int i = 0; i < n; i++) {
                double a0 = Math.PI * 2 * i / n, a1 = Math.PI * 2 * (i + 1) / n;
                float w = 0.011f;
                float[][] c = new float[2][];
                for (int k = 0; k < 2; k++) {
                    double a = k == 0 ? a0 : a1;
                    c[k] = new float[]{(float) Math.cos(a), (float) Math.sin(a)};
                }
                for (int f = 0; f < 4; f++) {
                    // The rim's section is a square: front, outside, back, inside.
                    float[][] e = {{-w, STEER_R - w}, {-w, STEER_R + w}, {w, STEER_R + w}, {w, STEER_R - w}};
                    float[] e0 = e[f], e1 = e[(f + 1) % 4];
                    float mx = (e0[0] + e1[0]) / 2, mr = (e0[1] + e1[1]) / 2 - STEER_R;
                    m.quad(rim, new float[]{e0[0], e0[1] * c[0][0], e0[1] * c[0][1], e0[0], e0[1] * c[1][0], e0[1] * c[1][1],
                            e1[0], e1[1] * c[1][0], e1[1] * c[1][1], e1[0], e1[1] * c[0][0], e1[1] * c[0][1]}, null, mx, mr * c[0][0], mr * c[0][1]);
                }
            }
            m.box(CHROME, -0.004f, -0.012f, -STEER_R, 0.004f, 0.012f, STEER_R);
            m.box(CHROME, -0.004f, -STEER_R, -0.012f, 0.004f, 0, 0.012f);
            m.tube(LEATHER2, BADGE, 0, -0.02f, 0.006f, 0, 0, 0.032f, 10);
            return m;
        });
    }

    /** A gauge needle, pointing up from (0, 0, 0). */
    static CarMesh needle() {
        return once("needle", () -> new CarMesh().glow(DASH).box(TAIL, -0.001f, -0.008f, -0.0025f, 0.001f, 0.036f, 0.0025f).glow(0)
                .box(RUBBER, -0.002f, -0.005f, -0.005f, 0.002f, 0.005f, 0.005f));
    }

    /** A little golem that nods on the dash. */
    static CarMesh bobble() {
        return once("bobble", () -> new CarMesh().box(ENGINE, -0.022f, 0, -0.024f, 0.022f, 0.045f, 0.024f).glow(DASH)
                .box(TAIL, -0.0235f, 0.022f, -0.016f, -0.021f, 0.031f, -0.006f).box(TAIL, -0.0235f, 0.022f, 0.006f, -0.021f, 0.031f, 0.016f).glow(0)
                .box(RUST, -0.03f, 0.008f, -0.006f, -0.02f, 0.021f, 0.006f).box(CHROME, -0.003f, 0.045f, -0.003f, 0.003f, 0.065f, 0.003f)
                .glow(DASH).box(TAIL, -0.006f, 0.065f, -0.006f, 0.006f, 0.077f, 0.006f).glow(0));
    }

    static CarMesh bobbleBody() {
        return once("bobbleBody", () -> new CarMesh().box(RUST, -0.016f, 0, -0.02f, 0.016f, 0.034f, 0.02f).box(ENGINE, -0.012f, 0.008f, -0.03f, 0.012f, 0.03f, 0.03f)
                .box(CHROME, -0.003f, 0.034f, -0.003f, 0.003f, 0.046f, 0.003f));
    }

    // =================================================================== War Rig
    private static CarMesh warRig(CarEngine e) {
        CarMesh m = new CarMesh();
        Plan p = WAR_PLAN;
        chassis(m, -1.36f, 1.3f, 0.24f, 0.33f, 0.36f);
        // Nose: wings and bonnet falling away to the grille.
        m.loft(WAR, WAR, STEEL, new float[]{0.44f, 0.36f, 0.83f, 0.52f, 0.5f}, new float[]{0.7f, 0.36f, 0.81f, 0.52f, 0.49f},
                new float[]{1.2f, 0.38f, 0.74f, 0.5f, 0.46f}, new float[]{1.3f, 0.42f, 0.68f, 0.48f, 0.44f});
        // A raised middle to the bonnet, louvred, with two latches.
        m.loft(WAR, WAR, WAR, new float[]{0.48f, 0.8f, 0.865f, 0.24f, 0.21f}, new float[]{1.1f, 0.74f, 0.79f, 0.22f, 0.19f});
        m.both(() -> {
            for (int k = 0; k < 4; k++) {
                float x = 0.56f + k * 0.1f;
                m.slab(RUBBER, x, 0.838f - k * 0.012f, x + 0.05f, 0.845f - k * 0.012f, 0.012f, 0.29f, 0.42f);
            }
            m.box(CHROME, 1.14f, 0.74f, 0.3f, 1.2f, 0.765f, 0.33f);
        });
        // Grille, round lamps in chrome rings, indicators.
        m.box(STEEL, 1.29f, 0.43f, -0.3f, 1.315f, 0.68f, 0.3f);
        m.faceX(GRILLE, 1.317f, 1, 0.45f, 0.67f, -0.16f, 0.16f);
        m.both(() -> {
            m.tube(CHROME, CHROME, 0, 1.28f, 1.335f, 0.575f, 0.335f, 0.086f, 12);
            m.glow(HEAD).disc(HEADLIGHT, 0, 1.337f, 1, 0.575f, 0.335f, 0.074f, 12).glow(0);
            m.box(AMBER, 1.3f, 0.455f, 0.29f, 1.322f, 0.485f, 0.38f);
        });
        // Bumper, winch and a bull bar.
        m.prism(STEEL, STEEL, -0.58f, 0.58f, 1.27f, 0.25f, 1.27f, 0.39f, 1.37f, 0.39f, 1.4f, 0.33f, 1.36f, 0.25f);
        m.tube(CHROME, STEEL, 2, -0.11f, 0.11f, 1.37f, 0.415f, 0.036f, 10);
        m.both(() -> {
            m.box(STEEL, 1.33f, 0.38f, 0.11f, 1.41f, 0.46f, 0.13f);
            m.slab(CHROME, 1.385f, 0.38f, 1.37f, 0.74f, 0.034f, 0.2f, 0.234f);
            m.box(TAIL, 1.395f, 0.3f, 0.46f, 1.415f, 0.34f, 0.5f);
        });
        m.tube(CHROME, CHROME, 2, -0.24f, 0.24f, 1.37f, 0.74f, 0.019f, 8);
        // Wheel arches, with a dark well behind each wheel.
        m.both(() -> {
            arch(m, p.front, WAR, 0.5f, 0.7f, 0.05f);
            arch(m, p.rear, WAR, 0.5f, 0.73f, 0.05f);
            // Side step, and rivets of scrap patched on.
            m.box(DIAMOND, -0.5f, 0.27f, 0.5f, 0.52f, 0.3f, 0.64f);
            m.box(STEEL, -0.36f, 0.24f, 0.4f, -0.32f, 0.28f, 0.62f);
            m.box(STEEL, 0.34f, 0.24f, 0.4f, 0.38f, 0.28f, 0.62f);
            // Lower body and the door, with its seams, handle and hinges.
            m.box(WAR, -0.52f, 0.34f, 0.49f, 0.46f, 0.82f, 0.55f);
            m.box(SCRAP, -0.5f, 0.345f, 0.55f, 0.44f, 0.42f, 0.56f);
            seam(m, -0.36f, 0.43f, 0.81f, 0.551f);
            seam(m, 0.36f, 0.43f, 0.81f, 0.551f);
            m.box(CHROME, -0.31f, 0.71f, 0.55f, -0.21f, 0.735f, 0.575f);
            for (float y : new float[]{0.5f, 0.72f}) {
                m.box(STEEL, 0.34f, y, 0.55f, 0.42f, y + 0.03f, 0.562f);
            }
            m.faceZ(NUMBER, 0.552f, 1, -0.1f, 0.2f, 0.47f, 0.7f);
        });
        cab(m, p, WAR, 0.52f, 0.045f, true);
        // Light bar over the windscreen, an antenna and a snorkel.
        m.box(STEEL, 0.05f, 1.33f, -0.46f, 0.1f, 1.36f, 0.46f);
        for (float z : new float[]{-0.36f, -0.12f, 0.12f, 0.36f}) {
            m.tube(STEEL, RUBBER, 0, 0.03f, 0.11f, 1.405f, z, 0.058f, 10);
            m.glow(HEAD).disc(HEADLIGHT, 0, 0.113f, 1, 1.405f, z, 0.05f, 10).glow(0);
        }
        m.box(STEEL, 0.52f, 0.6f, 0.52f, 0.6f, 0.68f, 0.6f);
        m.slab(STEEL, 0.56f, 0.66f, 0.46f, 0.86f, 0.06f, 0.54f, 0.6f);
        m.slab(STEEL, 0.46f, 0.84f, 0.17f, 1.34f, 0.06f, 0.55f, 0.61f);
        m.tube(STEEL, VENT, 0, 0.12f, 0.24f, 1.37f, 0.58f, 0.05f, 8);
        m.tube(RUBBER, RUBBER, 1, 0.83f, 1.75f, -0.46f, -0.5f, 0.006f, 4);
        // The bed: plank floor, steel sides with ribs, a tailgate.
        m.box(STEEL, PLANKS, -1.34f, 0.5f, -0.5f, -0.5f, 0.56f, 0.5f);
        m.both(() -> {
            m.box(WAR, -1.36f, 0.42f, 0.48f, -0.5f, 0.84f, 0.54f);
            m.box(STEEL, -1.37f, 0.84f, 0.465f, -0.5f, 0.87f, 0.555f);
            for (float x : new float[]{-1.33f, -0.55f}) {
                m.box(STEEL, x, 0.56f, 0.45f, x + 0.04f, 0.84f, 0.48f);
            }
            m.box(SCRAP, -1.3f, 0.56f, 0.465f, -0.56f, 0.7f, 0.482f);
            m.glow(REAR).box(TAIL, -1.385f, 0.66f, 0.47f, -1.36f, 0.78f, 0.535f).glow(0);
            m.box(AMBER, -1.383f, 0.61f, 0.47f, -1.36f, 0.65f, 0.535f);
        });
        m.box(WAR, -1.38f, 0.5f, -0.465f, -1.34f, 0.8f, 0.465f);
        m.faceX(BADGE, -1.382f, -1, 0.58f, 0.74f, 0.12f, 0.28f);
        m.faceX(PLATE, -1.442f, -1, 0.33f, 0.41f, -0.1f, 0.1f);
        m.box(STEEL, -1.44f, 0.3f, -0.52f, -1.36f, 0.42f, 0.52f);
        // Twin stacks behind the cab, and a tool box across the bed.
        m.both(() -> {
            m.tube(CHROME, RUBBER, 1, 0.56f, 1.5f, -0.55f, 0.43f, 0.042f, 10);
            m.tube(STEEL, STEEL, 1, 0.8f, 1.16f, -0.55f, 0.43f, 0.055f, 10);
            m.slab(CHROME, -0.55f, 1.49f, -0.61f, 1.58f, 0.075f, 0.395f, 0.465f);
        });
        m.box(DIAMOND, -0.66f, 0.56f, -0.36f, -0.52f, 0.76f, 0.36f);
        // Side pipes.
        m.both(() -> m.tube(CHROME, RUBBER, 0, -0.56f, 0.6f, 0.22f, 0.5f, 0.034f, 8));
        blower(m, 0.86f, 0.8f, e, e != CarEngine.STOCK);
        return m;
    }

    private static void seam(CarMesh m, float x, float y0, float y1, float z) {
        m.shade(0.35f).box(RUBBER, x - 0.005f, y0, z - 0.004f, x + 0.005f, y1, z + 0.001f).shade(1f);
    }

    private static void chassis(CarMesh m, float x0, float x1, float y0, float y1, float w) {
        m.both(() -> m.box(STEEL, x0, y0, w - 0.08f, x1, y1, w));
        for (float t = 0.05f; t < 1; t += 0.18f) {
            float x = x0 + (x1 - x0) * t;
            m.box(STEEL, x - 0.03f, y0 + 0.01f, -w, x + 0.03f, y1 - 0.01f, w);
        }
    }

    /** A flared arch over a wheel, with a dark well in the body behind it. */
    private static void arch(CarMesh m, float[] axle, int paint, float in, float out, float lip) {
        float r = axle[1] + (lip < 0.04f ? 0.03f : 0.05f);
        m.arch(paint, axle[0], axle[1], r, r + lip, in, out, -8, 188, 9);
        m.shade(0.45f);
        for (int i = 0; i < 6; i++) {
            double a0 = Math.toRadians(180.0 * i / 6), a1 = Math.toRadians(180.0 * (i + 1) / 6);
            float z = in + 0.056f;
            m.quad(RUBBER, new float[]{axle[0], axle[1] - 0.06f, z, axle[0] + (float) Math.cos(a0) * r, axle[1] + (float) Math.sin(a0) * r - 0.06f * (i == 0 ? 1 : 0), z,
                    axle[0] + (float) Math.cos(a1) * r, axle[1] + (float) Math.sin(a1) * r - 0.06f * (i == 5 ? 1 : 0), z, axle[0], axle[1] - 0.06f, z + 1e-5f}, null, 0, 0, 1);
        }
        m.shade(1f);
    }

    /** Pillars, windscreen, roof and mirrors: what you look out through. */
    private static void cab(CarMesh m, Plan p, int paint, float w, float post, boolean flat) {
        float r = p.roof, rf = p.roofFront, wl = p.waist, cowl = p.cowl, back = p.back;
        m.both(() -> {
            m.slab(paint, cowl - 0.01f, wl - 0.01f, rf, r + 0.01f, post, w - 0.04f, w + 0.005f);
            m.box(paint, back, wl, w - 0.045f, back + 0.06f, r + 0.01f, w + 0.005f);
            m.box(STEEL, back + 0.04f, wl - 0.005f, w - 0.035f, cowl - 0.02f, wl + 0.014f, w + 0.012f);
            // Mirrors on brackets.
            m.slab(STEEL, cowl - 0.08f, wl + 0.03f, cowl - 0.1f, wl + 0.11f, 0.014f, w, w + 0.09f);
            m.box(paint, cowl - 0.12f, wl + 0.07f, w + 0.06f, cowl - 0.085f, wl + 0.17f, w + 0.15f);
            m.faceX(MIRROR, cowl - 0.122f, -1, wl + 0.08f, wl + 0.16f, w + 0.067f, w + 0.143f);
            // Quarter light.
            m.quad(GLASS, new float[]{cowl - 0.04f, wl + 0.012f, w - 0.02f, cowl - 0.14f, wl + 0.012f, w - 0.02f, cowl - 0.14f, wl + 0.012f + (r - wl) * 0.1f / (cowl - rf) * 0.9f, w - 0.02f,
                    cowl - 0.05f, wl + 0.02f, w - 0.02f}, null, 0, 0, 1);
            m.box(STEEL, cowl - 0.146f, wl, w - 0.026f, cowl - 0.136f, wl + (r - wl) * 0.1f / (cowl - rf) + 0.02f, w - 0.014f);
        });
        // Windscreen with a frame and a wiper either side.
        m.quad(GLASS, new float[]{cowl - 0.005f, wl, w - 0.03f, cowl - 0.005f, wl, -w + 0.03f, rf + 0.003f, r, -w + 0.03f, rf + 0.003f, r, w - 0.03f}, null, 1, 0.4f, 0);
        m.box(RUBBER, cowl - 0.03f, wl - 0.006f, -w + 0.03f, cowl + 0.012f, wl + 0.014f, w - 0.03f);
        float dx = (rf - cowl) * 0.2f, dy = (r - wl) * 0.2f;
        m.both(() -> m.quad(RUBBER, new float[]{cowl + 0.006f, wl + 0.016f, 0.08f, cowl + 0.006f, wl + 0.028f, 0.08f, cowl + dx + 0.006f, wl + dy + 0.006f, 0.34f,
                cowl + dx + 0.006f, wl + dy - 0.006f, 0.34f}, null, 1, 0.4f, 0));
        // Roof, rounded off at the front and back.
        m.loft(paint, paint, CANVAS, new float[]{back - 0.01f, r, r + 0.03f, w + 0.01f, w - 0.02f}, new float[]{back + 0.05f, r, r + 0.055f, w + 0.01f, w - 0.03f},
                new float[]{rf - 0.08f, r, r + 0.055f, w + 0.01f, w - 0.03f}, new float[]{rf + 0.02f, r, r + 0.02f, w + 0.01f, w - 0.02f});
        m.both(() -> m.box(STEEL, back, r - 0.004f, w + 0.005f, rf, r + 0.014f, w + 0.022f));
        if (flat) {
            // Back wall with a window, guarded by bars.
            m.both(() -> m.box(paint, back - 0.02f, wl, 0.3f, back + 0.02f, r, w - 0.03f));
            m.box(paint, back - 0.02f, r - 0.07f, -0.3f, back + 0.02f, r, 0.3f);
            m.box(paint, back - 0.02f, wl - 0.3f, -w + 0.02f, back + 0.02f, wl + 0.05f, w - 0.02f);
            m.quad(GLASS, new float[]{back, wl + 0.05f, 0.3f, back, wl + 0.05f, -0.3f, back, r - 0.07f, -0.3f, back, r - 0.07f, 0.3f}, null, -1, 0, 0);
            for (float z : new float[]{-0.18f, -0.06f, 0.06f, 0.18f}) {
                m.box(STEEL, back - 0.035f, wl + 0.03f, z - 0.008f, back - 0.02f, r - 0.05f, z + 0.008f);
            }
        }
    }

    /** A supercharger through the bonnet, or for a stock engine only an air scoop. */
    private static void blower(CarMesh m, float x, float y, CarEngine e, boolean full) {
        if (!full) {
            m.loft(STEEL, STEEL, STEEL, new float[]{x - 0.2f, y, y + 0.03f, 0.1f, 0.08f}, new float[]{x + 0.06f, y - 0.02f, y + 0.08f, 0.12f, 0.1f});
            m.faceX(VENT, x + 0.062f, 1, y, y + 0.072f, -0.1f, 0.1f);
            return;
        }
        m.box(ENGINE, x - 0.19f, y - 0.06f, -0.13f, x + 0.15f, y + 0.05f, 0.13f);
        m.prism(CHROME, CHROME, -0.11f, 0.11f, x - 0.18f, y + 0.05f, x - 0.18f, y + 0.12f, x - 0.14f, y + 0.15f, x + 0.1f, y + 0.15f, x + 0.14f, y + 0.12f, x + 0.14f, y + 0.05f);
        for (int k = 0; k < 6; k++) {
            m.box(STEEL, x - 0.15f + k * 0.05f, y + 0.06f, -0.114f, x - 0.14f + k * 0.05f, y + 0.154f, 0.114f);
        }
        m.prism(e == CarEngine.NITRO ? CarMesh.NITRO : RUST, STEEL, -0.1f, 0.1f, x - 0.12f, y + 0.15f, x - 0.1f, y + 0.21f, x + 0.06f, y + 0.23f, x + 0.09f, y + 0.15f);
        m.faceX(VENT, x + 0.086f, 1, y + 0.155f, y + 0.22f, -0.09f, 0.09f);
        m.tube(STEEL, CHROME, 0, x + 0.14f, x + 0.18f, y + 0.1f, 0, 0.05f, 10);
    }

    /** The blower's pulley, turning round x. */
    static CarMesh pulley() {
        return once("pulley", () -> new CarMesh().tube(RUBBER, RIM_CHROME, 0, 0, 0.022f, 0, 0, 0.062f, 10));
    }

    // =================================================================== Interceptor
    private static CarMesh interceptor(CarEngine e) {
        CarMesh m = new CarMesh();
        Plan p = RED_PLAN;
        chassis(m, -1.34f, 1.3f, 0.12f, 0.18f, 0.4f);
        // A long bonnet with a dropped nose, and hips over the back wheels.
        m.loft(RED, RED, STEEL, new float[]{0.42f, 0.17f, 0.58f, 0.52f, 0.5f}, new float[]{0.8f, 0.17f, 0.57f, 0.52f, 0.49f},
                new float[]{1.22f, 0.19f, 0.52f, 0.5f, 0.46f}, new float[]{1.38f, 0.25f, 0.45f, 0.46f, 0.42f});
        m.loft(RED, RED, STEEL, new float[]{-1.42f, 0.27f, 0.58f, 0.48f, 0.45f}, new float[]{-1.3f, 0.2f, 0.63f, 0.51f, 0.47f}, new float[]{-0.9f, 0.18f, 0.63f, 0.54f, 0.5f},
                new float[]{-0.52f, 0.17f, 0.6f, 0.53f, 0.51f});
        m.loft(RED, RED, RED, new float[]{0.5f, 0.57f, 0.6f, 0.2f, 0.17f}, new float[]{1.2f, 0.5f, 0.55f, 0.16f, 0.12f});
        // Doors: one long panel with a crease, a handle and a side vent.
        m.both(() -> {
            m.box(RED, -0.54f, 0.15f, 0.49f, 0.44f, 0.575f, 0.55f);
            m.prism(RED, RED, 0.55f, 0.562f, -0.5f, 0.4f, -0.5f, 0.43f, 0.4f, 0.42f, 0.4f, 0.38f);
            m.box(STEEL, -0.56f, 0.13f, 0.47f, 0.5f, 0.18f, 0.58f);
            seam(m, -0.44f, 0.19f, 0.57f, 0.551f);
            seam(m, 0.34f, 0.19f, 0.57f, 0.551f);
            m.box(CHROME, -0.39f, 0.49f, 0.55f, -0.3f, 0.51f, 0.57f);
            m.faceZ(NUMBER, 0.564f, 1, -0.16f, 0.14f, 0.2f, 0.42f);
            arch(m, p.front, RED, 0.49f, 0.655f, 0.035f);
            arch(m, p.rear, RED, 0.51f, 0.73f, 0.045f);
            // Four pipes out of each flank into a side exhaust.
            for (int k = 0; k < 4; k++) {
                m.slab(CHROME, 0.58f - k * 0.055f, 0.34f, 0.52f - k * 0.055f, 0.2f, 0.036f, 0.52f, 0.6f);
            }
            m.tube(CHROME, RUBBER, 0, -0.5f, 0.56f, 0.16f, 0.6f, 0.038f, 8);
            m.slab(CHROME, -0.48f, 0.16f, -0.6f, 0.19f, 0.07f, 0.565f, 0.635f);
        });
        cab(m, p, RED, 0.51f, 0.04f, false);
        // Fastback window and its pillars.
        float r = p.roof, back = p.back;
        m.both(() -> m.prism(RED, RED, 0.43f, 0.51f, back + 0.06f, r + 0.02f, back + 0.06f, 0.6f, -0.86f, 0.62f));
        m.quad(GLASS, new float[]{back + 0.01f, r + 0.005f, 0.43f, back + 0.01f, r + 0.005f, -0.43f, -0.84f, 0.635f, -0.43f, -0.84f, 0.635f, 0.43f}, null, -0.5f, 1, 0);
        for (int k = 0; k < 4; k++) {
            float t = 0.16f + k * 0.2f, x = back + 0.01f + (-0.84f - back) * t, y = r + (0.635f - r) * t;
            m.slab(RED, x + 0.03f, y + 0.02f, x - 0.05f, y + 0.012f, 0.012f, -0.42f, 0.42f);
        }
        // Nose: a slot grille with sunken lamps, a splitter and a plate.
        m.box(STEEL, 1.36f, 0.27f, -0.4f, 1.392f, 0.43f, 0.4f);
        m.faceX(GRILLE, 1.394f, 1, 0.28f, 0.42f, -0.2f, 0.2f);
        m.both(() -> {
            m.tube(CHROME, CHROME, 0, 1.36f, 1.398f, 0.355f, 0.29f, 0.066f, 12);
            m.glow(HEAD).disc(HEADLIGHT, 0, 1.4f, 1, 0.355f, 0.29f, 0.056f, 12).glow(0);
            m.box(AMBER, 1.37f, 0.22f, 0.3f, 1.39f, 0.25f, 0.42f);
            m.glow(REAR);
            for (int k = 0; k < 3; k++) {
                m.box(TAIL, -1.436f, 0.42f, 0.2f + k * 0.085f, -1.415f, 0.52f, 0.27f + k * 0.085f);
            }
            m.glow(0);
        });
        m.prism(STEEL, STEEL, -0.56f, 0.56f, 1.2f, 0.12f, 1.2f, 0.17f, 1.4f, 0.16f, 1.46f, 0.12f);
        m.box(CHROME, 1.38f, 0.2f, -0.48f, 1.42f, 0.24f, 0.48f);
        m.box(CHROME, -1.46f, 0.25f, -0.5f, -1.4f, 0.31f, 0.5f);
        m.box(STEEL, -1.428f, 0.35f, -0.46f, -1.418f, 0.54f, 0.46f);
        m.faceX(PLATE, -1.432f, -1, 0.36f, 0.43f, -0.09f, 0.09f);
        m.faceX(BADGE, -1.431f, -1, 0.45f, 0.53f, -0.04f, 0.04f);
        // Spoiler on two stands.
        m.both(() -> {
            m.slab(STEEL, -1.24f, 0.62f, -1.3f, 0.84f, 0.05f, 0.34f, 0.37f);
            m.prism(RED, RED, 0.56f, 0.585f, -1.48f, 0.8f, -1.46f, 0.92f, -1.2f, 0.9f, -1.18f, 0.8f);
        });
        m.prism(RED, RED, -0.56f, 0.56f, -1.45f, 0.875f, -1.43f, 0.9f, -1.2f, 0.855f, -1.2f, 0.84f);
        blower(m, 0.84f, 0.59f, e == CarEngine.STOCK ? CarEngine.V8 : e, true);
        if (e == CarEngine.NITRO) {
            m.both(() -> m.tube(CarMesh.NITRO, CHROME, 0, -0.95f, -0.62f, 0.7f, 0.1f, 0.06f, 10));
        }
        return m;
    }

    // =================================================================== Juggernaut
    private static CarMesh juggernaut() {
        CarMesh m = new CarMesh();
        Plan p = JUG_PLAN;
        // Hull with a sloped nose, sponsons over the tracks.
        m.loft(OLIVE, OLIVE, STEEL, new float[]{-1.36f, 0.34f, 0.8f, 0.5f, 0.5f}, new float[]{-1.24f, 0.22f, 0.86f, 0.52f, 0.52f}, new float[]{0.16f, 0.22f, 0.86f, 0.52f, 0.52f});
        m.loft(OLIVE, OLIVE, STEEL, new float[]{1.04f, 0.22f, 0.86f, 0.52f, 0.52f}, new float[]{1.2f, 0.24f, 0.78f, 0.52f, 0.52f}, new float[]{1.4f, 0.4f, 0.56f, 0.5f, 0.5f});
        m.both(() -> {
            m.box(OLIVE, 0.14f, 0.22f, 0.5f, 1.06f, 0.86f, 0.56f);
            m.loft2(OLIVE, 0.54f, 0.82f, new float[]{-1.42f, 0.5f, 0.56f}, new float[]{-1.3f, 0.52f, 0.66f}, new float[]{1.3f, 0.52f, 0.66f}, new float[]{1.44f, 0.44f, 0.5f});
            m.box(SCRAP, -1.2f, 0.34f, 0.815f, 1.1f, 0.54f, 0.835f);
            for (int k = 0; k < 5; k++) {
                seam(m, -0.8f + k * 0.42f, 0.35f, 0.53f, 0.836f);
            }
            // Boxes and a shovel along the sponson.
            m.box(DIAMOND, -1.2f, 0.66f, 0.56f, -0.84f, 0.8f, 0.8f);
            m.box(JERRY, -0.78f, 0.66f, 0.6f, -0.66f, 0.84f, 0.78f);
            m.slab(WOOD, -0.56f, 0.685f, 0.0f, 0.685f, 0.022f, 0.68f, 0.702f);
            m.box(STEEL, 0f, 0.67f, 0.64f, 0.1f, 0.695f, 0.74f);
            m.box(RUBBER, -0.5f, 0.66f, 0.77f, 0.9f, 0.7f, 0.81f);
            // Lamps in cages, tow hooks.
            m.tube(STEEL, STEEL, 0, 1.24f, 1.33f, 0.76f, 0.4f, 0.066f, 10);
            m.glow(HEAD).disc(HEADLIGHT, 0, 1.332f, 1, 0.76f, 0.4f, 0.056f, 10).glow(0);
            for (float z : new float[]{0.36f, 0.4f, 0.44f}) {
                m.box(STEEL, 1.35f, 0.69f, z - 0.005f, 1.36f, 0.83f, z + 0.005f);
            }
            m.box(STEEL, 1.34f, 0.43f, 0.3f, 1.44f, 0.49f, 0.35f);
            m.glow(REAR).box(TAIL, -1.385f, 0.64f, 0.38f, -1.355f, 0.72f, 0.48f).glow(0);
            // Exhausts at the back.
            m.tube(STEEL, RUBBER, 1, 0.84f, 1.22f, -1.24f, 0.4f, 0.05f, 8);
            m.slab(STEEL, -1.24f, 1.2f, -1.32f, 1.3f, 0.09f, 0.355f, 0.445f);
        });
        m.box(SCRAP, 1.1f, 0.84f, -0.24f, 1.17f, 0.87f, 0.24f);
        // Spare track links bolted across the nose.
        for (float z : new float[]{-0.2f, 0f, 0.2f}) {
            m.slab(TRACK, 1.245f, 0.755f, 1.36f, 0.625f, 0.05f, z - 0.085f, z + 0.085f);
        }
        // Armoured cab: thick posts, a brow over the screen, and bolted plates on the doors.
        cab(m, p, OLIVE, 0.53f, 0.09f, true);
        m.box(OLIVE, 0.86f, 1.28f, -0.54f, 0.98f, 1.34f, 0.54f);
        m.both(() -> {
            m.box(OLIVE, 0.2f, 0.9f, 0.53f, 0.5f, 1.02f, 0.56f);
            m.box(STEEL, 0.24f, 0.93f, 0.56f, 0.28f, 0.99f, 0.566f);
            m.box(STEEL, 0.42f, 0.93f, 0.56f, 0.46f, 0.99f, 0.566f);
            m.faceZ(NUMBER, 0.562f, 1, 0.36f, 0.62f, 0.64f, 0.84f);
            seam(m, 0.24f, 0.62f, 0.85f, 0.561f);
            seam(m, 0.88f, 0.62f, 0.85f, 0.561f);
        });
        m.box(STEEL, HATCH, 0.3f, 1.35f, 0.08f, 0.62f, 1.38f, 0.4f);
        m.tube(RUBBER, RUBBER, 1, 1.35f, 2.05f, 0.22f, -0.42f, 0.006f, 4);
        // Turret ring, a bin and engine grilles at the back.
        m.tube(STEEL, STEEL, 1, 0.86f, 0.94f, -0.4f, 0, 0.44f, 16);
        m.box(STEEL, VENT, -1.18f, 0.86f, -0.24f, -0.9f, 0.885f, 0.24f);
        m.box(DIAMOND, -1.46f, 0.46f, -0.3f, -1.36f, 0.74f, 0.3f);
        m.faceX(PLATE, -1.462f, -1, 0.6f, 0.68f, -0.1f, 0.1f);
        return m;
    }

    /** The Juggernaut's turret, turning round (0, 0, 0). */
    static CarMesh turretTop() {
        return once("turretTop", () -> {
            CarMesh m = new CarMesh();
            m.loft(OLIVE, OLIVE, STEEL, new float[]{-0.44f, 0.06f, 0.4f, 0.26f, 0.2f}, new float[]{-0.3f, 0f, 0.5f, 0.38f, 0.32f}, new float[]{0.14f, 0f, 0.56f, 0.4f, 0.32f},
                    new float[]{0.34f, 0.04f, 0.52f, 0.28f, 0.22f});
            m.box(OLIVE, -0.6f, 0.1f, -0.24f, -0.42f, 0.36f, 0.24f);
            m.tube(STEEL, HATCH, 1, 0.54f, 0.6f, -0.12f, 0.14f, 0.13f, 12);
            m.box(STEEL, 0.02f, 0.55f, -0.22f, 0.1f, 0.62f, -0.12f);
            m.faceX(MIRROR, 0.102f, 1, 0.56f, 0.615f, -0.215f, -0.125f);
            m.both(() -> {
                m.faceZ(NUMBER, 0.392f, 1, -0.2f, 0.06f, 0.06f, 0.28f);
                for (int k = 0; k < 3; k++) {
                    m.tube(STEEL, RUBBER, 0, 0.1f, 0.24f, 0.3f + k * 0.07f, 0.4f, 0.028f, 6);
                }
            });
            m.tube(RUBBER, RUBBER, 1, 0.5f, 1.2f, -0.36f, -0.16f, 0.006f, 4);
            return m;
        });
    }

    /** The gun, which kicks back when it fires. */
    static CarMesh gun() {
        return once("gun", () -> new CarMesh().box(STEEL, 0.3f, 0.32f, -0.13f, 0.44f, 0.54f, 0.13f).tube(OLIVE, STEEL, 0, 0.42f, 0.72f, 0.445f, 0, 0.066f, 10)
                .tube(OLIVE, STEEL, 0, 0.7f, 1.62f, 0.445f, 0, 0.046f, 10).tube(STEEL, STEEL, 0, 1.05f, 1.2f, 0.445f, 0, 0.066f, 10)
                .tube(STEEL, RUBBER, 0, 1.58f, 1.76f, 0.445f, 0, 0.074f, 10).box(RUBBER, 1.62f, 0.415f, -0.078f, 1.66f, 0.475f, 0.078f));
    }

    // =================================================================== Swamp Skimmer
    private static CarMesh skimmer() {
        CarMesh m = new CarMesh();
        Plan p = SKI_PLAN;
        // A flat hull with a raised bow, planked deck and a rubbing strip.
        m.loft(TEAL, PLANKS, STEEL, new float[]{-1.3f, 0.3f, 0.42f, 0.56f, 0.58f}, new float[]{-1.16f, 0.24f, 0.42f, 0.6f, 0.62f}, new float[]{0.72f, 0.24f, 0.42f, 0.6f, 0.62f});
        m.loft(TEAL, TEAL, STEEL, new float[]{0.72f, 0.24f, 0.67f, 0.6f, 0.6f}, new float[]{1.1f, 0.28f, 0.65f, 0.52f, 0.54f}, new float[]{1.42f, 0.42f, 0.6f, 0.3f, 0.36f});
        m.both(() -> {
            m.box(TEAL, -1.28f, 0.4f, 0.57f, 0.74f, 0.64f, 0.62f);
            m.box(CHROME, -1.28f, 0.64f, 0.56f, 0.74f, 0.665f, 0.635f);
            m.box(RUBBER, -1.28f, 0.44f, 0.62f, 1.04f, 0.48f, 0.645f);
            m.faceZ(NUMBER, 0.623f, 1, 0.2f, 0.5f, 0.47f, 0.64f);
            // Life rings and mooring cleats.
            m.disc(RING, 2, 0.626f, 1, -0.3f, 0.5f, 0.12f, 12);
            m.box(CHROME, 0.86f, 0.66f, 0.4f, 0.98f, 0.685f, 0.43f);
            m.tube(CHROME, CHROME, 0, 1.2f, 1.34f, 0.66f, 0.2f, 0.066f, 10);
            m.glow(HEAD).disc(HEADLIGHT, 0, 1.342f, 1, 0.66f, 0.2f, 0.056f, 10).glow(0);
            m.glow(REAR).box(TAIL, -1.325f, 0.48f, 0.46f, -1.3f, 0.56f, 0.56f).glow(0);
        });
        // Windscreen in a chrome frame.
        float w = 0.5f;
        m.quad(GLASS, new float[]{0.8f, 0.67f, w, 0.8f, 0.67f, -w, 0.66f, 0.98f, -w, 0.66f, 0.98f, w}, null, 1, 0.4f, 0);
        m.tube(CHROME, CHROME, 2, -w, w, 0.66f, 0.985f, 0.012f, 6);
        m.both(() -> {
            m.slab(CHROME, 0.8f, 0.66f, 0.66f, 0.99f, 0.022f, w - 0.005f, w + 0.015f);
            m.quad(GLASS, new float[]{0.78f, 0.67f, w, 0.52f, 0.67f, 0.56f, 0.52f, 0.86f, 0.56f, 0.68f, 0.95f, w}, null, 0, 0, 1);
            // Poles for the canvas top.
            m.slab(CHROME, 0.56f, 0.64f, 0.5f, p.roof, 0.022f, 0.56f, 0.582f);
            m.slab(CHROME, -0.24f, 0.64f, -0.22f, p.roof, 0.022f, 0.56f, 0.582f);
            m.box(CANVAS, -0.3f, p.roof - 0.05f, 0.585f, 0.58f, p.roof + 0.02f, 0.6f);
        });
        m.loft(CANVAS, CANVAS, CANVAS, new float[]{-0.3f, p.roof - 0.01f, p.roof + 0.015f, 0.6f, 0.58f}, new float[]{-0.02f, p.roof + 0.02f, p.roof + 0.05f, 0.6f, 0.56f},
                new float[]{0.3f, p.roof + 0.02f, p.roof + 0.05f, 0.6f, 0.56f}, new float[]{0.58f, p.roof - 0.01f, p.roof + 0.015f, 0.6f, 0.58f});
        // Rope, anchor and a crate on the bow.
        m.tube(CANVAS, CANVAS, 1, 0.66f, 0.71f, 1.0f, -0.22f, 0.1f, 10);
        m.box(WOOD, 0.9f, 0.65f, 0.06f, 1.08f, 0.77f, 0.28f);
        // The engine on its bed, feeding the fan.
        m.both(() -> {
            m.slab(STEEL, -0.6f, 0.42f, -0.7f, 0.86f, 0.04f, 0.16f, 0.2f);
            m.slab(STEEL, -0.98f, 0.42f, -0.9f, 0.86f, 0.04f, 0.16f, 0.2f);
            m.box(ENGINE, -0.94f, 0.9f, 0.06f, -0.62f, 1.02f, 0.2f);
            for (int k = 0; k < 3; k++) {
                m.slab(CHROME, -0.86f + k * 0.1f, 0.95f, -0.9f + k * 0.1f, 1.14f, 0.032f, 0.2f, 0.232f);
            }
        });
        m.box(ENGINE, -0.98f, 0.82f, -0.14f, -0.58f, 1.0f, 0.14f);
        m.box(RUST, -0.86f, 1.0f, -0.1f, -0.66f, 1.08f, 0.1f);
        m.tube(CHROME, RUBBER, 1, 1.06f, 1.14f, -0.76f, 0, 0.075f, 10);
        m.box(JERRY, -0.98f, 0.42f, -0.12f, -0.84f, 0.66f, 0.12f);
        // The cage round the fan: two rings joined by bars, and mesh front and back.
        for (float x : new float[]{-1.0f, -1.24f}) {
            m.ring(STEEL, x - 0.014f, x + 0.014f, 1.0f, 0, 0.55f, 0.585f, 20);
        }
        for (int k = 0; k < 10; k++) {
            double a = Math.PI * 2 * k / 10;
            float y = 1.0f + 0.57f * (float) Math.cos(a), z = 0.57f * (float) Math.sin(a);
            m.box(STEEL, -1.24f, y - 0.01f, z - 0.01f, -1.0f, y + 0.01f, z + 0.01f);
        }
        for (float x : new float[]{-1.0f, -1.24f}) {
            for (int k = 0; k < 6; k++) {
                m.spoke(STEEL, x, 1.0f, 0, 0.57f, 180f * k / 6, 0.007f);
            }
            m.ring(STEEL, x - 0.006f, x + 0.006f, 1.0f, 0, 0.27f, 0.285f, 16);
        }
        m.both(() -> m.slab(STEEL, -1.12f, 0.42f, -1.12f, 0.7f, 0.06f, 0.42f, 0.46f));
        // Rudders.
        for (float z : new float[]{-0.24f, 0.24f}) {
            m.prism(TEAL, TEAL, z - 0.012f, z + 0.012f, -1.28f, 0.56f, -1.28f, 1.46f, -1.46f, 1.4f, -1.46f, 0.62f);
        }
        m.tube(CHROME, CHROME, 2, -0.26f, 0.26f, -1.3f, 1.0f, 0.012f, 6);
        m.faceX(PLATE, -1.302f, -1, 0.34f, 0.41f, -0.1f, 0.1f);
        return m;
    }

    static CarMesh fan() {
        return once("fan", () -> {
            CarMesh m = new CarMesh();
            m.tube(CHROME, CHROME, 0, -0.08f, 0.05f, 0, 0, 0.06f, 10);
            for (int k = 0; k < 4; k++) {
                double a = Math.PI / 2 * k;
                float c = (float) Math.cos(a), s = (float) Math.sin(a), h = 0.065f;
                m.quad(CarMesh.BLADE, new float[]{-0.03f, c * 0.05f + s * h, s * 0.05f - c * h, 0.03f, c * 0.05f - s * h, s * 0.05f + c * h,
                        0.015f, c * 0.53f - s * h, s * 0.53f + c * h, -0.015f, c * 0.53f + s * h, s * 0.53f - c * h}, new float[]{0, 1, 1, 1, 1, 0, 0, 0}, 1, 0, 0);
            }
            return m;
        });
    }

    static CarMesh skirt() {
        return once("skirt", () -> new CarMesh().loft(SKIRT, SKIRT, RUBBER, new float[]{-1.36f, 0.06f, 0.26f, 0.44f, 0.54f}, new float[]{-1.24f, 0f, 0.28f, 0.62f, 0.66f},
                new float[]{1.0f, 0f, 0.28f, 0.62f, 0.66f}, new float[]{1.3f, 0.03f, 0.32f, 0.42f, 0.48f}, new float[]{1.42f, 0.1f, 0.34f, 0.26f, 0.34f}));
    }

    // =================================================================== running gear
    /** A wheel standing round (0, 0, 0), its outside facing +z. */
    static CarMesh wheel(float r, float width, CarWheels kind) {
        return once("wheel" + r + "/" + width + kind, () -> {
            CarMesh m = new CarMesh();
            float h = width / 2, rim = r * (kind == CarWheels.SLICKS ? 0.72f : 0.6f);
            int n = 16;
            // Tread, rounded shoulders, sidewalls.
            m.tube(kind == CarWheels.SLICKS ? RUBBER : TREAD, -1, 2, -h * 0.72f, h * 0.72f, 0, 0, r, n);
            m.cone(RUBBER, -1, 2, h * 0.72f, h, 0, 0, r, r * 0.9f, n);
            m.cone(RUBBER, -1, 2, -h, -h * 0.72f, 0, 0, r * 0.9f, r, n);
            m.disc(SIDEWALL, 2, h, 1, 0, 0, r * 0.9f, n).disc(RUBBER, 2, -h, -1, 0, 0, r * 0.9f, n);
            m.tube(CHROME, -1, 2, h - 0.01f, h + 0.012f, 0, 0, rim + 0.012f, n);
            m.disc(kind == CarWheels.SLICKS ? RIM_CHROME : RIM, 2, h + 0.008f, 1, 0, 0, rim, n);
            m.cone(CHROME, CHROME, 2, h, h + 0.03f, 0, 0, rim * 0.24f, rim * 0.18f, 8);
            if (kind == CarWheels.OFFROAD) {
                for (int k = 0; k < n; k++) {
                    double a = Math.PI * 2 * k / n;
                    float c = (float) Math.cos(a), s = (float) Math.sin(a), t = 0.03f, o = r * 1.1f, i = r * 0.96f, z0 = k % 2 == 0 ? -h : -h * 0.1f, z1 = k % 2 == 0 ? h * 0.1f : h;
                    float[][] q = {{c * i - s * t, s * i + c * t}, {c * o - s * t, s * o + c * t}, {c * o + s * t, s * o - c * t}, {c * i + s * t, s * i - c * t}};
                    m.prism(RUBBER, RUBBER, z0, z1, q[0][0], q[0][1], q[1][0], q[1][1], q[2][0], q[2][1], q[3][0], q[3][1]);
                }
            } else if (kind == CarWheels.SPIKED) {
                m.cone(CHROME, -1, 2, h + 0.02f, h + 0.2f, 0, 0, rim * 0.3f, 0.004f, 8);
                for (int k = 0; k < 5; k++) {
                    double a = Math.PI * 2 * k / 5;
                    m.cone(CHROME, -1, 2, h, h + 0.08f, (float) Math.cos(a) * rim * 0.7f, (float) Math.sin(a) * rim * 0.7f, 0.022f, 0.002f, 6);
                }
            }
            return m;
        });
    }

    /** One track, on the right side: the belt round its wheels. */
    static CarMesh track() {
        return once("track", () -> {
            CarMesh m = new CarMesh();
            float[] o = {-1.16f, 0f, 1.06f, 0f, 1.34f, 0.2f, 1.4f, 0.36f, 1.28f, 0.5f, -1.26f, 0.5f, -1.38f, 0.36f, -1.34f, 0.18f};
            m.prism(RUBBER, TRACK, 0.545f, 0.79f, o);
            int n = o.length / 2;
            for (int i = 0; i < n; i++) {
                int j = (i + 1) % n;
                float dx = o[j * 2] - o[i * 2], dy = o[j * 2 + 1] - o[i * 2 + 1], l = (float) Math.hypot(dx, dy);
                int links = Math.max(1, Math.round(l / 0.12f));
                for (int k = 0; k < links; k++) {
                    float t = (k + 0.5f) / links, x = o[i * 2] + dx * t, y = o[i * 2 + 1] + dy * t, ux = dx / l, uy = dy / l;
                    m.slab(TRACK, x - ux * 0.036f, y - uy * 0.036f, x + ux * 0.036f, y + uy * 0.036f, 0.05f, 0.535f, 0.8f);
                }
            }
            return m;
        });
    }

    static CarMesh roadWheel(boolean spiked) {
        return once("roadWheel" + spiked, () -> {
            CarMesh m = new CarMesh().tube(RUBBER, RIM, 2, -0.03f, 0.03f, 0, 0, 0.15f, 12).cone(CHROME, CHROME, 2, 0.03f, 0.05f, 0, 0, 0.04f, 0.03f, 8);
            return spiked ? m.cone(CHROME, -1, 2, 0.04f, 0.2f, 0, 0, 0.05f, 0.003f, 8) : m;
        });
    }

    // =================================================================== on the lift
    /** The frame by itself, with a driver's seat, a wheel and a dash to come. */
    static CarMesh frame(RigVariant v) {
        return once("frame" + v, () -> {
            CarMesh m = new CarMesh();
            Plan p = plan(v);
            boolean wide = v == RigVariant.JUGGERNAUT || v == RigVariant.SKIMMER;
            float y = p.floor - 0.1f;
            chassis(m, -1.32f, 1.28f, y, y + 0.08f, 0.4f);
            if (!wide) {
                m.tube(CHROME, STEEL, 2, -0.52f, 0.52f, p.front[0], p.front[1], 0.035f, 8).tube(CHROME, STEEL, 2, -0.52f, 0.52f, p.rear[0], p.rear[1], 0.045f, 8);
                m.tube(ENGINE, ENGINE, 2, -0.1f, 0.1f, p.rear[0], p.rear[1], 0.1f, 10).tube(STEEL, STEEL, 0, p.rear[0], 0.5f, p.rear[1], 0, 0.03f, 8);
            }
            m.box(DIAMOND, p.back, p.floor - 0.02f, -0.5f, p.dash() + 0.1f, p.floor, 0.5f);
            seat(m, p.seatX, p.seatY, p.floor, -SEAT_Z, LEATHER, false);
            m.slab(STEEL, p.dash() + 0.05f, p.floor, p.wheelX() + 0.02f, p.wheelY() - 0.01f, 0.035f, -SEAT_Z - 0.018f, -SEAT_Z + 0.018f);
            m.both(() -> m.box(STEEL, p.dash() + 0.04f, p.floor, 0.46f, p.dash() + 0.08f, p.seatY + 0.3f, 0.5f));
            m.box(STEEL, p.dash() + 0.04f, p.seatY + 0.27f, -0.5f, p.dash() + 0.08f, p.seatY + 0.3f, 0.5f);
            return m;
        });
    }

    /** The engine by itself, standing on y = 0. */
    static CarMesh engine(CarEngine e) {
        return once("engine" + e, () -> {
            CarMesh m = new CarMesh();
            m.box(ENGINE, -0.22f, 0, -0.1f, 0.2f, 0.2f, 0.1f).box(STEEL, -0.2f, -0.06f, -0.08f, 0.14f, 0, 0.08f);
            m.both(() -> {
                m.prism(ENGINE, ENGINE, 0.07f, 0.19f, -0.2f, 0.12f, -0.2f, 0.28f, 0.18f, 0.28f, 0.18f, 0.12f);
                m.box(e == CarEngine.NITRO ? CarMesh.NITRO : e == CarEngine.V8 ? RUST : STEEL, -0.18f, 0.28f, 0.09f, 0.16f, 0.32f, 0.18f);
                int pipes = e == CarEngine.STOCK ? 2 : 4;
                for (int k = 0; k < pipes; k++) {
                    float x = -0.16f + k * 0.3f / (pipes - 1);
                    m.slab(CHROME, x, 0.2f, x - 0.05f, 0.04f, 0.035f, 0.19f, 0.25f);
                }
            });
            m.tube(STEEL, RIM_CHROME, 0, 0.2f, 0.24f, 0.08f, 0, 0.07f, 10).tube(STEEL, CarMesh.BLADE, 0, 0.24f, 0.25f, 0.2f, 0, 0.11f, 10);
            if (e == CarEngine.STOCK) {
                m.tube(CHROME, CHROME, 1, 0.2f, 0.34f, 0, 0, 0.09f, 10);
            } else {
                blower(m, 0, 0.26f, e, true);
            }
            if (e == CarEngine.NITRO) {
                m.both(() -> m.tube(CarMesh.NITRO, CHROME, 0, -0.5f, -0.26f, 0.06f, 0.09f, 0.06f, 10));
            }
            return m;
        });
    }

    // =================================================================== bolt-ons
    /** The nose, the top of the bonnet, the tail, and the roof (or deck) where things can be fixed. */
    private record Mounts(float front, float hood, float hoodX, float rear, float x0, float x1, float roof) {
    }

    private static Mounts mounts(RigVariant v) {
        return switch (v) {
            case INTERCEPTOR -> new Mounts(1.4f, 0.55f, 0.98f, -1.46f, -0.5f, -0.06f, 1.1f);
            case JUGGERNAUT -> new Mounts(1.42f, 0.79f, 1.12f, -1.46f, 0.22f, 0.76f, 1.37f);
            case SKIMMER -> new Mounts(1.42f, 0.66f, 1.1f, -1.3f, -0.24f, 0.5f, 1.39f);
            default -> new Mounts(1.4f, 0.79f, 0.98f, -1.44f, -0.44f, 0.02f, 1.33f);
        };
    }

    static CarMesh ram(RigVariant v) {
        return once("ram" + v, () -> {
            CarMesh m = new CarMesh();
            float x = mounts(v).front, y = v == RigVariant.JUGGERNAUT ? 0.46f : 0.34f;
            m.box(SCRAP, x - 0.04f, y - 0.07f, -0.6f, x + 0.05f, y + 0.09f, 0.6f);
            m.box(HAZARD, x + 0.045f, y - 0.05f, -0.58f, x + 0.055f, y + 0.07f, 0.58f);
            for (float z : new float[]{-0.48f, -0.24f, 0f, 0.24f, 0.48f}) {
                m.cone(CHROME, -1, 0, x + 0.05f, x + 0.3f, y + 0.01f, z, 0.055f, 0.003f, 8);
            }
            return m;
        });
    }

    static CarMesh plating(RigVariant v) {
        return once("plating" + v, () -> {
            CarMesh m = new CarMesh();
            Plan p = plan(v);
            boolean tank = v == RigVariant.JUGGERNAUT, boat = v == RigVariant.SKIMMER;
            float z = tank ? 0.835f : boat ? 0.645f : 0.57f, y0 = tank ? 0.36f : p.floor - 0.02f, y1 = tank ? 0.52f : p.waist - 0.03f;
            m.both(() -> {
                m.box(SCRAP, p.back + 0.04f, y0, z, p.cowl - 0.06f, y1, z + 0.025f);
                for (float x = p.back + 0.08f; x < p.cowl - 0.08f; x += 0.16f) {
                    m.tube(CHROME, CHROME, 2, z + 0.02f, z + 0.036f, x, y1 - 0.03f, 0.013f, 6).tube(CHROME, CHROME, 2, z + 0.02f, z + 0.036f, x, y0 + 0.03f, 0.013f, 6);
                }
                if (!tank && !boat) {
                    // Slatted guards over the lower half of the windows.
                    for (int k = 0; k < 3; k++) {
                        m.box(STEEL, p.back + 0.06f, p.waist + 0.03f + k * 0.055f, 0.53f, p.cowl - 0.14f - k * 0.03f, p.waist + 0.05f + k * 0.055f, 0.545f);
                    }
                }
            });
            return m;
        });
    }

    static CarMesh harpoon(RigVariant v) {
        return once("harpoon" + v, () -> {
            CarMesh m = new CarMesh();
            Mounts o = mounts(v);
            float x = o.hoodX, y = o.hood - 0.03f, z = 0.34f;
            m.tube(STEEL, STEEL, 1, y, y + 0.07f, x, z, 0.06f, 8).box(STEEL, x - 0.2f, y + 0.07f, z - 0.04f, x + 0.24f, y + 0.15f, z + 0.04f);
            m.tube(CANVAS, STEEL, 2, z - 0.07f, z + 0.07f, x - 0.16f, y + 0.11f, 0.055f, 10);
            m.tube(CHROME, CHROME, 0, x + 0.2f, x + 0.5f, y + 0.11f, z, 0.014f, 6).cone(CHROME, -1, 0, x + 0.5f, x + 0.6f, y + 0.11f, z, 0.036f, 0.002f, 6);
            m.slab(STEEL, x - 0.02f, y + 0.15f, x - 0.1f, y + 0.22f, 0.02f, z - 0.012f, z + 0.012f);
            return m;
        });
    }

    static CarMesh smoke(RigVariant v) {
        return once("smoke" + v, () -> {
            CarMesh m = new CarMesh();
            float x = mounts(v).rear;
            for (float z : new float[]{-0.4f, -0.27f}) {
                m.tube(OLIVE, CHROME, 1, 0.34f, 0.62f, x - 0.06f, z, 0.055f, 10).tube(CHROME, CHROME, 1, 0.62f, 0.67f, x - 0.06f, z, 0.022f, 6);
            }
            return m.box(AMBER, x - 0.12f, 0.46f, -0.47f, x - 0.005f, 0.485f, -0.2f);
        });
    }

    static CarMesh spikes(RigVariant v) {
        return once("spikes" + v, () -> {
            CarMesh m = new CarMesh();
            float x = mounts(v).rear - 0.05f;
            m.tube(RUBBER, CHROME, 2, -0.44f, 0.44f, x, 0.24f, 0.05f, 8);
            for (int k = -5; k <= 5; k++) {
                m.cone(CHROME, -1, 0, x - 0.04f, x - 0.11f, 0.24f, k * 0.08f, 0.014f, 0.002f, 4);
            }
            return m;
        });
    }

    static CarMesh rack(RigVariant v) {
        return once("rack" + v, () -> {
            CarMesh m = new CarMesh();
            Mounts o = mounts(v);
            float y = o.roof, x0 = o.x0, x1 = o.x1;
            m.both(() -> {
                m.box(STEEL, x0, y + 0.09f, 0.42f, x1, y + 0.11f, 0.44f);
                for (float x : new float[]{x0, (x0 + x1) / 2, x1 - 0.02f}) {
                    m.box(STEEL, x, y - 0.03f, 0.42f, x + 0.02f, y + 0.1f, 0.44f);
                }
            });
            for (int k = 0; k <= 4; k++) {
                float x = x0 + (x1 - x0 - 0.02f) * k / 4;
                m.box(STEEL, x, y + 0.02f, -0.43f, x + 0.02f, y + 0.035f, 0.43f);
            }
            float mid = (x0 + x1) / 2;
            m.box(WOOD, x0 + 0.03f, y + 0.035f, -0.36f, mid, y + 0.2f, -0.06f);
            m.box(CANVAS, mid + 0.02f, y + 0.035f, -0.38f, x1 - 0.03f, y + 0.12f, -0.02f);
            m.tube(TREAD, SIDEWALL, 1, y + 0.035f, y + 0.13f, mid, 0.2f, 0.18f, 12).tube(CHROME, RIM, 1, y + 0.06f, y + 0.135f, mid, 0.2f, 0.1f, 10);
            return m.box(AMBER, x0 + 0.06f, y + 0.2f, -0.37f, x0 + 0.085f, y + 0.204f, -0.05f);
        });
    }

    /** Where the bolt-on gun turret stands. */
    static float[] turretAt(RigVariant v) {
        Mounts o = mounts(v);
        return new float[]{(o.x0 + o.x1) / 2, o.roof - 0.01f};
    }

    static CarMesh gunTurret() {
        return once("gunTurret", () -> {
            CarMesh m = new CarMesh();
            m.tube(STEEL, STEEL, 1, 0, 0.06f, 0, 0, 0.16f, 12).box(SCRAP, -0.15f, 0.06f, -0.1f, 0.1f, 0.24f, 0.1f);
            m.both(() -> {
                m.slab(STEEL, 0.1f, 0.06f, 0.13f, 0.3f, 0.02f, 0.03f, 0.2f);
                m.tube(STEEL, RUBBER, 0, 0.08f, 0.56f, 0.16f, 0.055f, 0.02f, 8).tube(STEEL, RUBBER, 0, 0.5f, 0.6f, 0.16f, 0.055f, 0.03f, 8);
            });
            return m.box(JERRY, -0.14f, 0.08f, 0.1f, 0.02f, 0.2f, 0.18f).box(CHROME, -0.02f, 0.24f, -0.01f, 0.06f, 0.27f, 0.01f);
        });
    }

    /** Lamps: {x, y, z} of a headlight and of a tail light, for their glow. */
    static float[][] lamps(RigVariant v) {
        return switch (v) {
            case INTERCEPTOR -> new float[][]{{1.41f, 0.355f, 0.29f}, {-1.44f, 0.47f, 0.32f}};
            case JUGGERNAUT -> new float[][]{{1.34f, 0.76f, 0.4f}, {-1.39f, 0.68f, 0.43f}};
            case SKIMMER -> new float[][]{{1.35f, 0.66f, 0.2f}, {-1.33f, 0.52f, 0.51f}};
            default -> new float[][]{{1.34f, 0.575f, 0.335f}, {-1.39f, 0.72f, 0.5f}};
        };
    }
}
