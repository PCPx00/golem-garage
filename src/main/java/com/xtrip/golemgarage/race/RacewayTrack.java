package com.xtrip.golemgarage.race;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The Badlands Raceway's circuit: a closed curve through a list of corners, and for every spot how far it is from the
 * track and how far round the lap. The same circuit repeats every 1024 blocks east, so several races can run at once.
 */
public final class RacewayTrack {
    /** Half the width of the tarmac, and the distance between one copy of the circuit and the next. */
    public static final int ROAD = 7, LANE = 1024;
    public static final int BASE = 64;
    private static final double[][] CORNERS = {{-110, 92}, {-50, 94}, {40, 94}, {104, 86}, {142, 52}, {130, 10}, {90, -8}, {58, 22}, {20, 34},
            {-6, 2}, {22, -38}, {80, -50}, {126, -70}, {112, -106}, {50, -106}, {-8, -92}, {-46, -104}, {-96, -100}, {-134, -66},
            {-122, -24}, {-78, -12}, {-66, 26}, {-112, 36}, {-142, 50}, {-144, 76}};
    private static final int N = 1200, GRID_X = 210, GRID_Z = 170;
    private static final double[] X = new double[N], Z = new double[N], BEND = new double[N];
    private static final float[] DIST = new float[(GRID_X * 2 + 1) * (GRID_Z * 2 + 1)];
    private static final short[] NEAR = new short[DIST.length];
    public static final double LENGTH;

    static {
        // Evenly spaced points along a Catmull-Rom curve.
        int fine = 60, n = CORNERS.length;
        double[] fx = new double[n * fine + 1], fz = new double[n * fine + 1], run = new double[n * fine + 1];
        for (int i = 0; i <= n * fine; i++) {
            int c = i / fine % n;
            double t = i % fine / (double) fine;
            fx[i] = curve(c, t, 0);
            fz[i] = curve(c, t, 1);
            run[i] = i == 0 ? 0 : run[i - 1] + Math.hypot(fx[i] - fx[i - 1], fz[i] - fz[i - 1]);
        }
        LENGTH = run[n * fine];
        for (int i = 0, j = 0; i < N; i++) {
            double at = LENGTH * i / N;
            while (run[j + 1] < at) {
                j++;
            }
            double t = (at - run[j]) / Math.max(1e-9, run[j + 1] - run[j]);
            X[i] = Mth.lerp(t, fx[j], fx[j + 1]);
            Z[i] = Mth.lerp(t, fz[j], fz[j + 1]);
        }
        for (int i = 0; i < N; i++) {
            int a = Math.floorMod(i - 8, N), b = (i + 8) % N;
            double h1 = Math.atan2(Z[i] - Z[a], X[i] - X[a]), h2 = Math.atan2(Z[b] - Z[i], X[b] - X[i]);
            BEND[i] = Mth.wrapDegrees((h2 - h1) * Mth.RAD_TO_DEG);
        }
        for (int z = -GRID_Z; z <= GRID_Z; z++) {
            for (int x = -GRID_X; x <= GRID_X; x++) {
                double best = Double.MAX_VALUE;
                int at = 0;
                for (int i = 0; i < N; i += 4) {
                    double d = sq(X[i] - x - 0.5) + sq(Z[i] - z - 0.5);
                    if (d < best) {
                        best = d;
                        at = i;
                    }
                }
                int mid = at;
                for (int k = -4; k <= 4; k++) {
                    int i = Math.floorMod(mid + k, N);
                    double d = sq(X[i] - x - 0.5) + sq(Z[i] - z - 0.5);
                    if (d < best) {
                        best = d;
                        at = i;
                    }
                }
                int c = cell(x, z);
                DIST[c] = (float) Math.sqrt(best);
                NEAR[c] = (short) at;
            }
        }
    }

    private RacewayTrack() {
    }

    private static double sq(double v) {
        return v * v;
    }

    private static double curve(int c, double t, int axis) {
        int n = CORNERS.length;
        double a = CORNERS[(c + n - 1) % n][axis], b = CORNERS[c][axis], d = CORNERS[(c + 1) % n][axis], e = CORNERS[(c + 2) % n][axis];
        return 0.5 * (2 * b + (d - a) * t + (2 * a - 5 * b + 4 * d - e) * t * t + (3 * b - a - 3 * d + e) * t * t * t);
    }

    private static int cell(int x, int z) {
        return (z + GRID_Z) * (GRID_X * 2 + 1) + x + GRID_X;
    }

    /** East-west, the spot on this copy of the circuit. */
    public static int local(int x) {
        return Math.floorMod(x + LANE / 2, LANE) - LANE / 2;
    }

    public static boolean far(int lx, int z) {
        return Math.abs(lx) > GRID_X || Math.abs(z) > GRID_Z;
    }

    /** Blocks to the middle of the track. */
    public static float dist(int lx, int z) {
        return far(lx, z) ? 200 : DIST[cell(lx, z)];
    }

    /** The nearest point of the lap, 0 to {@link #points()}. */
    public static int near(int lx, int z) {
        return far(lx, z) ? 0 : NEAR[cell(lx, z)];
    }

    public static int points() {
        return N;
    }

    /** How hard the track turns here, in degrees: positive to the right. */
    public static double bend(int i) {
        return BEND[Math.floorMod(i, N)];
    }

    /** Which side of the track a spot is on: positive is the right, seen by a driver. */
    public static double side(int lx, int z, int i) {
        int b = (i + 3) % N, a = Math.floorMod(i - 3, N);
        return (X[b] - X[a]) * (z + 0.5 - Z[i]) - (Z[b] - Z[a]) * (lx + 0.5 - X[i]);
    }

    /** The height of the tarmac: a few long hills, flat by the start. */
    public static int height(int i) {
        double p = Math.floorMod(i, N) / (double) N, hill = Math.sin(Math.PI * p);
        return BASE + (int) Math.round(hill * hill * (5 + 3.2 * Math.sin(p * Math.PI * 6) + 1.6 * Math.sin(p * Math.PI * 14)));
    }

    /** The top of the ground at a spot on or beside the track: what a wheel stands on is the block below. */
    public static int ground(int x, int z) {
        return height(near(local(x), z)) + 1;
    }

    /** The point i along the lap, on copy number lane. */
    public static Vec3 at(int i, int lane) {
        int k = Math.floorMod(i, N);
        return new Vec3(X[k] + (double) lane * LANE, height(k) + 1, Z[k]);
    }

    /** The start line is part way along the south straight. */
    public static final int START = 60;

    /** The checkpoints of one lap, ending on the start line. */
    public static List<BlockPos> gates(int lane) {
        List<BlockPos> out = new ArrayList<>();
        int n = 48;
        for (int g = 1; g <= n; g++) {
            out.add(BlockPos.containing(at(START + N * g / n, lane)));
        }
        return out;
    }
}
