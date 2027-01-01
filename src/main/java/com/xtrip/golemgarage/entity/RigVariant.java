package com.xtrip.golemgarage.entity;

import com.xtrip.golemgarage.item.ModItems;
import net.minecraft.world.item.Item;

import java.util.Locale;

/**
 * The four rigs you can build. Each has its own look, handling and toughness:
 * <ul>
 *   <li>War Rig: the all-rounder.</li>
 *   <li>Interceptor: fast and light, with a nitro boost (hold jump, let go to fire it).</li>
 *   <li>Juggernaut: a slow tracked tank with thick armour, a heavy ram and a cannon that shells hostile mobs.</li>
 *   <li>Swamp Skimmer: a hovercraft with a big fan on the back. Rides over water as easily as land.</li>
 * </ul>
 */
public enum RigVariant {
    WAR_RIG(80, 0.34, 8, 1.05, 1.0f, -0.16f, 0.46f, -1.06f, 0.56f),
    INTERCEPTOR(56, 0.46, 4, 1.05, 0.8f, -0.24f, 0.26f, -1.06f, 0.63f),
    JUGGERNAUT(180, 0.24, 16, 1.6, 1.7f, 0.5f, 0.5f, -1.08f, 0.88f),
    SKIMMER(70, 0.36, 6, 1.05, 0.8f, 0.14f, 0.52f, -0.36f, 0.42f);

    /** How far each seat is from the middle of the car. */
    public static final float SEAT_Z = 0.238f;

    public final double health, speed, armor, step;
    public final float ram;
    /** In car units: where the front seats are, their cushions' height, and where the crew rides and how high. */
    public final float seatX, seatY, deckX, deckY;

    RigVariant(double health, double speed, double armor, double step, float ram, float seatX, float seatY, float deckX, float deckY) {
        this.health = health;
        this.speed = speed;
        this.armor = armor;
        this.step = step;
        this.ram = ram;
        this.seatX = seatX;
        this.seatY = seatY;
        this.deckX = deckX;
        this.deckY = deckY;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public Item item() {
        return switch (this) {
            case WAR_RIG -> ModItems.RIG.get();
            case INTERCEPTOR -> ModItems.RIG_INTERCEPTOR.get();
            case JUGGERNAUT -> ModItems.RIG_JUGGERNAUT.get();
            case SKIMMER -> ModItems.RIG_SKIMMER.get();
        };
    }

    public static RigVariant of(int i) {
        return values()[Math.floorMod(i, values().length)];
    }
}
