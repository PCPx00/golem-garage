package com.xtrip.golemgarage.golem;

import com.xtrip.golemgarage.golem.GolemRule.Action;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

import static com.xtrip.golemgarage.golem.JobSwitch.*;

/**
 * What a golem does all day, picked with one click. A job is turned into rules by {@link JobOrder#rules}, so players
 * never see them. CUSTOM runs the rules written by hand in the Advanced editor.
 */
public enum GolemJob {
    FOLLOW(Action.FOLLOW_OWNER, false, false, false, PROTECT.bit(), PROTECT, FIGHT, PICK_UP),
    GUARD(Action.ATTACK_HOSTILE, true, false, false, 0, PATROL, PICK_UP),
    FARM(Action.HARVEST_CROPS, true, false, true, PICK_UP.bit(), PICK_UP, FIGHT, NIGHT),
    HAUL(Action.PICK_UP_ITEMS, true, true, true, 0, FIGHT, NIGHT),
    FISH(Action.FISH, true, false, true, 0, FIGHT, NIGHT),
    BEES(Action.KEEP_BEES, true, true, true, 0, FIGHT, NIGHT),
    MEDIC(Action.REPAIR_GOLEMS, true, true, false, WITH_ME.bit(), WITH_ME, FIGHT),
    TRADE(Action.TRADE, true, true, true, 0, FIGHT, NIGHT),
    STAY(Action.GO_TO_POST, true, false, false, 0, FIGHT),
    CUSTOM(null, false, false, false, 0);

    /** The jobs on the job screen, in order. */
    public static final List<GolemJob> PICKS = List.of(FOLLOW, GUARD, STAY, FARM, HAUL, FISH, BEES, TRADE, MEDIC);

    /** The action it's about; a server that turns the action off turns the job off. */
    public final Action main;
    /** It's done around a spot, takes things from a chest, puts things in a chest. */
    public final boolean spot, takes, puts;
    public final int defaults;
    public final List<JobSwitch> switches;
    /** The less common ones, on the More options page. */
    public final List<JobSwitch> extras;

    GolemJob(Action main, boolean spot, boolean takes, boolean puts, int defaults, JobSwitch... switches) {
        this.main = main;
        this.spot = spot;
        this.takes = takes;
        this.puts = puts;
        this.switches = List.of(switches);
        boolean own = main == null;
        this.defaults = own ? 0 : defaults | REPAIR.bit();
        this.extras = own ? List.of() : java.util.stream.Stream.of(REPAIR, PROTECT, PICK_UP, NIGHT, RAIN)
                .filter(s -> !this.switches.contains(s) && (s != NIGHT && s != RAIN || spot && !name().equals("GUARD") && !name().equals("STAY"))).toList();
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public Component title() {
        return Component.translatable("golemgarage.job." + id());
    }

    public Component help() {
        return Component.translatable("golemgarage.job." + id() + ".help");
    }

    /** It works an area around its spot whose size can be chosen. */
    public boolean sized() {
        return spot && this != STAY;
    }

    public boolean isOff() {
        return main != null && main.isDisabled();
    }

    public static GolemJob byId(String id) {
        for (GolemJob j : values()) {
            if (j.id().equalsIgnoreCase(id)) {
                return j;
            }
        }
        return null;
    }
}
