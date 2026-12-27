package com.xtrip.golemgarage.combat;

import com.xtrip.golemgarage.entity.GolemEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;

/**
 * Golem melee with weight behind it: the arms draw back first (how long depends on the arms), then the hit lands if
 * the target is still there. A target that is nearly done may get a finishing move instead.
 */
public class GolemMeleeGoal extends MeleeAttackGoal {
    private final GolemEntity golem;
    private int winding;
    private boolean finisher;
    private int nextFinisher;

    public GolemMeleeGoal(GolemEntity golem) {
        super(golem, 1.1, true);
        this.golem = golem;
    }

    @Override
    public void start() {
        super.start();
        winding = 0;
    }

    @Override
    protected void checkAndPerformAttack(LivingEntity target) {
        if (winding > 0) {
            golem.getNavigation().stop();
            if (--winding == 0) {
                boolean near = golem.distanceToSqr(target) <= reachSqr(target);
                if (finisher) {
                    nextFinisher = golem.tickCount + 160;
                }
                ArmStyle.strike(golem, near ? target : null, finisher);
            }
            return;
        }
        if (canPerformAttack(target)) {
            finisher = golem.tickCount >= nextFinisher && ArmStyle.canFinish(golem, target);
            winding = golem.beginWindup(finisher);
            resetAttackCooldown();
        }
    }

    /** A little more than normal reach, so a hit isn't lost to one step, but a dodge still works. */
    private double reachSqr(LivingEntity target) {
        double r = golem.getBbWidth() * 1.35 + target.getBbWidth() * 0.5 + 1.0;
        return r * r;
    }
}
