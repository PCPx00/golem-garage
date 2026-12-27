package com.xtrip.golemgarage.world;

import com.xtrip.golemgarage.GolemGarage;
import com.xtrip.golemgarage.entity.GolemEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Golem Arena duels. Ring an Arena Bell with two golems inside the ring (6 blocks) and they spar: a boss bar shows
 * both, and the first to drop to a quarter of its health yields. Nobody breaks down. The winner earns 40
 * experience and an arena win; the loser still earns 15. A minute without a winner is a draw.
 */
@EventBusSubscriber(modid = GolemGarage.MOD_ID)
public final class Arena {
    public static final int RING = 6, MAX_TICKS = 1200;

    private static final class Duel {
        final GolemEntity a, b;
        final BlockPos bell;
        final ServerBossEvent barA, barB;
        int ticks;
        @org.jetbrains.annotations.Nullable
        java.util.function.Consumer<GolemEntity> then;

        Duel(GolemEntity a, GolemEntity b, BlockPos bell) {
            this.a = a;
            this.b = b;
            this.bell = bell;
            this.barA = new ServerBossEvent(a.getDisplayName(), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10);
            this.barB = new ServerBossEvent(b.getDisplayName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
        }
    }

    private static final List<Duel> DUELS = new ArrayList<>();

    private Arena() {
    }

    public static void reset() {
        DUELS.clear();
    }

    public static boolean opponents(GolemEntity x, GolemEntity y) {
        for (Duel d : DUELS) {
            if (d.a == x && d.b == y || d.a == y && d.b == x) {
                return true;
            }
        }
        return false;
    }

    public static boolean inDuel(GolemEntity g) {
        return dueling(g);
    }

    private static boolean dueling(GolemEntity g) {
        return DUELS.stream().anyMatch(d -> d.a == g || d.b == g);
    }

    /** Rings the bell: picks the two nearest golems in the ring and starts a bout. Returns a message key if not. */
    public static String ring(ServerLevel level, BlockPos bell, Player by) {
        if (DUELS.stream().anyMatch(d -> d.bell.equals(bell))) {
            return "golemgarage.arena.busy";
        }
        List<GolemEntity> in = new ArrayList<>(level.getEntitiesOfClass(GolemEntity.class, new AABB(bell).inflate(RING),
                g -> g.isAlive() && !g.isBroken() && !g.isRogue() && !dueling(g) && !g.isPassenger()));
        in.sort((p, q) -> Double.compare(p.distanceToSqr(bell.getCenter()), q.distanceToSqr(bell.getCenter())));
        if (in.size() < 2) {
            return "golemgarage.arena.need_two";
        }
        duel(level, in.get(0), in.get(1), bell, null);
        return null;
    }

    /** Starts a bout between two golems; {@code then} gets the winner, or null for a draw. */
    public static void duel(ServerLevel level, GolemEntity a, GolemEntity b, BlockPos bell,
                            @org.jetbrains.annotations.Nullable java.util.function.Consumer<GolemEntity> then) {
        Duel d = new Duel(a, b, bell);
        d.then = then;
        DUELS.add(d);
        level.playSound(null, bell, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 2f, 0.8f);
        level.playSound(null, bell, SoundEvents.RAID_HORN.value(), SoundSource.BLOCKS, 0.6f, 1.4f);
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(bell.getCenter()) < 48 * 48) {
                d.barA.addPlayer(p);
                d.barB.addPlayer(p);
                p.displayClientMessage(Component.translatable("golemgarage.arena.start", d.a.getDisplayName(), d.b.getDisplayName())
                        .withStyle(ChatFormatting.GOLD), true);
            }
        }
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        for (Duel d : new ArrayList<>(DUELS)) {
            d.ticks++;
            if (!d.a.isAlive() || !d.b.isAlive() || d.a.isBroken() || d.b.isBroken() || d.a.level() != d.b.level()
                    || d.a.distanceToSqr(d.bell.getCenter()) > (RING + 14) * (RING + 14)
                    || d.b.distanceToSqr(d.bell.getCenter()) > (RING + 14) * (RING + 14)) {
                end(d, null);
                continue;
            }
            if (d.ticks > MAX_TICKS) {
                end(d, null);
                continue;
            }
            d.a.setTarget(d.b);
            d.b.setTarget(d.a);
            d.barA.setProgress(Math.max(0, d.a.getHealth() / d.a.getMaxHealth()));
            d.barB.setProgress(Math.max(0, d.b.getHealth() / d.b.getMaxHealth()));
        }
    }

    /** Duel hits go through between the two, even for one owner. */
    public static boolean onDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof GolemEntity victim) || !(event.getSource().getEntity() instanceof GolemEntity hitter)) {
            return false;
        }
        if (opponents(victim, hitter)) {
            return true;
        }
        if (offLimits(hitter, victim)) {
            event.setCanceled(true);
            return true;
        }
        return false;
    }

    /** Golems stay out of other golems' bouts, and visiting crews and yours only fight each other in the ring. */
    public static boolean offLimits(GolemEntity x, GolemEntity y) {
        if (x.isRogue() || y.isRogue() || opponents(x, y)) {
            return false;
        }
        return dueling(x) || dueling(y) || justFought(x) || justFought(y) || com.xtrip.golemgarage.rival.Rivals.isVisitor(x)
                || com.xtrip.golemgarage.rival.Rivals.isVisitor(y);
    }

    /** The hit that would take a duelling golem to a quarter health (after its armor) ends the bout instead. */
    @SubscribeEvent
    public static void onHit(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof GolemEntity victim) || !(event.getSource().getEntity() instanceof GolemEntity hitter)) {
            return;
        }
        for (Duel d : new ArrayList<>(DUELS)) {
            if ((d.a == victim && d.b == hitter || d.b == victim && d.a == hitter)
                    && victim.getHealth() - event.getNewDamage() <= victim.getMaxHealth() * 0.25f) {
                event.setNewDamage(0);
                end(d, hitter);
            }
        }
    }

    /** True for a second after a bout, so the last blow and anything thrown with it still count as sport. */
    public static boolean justFought(GolemEntity g) {
        return g.getPersistentData().contains("GGBout") && g.level().getGameTime() - g.getPersistentData().getLong("GGBout") < 20;
    }

    private static void end(Duel d, GolemEntity winner) {
        DUELS.remove(d);
        d.a.getPersistentData().putLong("GGBout", d.a.level().getGameTime());
        d.b.getPersistentData().putLong("GGBout", d.b.level().getGameTime());
        d.barA.removeAllPlayers();
        d.barB.removeAllPlayers();
        for (GolemEntity g : List.of(d.a, d.b)) {
            g.setTarget(null);
            g.setLastHurtByMob(null); // no hard feelings
        }
        if (!(d.a.level() instanceof ServerLevel level)) {
            return;
        }
        Component msg;
        if (winner == null) {
            msg = Component.translatable("golemgarage.arena.draw").withStyle(ChatFormatting.GRAY);
        } else {
            GolemEntity loser = winner == d.a ? d.b : d.a;
            winner.addXp(40, true);
            loser.addXp(15, true);
            winner.memory().note(winner, "duel_won", com.xtrip.golemgarage.golem.GolemMemory.nameOf(loser));
            loser.memory().note(loser, "duel_lost", com.xtrip.golemgarage.golem.GolemMemory.nameOf(winner));
            loser.memory().feel(loser, winner, -8);
            winner.getPersistentData().putInt("GGArenaWins", winner.getPersistentData().getInt("GGArenaWins") + 1);
            msg = Component.translatable("golemgarage.arena.win", winner.getDisplayName(),
                    winner.getPersistentData().getInt("GGArenaWins")).withStyle(ChatFormatting.GOLD);
            level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, winner.getX(), winner.getY() + 2, winner.getZ(), 40, 0.5, 0.8, 0.5, 0.3);
            level.playSound(null, d.bell, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 1f, 1f);
            com.xtrip.golemgarage.advancement.ModTriggers.award(winner.getOwner(), "arena_win");
            int wins = winner.getPersistentData().getInt("GGArenaWins");
            if (wins % 5 == 0 && !com.xtrip.golemgarage.rival.Rivals.isVisitor(winner)) {
                com.xtrip.golemgarage.deco.MedalItem.award(com.xtrip.golemgarage.deco.DecoBlocks.ARENA_MEDAL.get(), winner,
                        winner.getOwner(), Component.translatable("golemgarage.medal.arena_line", wins));
            }
        }
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(d.bell.getCenter()) < 48 * 48) {
                p.displayClientMessage(msg, false);
            }
        }
        if (d.then != null) {
            d.then.accept(winner);
        }
    }
}
