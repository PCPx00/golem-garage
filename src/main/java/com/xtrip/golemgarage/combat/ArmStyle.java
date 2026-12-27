package com.xtrip.golemgarage.combat;

import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.golem.PartInstance;
import com.xtrip.golemgarage.golem.PartSlot;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** How each kind of arms fights: how long it winds up, how well it blocks and how it finishes a fight. */
public enum ArmStyle {
    /** An uppercut that launches the target. */
    FISTS("golem_fists", 7, 0.15f),
    /** Grabs the target and throws it. */
    CLAWS("grabber_claws", 6, 0.12f),
    /** Slams the ground: everything close is hurt and thrown back. */
    HAMMERS("hammer_arms", 12, 0.12f),
    /** Spins right round with both blades out. */
    SCYTHES("scythe_arms", 8, 0.12f),
    /** A shield bash that leaves the target dazed. */
    SHIELD("shield_arms", 9, 0.5f),
    NONE("", 6, 0.05f);

    public final String shape;
    public final int windup;
    public final float block;

    ArmStyle(String shape, int windup, float block) {
        this.shape = shape;
        this.windup = windup;
        this.block = block;
    }

    public static ArmStyle of(GolemEntity g) {
        PartInstance p = g.getPart(PartSlot.ARMS);
        if (p != null && !p.isBroken()) {
            for (ArmStyle s : values()) {
                if (s.shape.equals(p.shape().id())) {
                    return s;
                }
            }
        }
        return NONE;
    }

    /** Finishing moves are for mobs with one or two hits left in them, never for players, bosses or sparring partners. */
    static boolean canFinish(GolemEntity g, LivingEntity t) {
        return !(t instanceof Player) && !(t instanceof GolemEntity o && (o.isBoss() || !o.isRogue() && !g.isRogue()))
                && of(g) != NONE && t.getMaxHealth() >= 16
                && t.getHealth() <= g.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) * 1.6;
    }

    /** The blow itself. A null target got away in time: the swing hits air. */
    static void strike(GolemEntity g, @Nullable LivingEntity target, boolean finisher) {
        ServerLevel level = (ServerLevel) g.level();
        if (target == null) {
            g.swingAtAir();
            return;
        }
        if (!finisher) {
            g.doHurtTarget(target);
            return;
        }
        Vec3 out = target.position().subtract(g.position()).multiply(1, 0, 1).normalize();
        g.strikeBonus = 2f;
        boolean hit = g.doHurtTarget(target);
        g.strikeBonus = 1f;
        g.playSound(SoundEvents.PLAYER_ATTACK_CRIT, 1.2f, 0.7f);
        level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.6), target.getZ(), 24, 0.4, 0.5, 0.4, 0.4);
        switch (of(g)) {
            case FISTS -> push(target, new Vec3(out.x * 0.3, 1.0, out.z * 0.3));
            case CLAWS -> push(target, new Vec3(out.x * 1.8, 0.6, out.z * 1.8));
            case HAMMERS -> {
                g.playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.6f, 1.2f);
                level.sendParticles(ParticleTypes.EXPLOSION, target.getX(), target.getY() + 0.2, target.getZ(), 3, 0.8, 0.1, 0.8, 0);
                around(g, target, 3.5, 0.7f, 0.8);
            }
            case SCYTHES -> {
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, g.getX(), g.getY(0.5), g.getZ(), 8, 1.6, 0.2, 1.6, 0);
                around(g, target, 3.2, 0.9f, 0.4);
            }
            case SHIELD -> {
                push(target, new Vec3(out.x * 1.2, 0.35, out.z * 1.2));
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 3));
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 1));
            }
            default -> {
            }
        }
        if (hit && !target.isAlive()) {
            g.addXp(3, true);
            g.memory().count("finishers", g);
        }
    }

    private static void around(GolemEntity g, LivingEntity main, double r, float share, double lift) {
        for (LivingEntity e : g.level().getEntitiesOfClass(LivingEntity.class, g.getBoundingBox().inflate(r),
                e -> e != main && e != g && e.isAlive() && (g.isRogue() ? e == g.getTarget() : GolemEntity.isHostile(e)))) {
            if (e.hurt(g.damageSources().mobAttack(g), (float) g.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) * share)) {
                Vec3 out = e.position().subtract(g.position()).multiply(1, 0, 1).normalize();
                push(e, new Vec3(out.x * 0.8, lift * 0.6, out.z * 0.8));
            }
        }
        push(main, new Vec3(0, lift, 0));
    }

    private static void push(LivingEntity e, Vec3 v) {
        e.setDeltaMovement(e.getDeltaMovement().multiply(0.3, 0, 0.3).add(v));
        e.hurtMarked = true;
    }
}
