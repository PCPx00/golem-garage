package com.xtrip.golemgarage.companion;

import com.xtrip.golemgarage.Config;
import com.xtrip.golemgarage.GolemGarage;
import com.xtrip.golemgarage.ModEvents;
import com.xtrip.golemgarage.entity.CubEntity;
import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.golem.GolemRegistry;
import com.xtrip.golemgarage.golem.GolemRule;
import com.xtrip.golemgarage.world.Arena;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Keeps cubs and following golems with their owner through teleports, portals and dimension changes. They jump when
 * the owner does; a cub that still gets left behind is fetched, from an unloaded chunk if need be.
 */
@EventBusSubscriber(modid = GolemGarage.MOD_ID)
public final class Companions {
    /** Moving this far in one tick is a teleport, not travel. */
    private static final double JUMP = 24, CUB_REACH = 64, GOLEM_REACH = 32, GOLEM_LOST = 128;
    private static final int RETRY = 600, TRIES = 3;

    private record Spot(ResourceKey<Level> dimension, Vec3 pos) {
    }

    private static final Map<UUID, Spot> LAST = new HashMap<>();
    /** Golems that were following their owner when last seen, by owner. */
    private static final Map<UUID, Set<UUID>> ESCORT = new HashMap<>();
    private static final Set<UUID> FETCHING = new HashSet<>();
    /** Cubs told to stay whose owner has called them since. */
    private static final Set<UUID> CALLED = new HashSet<>();
    /** Cubs that weren't where they should be: how often, and when to look again. */
    private static final Map<UUID, int[]> MISSED = new HashMap<>();

    private Companions() {
    }

    public static void reset() {
        LAST.clear();
        FETCHING.clear();
        CALLED.clear();
        ESCORT.clear();
        MISSED.clear();
    }

    private static boolean on() {
        return Config.get(Config.COMPANIONS_TELEPORT::get, true);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (!on()) {
            LAST.clear();
            return;
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isSpectator() || !p.isAlive() || com.xtrip.golemgarage.race.Raceway.at(p)) {
                continue; // they wait where they are until the player is back
            }
            Spot now = new Spot(p.level().dimension(), p.position()), was = LAST.put(p.getUUID(), now);
            if (was != null && (was.dimension != now.dimension || was.pos.distanceToSqr(now.pos) > JUMP * JUMP)) {
                jumped(server, p, was);
            }
            if ((server.getTickCount() + p.getId()) % 100 == 0) {
                strays(server, p);
            }
        }
        // Once per world: cubs lost before there was a list of them.
        if (server.getTickCount() == 200 && !CubRegistry.get(server).searched() && !server.getClass().getSimpleName().contains("GameTest")) {
            LostCubs.search(server, n -> {
                CubRegistry.get(server).setSearched();
                GolemGarage.LOGGER.info("Found {} cubs in unloaded chunks", n);
            });
        }
    }

    /** The player has teleported: whoever was at their side comes too. */
    private static void jumped(MinecraftServer server, ServerPlayer p, Spot was) {
        ServerLevel from = server.getLevel(was.dimension);
        if (from == null) {
            return;
        }
        for (CubEntity c : from.getEntitiesOfClass(CubEntity.class, around(was.pos, CUB_REACH), c -> p.getUUID().equals(c.getOwnerUuid()) && !c.isStaying())) {
            bring(c, p);
        }
        for (GolemEntity g : from.getEntitiesOfClass(GolemEntity.class, around(was.pos, GOLEM_REACH), g -> p.getUUID().equals(g.getOwnerUuid()) && following(g))) {
            bring(g, p);
        }
    }

    private static AABB around(Vec3 c, double r) {
        return new AABB(c, c).inflate(r);
    }

    private static boolean follows(GolemEntity g) {
        return g.onJob() && (g.jobOrder().job() == com.xtrip.golemgarage.golem.GolemJob.FOLLOW
                || g.jobOrder().on(com.xtrip.golemgarage.golem.JobSwitch.WITH_ME));
    }

    /** Golems told to follow come along; ones with a job, a post, a crew or a seat stay where they are. */
    static boolean following(GolemEntity g) {
        return !g.isBroken() && !g.isBreakingDown() && !g.isRogue() && g.derelict() == 0 && !g.isPaused() && !g.isPassenger()
                && g.crewRole() == null && !Arena.inDuel(g)
                && (follows(g) || g.activeAction() == GolemRule.Action.FOLLOW_OWNER);
    }

    /** Called by each loaded cub now and then: notes where it is, and sends it after its owner if they're somewhere else. */
    public static void check(CubEntity cub) {
        if (cub.getOwnerUuid() == null || !(cub.level() instanceof ServerLevel level)) {
            return;
        }
        CubRegistry.get(level.getServer()).put(cub.getUUID(), cub.getOwnerUuid(), level.dimension(), cub.blockPosition(), cub.isStaying());
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(cub.getOwnerUuid());
        if (p != null && on() && !cub.isStaying() && away(cub, p)) {
            bring(cub, p);
        }
    }

    /** Called by each loaded golem every couple of seconds: remembers who is following whom. */
    public static void escort(GolemEntity g) {
        if (g.getOwnerUuid() == null || g.isRogue() || g.tickCount < 40) {
            return;
        }
        if (following(g)) {
            ESCORT.computeIfAbsent(g.getOwnerUuid(), k -> new HashSet<>()).add(g.getUUID());
        } else {
            dismiss(g);
        }
    }

    /** A golem that has only just loaded hasn't read its rules yet: it was following when last seen, so it still is. */
    private static boolean stillFollowing(GolemEntity g) {
        return g.tickCount < 40 && !g.isPaused() && !g.isPassenger() || following(g);
    }

    private static void dismiss(GolemEntity g) {
        Set<UUID> s = ESCORT.get(g.getOwnerUuid());
        if (s != null) {
            s.remove(g.getUUID());
        }
    }

    private static boolean away(Mob e, ServerPlayer p) {
        double far = e instanceof CubEntity ? CUB_REACH : GOLEM_LOST;
        return p.isAlive() && !p.isSpectator() && !com.xtrip.golemgarage.race.Raceway.at(p) && (p.level() != e.level() || p.distanceToSqr(e) > far * far);
    }

    /** Any of the player's companions that aren't loaded anywhere: open their chunk for a moment and bring them home. */
    private static void strays(MinecraftServer server, ServerPlayer p) {
        for (CubRegistry.Entry e : CubRegistry.get(server).of(p.getUUID())) {
            if (find(server, e.cub()) instanceof CubEntity cub) {
                if (away(cub, p) && !cub.isStaying()) {
                    bring(cub, p); // loaded, but too far from anyone to be ticking
                }
                continue;
            }
            if (!e.staying()) {
                seek(server, e.cub(), e.owner(), e.dimension(), e.pos());
            }
        }
        Set<UUID> golems = ESCORT.get(p.getUUID());
        if (golems == null) {
            return;
        }
        for (UUID id : Set.copyOf(golems)) {
            if (find(server, id) instanceof GolemEntity g) {
                if (!stillFollowing(g)) {
                    golems.remove(id);
                } else if (away(g, p)) {
                    bring(g, p);
                }
                continue;
            }
            GolemRegistry.Entry e = GolemRegistry.get(server).get(id);
            if (e == null) {
                golems.remove(id); // picked up or broken down
            } else {
                seek(server, id, p.getUUID(), e.dimension(), e.pos());
            }
        }
    }

    private static void seek(MinecraftServer server, UUID id, UUID owner, ResourceKey<Level> dimension, BlockPos pos) {
        int[] miss = MISSED.get(id);
        if (!FETCHING.contains(id) && (miss == null || server.getTickCount() >= miss[1])) {
            fetch(server, id, owner, dimension, pos);
        }
    }

    /** Forgets failed tries, so the next check looks for every cub again. */
    public static void lookAgain(MinecraftServer server, ServerPlayer p) {
        CubRegistry.get(server).of(p.getUUID()).forEach(e -> MISSED.remove(e.cub()));
        strays(server, p);
    }

    private static void fetch(MinecraftServer server, UUID id, UUID owner, ResourceKey<Level> dimension, BlockPos pos) {
        ServerLevel level = server.getLevel(dimension);
        if (level == null) {
            return;
        }
        FETCHING.add(id);
        ChunkPos cp = new ChunkPos(pos);
        boolean forced = level.getForcedChunks().contains(cp.toLong());
        level.setChunkForced(cp.x, cp.z, true);
        ModEvents.later(server, 200, tick -> {
            Entity found = find(server, id);
            if (found == null && tick < 200) {
                return false;
            }
            FETCHING.remove(id);
            if (CALLED.remove(id) && found instanceof CubEntity cub) {
                cub.setStaying(false);
            }
            if (found instanceof Mob e && (e instanceof CubEntity c && !c.isStaying() || e instanceof GolemEntity g && stillFollowing(g))) {
                MISSED.remove(id);
                ServerPlayer p = server.getPlayerList().getPlayer(owner);
                if (p != null && away(e, p)) {
                    bring(e, p);
                }
            } else if (found == null) {
                int[] miss = MISSED.computeIfAbsent(id, k -> new int[2]);
                miss[1] = server.getTickCount() + RETRY;
                if (++miss[0] >= TRIES) {
                    MISSED.remove(id);
                    CubRegistry.get(server).remove(id); // it really isn't there
                    ESCORT.values().forEach(s -> s.remove(id));
                }
            }
            if (!forced) {
                level.setChunkForced(cp.x, cp.z, false);
            }
            return true;
        });
    }

    @Nullable
    static Entity find(MinecraftServer server, UUID id) {
        for (ServerLevel l : server.getAllLevels()) {
            Entity e = l.getEntity(id);
            if (e != null && !e.isRemoved()) {
                return e;
            }
        }
        return null;
    }

    /** Moves one companion to a clear spot beside its owner, across dimensions if it has to. */
    public static void bring(Mob e, ServerPlayer p) {
        ServerLevel to = p.serverLevel();
        e.stopRiding();
        e.getNavigation().stop();
        e.setTarget(null);
        if (e instanceof CubEntity cub) {
            cub.leaveBed();
        }
        if (e.level() instanceof ServerLevel from) {
            from.sendParticles(ParticleTypes.POOF, e.getX(), e.getY(0.5), e.getZ(), 6, 0.3, 0.3, 0.3, 0.02);
        }
        Vec3 at = spot(e, p);
        Entity there;
        if (e.level() == to) {
            e.teleportTo(at.x, at.y, at.z);
            there = e;
        } else {
            there = e.changeDimension(new DimensionTransition(to, at, Vec3.ZERO, p.getYRot(), 0f, DimensionTransition.DO_NOTHING));
        }
        if (there == null) {
            return; // another mod won't let it into this dimension
        }
        there.setDeltaMovement(Vec3.ZERO);
        there.resetFallDistance();
        there.setPortalCooldown(); // or a portal the owner stepped out of would take it straight back
        if (there instanceof LivingEntity l && !p.onGround()) {
            l.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 300, 0, false, false));
        }
        if (there instanceof CubEntity cub && cub.getOwnerUuid() != null) {
            CubRegistry.get(to.getServer()).put(cub.getUUID(), cub.getOwnerUuid(), to.dimension(), cub.blockPosition(), cub.isStaying());
        }
        if (there instanceof GolemEntity g) {
            GolemRegistry.get(to.getServer()).update(g);
            if (g.getOwnerUuid() != null) {
                ESCORT.computeIfAbsent(g.getOwnerUuid(), k -> new HashSet<>()).add(g.getUUID());
            }
        }
        to.sendParticles(ParticleTypes.POOF, at.x, at.y + 0.4, at.z, 6, 0.3, 0.3, 0.3, 0.02);
        to.playSound(null, at.x, at.y, at.z, SoundEvents.CHICKEN_EGG, SoundSource.NEUTRAL, 0.5f, 1.4f);
    }

    /** Somewhere dry, solid and roomy within a few blocks; the owner's own spot if there's nowhere. */
    private static Vec3 spot(Mob e, ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        double turn = e.getRandom().nextDouble() * Math.PI * 2;
        for (int i = 0; i < 24; i++) {
            double a = turn + i * 2.4, r = 1.8 + i * 0.12;
            BlockPos c = BlockPos.containing(p.getX() + Math.cos(a) * r, p.getY(), p.getZ() + Math.sin(a) * r);
            for (int dy : new int[]{0, 1, -1, 2, -2, -3}) {
                BlockPos q = c.above(dy);
                if (standable(e, level, q)) {
                    return Vec3.atBottomCenterOf(q);
                }
            }
        }
        // The owner is in the air: the first good ground below them.
        for (int i = 0; i < 12 && !p.onGround(); i++) {
            double a = turn + i * 2.4, r = i * 0.5;
            BlockPos c = BlockPos.containing(p.getX() + Math.cos(a) * r, p.getY(), p.getZ() + Math.sin(a) * r);
            for (int dy = 4; dy < 60; dy++) {
                BlockPos q = c.below(dy);
                if (standable(e, level, q)) {
                    return Vec3.atBottomCenterOf(q);
                }
                if (!level.getFluidState(q).isEmpty()) {
                    break;
                }
            }
        }
        return p.position();
    }

    private static boolean standable(Mob e, ServerLevel level, BlockPos q) {
        return level.isLoaded(q) && level.getBlockState(q.below()).isFaceSturdy(level, q.below(), Direction.UP) && level.getFluidState(q).isEmpty()
                && level.getFluidState(q.below()).isEmpty() && level.noCollision(e.getDimensions(e.getPose()).makeBoundingBox(Vec3.atBottomCenterOf(q)));
    }

    /** /golemgarage cubs: calls every cub, and searches the world for ones that got lost. */
    public static int call(ServerPlayer p) {
        MinecraftServer server = p.getServer();
        for (CubRegistry.Entry e : CubRegistry.get(server).of(p.getUUID())) {
            if (find(server, e.cub()) instanceof CubEntity cub && cub.isStaying()) {
                cub.setStaying(false); // called means called
                bring(cub, p);
            } else if (e.staying()) {
                CubRegistry.get(server).put(e.cub(), e.owner(), e.dimension(), e.pos(), false);
                CALLED.add(e.cub());
            }
        }
        lookAgain(server, p);
        boolean started = LostCubs.search(server, n -> {
            CubRegistry.get(server).setSearched();
            if (p.hasDisconnected()) {
                return;
            }
            lookAgain(server, p);
            int all = CubRegistry.get(server).of(p.getUUID()).size();
            p.sendSystemMessage((all == 0 ? Component.translatable("golemgarage.cubs.none")
                    : Component.translatable("golemgarage.cubs.found", all)).withStyle(all == 0 ? ChatFormatting.YELLOW : ChatFormatting.GREEN));
        });
        p.sendSystemMessage(Component.translatable(started ? "golemgarage.cubs.searching" : "golemgarage.cubs.busy").withStyle(ChatFormatting.GRAY));
        return 1;
    }
}
