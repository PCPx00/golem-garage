package com.xtrip.golemgarage.client;

import com.xtrip.golemgarage.entity.RigVariant;

import static com.xtrip.golemgarage.client.CarMesh.*;

/** Everything welded, chained and wired onto the rigs after they left the factory. See {@link CarShapes} for the cars. */
final class CarScrap {
    private CarScrap() {
    }

    /** Dresses a finished body. */
    static CarMesh dress(CarMesh m, RigVariant v) {
        switch (v) {
            case INTERCEPTOR -> interceptor(m);
            case JUGGERNAUT -> juggernaut(m);
            case SKIMMER -> skimmer(m);
            default -> warRig(m);
        }
        return m;
    }

    // =================================================================== pieces
    /** A patch of plate with a bolt in each corner, on a side facing out at z. Tilted by a little, never quite straight. */
    private static void patch(CarMesh m, int mat, float x, float y, float w, float h, float z, float tilt) {
        float dx = (float) Math.cos(tilt) * w / 2, dy = (float) Math.sin(tilt) * w / 2;
        m.slab(mat, x - dx, y - dy, x + dx, y + dy, h, z - 0.01f, z + 0.012f);
        for (int i = -1; i <= 1; i += 2) {
            for (int j = -1; j <= 1; j += 2) {
                float bx = x + i * dx * 0.84f - j * (float) Math.sin(tilt) * h * 0.4f, by = y + i * dy * 0.84f + j * (float) Math.cos(tilt) * h * 0.4f;
                m.box(STEEL, bx - 0.009f, by - 0.009f, z + 0.01f, bx + 0.009f, by + 0.009f, z + 0.021f);
            }
        }
    }

    /** The same lying flat on a bonnet or a roof; y0 and y1 are its heights at its two ends. */
    private static void plate(CarMesh m, int mat, float x0, float y0, float x1, float y1, float z0, float z1) {
        m.slab(mat, x0, y0, x1, y1, 0.018f, z0, z1);
        for (float z : new float[]{z0 + 0.025f, z1 - 0.025f}) {
            for (float t : new float[]{0.1f, 0.9f}) {
                float x = x0 + (x1 - x0) * t, y = y0 + (y1 - y0) * t;
                m.box(CHROME, x - 0.009f, y, z - 0.009f, x + 0.009f, y + 0.018f, z + 0.009f);
            }
        }
    }

    /** A drum standing up, dented, with two hoops and a strap to hold it. */
    private static void drum(CarMesh m, int mat, float x, float y, float z, float r, float h) {
        m.tube(mat, STEEL, 1, y, y + h, x, z, r, 10);
        for (float t : new float[]{0.02f, 0.34f, 0.68f, 0.95f}) {
            m.tube(mat, mat, 1, y + h * t, y + h * t + 0.016f, x, z, r * 1.07f, 10);
        }
        m.tube(CHROME, CHROME, 1, y + h, y + h + 0.014f, x + r * 0.5f, z, 0.02f, 6);
    }

    /** A chain hanging between two points, sagging in the middle. */
    private static void chain(CarMesh m, float x0, float y0, float z0, float x1, float y1, float z1, float sag) {
        float l = (float) Math.sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0) + (z1 - z0) * (z1 - z0)) + sag;
        int n = Math.max(3, Math.round(l / 0.036f));
        for (int i = 0; i <= n; i++) {
            float t = i / (float) n, x = x0 + (x1 - x0) * t, y = y0 + (y1 - y0) * t - sag * 4 * t * (1 - t), z = z0 + (z1 - z0) * t;
            float a = i % 2 == 0 ? 0.014f : 0.006f, b = i % 2 == 0 ? 0.006f : 0.014f;
            m.box(STEEL, x - Math.max(a, 0.008f), y - b, z - Math.max(b, 0.008f), x + Math.max(a, 0.008f), y + a, z + Math.max(b, 0.008f));
        }
    }

    /** The skull of some horned beast, looking along +x, its crown at y. s scales it: 1 is 0.24 wide without the horns. */
    private static void skull(CarMesh m, float x, float y, float z, float s) {
        // Brow, cheeks, snout and teeth.
        m.box(BONE, x - 0.05f * s, y - 0.07f * s, z - 0.085f * s, x + 0.045f * s, y, z + 0.085f * s);
        m.box(BONE, x - 0.04f * s, y - 0.13f * s, z - 0.065f * s, x + 0.055f * s, y - 0.07f * s, z + 0.065f * s);
        m.box(BONE, x - 0.03f * s, y - 0.22f * s, z - 0.045f * s, x + 0.07f * s, y - 0.13f * s, z + 0.045f * s);
        m.both0(z, () -> {
            m.shade(0.3f).box(RUBBER, x + 0.02f * s, y - 0.1f * s, z + 0.025f * s, x + 0.0565f * s, y - 0.055f * s, z + 0.0655f * s).shade(1f);
            m.shade(0.3f).box(RUBBER, x + 0.05f * s, y - 0.205f * s, z + 0.012f * s, x + 0.0715f * s, y - 0.175f * s, z + 0.03f * s).shade(1f);
            // Horns: out, then up and forward.
            float[][] c = {{0.085f, -0.03f, 0f, 0.030f}, {0.13f, -0.034f, 0f, 0.028f}, {0.175f, -0.028f, 0.006f, 0.025f}, {0.215f, -0.008f, 0.016f, 0.022f},
                    {0.245f, 0.022f, 0.03f, 0.018f}, {0.262f, 0.058f, 0.046f, 0.014f}, {0.268f, 0.092f, 0.062f, 0.009f}};
            for (float[] h : c) {
                float w = 0.026f * s;
                m.box(BONE, x + h[2] * s - h[3] * s, y + h[1] * s - h[3] * s, z + h[0] * s - w, x + h[2] * s + h[3] * s, y + h[1] * s + h[3] * s, z + h[0] * s + w);
            }
        });
    }

    /** A pike with a torn rag flying back from it. */
    private static void pike(CarMesh m, float x, float y0, float y1, float z, int rag) {
        m.tube(STEEL, STEEL, 1, y0, y1, x, z, 0.012f, 6);
        m.cone(CHROME, -1, 1, y1, y1 + 0.1f, x, z, 0.02f, 0.002f, 4);
        float[] w = {0.2f, 0.24f, 0.19f, 0.25f, 0.14f};
        for (int k = 0; k < w.length; k++) {
            float y = y1 - 0.03f - k * 0.04f;
            m.box(rag, x - w[k], y - 0.04f, z - 0.004f + (k % 2) * 0.005f, x - 0.008f, y, z + 0.004f + (k % 2) * 0.005f);
        }
    }

    /** Spikes in a row along x, pointing up. */
    private static void teeth(CarMesh m, float x0, float y0, float x1, float y1, float z, int n, float h) {
        for (int k = 0; k < n; k++) {
            float t = n == 1 ? 0 : k / (n - 1f);
            m.cone(CHROME, -1, 1, y0 + (y1 - y0) * t, y0 + (y1 - y0) * t + h * (k % 2 == 0 ? 1f : 0.76f), x0 + (x1 - x0) * t, z, 0.02f, 0.002f, 4);
        }
    }

    /** Rope or sacking wound round an upright post. */
    private static void wrap(CarMesh m, float x, float y, float z, float r, float h) {
        for (int k = 0; k < 3; k++) {
            float o = (k % 2) * 0.004f;
            m.box(CANVAS, x - r - o, y + k * h / 3, z - r - o, x + r + o, y + (k + 0.86f) * h / 3, z + r + o);
        }
    }

    private static void jerry(CarMesh m, float x, float y, float z) {
        m.box(JERRY, x - 0.075f, y, z, x + 0.075f, y + 0.19f, z + 0.07f);
        m.box(STEEL, x - 0.03f, y + 0.19f, z + 0.02f, x + 0.03f, y + 0.21f, z + 0.045f);
        m.box(LEATHER, x - 0.08f, y + 0.08f, z - 0.004f, x + 0.08f, y + 0.1f, z + 0.076f);
    }

    /** A spare tyre flat against a side facing out at z. */
    private static void spare(CarMesh m, float x, float y, float z, float r) {
        m.tube(TREAD, SIDEWALL, 2, z, z + 0.09f, x, y, r, 14).disc(RIM, 2, z + 0.092f, 1, x, y, r * 0.58f, 12);
    }

    // =================================================================== the rigs
    private static void warRig(CarMesh m) {
        // Plates over the rust holes: no two the same.
        patch(m, SCRAP, -0.94f, 0.72f, 0.3f, 0.17f, 0.552f, 0.05f);
        m.both(() -> {
            patch(m, RUST, 0.6f, 0.7f, 0.18f, 0.12f, 0.512f, -0.06f);
            m.box(STEEL, -0.34f, 0.44f, 0.55f, 0.35f, 0.47f, 0.563f);
            // A beam down each flank with spikes along it.
            m.box(RUST, -0.5f, 0.3f, 0.6f, 0.5f, 0.35f, 0.66f);
            for (int k = 0; k < 6; k++) {
                m.cone(CHROME, -1, 2, 0.66f, 0.76f - (k % 2) * 0.03f, -0.42f + k * 0.168f, 0.325f, 0.022f, 0.002f, 4);
            }
            // Arrow bars across the lower half of each window.
            m.slab(STEEL, -0.42f, 0.9f, 0.24f, 0.87f, 0.02f, 0.525f, 0.545f);
            m.slab(RUST, -0.42f, 0.96f, 0.16f, 0.94f, 0.02f, 0.525f, 0.545f);
            // A rail of scaffold round the bed.
            for (float x : new float[]{-1.33f, -0.97f, -0.64f}) {
                m.tube(RUST, STEEL, 1, 0.84f, 1.14f, x, 0.51f, 0.017f, 6);
            }
            m.tube(STEEL, STEEL, 0, -1.4f, -0.52f, 1.12f, 0.51f, 0.017f, 6);
            m.tube(RUST, STEEL, 0, -1.38f, -0.56f, 0.98f, 0.51f, 0.013f, 6);
            wrap(m, -0.97f, 1.08f, 0.51f, 0.026f, 0.075f);
            chain(m, -1.33f, 1.1f, 0.535f, -0.97f, 1.1f, 0.535f, 0.12f);
            chain(m, -0.97f, 1.1f, 0.535f, -0.64f, 1.1f, 0.535f, 0.1f);
            drum(m, RUST, -1.2f, 0.56f, 0.33f, 0.115f, 0.36f);
            // Blades on the corners of the bumper.
            m.prism(STEEL, CHROME, 0.5f, 0.52f, 1.34f, 0.26f, 1.34f, 0.4f, 1.62f, 0.3f);
            m.prism(STEEL, CHROME, 0.4f, 0.42f, 1.36f, 0.28f, 1.36f, 0.39f, 1.56f, 0.32f);
            chain(m, 1.41f, 0.37f, 0.46f, 1.43f, 0.37f, 0f, 0.09f);
            teeth(m, 0.72f, 0.7f, 1.16f, 0.66f, 0.62f, 4, 0.1f);
            wrap(m, 1.373f, 0.56f, 0.217f, 0.026f, 0.1f);
        });
        plate(m, SCRAP, 0.5f, 0.84f, 0.66f, 0.825f, -0.44f, -0.26f);
        plate(m, RUST, 0.96f, 0.79f, 1.16f, 0.757f, 0.24f, 0.42f);
        skull(m, 1.38f, 0.86f, 0, 1.15f);
        // Roof: a patch, a row of teeth, and what they sleep on.
        plate(m, SCRAP, -0.4f, 1.33f, -0.12f, 1.33f, 0.1f, 0.42f);
        m.both(() -> teeth(m, -0.46f, 1.32f, 0.0f, 1.32f, 0.5f, 5, 0.09f));
        m.tube(CANVAS, LEATHER, 2, -0.42f, -0.02f, -0.3f, 1.38f, 0.06f, 8);
        m.box(LEATHER, -0.364f, 1.33f, -0.34f, -0.236f, 1.444f, -0.31f).box(LEATHER, -0.364f, 1.33f, -0.13f, -0.236f, 1.444f, -0.1f);
        spare(m, -1.0f, 0.9f, 0.53f, 0.19f);
        pike(m, -1.37f, 0.84f, 1.78f, -0.51f, RAG);
        pike(m, -1.37f, 0.84f, 1.6f, 0.51f, LEATHER2);
        m.faceX(MARK, -1.3825f, -1, 0.53f, 0.79f, -0.3f, -0.04f);
    }

    private static void interceptor(CarMesh m) {
        patch(m, STEEL, -0.2f, 0.47f, 0.24f, 0.12f, 0.562f, -0.06f);
        m.both(() -> {
            patch(m, SCRAP, -1.06f, 0.56f, 0.2f, 0.1f, 0.535f, 0.07f);
            // Open pipes sweeping up past the back wheel.
            for (int k = 0; k < 3; k++) {
                m.slab(RUST, 0.02f - k * 0.06f, 0.24f + k * 0.03f, -0.42f - k * 0.05f, 0.3f + k * 0.05f, 0.032f, 0.6f, 0.632f);
                m.slab(CHROME, -0.42f - k * 0.05f, 0.3f + k * 0.05f, -0.62f - k * 0.05f, 0.62f + k * 0.03f, 0.036f, 0.6f, 0.634f);
            }
            // Guards across the side windows, and a cage over the roof.
            m.slab(STEEL, -0.46f, 0.66f, 0.26f, 0.64f, 0.018f, 0.515f, 0.533f);
            m.slab(RUST, -0.44f, 0.72f, 0.18f, 0.705f, 0.018f, 0.515f, 0.533f);
            m.slab(STEEL, 0.44f, 0.6f, 0.06f, 1.12f, 0.026f, 0.53f, 0.556f);
            m.slab(STEEL, 0.07f, 1.12f, -0.56f, 1.13f, 0.026f, 0.53f, 0.556f);
            m.slab(STEEL, -0.55f, 1.13f, -0.92f, 0.64f, 0.026f, 0.53f, 0.556f);
            wrap(m, -0.2f, 1.095f, 0.543f, 0.026f, 0.06f);
            teeth(m, -0.48f, 1.13f, -0.02f, 1.12f, 0.543f, 4, 0.08f);
            // Nose: a bar with tusks, and chain holding the bonnet down.
            m.slab(STEEL, 1.34f, 0.3f, 1.5f, 0.3f, 0.03f, 0.34f, 0.37f);
            m.cone(BONE, -1, 0, 1.5f, 1.74f, 0.3f, 0.355f, 0.032f, 0.003f, 6);
            m.cone(CHROME, -1, 0, 1.44f, 1.58f, 0.2f, 0.46f, 0.026f, 0.003f, 4);
            m.slab(RUST, 0.84f, 0.535f, 1.0f, 0.515f, 0.02f, 0.3f, 0.46f);
            chain(m, 1.1f, 0.545f, 0.13f, 1.2f, 0.5f, 0.44f, 0f);
            // Saw teeth on the splitter's ends.
            m.prism(STEEL, CHROME, 0.54f, 0.56f, 1.2f, 0.12f, 1.22f, 0.24f, 1.56f, 0.14f);
        });
        m.tube(RUST, STEEL, 2, -0.5f, 0.5f, 1.47f, 0.3f, 0.024f, 8);
        m.tube(STEEL, STEEL, 2, -0.54f, 0.54f, 0.06f, 1.12f, 0.015f, 6);
        m.tube(STEEL, STEEL, 2, -0.54f, 0.54f, -0.55f, 1.13f, 0.015f, 6);
        plate(m, SCRAP, -0.42f, 1.1f, -0.14f, 1.1f, -0.36f, -0.06f);
        plate(m, STEEL, 0.52f, 0.598f, 0.66f, 0.588f, 0.22f, 0.42f);
        skull(m, 1.5f, 0.44f, 0, 0.85f);
        // A spare and a can strapped to the tail.
        m.tube(TREAD, SIDEWALL, 1, 0.64f, 0.73f, -1.13f, -0.2f, 0.19f, 14).disc(RIM, 1, 0.732f, 1, -1.13f, -0.2f, 0.11f, 12);
        m.slab(LEATHER, -1.33f, 0.74f, -0.93f, 0.74f, 0.01f, -0.22f, -0.18f);
        m.box(JERRY, -1.24f, 0.63f, 0.1f, -1.06f, 0.78f, 0.32f);
        m.box(LEATHER, -1.17f, 0.63f, 0.095f, -1.14f, 0.787f, 0.325f);
        m.quad(MARK, new float[]{0.74f, 0.5795f, 0.26f, 0.74f, 0.5795f, 0.48f, 0.52f, 0.592f, 0.48f, 0.52f, 0.592f, 0.26f}, new float[]{0, 1, 1, 1, 1, 0, 0, 0}, 0, 1, 0);
        pike(m, -1.4f, 0.56f, 1.42f, 0.46f, RAG);
    }

    private static void juggernaut(CarMesh m) {
        m.both(() -> {
            // Skirts of whatever was to hand, over the track guards.
            patch(m, RUST, -0.94f, 0.45f, 0.36f, 0.24f, 0.842f, 0.05f);
            patch(m, DIAMOND, -0.06f, 0.44f, 0.4f, 0.22f, 0.842f, -0.04f);
            patch(m, STEEL, 0.74f, 0.45f, 0.34f, 0.25f, 0.842f, 0.03f);
            teeth(m, 0.9f, 0.66f, 1.26f, 0.66f, 0.78f, 4, 0.12f);
            m.tube(WOOD, PLANKS, 0, -0.62f, 0.26f, 0.715f, 0.69f, 0.05f, 8);
            m.box(CANVAS, -0.46f, 0.66f, 0.636f, -0.42f, 0.77f, 0.744f).box(CANVAS, 0.06f, 0.66f, 0.636f, 0.1f, 0.77f, 0.744f);
            // Tusks and teeth at the front.
            m.cone(RUST, -1, 0, 1.4f, 1.78f, 0.5f, 0.56f, 0.045f, 0.004f, 6);
            m.cone(CHROME, -1, 0, 1.38f, 1.6f, 0.42f, 0.24f, 0.034f, 0.003f, 4);
            chain(m, 1.44f, 0.46f, 0.325f, 1.46f, 0.46f, 0f, 0.1f);
            // Bars over the side windows.
            m.slab(STEEL, 0.26f, 0.95f, 0.9f, 0.93f, 0.02f, 0.535f, 0.555f);
            m.slab(RUST, 0.26f, 1.02f, 0.86f, 1.0f, 0.02f, 0.535f, 0.555f);
            teeth(m, 0.24f, 1.34f, 0.72f, 1.34f, 0.5f, 4, 0.1f);
            drum(m, RUST, -1.06f, 0.86f, 0.36f, 0.1f, 0.3f);
            pike(m, -1.36f, 0.66f, 1.86f, 0.62f, RAG);
        });
        skull(m, 1.33f, 0.82f, 0, 1.25f);
        plate(m, RUST, 0.5f, 1.362f, 0.8f, 1.362f, -0.36f, -0.06f);
        chain(m, -1.47f, 0.72f, 0.28f, -1.47f, 0.72f, -0.28f, 0.14f);
        m.faceZ(MARK, 0.5615f, 1, 0.64f, 0.84f, 0.63f, 0.83f);
    }

    /** What's been welded to the Juggernaut's turret. */
    static void turret(CarMesh m) {
        patch(m, RUST, -0.02f, 0.4f, 0.3f, 0.16f, 0.385f, 0.08f);
        m.both(() -> {
            teeth(m, -0.3f, 0.5f, 0.1f, 0.55f, 0.28f, 4, 0.1f);
            chain(m, -0.3f, 0.34f, 0.37f, 0.16f, 0.24f, 0.4f, 0.08f);
        });
        plate(m, SCRAP, -0.34f, 0.52f, -0.1f, 0.565f, -0.28f, -0.02f);
        spare(m, -0.52f, 0.24f, 0.24f, 0.13f);
    }

    private static void skimmer(CarMesh m) {
        m.both(() -> {
            patch(m, RUST, -0.66f, 0.53f, 0.26f, 0.18f, 0.624f, 0.06f);
            patch(m, SCRAP, 0.06f, 0.55f, 0.22f, 0.15f, 0.624f, -0.07f);
            // Ribs down the bow, like the jaw of something big.
            for (int k = 0; k < 4; k++) {
                float x = 0.78f + k * 0.15f, z = 0.6f - k * k * 0.022f;
                m.cone(BONE, -1, 1, 0.56f, 0.9f - k * 0.02f, x, z, 0.034f, 0.006f, 6);
                m.box(CANVAS, x - 0.03f, 0.6f, z - 0.034f, x + 0.03f, 0.63f, z + 0.034f);
            }
            m.cone(CHROME, -1, 0, 1.36f, 1.68f, 0.5f, 0.22f, 0.036f, 0.003f, 4);
            teeth(m, -0.5f, 0.66f, -1.2f, 0.66f, 0.6f, 5, 0.1f);
            jerry(m, -0.42f, 0.44f, 0.625f);
            wrap(m, 0.53f, 0.9f, 0.571f, 0.03f, 0.12f);
            wrap(m, -0.225f, 0.94f, 0.571f, 0.03f, 0.1f);
            chain(m, 0.5f, 1.3f, 0.6f, -0.24f, 1.3f, 0.6f, 0.07f);
            drum(m, RUST, -1.14f, 0.42f, 0.44f, 0.1f, 0.28f);
        });
        // Patches on the awning and the bow; a skull up front.
        plate(m, RUST, -0.14f, 1.4f, 0.16f, 1.4f, 0.06f, 0.44f);
        plate(m, SCRAP, 0.1f, 1.402f, 0.38f, 1.402f, -0.42f, -0.16f);
        plate(m, STEEL, 0.8f, 0.68f, 0.96f, 0.672f, -0.5f, -0.3f);
        skull(m, 1.38f, 0.82f, 0, 1.1f);
        pike(m, -1.27f, 0.42f, 1.84f, 0.57f, RAG);
        pike(m, -1.27f, 0.42f, 1.7f, -0.57f, LEATHER2);
    }

    // =================================================================== inside
    /** Repairs to the cabin: tape, wire, a plate where the glovebox was, and a bone for a gear knob. */
    static void cabin(CarMesh m, RigVariant v, CarShapes.Plan p) {
        float dx = p.dash(), cy = p.seatY(), sx = p.seatX();
        boolean open = v == RigVariant.SKIMMER;
        // A plate over the glovebox, and sacking taped over a split in the dash.
        m.box(SCRAP, dx - 0.018f, cy + 0.185f, 0.15f, dx - 0.01f, cy + 0.262f, 0.4f);
        for (float z : new float[]{0.165f, 0.385f}) {
            for (float y : new float[]{0.197f, 0.25f}) {
                m.box(CHROME, dx - 0.026f, cy + y - 0.006f, z - 0.006f, dx - 0.017f, cy + y + 0.006f, z + 0.006f);
            }
        }
        m.slab(CANVAS, dx + 0.012f, cy + 0.388f, dx + 0.1f, cy + 0.392f, 0.008f, 0.17f, 0.25f);
        m.slab(CANVAS, dx - 0.01f, cy + 0.345f, dx + 0.018f, cy + 0.391f, 0.008f, 0.17f, 0.25f);
        // Loose wires under the dash.
        m.slab(TAIL, dx - 0.012f, cy + 0.19f, dx - 0.03f, cy + 0.11f, 0.006f, 0.02f, 0.026f);
        m.slab(AMBER, dx - 0.03f, cy + 0.11f, dx + 0.02f, cy + 0.08f, 0.006f, 0.02f, 0.026f);
        m.slab(AMBER, dx - 0.012f, cy + 0.19f, dx - 0.022f, cy + 0.13f, 0.006f, -0.03f, -0.024f);
        if (!open) {
            // The knob: a little skull.
            m.box(BONE, sx + 0.15f, cy + 0.125f, -0.027f, sx + 0.206f, cy + 0.175f, 0.027f);
            m.box(BONE, sx + 0.155f, cy + 0.105f, -0.018f, sx + 0.2f, cy + 0.125f, 0.018f);
            m.shade(0.3f).box(RUBBER, sx + 0.148f, cy + 0.138f, -0.019f, sx + 0.152f, cy + 0.154f, -0.006f)
                    .box(RUBBER, sx + 0.148f, cy + 0.138f, 0.006f, sx + 0.152f, cy + 0.154f, 0.019f).shade(1f);
            // Something on a string from the mirror.
            float rf = p.roofFront(), r = p.roof();
            m.box(LEATHER, rf - 0.017f, r - 0.15f, 0.039f, rf - 0.013f, r - 0.085f, 0.043f);
            m.cone(BONE, -1, 1, r - 0.15f, r - 0.21f, rf - 0.015f, 0.041f, 0.012f, 0.002f, 5);
            m.both(() -> m.box(SCRAP, sx - 0.12f, cy + 0.17f, 0.463f, sx + 0.1f, cy + 0.235f, 0.469f));
        }
    }
}
