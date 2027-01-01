package com.xtrip.golemgarage.entity;

import java.util.Locale;

/** The engines a Garage can build into a rig. */
public enum CarEngine {
    /** What every crafted rig comes with. */
    STOCK(1.0, 1f),
    /** Faster, and thirstier. */
    V8(1.15, 1.5f),
    /** The fastest, drinks twice the fuel, and gives any rig the nitro boost. */
    NITRO(1.25, 2f);

    public final double speed;
    public final float thirst;

    CarEngine(double speed, float thirst) {
        this.speed = speed;
        this.thirst = thirst;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static CarEngine of(int i) {
        return values()[Math.floorMod(i, values().length)];
    }
}
