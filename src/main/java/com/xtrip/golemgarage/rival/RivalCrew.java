package com.xtrip.golemgarage.rival;

import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.UUID;

/** The three rival garages. Each has its colours, its favourite parts and rigs, and someone in charge. */
public enum RivalCrew {
    /** Scavengers in rust. Hammers and rams. */
    VULTURES("rust", 12, 0xD8743A, "copper", "hammer_arms", "tread_legs"),
    /** Proud and polished. Fists and shields. */
    SAINTS("chrome", 0, 0xD8E4F0, "steel", "shield_arms", "strider_legs"),
    /** Quick, cheap and everywhere. Scythes and wheels. */
    RATS("camo", 13, 0x8FC060, "iron", "scythe_arms", "wheel_legs");

    public final String finish, material, arms, legs;
    public final int paint, color;

    RivalCrew(String finish, int paint, int color, String material, String arms, String legs) {
        this.finish = finish;
        this.paint = paint;
        this.color = color;
        this.material = material;
        this.arms = arms;
        this.legs = legs;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public Component title() {
        return Component.translatable("golemgarage.rival." + id()).withStyle(s -> s.withColor(color));
    }

    public Component boss() {
        return Component.translatable("golemgarage.rival." + id() + ".boss").withStyle(s -> s.withColor(color));
    }

    /** The owner of its golems and rigs, so nobody else can open or pack them. */
    public UUID uuid() {
        return UUID.nameUUIDFromBytes(("golemgarage:" + id()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    public static RivalCrew of(int i) {
        return values()[Math.floorMod(i, values().length)];
    }
}
