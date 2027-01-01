package com.xtrip.golemgarage.client;

import java.util.ArrayList;
import java.util.List;

/**
 * Quads for the rigs, built once and kept. Plain geometry with no Minecraft in it: boxes, bodies with sloping
 * panels, tubes and decals. Car space: x forward, y up from the ground, z to the right; about 2.8 long, 1.3 wide.
 * Surfaces take their texture straight from the side, the top or the front, so paint runs on across panels.
 */
final class CarMesh {
    /** Big tiles of car.png, 64 pixels for 2.9 units. The first eight are body paint: side, then top. */
    static final int WAR = 0, RED = 2, OLIVE = 4, TEAL = 6, FINISH = 8, STEEL = 14, CHROME = 15, LEATHER = 16, LEATHER2 = 17, CARPET = 18,
            PLASTIC = 19, RUBBER = 20, PLANKS = 21, DIAMOND = 22, CANVAS = 23, RUST = 24, MESH = 25, SKIRT = 26, GLASS = 27, WOOD = 28,
            SCRAP = 29, ENGINE = 30, TRACK = 31, METAL = 40, COAT = 42;
    /** Small pictures, 32 pixels each, stretched over one face. */
    static final int HEADLIGHT = 100, TAIL = 101, AMBER = 102, GRILLE = 103, SPEEDO = 104, FUEL = 105, RADIO = 106, RIM = 107, RIM_CHROME = 108,
            SIDEWALL = 109, JERRY = 110, NITRO = 111, VENT = 112, PLATE = 113, BADGE = 114, MIRROR = 115, HAZARD = 116, SPEAKER = 117, BLADE = 118,
            SWITCHES = 119, PHOTO = 120, TREAD = 121, NUMBER = 122, HATCH = 123, RING = 124, WARN = 125, BONE = 126, MARK = 127, RAG = 128;
    /** What lights a quad up: nothing, the headlights, the tail lights or the dash. */
    static final int HEAD = 1, REAR = 2, DASH = 3;

    record Quad(int mat, float[] p, float[] uv, float nx, float ny, float nz, float shade, int glow) {
    }

    final List<Quad> quads = new ArrayList<>();
    final List<Quad> glass = new ArrayList<>();
    private boolean flip;
    private float shade = 1f;
    private int glow;

    CarMesh shade(float s) {
        shade = s;
        return this;
    }

    CarMesh glow(int g) {
        glow = g;
        return this;
    }

    /** Runs it twice, the second time mirrored to the other side of the car. */
    CarMesh both(Runnable r) {
        r.run();
        flip = true;
        r.run();
        flip = false;
        return this;
    }

    /** The same again mirrored about the line z = c. */
    CarMesh both0(float c, Runnable r) {
        int q = quads.size();
        r.run();
        for (Quad k : List.copyOf(quads.subList(q, quads.size()))) {
            float[] p = k.p.clone();
            for (int i = 2; i < 12; i += 3) {
                p[i] = 2 * (flip ? -c : c) - p[i];
            }
            quads.add(new Quad(k.mat, p, k.uv, k.nx, k.ny, -k.nz, k.shade, k.glow));
        }
        return this;
    }

    // =================================================================== one face
    /** Four corners in order; (ox, oy, oz) points roughly outwards. uv null takes the texture from the surface's direction. */
    CarMesh quad(int mat, float[] p, float[] uv, float ox, float oy, float oz) {
        float[] q = p.clone();
        if (flip) {
            for (int i = 2; i < 12; i += 3) {
                q[i] = -q[i];
            }
            oz = -oz;
        }
        float ax = q[6] - q[0], ay = q[7] - q[1], az = q[8] - q[2], bx = q[9] - q[3], by = q[10] - q[4], bz = q[11] - q[5];
        float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1e-9f) {
            return this;
        }
        nx /= len;
        ny /= len;
        nz /= len;
        if (nx * ox + ny * oy + nz * oz < 0) {
            nx = -nx;
            ny = -ny;
            nz = -nz;
        }
        int m = mat;
        if (mat < 8 && Math.abs(ny) > 0.72f) {
            m = mat | 1; // the top of a painted panel
        }
        float[] t = uv;
        if (t == null) {
            t = new float[8];
            for (int i = 0; i < 4; i++) {
                float x = q[i * 3], y = q[i * 3 + 1], z = q[i * 3 + 2];
                float u, v;
                if (Math.abs(ny) >= Math.abs(nx) && Math.abs(ny) >= Math.abs(nz)) {
                    u = (x + 1.45f) / 2.9f;
                    v = (z + 1.45f) / 2.9f;
                } else if (Math.abs(nz) >= Math.abs(nx)) {
                    u = (x + 1.45f) / 2.9f;
                    v = (1.7f - y) / 2.9f;
                } else {
                    u = (z + 1.45f) / 2.9f;
                    v = (1.7f - y) / 2.9f;
                }
                t[i * 2] = Math.max(0.004f, Math.min(0.996f, u));
                t[i * 2 + 1] = Math.max(0.004f, Math.min(0.996f, v));
            }
        }
        (mat == GLASS ? glass : quads).add(new Quad(m, q, t, nx, ny, nz, shade, glow));
        return this;
    }

    private static final float[] FULL = {0, 1, 1, 1, 1, 0, 0, 0};

    // =================================================================== solids
    CarMesh box(int mat, float x0, float y0, float z0, float x1, float y1, float z1) {
        return box(mat, mat, x0, y0, z0, x1, y1, z1);
    }

    /** A box whose top can be made of something else. */
    CarMesh box(int mat, int top, float x0, float y0, float z0, float x1, float y1, float z1) {
        quad(mat, new float[]{x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1}, mat >= 100 ? FULL : null, 0, 0, 1);
        quad(mat, new float[]{x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0}, mat >= 100 ? FULL : null, 0, 0, -1);
        quad(mat, new float[]{x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1}, mat >= 100 ? FULL : null, 1, 0, 0);
        quad(mat, new float[]{x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0}, mat >= 100 ? FULL : null, -1, 0, 0);
        quad(top, new float[]{x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0}, top >= 100 ? FULL : null, 0, 1, 0);
        quad(mat, new float[]{x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1}, mat >= 100 ? FULL : null, 0, -1, 0);
        return this;
    }

    /**
     * A body: cross-sections from back to front, each {x, bottom, top, half width at the bottom, half width at the
     * top}, joined by flat panels.
     */
    CarMesh loft(int side, int top, int under, float[]... s) {
        for (int i = 0; i + 1 < s.length; i++) {
            float[] a = s[i], b = s[i + 1];
            for (int k = -1; k <= 1; k += 2) {
                quad(side, new float[]{a[0], a[1], a[3] * k, b[0], b[1], b[3] * k, b[0], b[2], b[4] * k, a[0], a[2], a[4] * k}, null, 0, 0, k);
            }
            quad(top, new float[]{a[0], a[2], a[4], b[0], b[2], b[4], b[0], b[2], -b[4], a[0], a[2], -a[4]}, null, 0, 1, 0);
            quad(under, new float[]{a[0], a[1], a[3], b[0], b[1], b[3], b[0], b[1], -b[3], a[0], a[1], -a[3]}, null, 0, -1, 0);
        }
        cap(side, s[0], -1);
        cap(side, s[s.length - 1], 1);
        return this;
    }

    /** A strip along the right side between two distances from the middle: {x, bottom, top}. */
    CarMesh loft2(int mat, float z0, float z1, float[]... s) {
        for (int i = 0; i + 1 < s.length; i++) {
            float[] a = s[i], b = s[i + 1];
            prism(mat, mat, z0, z1, a[0], a[1], a[0], a[2], b[0], b[2], b[0], b[1]);
        }
        return this;
    }

    /** A flat ring round x. */
    CarMesh ring(int mat, float x0, float x1, float y, float z, float in, float out, int n) {
        for (int i = 0; i < n; i++) {
            double t0 = Math.PI * 2 * i / n, t1 = Math.PI * 2 * (i + 1) / n;
            float c0 = (float) Math.cos(t0), s0 = (float) Math.sin(t0), c1 = (float) Math.cos(t1), s1 = (float) Math.sin(t1);
            for (int k = 0; k < 2; k++) {
                float x = k == 0 ? x0 : x1, r = k == 0 ? in : out;
                quad(mat, new float[]{x, y + c0 * in, z + s0 * in, x, y + c1 * in, z + s1 * in, x, y + c1 * out, z + s1 * out, x, y + c0 * out, z + s0 * out}, null, k * 2 - 1, 0, 0);
                quad(mat, new float[]{x0, y + c0 * r, z + s0 * r, x1, y + c0 * r, z + s0 * r, x1, y + c1 * r, z + s1 * r, x0, y + c1 * r, z + s1 * r}, null,
                        0, (c0 + c1) * (k * 2 - 1), (s0 + s1) * (k * 2 - 1));
            }
        }
        return this;
    }

    /** A thin bar right across a ring. */
    CarMesh spoke(int mat, float x, float y, float z, float r, float deg, float t) {
        float c = (float) Math.cos(Math.toRadians(deg)), s = (float) Math.sin(Math.toRadians(deg));
        for (int k = -1; k <= 1; k += 2) {
            quad(mat, new float[]{x + k * t, y + c * r - s * t, z + s * r + c * t, x + k * t, y + c * r + s * t, z + s * r - c * t,
                    x + k * t, y - c * r + s * t, z - s * r - c * t, x + k * t, y - c * r - s * t, z - s * r + c * t}, null, k, 0, 0);
            quad(mat, new float[]{x - t, y + c * r - s * t * k, z + s * r + c * t * k, x + t, y + c * r - s * t * k, z + s * r + c * t * k,
                    x + t, y - c * r - s * t * k, z - s * r + c * t * k, x - t, y - c * r - s * t * k, z - s * r + c * t * k}, null, 0, -s * k, c * k);
        }
        return this;
    }

    private void cap(int mat, float[] a, int dir) {
        quad(mat, new float[]{a[0], a[1], a[3], a[0], a[1], -a[3], a[0], a[2], -a[4], a[0], a[2], a[4]}, null, dir, 0, 0);
    }

    /** A flat convex shape in x and y, given as x, y, x, y..., with thickness from z0 to z1. */
    CarMesh prism(int face, int edge, float z0, float z1, float... xy) {
        int n = xy.length / 2;
        float cx = 0, cy = 0;
        for (int i = 0; i < n; i++) {
            cx += xy[i * 2] / n;
            cy += xy[i * 2 + 1] / n;
        }
        for (int i = 1; i + 1 < n; i += 2) {
            int j = Math.min(i + 2, n - 1);
            for (int k = 0; k < 2; k++) {
                float z = k == 0 ? z0 : z1;
                quad(face, new float[]{xy[0], xy[1], z, xy[i * 2], xy[i * 2 + 1], z, xy[i * 2 + 2], xy[i * 2 + 3], z, xy[j * 2], xy[j * 2 + 1], z},
                        null, 0, 0, k == 0 ? z0 - z1 : z1 - z0);
            }
        }
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            quad(edge, new float[]{xy[i * 2], xy[i * 2 + 1], z0, xy[j * 2], xy[j * 2 + 1], z0, xy[j * 2], xy[j * 2 + 1], z1, xy[i * 2], xy[i * 2 + 1], z1},
                    null, (xy[i * 2] + xy[j * 2]) / 2 - cx, (xy[i * 2 + 1] + xy[j * 2 + 1]) / 2 - cy, 0);
        }
        return this;
    }

    /** A bar or a panel leaning in the x-y plane, from one point to another, t thick, between z0 and z1. */
    CarMesh slab(int mat, float x0, float y0, float x1, float y1, float t, float z0, float z1) {
        float dx = x1 - x0, dy = y1 - y0, l = (float) Math.sqrt(dx * dx + dy * dy), px = -dy / l * t / 2, py = dx / l * t / 2;
        return prism(mat, mat, z0, z1, x0 + px, y0 + py, x1 + px, y1 + py, x1 - px, y1 - py, x0 - px, y0 - py);
    }

    /** A tube along x (0), y (1) or z (2) between two points on that axis, with n sides. */
    CarMesh tube(int mat, int end, int axis, float a0, float a1, float b, float c, float r, int n) {
        return cone(mat, end, axis, a0, a1, b, c, r, r, n);
    }

    CarMesh cone(int mat, int end, int axis, float a0, float a1, float b, float c, float r0, float r1, int n) {
        for (int i = 0; i < n; i++) {
            double t0 = Math.PI * 2 * (i + 0.5) / n, t1 = Math.PI * 2 * (i + 1.5) / n;
            float s0 = (float) Math.sin(t0), c0 = (float) Math.cos(t0), s1 = (float) Math.sin(t1), c1 = (float) Math.cos(t1);
            float[] q = new float[12];
            at(q, 0, axis, a0, b + c0 * r0, c + s0 * r0);
            at(q, 1, axis, a1, b + c0 * r1, c + s0 * r1);
            at(q, 2, axis, a1, b + c1 * r1, c + s1 * r1);
            at(q, 3, axis, a0, b + c1 * r0, c + s1 * r0);
            float[] o = new float[12];
            at(o, 0, axis, 0, c0 + c1, s0 + s1);
            float u0 = (float) i / n, u1 = (i + 1f) / n;
            quad(mat, q, mat >= 100 ? new float[]{u0, 0, u0, 1, u1, 1, u1, 0} : null, o[0], o[1], o[2]);
        }
        disc(end, axis, a0, a0 < a1 ? -1 : 1, b, c, r0, n);
        disc(end, axis, a1, a0 < a1 ? 1 : -1, b, c, r1, n);
        return this;
    }

    /** A round face, its picture running right across it. */
    CarMesh disc(int mat, int axis, float a, int dir, float b, float c, float r, int n) {
        if (mat < 0 || r < 1e-4f) {
            return this;
        }
        float[] o = new float[12];
        at(o, 0, axis, dir, 0, 0);
        // Strips from edge to edge, so four corners are always enough.
        for (int i = 0; i + 1 < n / 2; i++) {
            int[] v = {i, i + 1, n - 2 - i, n - 1 - i};
            float[] q = new float[12], uv = new float[8];
            for (int k = 0; k < 4; k++) {
                double t = Math.PI * 2 * (v[k] + 0.5) / n;
                float cb = (float) Math.cos(t), sc = (float) Math.sin(t);
                at(q, k, axis, a, b + cb * r, c + sc * r);
                float across = axis == 0 ? sc : cb, up = axis == 0 ? cb : sc;
                uv[k * 2] = 0.5f + across * 0.498f;
                uv[k * 2 + 1] = 0.5f - up * 0.498f;
            }
            quad(mat, q, mat >= 100 ? uv : null, o[0], o[1], o[2]);
        }
        return this;
    }

    private static void at(float[] q, int i, int axis, float a, float b, float c) {
        q[i * 3] = axis == 0 ? a : b;
        q[i * 3 + 1] = axis == 0 ? b : axis == 1 ? a : c;
        q[i * 3 + 2] = axis == 2 ? a : c;
    }

    /** Part of a ring round an axle: a wheel arch. Angles in degrees, 0 forward, 90 up. */
    CarMesh arch(int mat, float x, float y, float in, float out, float z0, float z1, float from, float to, int n) {
        for (int i = 0; i < n; i++) {
            double t0 = Math.toRadians(from + (to - from) * i / n), t1 = Math.toRadians(from + (to - from) * (i + 1) / n);
            float c0 = (float) Math.cos(t0), s0 = (float) Math.sin(t0), c1 = (float) Math.cos(t1), s1 = (float) Math.sin(t1);
            quad(mat, new float[]{x + c0 * out, y + s0 * out, z0, x + c1 * out, y + s1 * out, z0, x + c1 * out, y + s1 * out, z1, x + c0 * out, y + s0 * out, z1},
                    null, c0 + c1, s0 + s1, 0);
            quad(mat, new float[]{x + c0 * in, y + s0 * in, z1, x + c1 * in, y + s1 * in, z1, x + c1 * out, y + s1 * out, z1, x + c0 * out, y + s0 * out, z1},
                    null, 0, 0, z1 - z0);
            quad(RUBBER, new float[]{x + c0 * in, y + s0 * in, z0, x + c1 * in, y + s1 * in, z0, x + c1 * in, y + s1 * in, z1, x + c0 * in, y + s0 * in, z1},
                    null, -c0 - c1, -s0 - s1, 0);
        }
        return this;
    }

    /** A picture on an upright face looking along x. */
    CarMesh faceX(int mat, float x, int dir, float y0, float y1, float z0, float z1) {
        boolean right = dir > 0;
        return quad(mat, new float[]{x, y0, right ? z1 : z0, x, y0, right ? z0 : z1, x, y1, right ? z0 : z1, x, y1, right ? z1 : z0}, mat >= 100 ? FULL : null, dir, 0, 0);
    }

    /** A picture on an upright face looking along z (given for the right side). */
    CarMesh faceZ(int mat, float z, int dir, float x0, float x1, float y0, float y1) {
        // Mirrored to the other side a picture would read backwards, so it's turned round there.
        boolean turn = flip != dir < 0;
        return quad(mat, new float[]{x0, y0, z, x1, y0, z, x1, y1, z, x0, y1, z}, mat >= 100 ? turn ? new float[]{1, 1, 0, 1, 0, 0, 1, 0} : FULL : null, 0, 0, dir);
    }
}
