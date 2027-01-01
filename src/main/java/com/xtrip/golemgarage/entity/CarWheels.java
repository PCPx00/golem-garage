package com.xtrip.golemgarage.entity;

import java.util.Locale;

/** The wheels (or tracks, or skirt) a Garage can fit to a rig. */
public enum CarWheels {
    STOCK(1.0, 0, 1f),
    /** Quick on the flat. */
    SLICKS(1.12, 0, 1f),
    /** Climbs half a block higher. */
    OFFROAD(0.96, 0.55, 1.1f),
    /** Hits twice as hard. */
    SPIKED(1.0, 0, 2f);

    public final double speed, step;
    public final float ram;

    CarWheels(double speed, double step, float ram) {
        this.speed = speed;
        this.step = step;
        this.ram = ram;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static CarWheels of(int i) {
        return values()[Math.floorMod(i, values().length)];
    }
}
