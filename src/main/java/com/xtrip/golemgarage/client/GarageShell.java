package com.xtrip.golemgarage.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.xtrip.golemgarage.block.GarageStyle;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * What makes a Garage look like a building instead of a box: a roof with eaves, corner posts, a foundation, window
 * and door frames, and each style's own details. It's a list of textured quads in the room's own space, so the
 * finished Garage in the world and the model in the Garage Planner are the same thing.
 * <p>
 * Room space: x runs along the front wall with 0 in the middle, z goes in from the front wall's outer face, and y is
 * up from the floor.
 */
final class GarageShell {
    static final int IRON = 96, RUSTED = 97, CLAD = 98, LED = 99, CONCRETE = 100, FORMED = 101, BARN_RED = 102, WHITE = 103,
            SHINGLE = 104, STONE = 105, AWNING = 106, SANDBAG = 107, LOUVRE = 108, BULB = 109, PLANK = 110, DARK = 111,
            PANE = 112, ROLLER = 113, HAZARD = 114, POST = 115, CONTROL = 116, CAMO = 117, GRAPHITE = 118, BRASS = 119,
            BONE = 120, RAG = 121, HIDE = 122, PATCH = 123;
    static final int FRONT = 0, BACK = 1, LEFT = 2, RIGHT = 3;
    private static final int GLOW = 0xF000F0;

    /** What the shell has to know about the room it wraps. */
    interface Room {
        /** 0 solid wall, 1 window, 2 door, 3 controller. i counts along the wall's inside, from 0. */
        int at(int side, int i, int y);

        /** Light at a point in room space. */
        int light(float x, float y, float z);

        /** Whether a corner or roof-edge spot (which the room itself doesn't need) has a block in it already. */
        default boolean filled(int side, int i, int y) {
            return true;
        }

        /** Where the controller is along the front wall. */
        default float entry() {
            return 0;
        }

        /** Whether there's open air for a roof to rise into. */
        boolean roofRoom();
    }

    record Quad(float[] p, float[] uv, float nx, float ny, float nz, int light) {
    }

    final List<Quad> quads = new ArrayList<>();
    final GarageStyle style;
    final int w, d, h;
    /** Half the outside width, the outside length, and the top of the walls. */
    final float a, len, top;
    /** Highest point, for framing the preview. */
    float peak;
    private final Room room;
    private boolean glow;

    GarageShell(GarageStyle style, int w, int d, int h, Room room, boolean walls) {
        this.style = style;
        this.w = w;
        this.d = d;
        this.h = h;
        this.room = room;
        this.a = w / 2f + 1;
        this.len = d + 2;
        this.top = h + 1;
        this.peak = top;
        if (walls) {
            plainWalls();
        } else {
            closeGaps();
        }
        switch (style) {
            case SHOWROOM -> showroom();
            case BUNKER -> bunker();
            case BARN -> barn();
            default -> wasteland();
        }
        rough();
    }

    // =================================================================== what's been nailed on since
    /** A number from 0 to 1 that's always the same for the same place. */
    private static float chance(int a, int b) {
        int k = (a + 1) * 73856093 ^ (b + 1) * 19349663 ^ 0x5bd1e995;
        k ^= k >>> 13;
        k *= 0x5bd1e995;
        k ^= k >>> 15;
        return (k & 1023) / 1023f;
    }

    /** Every style gets the same treatment out here: patches, spikes, chains, rags and bones. */
    private void rough() {
        int[] sheets = {PATCH, RUSTED, IRON, PATCH, HIDE};
        for (int side = 0; side < 4; side++) {
            int n = cells(side), own = style.ordinal() * 31;
            float half = half(side);
            // Sheets nailed over the walls, none of them level.
            for (int i = 0; i < n; i++) {
                for (int y = 0; y < h; y += 2) {
                    // The sign hangs by the controller: keep it readable.
                    boolean sign = side == FRONT && y < 4 && Math.abs(i + 0.5f - n / 2f - room.entry()) < 2.2f;
                    if (sign || chance(i * 5 + side + own, y * 3 + 1) < 0.42f || !solid(side, i, i, y, Math.min(h - 1, y + 1))) {
                        continue;
                    }
                    float u = i + 0.5f - n / 2f, tilt = (chance(i, y + side * 7) - 0.5f) * 0.22f, tall = 0.55f + 0.6f * chance(side + 3, i * 3 + y);
                    float v = y + 0.45f + 0.5f * chance(i + 11, y + side), out = 0.028f + 0.02f * chance(y, i);
                    int tile = sheets[(int) (chance(side * 9 + y + own, i) * 4.99f)];
                    brace(side, u - 0.43f, v - tilt, u + 0.43f, v + tilt, tall, out, tile);
                    for (int k = -1; k <= 1; k += 2) {
                        slab(side, u + k * 0.36f - 0.03f, v + tall * 0.36f + k * tilt * 0.8f - 0.03f, u + k * 0.36f + 0.03f, v + tall * 0.36f + k * tilt * 0.8f + 0.03f, out, out + 0.025f, DARK);
                    }
                }
            }
            // Stakes leaning out from the corners.
            for (int k = -1; k <= 1; k += 2) {
                for (int j = 0; j < 3; j++) {
                    float u = k * (half - 0.15f - j * 0.34f);
                    int cell = (int) Math.floor(u + n / 2f);
                    if (cell >= 0 && cell < n && room.at(side, cell, 0) != 0) {
                        continue;
                    }
                    float up = 1.35f - j * 0.22f + 0.2f * chance(side * 3 + j, k + 5);
                    spar(onWall(side, u, 0, 0.1f), onWall(side, u + k * 0.1f, up, 0.62f - j * 0.05f), 0.055f, 0.006f, j == 1 ? POST : PLANK);
                }
            }
        }
        float c = Mth.clamp(room.entry(), -a + 1.2f, a - 1.2f), cy = Math.min(h - 0.9f, 3f);
        switch (style) {
            case SHOWROOM -> {
                crown(top + 0.58f, 0.46f, 1.1f, RUSTED);
                skull(Mth.clamp(room.entry(), -a + 0.2f + Math.min(a - 0.2f, 3.2f), a - 0.2f - Math.min(a - 0.2f, 3.2f)), Math.min(h - 0.9f, 3.3f) + 0.85f, -1.78f, 1f);
                for (int s = -1; s <= 1; s += 2) {
                    mast(s * (a + 0.2f), top + 0.5f, -0.2f, 2.3f, RAG, s);
                    chain(new Vector3f(s * (a + 0.44f), top + 0.1f, 0.3f), new Vector3f(s * (a + 0.44f), top + 0.1f, len / 2), 0.5f);
                    chain(new Vector3f(s * (a + 0.44f), top + 0.1f, len / 2), new Vector3f(s * (a + 0.44f), top + 0.1f, len - 0.3f), 0.5f);
                }
                peak = Math.max(peak, top + 2.9f);
            }
            case BUNKER -> {
                skull(c, cy + 0.62f, -0.84f, 1.1f);
                for (int s = -1; s <= 1; s += 2) {
                    mast(s * (a + 0.1f), top + 0.7f, len - 0.2f, 2.4f, s < 0 ? RAG : HIDE, s);
                    chain(new Vector3f(c + s * 1.84f, cy + 0.05f, -0.8f), new Vector3f(c, cy + 0.05f, -0.8f), 0.3f);
                }
                spikes(top + 0.15f, 0.33f, 1.3f);
                peak = Math.max(peak, top + 3.2f);
            }
            case BARN -> {
                if (!room.roofRoom()) {
                    break;
                }
                float ry = top + a * 0.8f;
                skull(0, ry + 0.34f, -0.82f, 1.15f);
                for (float z = 0.1f; z < len; z += 0.9f) {
                    spar(new Vector3f(0, ry + 0.1f, z), new Vector3f(0, ry + 0.55f + 0.2f * chance((int) (z * 10), 3), z + 0.08f), 0.05f, 0.005f, POST);
                }
                for (int s = -1; s <= 1; s += 2) {
                    mast(s * (a + 0.28f), h * 0.5f, -0.2f, h * 0.5f + 2.2f, s < 0 ? HIDE : RAG, s);
                    // Sheets over the holes in the roof.
                    float x0 = s * (a + 0.3f), y0 = top, x1 = s * a * 0.76f, y1 = top + a * 0.38f;
                    plane(x0, y0 + 0.16f, x1, y1 + 0.16f, len * (s < 0 ? 0.2f : 0.55f), len * (s < 0 ? 0.2f : 0.55f) + 1.7f, 0.05f, s < 0 ? RUSTED : IRON);
                }
            }
            default -> {
                float hi = top + 1.35f;
                if (!room.roofRoom()) {
                    spikes(top, 0.2f, 0.9f);
                    skull(c, top + 0.1f, -0.3f, 1.1f);
                    break;
                }
                skull(c, hi + 0.5f, -0.78f, 1.5f);
                for (float x = -a - 0.3f; x <= a + 0.3f; x += 0.55f) {
                    if (Math.abs(x - c) > 0.9f) {
                        spar(new Vector3f(x, hi + 0.02f, -0.5f), new Vector3f(x + 0.05f, hi + 0.5f + 0.25f * chance((int) (x * 20), 8), -0.72f), 0.045f, 0.004f, POST);
                    }
                }
                nest(-a * 0.52f, top + 0.5f, len * 0.68f);
                for (int s = -1; s <= 1; s += 2) {
                    mast(s * (a + 0.28f), h * 0.4f, -0.28f, h * 0.6f + 3.6f, s < 0 ? RAG : HIDE, s);
                }
                stacks();
            }
        }
        // Chain slung along the front, off the eaves.
        if (style != GarageStyle.SHOWROOM) {
            float y = h + 0.55f;
            for (float x = -a + 0.3f; x + 1.4f < a; x += 1.5f) {
                chain(new Vector3f(x, y, -0.2f), new Vector3f(x + 1.4f, y, -0.2f), 0.28f + 0.12f * chance((int) (x * 10), 2));
            }
        }
    }

    /** Spikes pointing out and up all the way round, every so often. */
    private void spikes(float y, float out, float step) {
        for (int side = 0; side < 4; side++) {
            float half = half(side);
            int n = Math.max(2, Math.round(half * 2 / step));
            for (int i = 0; i <= n; i++) {
                float u = -half + half * 2 * i / n;
                spar(onWall(side, u, y, out), onWall(side, u, y + 0.34f, out + 0.5f), 0.05f, 0.004f, POST);
            }
        }
    }

    /** Ragged sheets standing along the top of a wall, with spikes between them. */
    private void crown(float y, float out, float step, int tile) {
        for (int side = 0; side < 4; side++) {
            float half = half(side) + out - 0.1f;
            int n = Math.max(2, Math.round(half * 2 / step));
            float w = half * 2 / n;
            for (int i = 0; i < n; i++) {
                float u = -half + w * i, tall = 0.25f + 0.55f * chance(i * 3, side + 2);
                slab(side, u + 0.04f, y - 0.05f, u + w - 0.04f, y + tall, out - 0.1f, out - 0.04f, i % 3 == 0 ? PATCH : i % 3 == 1 ? tile : IRON);
                spar(onWall(side, u, y, out - 0.12f), onWall(side, u, y + 0.95f, out - 0.02f), 0.045f, 0.004f, POST);
            }
        }
    }

    /** A pole with a rag streaming from it. side is which way the rag blows. */
    private void mast(float x, float y, float z, float tall, int rag, int side) {
        spar(new Vector3f(x, y, z), new Vector3f(x, y + tall, z), 0.045f, 0.035f, PLANK);
        spar(new Vector3f(x, y + tall, z), new Vector3f(x, y + tall + 0.4f, z), 0.05f, 0.004f, DARK);
        box(x - 0.07f, y + tall - 0.12f, z - 0.07f, x + 0.07f, y + tall - 0.04f, z + 0.07f, HIDE, HIDE);
        float[] l = {0.9f, 1.15f, 0.95f, 1.25f, 0.8f, 1.0f, 0.45f};
        for (int k = 0; k < l.length; k++) {
            float y1 = y + tall - 0.16f - k * 0.13f, x1 = x + side * l[k], o = (k % 2) * 0.012f;
            box(Math.min(x + side * 0.03f, x1), y1 - 0.13f, z - 0.012f + o, Math.max(x + side * 0.03f, x1), y1, z + 0.012f + o, rag, rag);
        }
        peak = Math.max(peak, y + tall + 0.4f);
    }

    /** A lookout on the roof: four crooked legs, a floor of planks, a rail and a scrap of shade. */
    private void nest(float x, float y, float z) {
        float f = y + 1.7f;
        for (int i = -1; i <= 1; i += 2) {
            for (int j = -1; j <= 1; j += 2) {
                spar(new Vector3f(x + i * 0.72f, y - 0.1f, z + j * 0.72f), new Vector3f(x + i * 0.58f, f + 1.75f + (i < 0 ? 0.25f : 0), z + j * 0.58f), 0.06f, 0.05f, PLANK);
            }
            spar(new Vector3f(x + i * 0.7f, y + 0.2f, z - 0.68f), new Vector3f(x + i * 0.62f, f - 0.1f, z + 0.62f), 0.035f, 0.035f, POST);
            spar(new Vector3f(x - 0.66f, f + 0.55f, z + i * 0.66f), new Vector3f(x + 0.66f, f + 0.6f, z + i * 0.66f), 0.035f, 0.035f, POST);
            spar(new Vector3f(x + i * 0.66f, f + 0.58f, z - 0.66f), new Vector3f(x + i * 0.66f, f + 0.52f, z + 0.66f), 0.035f, 0.035f, POST);
        }
        box(x - 0.78f, f, z - 0.78f, x + 0.78f, f + 0.09f, z + 0.78f, PLANK, PLANK);
        box(x - 0.7f, f + 0.1f, z - 0.7f, x + 0.1f, f + 0.62f, z - 0.64f, RUSTED, RUSTED);
        box(x - 0.72f, f + 0.12f, z - 0.2f, x - 0.66f, f + 0.7f, z + 0.6f, PATCH, PATCH);
        sheet(new Vector3f(x - 0.85f, f + 2.02f, z - 0.85f), new Vector3f(x - 0.85f, f + 2.0f, z + 0.85f), new Vector3f(x + 0.85f, f + 1.74f, z + 0.85f),
                new Vector3f(x + 0.85f, f + 1.76f, z - 0.85f), 0.04f, HIDE);
        glow = true;
        box(x - 0.1f, f + 1.5f, z - 0.1f, x + 0.1f, f + 1.68f, z + 0.1f, BULB, BULB);
        glow = false;
        peak = Math.max(peak, f + 2.1f);
    }

    /** Two great exhausts off some dead truck, running up the right-hand wall. */
    private void stacks() {
        for (int k = 0; k < 2; k++) {
            float z = len * 0.3f + k * 0.42f, x = a + 0.24f, t = top + 1.9f + k * 0.35f;
            spar(new Vector3f(x, h * 0.45f, z), new Vector3f(x, t, z), 0.12f, 0.12f, RUSTED);
            spar(new Vector3f(x, t - 0.06f, z), new Vector3f(x + 0.16f, t + 0.42f, z), 0.13f, 0.16f, POST);
            spar(new Vector3f(a - 0.05f, h * 0.45f + 0.1f, z), new Vector3f(x + 0.02f, h * 0.45f + 0.1f, z), 0.1f, 0.1f, POST);
            for (float y = h * 0.7f; y < t; y += 1.1f) {
                box(x - 0.16f, y, z - 0.16f, x + 0.16f, y + 0.07f, z + 0.16f, DARK, DARK);
            }
        }
    }

    /** Links hanging between two points. */
    private void chain(Vector3f p, Vector3f q, float sag) {
        int n = Math.max(4, Math.round((p.distance(q) + sag) / 0.13f));
        for (int i = 0; i <= n; i++) {
            float t = i / (float) n;
            Vector3f c = new Vector3f(p).lerp(q, t).sub(0, sag * 4 * t * (1 - t), 0);
            float r = i % 2 == 0 ? 0.045f : 0.018f, v = i % 2 == 0 ? 0.018f : 0.045f;
            box(c.x - 0.045f, c.y - v, c.z - r, c.x + 0.045f, c.y + v, c.z + r, POST, POST);
        }
    }

    /** The horned skull of some great beast over the way in, its crown at y, looking out of the front. */
    private void skull(float x, float y, float z, float s) {
        box(x - 0.2f * s, y - 0.2f * s, z - 0.12f * s, x + 0.2f * s, y, z + 0.1f * s, BONE, BONE);
        box(x - 0.15f * s, y - 0.34f * s, z - 0.14f * s, x + 0.15f * s, y - 0.2f * s, z + 0.08f * s, BONE, BONE);
        box(x - 0.1f * s, y - 0.56f * s, z - 0.18f * s, x + 0.1f * s, y - 0.34f * s, z + 0.04f * s, BONE, BONE);
        for (int k = -1; k <= 1; k += 2) {
            float e = x + k * 0.1f * s, q = x + k * 0.045f * s;
            box(e - 0.05f * s, y - 0.28f * s, z - 0.146f * s, e + 0.05f * s, y - 0.16f * s, z - 0.05f * s, DARK, DARK);
            box(q - 0.02f * s, y - 0.5f * s, z - 0.186f * s, q + 0.02f * s, y - 0.44f * s, z - 0.1f * s, DARK, DARK);
            float[][] h = {{0.18f, -0.08f, 0, 0.075f}, {0.42f, -0.1f, -0.02f, 0.065f}, {0.62f, -0.02f, -0.07f, 0.05f}, {0.74f, 0.16f, -0.14f, 0.032f}, {0.76f, 0.36f, -0.2f, 0.004f}};
            for (int i = 0; i + 1 < h.length; i++) {
                spar(new Vector3f(x + k * h[i][0] * s, y + h[i][1] * s, z + h[i][2] * s), new Vector3f(x + k * h[i + 1][0] * s, y + h[i + 1][1] * s, z + h[i + 1][2] * s),
                        h[i][3] * s, h[i + 1][3] * s, BONE);
            }
        }
        peak = Math.max(peak, y + 0.4f * s);
    }

    /** A square beam or spike between any two points, r0 thick (half) at the first and r1 at the second. */
    private void spar(Vector3f p, Vector3f q, float r0, float r1, int tile) {
        Vector3f dir = new Vector3f(q).sub(p);
        float l = dir.length();
        if (l < 1e-4f) {
            return;
        }
        dir.div(l);
        Vector3f side = Math.abs(dir.y) > 0.9f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0).cross(dir).normalize();
        Vector3f up = new Vector3f(dir).cross(side).normalize();
        side = new Vector3f(up).cross(dir).normalize();
        Vector3f[] e = {new Vector3f(side).add(up), new Vector3f(up).sub(side), new Vector3f(side).add(up).negate(), new Vector3f(side).sub(up)};
        int k = Math.max(1, Mth.ceil(l - 1e-3f));
        for (int i = 0; i < k; i++) {
            float t0 = i / (float) k, t1 = (i + 1) / (float) k, a0 = Mth.lerp(t0, r0, r1), a1 = Mth.lerp(t1, r0, r1);
            Vector3f c0 = new Vector3f(p).lerp(q, t0), c1 = new Vector3f(p).lerp(q, t1);
            for (int f = 0; f < 4; f++) {
                Vector3f x = e[f], y = e[(f + 1) % 4];
                add(at(c0, x, a0, y, 0), at(c0, y, a0, x, 0), at(c1, y, a1, x, 0), at(c1, x, a1, y, 0),
                        new float[]{0, 0, a0 * 2, 0, a1 * 2, l / k, 0, l / k}, new Vector3f(x).add(y).normalize(), tile);
            }
        }
        for (int end = 0; end < 2; end++) {
            float w = end == 0 ? r0 : r1;
            if (w > 0.01f) {
                Vector3f c = end == 0 ? p : q;
                add(at(c, e[0], w, e[1], 0), at(c, e[1], w, e[0], 0), at(c, e[2], w, e[0], 0), at(c, e[3], w, e[0], 0),
                        new float[]{0, 0, w * 2, 0, w * 2, w * 2, 0, w * 2}, end == 0 ? new Vector3f(dir).negate() : dir, tile);
            }
        }
    }

    // =================================================================== the four styles
    private void wasteland() {
        plinth(0.3f, 0.1f, FORMED);
        posts(0.42f, 0.13f, POST, top);
        piers(0.3f, 0.1f, POST, top);
        openings(POST, RUSTED, HAZARD);
        // Scrap sheets nailed over the walls, and braces holding it all up.
        for (int side = LEFT; side <= RIGHT; side++) {
            for (int i = 0; i + 2 < d; i += 3) {
                if (solid(side, i, i + 2, 0, h - 1)) {
                    float u = -d / 2f + i;
                    brace(side, u + 0.3f, 0.35f, u + 2.7f, h - 0.4f, 0.16f, 0.07f, POST);
                }
            }
        }
        for (int side : new int[]{FRONT, BACK}) {
            for (int s = -1; s <= 1; s += 2) {
                int i = s < 0 ? 0 : w - 1;
                if (solid(side, i, i, h - 2, h - 1)) {
                    float u = s * (w / 2f - 0.5f);
                    slab(side, u - 0.48f, h - 1.7f, u + 0.44f, h - 0.5f, 0, 0.05f, s < 0 ? RUSTED : IRON);
                }
            }
        }
        if (!room.roofRoom()) {
            ring(top - 0.15f, top + 0.12f, -0.4f, 0.2f, POST);
            return;
        }
        // A lean-to roof, high at the front, with sheets of iron that don't quite match.
        float o = 0.6f, hi = top + 1.35f, lo = top + 0.2f, z0 = -o, z1 = len + o;
        peak = hi + 0.6f;
        float slope = (hi - lo) / (z1 - z0);
        for (int k = 0; k < Math.ceil(2 * (a + o)); k++) {
            float x0 = -a - o + k, x1 = Math.min(a + o, x0 + 1);
            float jag = ((k * 7) % 3) * 0.05f;
            int tile = (k * 5 + 2) % 7 < 2 ? RUSTED : IRON;
            pitch(x0, x1, z0 - jag, hi + slope * jag, z1 + jag, lo - slope * jag, 0.09f, tile);
        }
        // A patch, two tyres to hold it down, and a tank.
        pitch(-a * 0.55f, -a * 0.55f + 1.4f, len * 0.35f, hi - slope * (len * 0.35f + o) + 0.05f, len * 0.35f + 1.5f,
                hi - slope * (len * 0.35f + 1.5f + o) + 0.05f, 0.05f, RUSTED);
        for (float[] t : new float[][]{{a * 0.35f, len * 0.3f}, {-a * 0.2f, len * 0.72f}}) {
            float y = hi - slope * (t[1] + o);
            box(t[0] - 0.4f, y - 0.05f, t[1] - 0.4f, t[0] + 0.4f, y + 0.24f, t[1] + 0.4f, GarageSkin.TYRE, GarageSkin.TYRE_TOP);
        }
        tank(a * 0.55f, hi - slope * (len * 0.62f + o), len * 0.62f);
        // Boarded-in gap under the high side, rafters poking out, and a row of bulbs.
        shedEnds(hi - 0.02f, lo - 0.02f, z0, z1, RUSTED);
        for (float x = -a + 0.5f; x <= a - 0.4f; x += 1.5f) {
            box(x - 0.07f, hi - 0.24f, z0 + 0.06f, x + 0.07f, hi - 0.08f, 0.2f, PLANK, PLANK);
        }
        glow = true;
        for (float x = -a + 0.25f; x <= a; x += 0.75f) {
            box(x - 0.055f, hi - 0.36f - 0.1f * Mth.abs(Mth.sin(x * 2.1f)), z0 + 0.02f, x + 0.055f, hi - 0.24f - 0.1f * Mth.abs(Mth.sin(x * 2.1f)),
                    z0 + 0.13f, BULB, BULB);
        }
        glow = false;
    }

    private void tank(float x, float y, float z) {
        for (float[] l : new float[][]{{-0.5f, -0.5f}, {0.42f, -0.5f}, {-0.5f, 0.42f}, {0.42f, 0.42f}}) {
            box(x + l[0], y - 0.3f, z + l[1], x + l[0] + 0.08f, y + 0.75f, z + l[1] + 0.08f, POST, POST);
        }
        box(x - 0.6f, y + 0.7f, z - 0.6f, x + 0.6f, y + 0.78f, z + 0.6f, PLANK, PLANK);
        box(x - 0.52f, y + 0.78f, z - 0.52f, x + 0.52f, y + 1.72f, z + 0.52f, IRON, RUSTED);
        box(x - 0.56f, y + 1.0f, z - 0.56f, x + 0.56f, y + 1.06f, z + 0.56f, POST, POST);
        box(x - 0.56f, y + 1.46f, z - 0.56f, x + 0.56f, y + 1.52f, z + 0.56f, POST, POST);
        box(x - 0.3f, y + 1.72f, z - 0.3f, x + 0.3f, y + 1.86f, z + 0.3f, RUSTED, RUSTED);
        peak = Math.max(peak, y + 1.9f);
    }

    private void showroom() {
        plinth(0.26f, 0.07f, DARK);
        posts(0.24f, 0.07f, DARK, top);
        openings(DARK, DARK, CLAD);
        // A deep white fascia floating on a line of light, with a dark cap.
        float f0 = top - 0.32f, f1 = top + 0.5f;
        peak = f1 + 0.6f;
        ring(f0, f1, -0.55f, 0.42f, CLAD);
        ring(f1, f1 + 0.08f, -0.6f, 0.48f, DARK);
        glow = true;
        ring(f0 - 0.07f, f0, -0.05f, 0.36f, LED);
        ring(f0 + 0.32f, f0 + 0.38f, 0.42f, 0.435f, LED);
        glow = false;
        // Entrance canopy.
        float cy = Math.min(h - 0.9f, 3.3f), cw = Math.min(a - 0.2f, 3.2f), out = 1.7f;
        float c = Mth.clamp(room.entry(), -a + 0.2f + cw, a - 0.2f - cw);
        box(c - cw, cy, -out, c + cw, cy + 0.2f, 0.02f, CLAD, GRAPHITE);
        box(c - cw - 0.03f, cy + 0.2f, -out - 0.03f, c + cw + 0.03f, cy + 0.25f, 0.02f, DARK, DARK);
        glow = true;
        box(c - cw + 0.06f, cy + 0.06f, -out - 0.012f, c + cw - 0.06f, cy + 0.12f, -out, LED, LED);
        for (float x = c - cw + 0.6f; x <= c + cw - 0.5f; x += (2 * cw - 1.2f) / 3f) {
            box(x - 0.11f, cy - 0.015f, -out / 2 - 0.11f, x + 0.11f, cy, -out / 2 + 0.11f, LED, LED);
        }
        glow = false;
        for (int s = -1; s <= 1; s += 2) {
            float x = c + s * (cw - 0.12f);
            box(x - 0.06f, -0.02f, -out + 0.08f, x + 0.06f, cy, -out + 0.2f, DARK, DARK);
            box(x - 0.13f, -0.02f, -out + 0.01f, x + 0.13f, 0.05f, -out + 0.27f, GRAPHITE, GRAPHITE);
        }
        // Air conditioning on the back corner.
        float hx = 0.05f, hz = len - 0.5f;
        box(hx - 0.7f, f1 + 0.08f, hz - 0.5f, hx + 0.6f, f1 + 0.16f, hz + 0.5f, DARK, DARK);
        box(hx - 0.62f, f1 + 0.16f, hz - 0.42f, hx + 0.52f, f1 + 0.78f, hz + 0.42f, LOUVRE, CLAD);
        box(hx - 0.33f, f1 + 0.78f, hz - 0.28f, hx + 0.23f, f1 + 0.82f, hz + 0.28f, GarageProps.GRILLE, GarageProps.GRILLE);
    }

    private void bunker() {
        plinth(0.5f, 0.16f, FORMED);
        openings(DARK, CONCRETE, HAZARD);
        // Sloped buttresses at the corners and along the walls.
        for (int side = 0; side < 4; side++) {
            float half = half(side);
            int n = cells(side);
            for (int s = -1; s <= 1; s += 2) {
                buttress(side, s * (half - 0.4f), 0.8f, 0.75f, CONCRETE);
            }
            for (int i = 2; i < n - 1; i += 3) {
                if (solid(side, i, i, 0, h - 1) && !(side == FRONT && Math.abs(i - (n - 1) / 2f - room.entry()) < 2.6f)) {
                    buttress(side, i + 0.5f - n / 2f, 0.44f, 0.5f, CONCRETE);
                }
            }
        }
        // A heavy lid with battlements, sandbags across the front.
        float t = top;
        ring(t - 0.35f, t + 0.3f, -0.8f, 0.32f, CONCRETE);
        ring(t - 0.05f, t + 0.03f, 0.32f, 0.35f, DARK);
        peak = t + 1.6f;
        for (int side = 0; side < 4; side++) {
            float half = half(side) + 0.32f;
            int n = Math.max(3, Math.round(half * 2 / 1.3f) | 1);
            float step = half * 2 / n;
            for (int i = 0; i < n; i += 2) {
                float u = -half + i * step;
                slab(side, u, t + 0.3f, u + step, t + 0.78f, -0.42f, 0.32f, CONCRETE);
                slab(side, u - 0.03f, t + 0.78f, u + step + 0.03f, t + 0.86f, -0.45f, 0.35f, FORMED);
            }
            if (side == FRONT) {
                for (int i = 1; i < n; i += 2) {
                    float u = -half + i * step;
                    slab(side, u + 0.02f, t + 0.3f, u + step - 0.02f, t + 0.62f, -0.36f, 0.26f, SANDBAG);
                }
            }
        }
        // A blast hood over the entrance.
        float cy = Math.min(h - 0.9f, 3f);
        float c = Mth.clamp(room.entry(), -a + 2, a - 2);
        box(c - 2.0f, cy, -0.75f, c + 2.0f, cy + 0.36f, 0.02f, CONCRETE, FORMED);
        box(c - 2.01f, cy + 0.06f, -0.77f, c + 2.01f, cy + 0.26f, -0.75f, HAZARD, HAZARD);
        for (int s = -1; s <= 1; s += 2) {
            box(c + s * 1.84f - 0.16f, -0.02f, -0.62f, c + s * 1.84f + 0.16f, cy, 0.02f, CONCRETE, CONCRETE);
        }
        // Radio mast.
        float mx = -a + 0.75f, mz = 0.75f;
        box(mx - 0.2f, t, mz - 0.2f, mx + 0.2f, t + 0.3f, mz + 0.2f, DARK, DARK);
        box(mx - 0.045f, t + 0.3f, mz - 0.045f, mx + 0.045f, t + 3f, mz + 0.045f, DARK, DARK);
        for (int k = 0; k < 3; k++) {
            box(mx - 0.4f + k * 0.08f, t + 1.7f + k * 0.45f, mz - 0.025f, mx + 0.4f - k * 0.08f, t + 1.75f + k * 0.45f, mz + 0.025f, DARK, DARK);
        }
        glow = true;
        box(mx - 0.06f, t + 3f, mz - 0.06f, mx + 0.06f, t + 3.12f, mz + 0.06f, GarageSkin.JERRY, GarageSkin.JERRY);
        glow = false;
    }

    private void barn() {
        plinth(0.42f, 0.12f, STONE);
        posts(0.34f, 0.08f, WHITE, top);
        piers(0.2f, 0.06f, WHITE, top);
        openings(WHITE, WHITE, WHITE);
        for (int side = 0; side < 4; side++) {
            float half = half(side);
            slab(side, -half, h + 0.72f, half, h + 0.94f, 0, 0.07f, WHITE);
        }
        if (!room.roofRoom()) {
            ring(top - 0.1f, top + 0.12f, -0.4f, 0.25f, SHINGLE);
            return;
        }
        // Gambrel roof: steep lower slopes, shallow upper ones, ridge running front to back.
        float ex = a + 0.5f, ey = top - 0.35f, kx = a * 0.66f, ky = top + a * 0.52f, ry = top + a * 0.8f, o = 0.65f;
        peak = ry + 1.7f;
        for (int s = -1; s <= 1; s += 2) {
            plane(s * ex, ey, s * kx, ky, -o, len + o, 0.13f, SHINGLE);
            plane(s * (kx + 0.05f), ky - 0.03f, 0, ry, -o, len + o, 0.13f, SHINGLE);
            // White rake boards on both gables.
            for (float z : new float[]{-o - 0.05f, len + o - 0.05f}) {
                rake(s * ex, ey, s * kx, ky, z, z + 0.1f, 0.24f, WHITE);
                rake(s * kx, ky, 0, ry, z, z + 0.1f, 0.24f, WHITE);
            }
        }
        box(-0.13f, ry - 0.02f, -o - 0.05f, 0.13f, ry + 0.13f, len + o + 0.05f, DARK, DARK);
        // Boarded gables.
        for (float y = top; y < ry - 0.02f; y += 0.125f) {
            float yy = Math.min(ry, y + 0.125f);
            float half = (yy < ky ? Mth.lerp((yy - ey) / (ky - ey), ex, kx) : Mth.lerp((yy - ky) / (ry - ky), kx, 0)) - 0.02f;
            half = Math.min(half, a);
            if (half > 0.05f) {
                box(-half, y, 0, half, yy, 0.12f, BARN_RED, BARN_RED);
                box(-half, y, len - 0.12f, half, yy, len, BARN_RED, BARN_RED);
            }
        }
        // Hayloft doors with a cross brace, and a hoist beam over them.
        float lw = Math.min(0.85f, kx * 0.5f), l0 = top + 0.12f, l1 = Math.min(ry - 0.45f, l0 + 1.5f);
        if (l1 - l0 > 0.7f) {
            for (int side : new int[]{FRONT, BACK}) {
                slab(side, -lw, l0, lw, l1, 0, 0.05f, BARN_RED);
                frame(side, -lw, l0, lw, l1, 0.12f, 0.09f, WHITE);
                slab(side, -0.05f, l0, 0.05f, l1, 0, 0.085f, WHITE);
                for (int s = -1; s <= 1; s += 2) {
                    brace(side, s * 0.08f, l0 + 0.12f, s * (lw - 0.1f), l1 - 0.12f, 0.09f, 0.075f, WHITE);
                    brace(side, s * (lw - 0.1f), l0 + 0.12f, s * 0.08f, l1 - 0.12f, 0.09f, 0.075f, WHITE);
                }
            }
            box(-0.09f, ry - 0.42f, -o - 0.45f, 0.09f, ry - 0.24f, 0.1f, PLANK, PLANK);
        }
        // Cupola on the ridge; its weather vane turns (GarageControllerRenderer).
        float cz = len / 2;
        box(-0.5f, ry - 0.3f, cz - 0.5f, 0.5f, ry + 0.75f, cz + 0.5f, WHITE, WHITE);
        for (int s = -1; s <= 1; s += 2) {
            box(s * 0.505f - 0.01f, ry + 0.2f, cz - 0.3f, s * 0.505f + 0.01f, ry + 0.65f, cz + 0.3f, LOUVRE, LOUVRE);
            box(-0.3f, ry + 0.2f, cz + s * 0.505f - 0.01f, 0.3f, ry + 0.65f, cz + s * 0.505f + 0.01f, LOUVRE, LOUVRE);
        }
        for (int k = 0; k < 5; k++) {
            float r = 0.68f - k * 0.14f;
            box(-r, ry + 0.75f + k * 0.12f, cz - r, r, ry + 0.87f + k * 0.12f, cz + r, SHINGLE, SHINGLE);
        }
    }

    /** Where the barn's weather vane stands, or null. */
    static float vaneHeight(int w, int h) {
        float a = w / 2f + 1;
        return h + 1 + a * 0.8f + 1.35f;
    }

    // =================================================================== parts of a building
    private float half(int side) {
        return side <= BACK ? a : len / 2;
    }

    private int cells(int side) {
        return side <= BACK ? w : d;
    }

    /** Whether a stretch of wall has no window, door or controller in it. */
    private boolean solid(int side, int i0, int i1, int y0, int y1) {
        for (int i = i0; i <= i1; i++) {
            for (int y = y0; y <= y1; y++) {
                if (i < 0 || i >= cells(side) || room.at(side, i, y) != 0) {
                    return false;
                }
            }
        }
        return true;
    }

    private void plinth(float hgt, float out, int tile) {
        for (int side = 0; side < 4; side++) {
            int n = cells(side);
            for (int i = -1; i <= n; i++) {
                if (i >= 0 && i < n && room.at(side, i, 0) != 0) {
                    continue;
                }
                float u = i - n / 2f;
                slab(side, i == -1 ? u - out : u, -0.02f, i == n ? u + 1 + out : u + 1, hgt, 0, out, tile);
            }
        }
    }

    private void posts(float width, float out, int tile, float hgt) {
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = 0; sz <= 1; sz++) {
                float x0 = sx < 0 ? -a - out : a - width, z0 = sz == 0 ? -out : len - width;
                box(x0, -0.02f, z0, x0 + width + out, hgt, z0 + width + out, tile, tile);
            }
        }
    }

    /** Slim uprights every third block where the wall is clear. */
    private void piers(float width, float out, int tile, float hgt) {
        for (int side = 0; side < 4; side++) {
            int n = cells(side);
            for (int i = 1; i < n; i++) {
                if (i % 3 != 0 || n - i < 2 || !solid(side, i - 1, i, 0, h - 1) || side == FRONT && Math.abs(i - n / 2f - room.entry()) < 2f) {
                    continue;
                }
                float u = i - n / 2f;
                slab(side, u - width / 2, 0, u + width / 2, hgt, 0, out, tile);
            }
        }
    }

    /** Frames round every window, with a sill, and a heavier one round the door. */
    private void openings(int frame, int sill, int door) {
        for (int side = 0; side < 4; side++) {
            int n = cells(side);
            for (int i = 0; i < n; i++) {
                for (int y = 0; y < h; y++) {
                    int k = room.at(side, i, y);
                    if (k != 1 && k != 2) {
                        continue;
                    }
                    float u = i - n / 2f, t = k == 2 ? 0.2f : 0.1f, out = k == 2 ? 0.16f : 0.09f;
                    int tile = k == 2 ? door : frame;
                    boolean l = i == 0 || room.at(side, i - 1, y) != k, r = i == n - 1 || room.at(side, i + 1, y) != k;
                    boolean up = y == h - 1 || room.at(side, i, y + 1) != k, dn = y > 0 && room.at(side, i, y - 1) != k;
                    if (l) {
                        slab(side, u - t, y, u, y + 1, 0, out, tile);
                    }
                    if (r) {
                        slab(side, u + 1, y, u + 1 + t, y + 1, 0, out, tile);
                    }
                    if (up) {
                        slab(side, l ? u - t : u, y + 1, r ? u + 1 + t : u + 1, y + 1 + t, 0, out + 0.02f, tile);
                    }
                    if (dn) {
                        slab(side, l ? u - t - 0.05f : u, y - t, r ? u + 1 + t + 0.05f : u + 1, y, 0, out + 0.1f, sill);
                    }
                }
            }
        }
    }

    /** A band all the way round, from n0 to n1 out from the walls. */
    private void ring(float y0, float y1, float n0, float n1, int tile) {
        box(-a - n1, y0, -n1, a + n1, y1, -n0, tile, tile);
        box(-a - n1, y0, len + n0, a + n1, y1, len + n1, tile, tile);
        box(-a - n1, y0, -n0, -a - n0, y1, len + n0, tile, tile);
        box(a + n0, y0, -n0, a + n1, y1, len + n0, tile, tile);
    }

    private void frame(int side, float u0, float y0, float u1, float y1, float t, float out, int tile) {
        slab(side, u0, y0, u0 + t, y1, 0, out, tile);
        slab(side, u1 - t, y0, u1, y1, 0, out, tile);
        slab(side, u0 + t, y0, u1 - t, y0 + t, 0, out, tile);
        slab(side, u0 + t, y1 - t, u1 - t, y1, 0, out, tile);
    }

    /** A box on a wall: u along it from its middle, n out of it. */
    private void slab(int side, float u0, float y0, float u1, float y1, float n0, float n1, int tile) {
        switch (side) {
            case FRONT -> box(u0, y0, -n1, u1, y1, -n0, tile, tile);
            case BACK -> box(u0, y0, len + n0, u1, y1, len + n1, tile, tile);
            case LEFT -> box(-a - n1, y0, len / 2 + u0, -a - n0, y1, len / 2 + u1, tile, tile);
            default -> box(a + n0, y0, len / 2 + u0, a + n1, y1, len / 2 + u1, tile, tile);
        }
    }

    private Vector3f onWall(int side, float u, float y, float n) {
        return switch (side) {
            case FRONT -> new Vector3f(u, y, -n);
            case BACK -> new Vector3f(u, y, len + n);
            case LEFT -> new Vector3f(-a - n, y, len / 2 + u);
            default -> new Vector3f(a + n, y, len / 2 + u);
        };
    }

    /** A straight board across a wall from one point to another. */
    private void brace(int side, float u0, float y0, float u1, float y1, float width, float out, int tile) {
        float du = u1 - u0, dy = y1 - y0, l = Mth.sqrt(du * du + dy * dy);
        float px = -dy / l * width / 2, py = du / l * width / 2;
        Vector3f[] f = {onWall(side, u0 - px, y0 - py, out), onWall(side, u1 - px, y1 - py, out),
                onWall(side, u1 + px, y1 + py, out), onWall(side, u0 + px, y0 + py, out)};
        Vector3f[] b = {onWall(side, u0 - px, y0 - py, 0), onWall(side, u1 - px, y1 - py, 0),
                onWall(side, u1 + px, y1 + py, 0), onWall(side, u0 + px, y0 + py, 0)};
        strip(f[0], f[1], f[2], f[3], tile);
        strip(b[0], b[1], f[1], f[0], tile);
        strip(f[3], f[2], b[2], b[3], tile);
        strip(b[0], f[0], f[3], b[3], tile);
        strip(f[1], b[1], b[2], f[2], tile);
    }

    /** Wedge leaning against a wall: deep at the foot, flush at the top. */
    private void buttress(int side, float u, float width, float deep, int tile) {
        float u0 = u - width / 2, u1 = u + width / 2, step = 0.5f;
        for (float y = 0; y < top - 0.35f; y += step) {
            float y1 = Math.min(top - 0.35f, y + step);
            float n0 = deep * (1 - y / top) + 0.06f, n1 = deep * (1 - y1 / top) + 0.06f;
            strip(onWall(side, u0, y, n0), onWall(side, u1, y, n0), onWall(side, u1, y1, n1), onWall(side, u0, y1, n1), tile);
            strip(onWall(side, u0, y, 0), onWall(side, u0, y, n0), onWall(side, u0, y1, n1), onWall(side, u0, y1, 0), tile);
            strip(onWall(side, u1, y, n0), onWall(side, u1, y, 0), onWall(side, u1, y1, 0), onWall(side, u1, y1, n1), tile);
        }
    }

    /** A sheet falling from front to back. */
    private void pitch(float x0, float x1, float z0, float y0, float z1, float y1, float thick, int tile) {
        Vector3f p0 = new Vector3f(x0, y0, z0), p1 = new Vector3f(x1, y0, z0), p2 = new Vector3f(x1, y1, z1), p3 = new Vector3f(x0, y1, z1);
        sheet(p0, p1, p2, p3, thick, tile);
    }

    /** A roof slope with its foot at (xe, ye) and its head at (xr, yr), running the length of the building. */
    private void plane(float xe, float ye, float xr, float yr, float z0, float z1, float thick, int tile) {
        sheet(new Vector3f(xe, ye, z0), new Vector3f(xe, ye, z1), new Vector3f(xr, yr, z1), new Vector3f(xr, yr, z0), thick, tile);
    }

    /** A flat four-cornered sheet with some thickness; the texture runs from p0-p1 up to p3-p2. */
    private void sheet(Vector3f p0, Vector3f p1, Vector3f p2, Vector3f p3, float thick, int tile) {
        Vector3f n = new Vector3f(p1).sub(p0).cross(new Vector3f(p3).sub(p0)).normalize();
        if (n.y < 0) {
            n.negate();
        }
        Vector3f o = new Vector3f(n).mul(thick);
        Vector3f q0 = new Vector3f(p0).add(o), q1 = new Vector3f(p1).add(o), q2 = new Vector3f(p2).add(o), q3 = new Vector3f(p3).add(o);
        area(q0, q1, q3, n, tile);
        area(p0, p1, p3, new Vector3f(n).negate(), tile);
        strip(p0, p1, q1, q0, tile);
        strip(p1, p2, q2, q1, tile);
        strip(p2, p3, q3, q2, tile);
        strip(p3, p0, q0, q3, tile);
    }

    /** The board along a gable's edge, hanging down from the roof line. */
    private void rake(float x0, float y0, float x1, float y1, float z0, float z1, float drop, int tile) {
        float up = 0.14f;
        Vector3f[] f = {new Vector3f(x0, y0 - drop, z0), new Vector3f(x1, y1 - drop, z0), new Vector3f(x1, y1 + up, z0), new Vector3f(x0, y0 + up, z0)};
        Vector3f[] b = {new Vector3f(x0, y0 - drop, z1), new Vector3f(x1, y1 - drop, z1), new Vector3f(x1, y1 + up, z1), new Vector3f(x0, y0 + up, z1)};
        strip(f[0], f[1], f[2], f[3], tile);
        strip(b[0], b[1], b[2], b[3], tile);
        strip(f[0], f[1], b[1], b[0], tile);
        strip(f[3], f[2], b[2], b[3], tile);
        strip(f[0], b[0], b[3], f[3], tile);
    }

    /** Fills the wedge between the wall tops and a lean-to roof. */
    private void shedEnds(float hi, float lo, float z0, float z1, int tile) {
        float slope = (hi - lo) / (z1 - z0);
        float front = hi - slope * (0 - z0), back = hi - slope * (len - z0);
        box(-a, top, 0, a, front, 0.1f, tile, tile);
        if (back > top) {
            box(-a, top, len - 0.1f, a, back, len, tile, tile);
        }
        for (float z = 0; z < len; z += 0.5f) {
            float ya = hi - slope * (z - z0), yb = hi - slope * (z + 0.5f - z0);
            for (int s = -1; s <= 1; s += 2) {
                float x = s * a;
                for (float y = top; y < ya; y += 1) {
                    float t0 = Math.min(ya, y + 1), t1 = Math.max(y, Math.min(yb, y + 1));
                    strip(new Vector3f(x, y, z), new Vector3f(x, y, z + 0.5f), new Vector3f(x, t1, z + 0.5f), new Vector3f(x, t0, z), tile);
                }
            }
        }
    }

    /** Rooms don't need corner blocks or a full roof edge, so cover the notches they leave with wall. */
    private void closeGaps() {
        GarageSkin.Palette pal = GarageSkin.palette(style);
        Vector3f up = new Vector3f(0, 1, 0);
        for (int side = 0; side < 4; side++) {
            int n = cells(side);
            for (int i = -1; i <= n; i++) {
                for (int y = 0; y <= h; y++) {
                    if (i >= 0 && i < n && y < h || room.filled(side, i, y)) {
                        continue;
                    }
                    float u = i - n / 2f;
                    area(onWall(side, u, y, 0), onWall(side, u + 1, y, 0), onWall(side, u, y + 1, 0), normal(side), pal.outer());
                    if (y == h) {
                        area(onWall(side, u, top, 0), onWall(side, u + 1, top, 0), onWall(side, u, top, -1), up, pal.roof());
                    }
                }
            }
        }
    }

    /** The plain room itself, for the model in the planner; in the world GarageSkin draws it over the real blocks. */
    private void plainWalls() {
        GarageSkin.Palette pal = GarageSkin.palette(style);
        for (int side = 0; side < 4; side++) {
            int n = cells(side);
            for (int i = -1; i <= n; i++) {
                for (int y = 0; y <= h; y++) {
                    int k = i < 0 || i >= n || y == h ? 0 : room.at(side, i, y);
                    float u = i - n / 2f, in = k == 1 ? 0.12f : k == 2 ? 0.3f : 0;
                    int tile = k == 1 ? PANE : k == 2 ? ROLLER : k == 3 ? CONTROL : y == 0 ? pal.outerBand() : pal.outer();
                    Vector3f p0 = onWall(side, u, y, -in), p1 = onWall(side, u + 1, y, -in), p3 = onWall(side, u, y + 1, -in);
                    area(p0, p1, p3, normal(side), tile);
                }
            }
        }
        for (int x = -1; x <= w; x++) {
            for (int z = 0; z < d + 2; z++) {
                boolean edge = x < 0 || x == w || z == 0 || z == d + 1;
                float x0 = x - w / 2f;
                area(new Vector3f(x0, top, z), new Vector3f(x0 + 1, top, z), new Vector3f(x0, top, z + 1), new Vector3f(0, 1, 0),
                        style.skylight() && !edge ? PANE : pal.roof());
            }
        }
    }

    private static Vector3f normal(int side) {
        return switch (side) {
            case FRONT -> new Vector3f(0, 0, -1);
            case BACK -> new Vector3f(0, 0, 1);
            case LEFT -> new Vector3f(-1, 0, 0);
            default -> new Vector3f(1, 0, 0);
        };
    }

    // =================================================================== geometry
    void box(float x0, float y0, float z0, float x1, float y1, float z1, int side, int cap) {
        if (x1 - x0 < 1e-4f || y1 - y0 < 1e-4f || z1 - z0 < 1e-4f) {
            return;
        }
        area(new Vector3f(x0, y0, z0), new Vector3f(x1, y0, z0), new Vector3f(x0, y1, z0), new Vector3f(0, 0, -1), side);
        area(new Vector3f(x0, y0, z1), new Vector3f(x1, y0, z1), new Vector3f(x0, y1, z1), new Vector3f(0, 0, 1), side);
        area(new Vector3f(x0, y0, z0), new Vector3f(x0, y0, z1), new Vector3f(x0, y1, z0), new Vector3f(-1, 0, 0), side);
        area(new Vector3f(x1, y0, z0), new Vector3f(x1, y0, z1), new Vector3f(x1, y1, z0), new Vector3f(1, 0, 0), side);
        area(new Vector3f(x0, y1, z0), new Vector3f(x1, y1, z0), new Vector3f(x0, y1, z1), new Vector3f(0, 1, 0), cap);
        area(new Vector3f(x0, y0, z0), new Vector3f(x1, y0, z0), new Vector3f(x0, y0, z1), new Vector3f(0, -1, 0), cap);
    }

    /** A rectangle with corner o, reaching to ou one way and ov the other, textured at one tile per block without stretching. */
    private void area(Vector3f o, Vector3f ou, Vector3f ov, Vector3f n, int tile) {
        Vector3f du = new Vector3f(ou).sub(o), dv = new Vector3f(ov).sub(o);
        float lu = du.length(), lv = dv.length();
        if (lu < 1e-4f || lv < 1e-4f) {
            return;
        }
        du.div(lu);
        dv.div(lv);
        // Line the texture up with the block grid.
        float su = Mth.positiveModulo(o.dot(du) + (Math.abs(du.x) > 0.9f ? w / 2f : 0), 1f), sv = Mth.positiveModulo(o.dot(dv), 1f);
        for (float u = 0; u < lu - 1e-4f; ) {
            float fu = frac(su + u), nu = Math.min(lu, u + 1 - fu);
            for (float v = 0; v < lv - 1e-4f; ) {
                float fv = frac(sv + v), nv = Math.min(lv, v + 1 - fv);
                Vector3f p0 = at(o, du, u, dv, v), p1 = at(o, du, nu, dv, v), p2 = at(o, du, nu, dv, nv), p3 = at(o, du, u, dv, nv);
                add(p0, p1, p2, p3, new float[]{fu, fv, fu + nu - u, fv, fu + nu - u, fv + nv - v, fu, fv + nv - v}, n, tile);
                v = nv;
            }
            u = nu;
        }
    }

    private static float frac(float f) {
        float r = f - (float) Math.floor(f);
        return r > 0.9999f ? 0 : r;
    }

    private static Vector3f at(Vector3f o, Vector3f du, float u, Vector3f dv, float v) {
        return new Vector3f(o.x + du.x * u + dv.x * v, o.y + du.y * u + dv.y * v, o.z + du.z * u + dv.z * v);
    }

    /** A narrow four-cornered face, cut into block-long pieces along p0-p1 so its texture keeps its size. */
    private void strip(Vector3f p0, Vector3f p1, Vector3f p2, Vector3f p3, int tile) {
        float l = Math.max(p0.distance(p1), p3.distance(p2)), wide = Math.min(1, Math.max(p0.distance(p3), p1.distance(p2)));
        if (l < 1e-4f || wide < 1e-4f) {
            return;
        }
        Vector3f n = new Vector3f(p1).sub(p0).cross(new Vector3f(p3).sub(p0));
        if (n.lengthSquared() < 1e-8f) {
            n = new Vector3f(p2).sub(p1).cross(new Vector3f(p0).sub(p1));
        }
        n.normalize();
        // Point it away from the middle of the building.
        Vector3f mid = new Vector3f(p0).add(p1).add(p2).add(p3).div(4).sub(0, h / 2f, len / 2);
        if (n.dot(mid) < 0) {
            n.negate();
        }
        int k = Math.max(1, Mth.ceil(l - 1e-3f));
        for (int i = 0; i < k; i++) {
            float t0 = i / (float) k, t1 = (i + 1) / (float) k, u1 = Math.min(1, l / k);
            add(new Vector3f(p0).lerp(p1, t0), new Vector3f(p0).lerp(p1, t1), new Vector3f(p3).lerp(p2, t1), new Vector3f(p3).lerp(p2, t0),
                    new float[]{0, 0, u1, 0, u1, wide, 0, wide}, n, tile);
        }
    }

    private void add(Vector3f p0, Vector3f p1, Vector3f p2, Vector3f p3, float[] uv, Vector3f n, int tile) {
        float[] tuv = new float[8];
        for (int i = 0; i < 4; i++) {
            tuv[i * 2] = (tile % 8 + Mth.clamp(uv[i * 2], 0.002f, 0.998f)) * 16 / 128f;
            tuv[i * 2 + 1] = (tile / 8 + 1 - Mth.clamp(uv[i * 2 + 1], 0.002f, 0.998f)) * 16 / 256f;
        }
        float mx = (p0.x + p1.x + p2.x + p3.x) / 4, my = (p0.y + p1.y + p2.y + p3.y) / 4, mz = (p0.z + p1.z + p2.z + p3.z) / 4;
        int light = glow ? GLOW : room.light(mx + n.x * 0.55f, my + n.y * 0.55f, mz + n.z * 0.55f);
        quads.add(new Quad(new float[]{p0.x, p0.y, p0.z, p1.x, p1.y, p1.z, p2.x, p2.y, p2.z, p3.x, p3.y, p3.z}, tuv, n.x, n.y, n.z, light));
    }

    void draw(PoseStack.Pose pose, VertexConsumer vc, float dy) {
        for (Quad q : quads) {
            for (int i = 0; i < 4; i++) {
                vc.addVertex(pose, q.p[i * 3], q.p[i * 3 + 1] + dy, q.p[i * 3 + 2]).setColor(255, 255, 255, 255)
                        .setUv(q.uv[i * 2], q.uv[i * 2 + 1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(q.light)
                        .setNormal(pose, q.nx, q.ny, q.nz);
            }
        }
    }

    /** The planner's model of a room that hasn't been built. */
    static GarageShell planned(GarageStyle style, int w, int d, int h) {
        return new GarageShell(style, w, d, h, new Room() {
            @Override
            public int at(int side, int i, int y) {
                int l = side <= BACK ? i - w / 2 : side == LEFT ? -w / 2 - 1 : w / 2 + 1;
                int dd = side == FRONT ? 0 : side == BACK ? d + 1 : i + 1;
                if (side == FRONT && l == 0 && y == 0) {
                    return 3;
                }
                if (side == BACK && Math.abs(l) <= (w >= 5 ? 1 : 0) && y <= Math.min(2, h - 2)) {
                    return 2;
                }
                return style.window(dd, l, y, w, d, h) ? 1 : 0;
            }

            @Override
            public int light(float x, float y, float z) {
                return GLOW;
            }

            @Override
            public boolean roofRoom() {
                return true;
            }
        }, true).stand();
    }

    /** A dark display base under the planner's model. */
    private GarageShell stand() {
        box(-a - 1.3f, -0.4f, -2f, a + 1.3f, -0.03f, len + 1.3f, DARK, FORMED);
        return this;
    }

    /** Radius of the whole model seen from above. */
    float radius() {
        return Mth.sqrt((a + 1.3f) * (a + 1.3f) + (len / 2 + 1.6f) * (len / 2 + 1.6f));
    }
}
