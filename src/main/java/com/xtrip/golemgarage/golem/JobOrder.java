package com.xtrip.golemgarage.golem;

import com.xtrip.golemgarage.golem.GolemRule.Action;
import com.xtrip.golemgarage.golem.GolemRule.Trigger;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;

/** A job with its switches and the size of its work area (0 small, 1 medium, 2 large). */
public record JobOrder(GolemJob job, int switches, int size) {
    public static final int[] REACH = {6, 12, 20};
    public static final JobOrder DEFAULT = of(GolemJob.FOLLOW);

    public JobOrder {
        size = Math.max(0, Math.min(2, size));
        int allowed = 0;
        for (JobSwitch s : job.switches) {
            allowed |= s.bit();
        }
        for (JobSwitch s : job.extras) {
            allowed |= s.bit();
        }
        switches &= allowed;
    }

    public static JobOrder of(GolemJob job) {
        return new JobOrder(job, job.defaults, 1);
    }

    public boolean on(JobSwitch s) {
        return (switches & s.bit()) != 0;
    }

    public JobOrder with(GolemJob next) {
        return new JobOrder(next, next.defaults, size);
    }

    public JobOrder flip(JobSwitch s) {
        return new JobOrder(job, switches ^ s.bit(), size);
    }

    public JobOrder sized(int next) {
        return new JobOrder(job, switches, next);
    }

    /** It works around its spot, rather than at its owner's side. */
    public boolean stationed() {
        return job.spot && !on(JobSwitch.WITH_ME);
    }

    public int reach() {
        return job == GolemJob.STAY ? 6 : REACH[size];
    }

    /** Never fights: it follows with both Protect me and Fight monsters off. */
    public boolean peaceful() {
        return job == GolemJob.FOLLOW && !on(JobSwitch.PROTECT) && !on(JobSwitch.FIGHT);
    }

    // =================================================================== the rules behind it
    /** What it does, most important first. {@code from}, {@code to}, {@code dock}, {@code garage}: places it was shown. */
    public List<GolemRule> rules(boolean from, boolean to, boolean dock, boolean garage) {
        List<GolemRule> r = new ArrayList<>();
        Action deposit = to ? Action.DEPOSIT_TO_B : Action.DEPOSIT_TO_NEAREST;
        if (garage && on(JobSwitch.REPAIR)) {
            r.add(new GolemRule(Trigger.PART_BROKEN, 0, Action.GO_TO_GARAGE));
            r.add(new GolemRule(Trigger.HEALTH_BELOW, 40, Action.GO_TO_GARAGE));
        }
        if (job == GolemJob.FOLLOW && on(JobSwitch.FIGHT)) {
            r.add(new GolemRule(Trigger.OWNER_BEYOND, 24, Action.FOLLOW_OWNER));
        }
        if (on(JobSwitch.PROTECT) && job != GolemJob.FOLLOW) {
            r.add(new GolemRule(Trigger.OWNER_ATTACKED, 0, Action.DEFEND_OWNER));
        }
        if (job == GolemJob.GUARD) {
            r.add(new GolemRule(Trigger.HOSTILE_WITHIN, reach() * 2, Action.ATTACK_HOSTILE));
        } else if (on(JobSwitch.FIGHT)) {
            r.add(new GolemRule(Trigger.HOSTILE_WITHIN, job == GolemJob.FOLLOW ? 12 : 8, Action.ATTACK_HOSTILE));
        }
        if (on(JobSwitch.NIGHT)) {
            r.add(new GolemRule(Trigger.NIGHT, 0, dock ? Action.GO_HOME : Action.GO_TO_POST));
        }
        if (on(JobSwitch.RAIN)) {
            r.add(new GolemRule(Trigger.RAINING, 0, dock ? Action.GO_HOME : Action.GO_TO_POST));
        }
        GolemRule tidy = new GolemRule(Trigger.ITEMS_NEAR, 0, Action.PICK_UP_ITEMS);
        GolemRule store = new GolemRule(Trigger.HAS_GOODS, 1, deposit);
        GolemRule supplies = new GolemRule(Trigger.NEEDS_SUPPLIES, 0, Action.FETCH_SUPPLIES);
        switch (job) {
            case FOLLOW -> {
                if (on(JobSwitch.PROTECT)) {
                    r.add(new GolemRule(Trigger.OWNER_ATTACKED, 0, Action.DEFEND_OWNER));
                }
                if (on(JobSwitch.PICK_UP)) {
                    r.add(new GolemRule(Trigger.ITEMS_NEAR, 0, Action.PICK_UP_ITEMS, 0, Trigger.OWNER_BEYOND, 12));
                }
                r.add(new GolemRule(Trigger.ALWAYS, 0, Action.FOLLOW_OWNER));
            }
            case GUARD -> {
                if (on(JobSwitch.PICK_UP)) {
                    r.add(tidy);
                }
                if (on(JobSwitch.PATROL)) {
                    r.add(new GolemRule(Trigger.ALWAYS, 0, Action.PATROL));
                }
            }
            case FARM -> {
                r.add(new GolemRule(Trigger.INVENTORY_FULL, 0, deposit));
                r.add(new GolemRule(Trigger.CROP_READY, reach(), Action.HARVEST_CROPS));
                if (on(JobSwitch.PICK_UP)) {
                    r.add(tidy);
                }
                r.add(store);
            }
            case HAUL -> {
                r.add(new GolemRule(Trigger.INVENTORY_FULL, 0, deposit));
                r.add(from ? new GolemRule(Trigger.CHEST_A_HAS, 1, Action.TAKE_FROM_A) : tidy);
                r.add(store);
            }
            case FISH -> {
                r.add(new GolemRule(Trigger.INVENTORY_FULL, 0, deposit));
                r.add(new GolemRule(Trigger.HAS_GOODS, 4, deposit));
                r.add(new GolemRule(Trigger.ALWAYS, 0, Action.FISH));
            }
            case BEES -> {
                r.add(supplies);
                r.add(new GolemRule(Trigger.INVENTORY_FULL, 0, deposit));
                r.add(new GolemRule(Trigger.HONEY_READY, 0, Action.KEEP_BEES));
                r.add(store);
            }
            case TRADE -> {
                r.add(new GolemRule(Trigger.INVENTORY_FULL, 0, deposit));
                r.add(new GolemRule(Trigger.CAN_SELL, 0, Action.TRADE));
                r.add(supplies);
                r.add(store);
            }
            case MEDIC -> {
                r.add(supplies);
                r.add(new GolemRule(Trigger.GOLEM_HURT, 0, Action.REPAIR_GOLEMS));
                if (on(JobSwitch.WITH_ME)) {
                    r.add(new GolemRule(Trigger.ALWAYS, 0, Action.FOLLOW_OWNER));
                }
            }
            default -> {
            }
        }
        if (on(JobSwitch.PICK_UP) && job.extras.contains(JobSwitch.PICK_UP) && !r.contains(tidy)) {
            r.add(tidy);
        }
        if (job.spot) {
            r.add(new GolemRule(Trigger.ALWAYS, 0, Action.GO_TO_POST));
        }
        return r;
    }

    // =================================================================== save / load
    public int pack() {
        return job.ordinal() | switches << 8 | size << 20;
    }

    public static JobOrder unpack(int v) {
        GolemJob[] all = GolemJob.values();
        return new JobOrder(all[Math.min(v & 255, all.length - 1)], v >> 8 & 0xFFF, v >> 20 & 3);
    }

    public CompoundTag write(CompoundTag tag) {
        tag.putString("Job", job.id());
        tag.putInt("JobSwitches", switches);
        tag.putInt("JobSize", size);
        tag.putInt("JobVersion", 2);
        return tag;
    }

    /**
     * The job in a saved golem, card or blueprint. Ones from before 0.34 have rules, and maybe a mode: the mode or the
     * starting rules become Follow me, and any other rules go on as they were.
     */
    public static JobOrder read(CompoundTag tag, List<GolemRule> rules) {
        GolemJob j = GolemJob.byId(tag.getString("Job"));
        if (j != null) {
            return new JobOrder(j, tag.contains("JobSwitches", Tag.TAG_INT) ? tag.getInt("JobSwitches")
                    | (tag.getInt("JobVersion") < 2 ? JobSwitch.REPAIR.bit() : 0) : j.defaults,
                    tag.contains("JobSize", Tag.TAG_INT) ? tag.getInt("JobSize") : 1);
        }
        return switch (tag.getString("Mode")) {
            case "aggressive" -> new JobOrder(GolemJob.FOLLOW, JobSwitch.PROTECT.bit() | JobSwitch.FIGHT.bit(), 1);
            case "guard" -> DEFAULT;
            case "peaceful" -> new JobOrder(GolemJob.FOLLOW, 0, 1);
            default -> rules.isEmpty() || rules.equals(GolemRule.followerPreset()) ? DEFAULT : of(GolemJob.CUSTOM);
        };
    }
}
