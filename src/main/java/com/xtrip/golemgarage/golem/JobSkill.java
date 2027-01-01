package com.xtrip.golemgarage.golem;

import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

/**
 * Experience in each job. A golem gets better at whatever it does: every job has its own points and five levels, from
 * Beginner to Master, and its own rewards. One golem can learn them all, and nothing is ever forgotten.
 */
public final class JobSkill {
    /** The jobs that can be mastered, in the order they're saved: add new ones at the end. */
    public static final List<GolemJob> JOBS = List.of(GolemJob.FOLLOW, GolemJob.GUARD, GolemJob.FARM, GolemJob.HAUL, GolemJob.FISH,
            GolemJob.BEES, GolemJob.TRADE, GolemJob.MEDIC);
    /** Points needed for each level. */
    public static final int[] LEVELS = {0, 40, 120, 280, 600};
    public static final int MASTER = LEVELS.length - 1, FULL = LEVELS[MASTER];
    /** What each bit of work teaches. */
    public static final int KILL = 8, BODYGUARD_KILL = 10, CROP = 1, STACK = 2, CATCH = 8, HIVE = 20, SALE = 10, PATCH = 15;

    private JobSkill() {
    }

    public static int level(int points) {
        int l = 0;
        while (l < MASTER && points >= LEVELS[l + 1]) {
            l++;
        }
        return l;
    }

    /** How far through this level, 0 to 1. */
    public static float progress(int points) {
        int l = level(points);
        return l == MASTER ? 1f : (points - LEVELS[l]) / (float) (LEVELS[l + 1] - LEVELS[l]);
    }

    public static Component title(int level) {
        return Component.translatable("golemgarage.skill.level." + level);
    }

    /** The trade's name for someone who does it: Fisher, Farmer... */
    public static Component trade(GolemJob job) {
        return Component.translatable("golemgarage.skill." + id(job));
    }

    private static String id(GolemJob job) {
        return job.name().toLowerCase(Locale.ROOT);
    }

    /** What this level gives, in one or two lines; the last is for what comes later. */
    public static List<Component> perks(GolemJob job, int l) {
        String k = "golemgarage.skill." + id(job) + ".perk";
        Object[] n = switch (job) {
            case FOLLOW -> new Object[]{5 * l, 4 * l};
            case GUARD -> new Object[]{6 * l, 2 * l};
            case FARM -> new Object[]{8 * l};
            case HAUL -> new Object[]{1 + l};
            case FISH -> new Object[]{10 * l};
            case BEES -> new Object[]{l, 15 * l};
            case TRADE -> new Object[]{8 * l};
            case MEDIC -> new Object[]{25 * l, 12 * l};
            default -> new Object[0];
        };
        return List.of(Component.translatable("golemgarage.skill.faster", 12 * l), Component.translatable(k, n), Component.translatable(k + ".later"));
    }

    public static String event(GolemJob job) {
        return "master_" + id(job);
    }
}
