package com.xtrip.golemgarage.rival;

import com.xtrip.golemgarage.Config;
import com.xtrip.golemgarage.GolemGarage;
import com.xtrip.golemgarage.advancement.ModTriggers;
import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.entity.ModEntities;
import com.xtrip.golemgarage.entity.RigEntity;
import com.xtrip.golemgarage.entity.RigVariant;
import com.xtrip.golemgarage.golem.GolemData;
import com.xtrip.golemgarage.golem.GolemMaterials;
import com.xtrip.golemgarage.golem.GolemRegistry;
import com.xtrip.golemgarage.golem.GolemRule;
import com.xtrip.golemgarage.race.Race;
import com.xtrip.golemgarage.race.Raceway;
import com.xtrip.golemgarage.world.Arena;
import com.xtrip.golemgarage.world.Raids;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Rival garages. Now and then in the morning one of them drives up and parks nearby for a few minutes: you can trade,
 * race them, duel their champion, or pick a fight. They remember. Crews that respect you send help when raiders come;
 * crews you've crossed come as the raiders.
 */
@EventBusSubscriber(modid = GolemGarage.MOD_ID)
public final class Rivals {
    /** Marks golems and rigs that belong to a visiting crew. They leave on their own. */
    public static final String VISITOR = "golemgarage_visitor", BOSS = "golemgarage_crew_boss";
    public static final int STAY = 20 * 60 * 6, STAKE = 8;
    public static final int TRADE = 0, RACE = 1, DUEL = 2, INSULT = 3, RACEWAY = 4;
    private static long lastDay = -1;

    private Rivals() {
    }

    public static void reset() {
        lastDay = -1;
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        long day = level.getDayTime() % 24000;
        boolean morning = Raids.passed(lastDay, day, 1200);
        lastDay = day;
        if (!morning || !Config.get(Config.RIVALS::get, true)) {
            return;
        }
        for (ServerPlayer p : level.players()) {
            if (!p.isSpectator() && GolemRegistry.get(level.getServer()).forOwner(p.getUUID()).size() >= 2 && Raceway.morning(p)) {
                continue;
            }
            if (!p.isSpectator() && level.random.nextInt(4) == 0 && GolemRegistry.get(level.getServer()).forOwner(p.getUUID()).size() >= 2) {
                visit(p, RivalCrew.of(level.random.nextInt(3)));
            }
        }
    }

    // =================================================================== who they are
    public static boolean isVisitor(net.minecraft.world.entity.Entity e) {
        return e.getTags().contains(VISITOR);
    }

    public static RivalCrew crewOf(net.minecraft.world.entity.Entity e) {
        return RivalCrew.of(e.getPersistentData().getInt("GGCrew"));
    }

    /** One of a crew's golems, in its colours, leaving by itself after a while. */
    @Nullable
    public static GolemEntity member(ServerLevel level, RivalCrew crew, Vec3 at, boolean boss, int stay) {
        GolemEntity g = ModEntities.GOLEM.get().create(level);
        if (g == null) {
            return null;
        }
        CompoundTag tag = GolemData.preset(GolemMaterials.get(crew.material), boss ? "visor_head" : "sentry_head", "plated_chest",
                crew.arms, crew.legs, "redstone_core");
        tag.put("Rules", GolemRule.toTag(List.of(new GolemRule(GolemRule.Trigger.HOSTILE_WITHIN, 12, GolemRule.Action.ATTACK_HOSTILE),
                new GolemRule(GolemRule.Trigger.ALWAYS, 0, GolemRule.Action.WAIT))).get("Rules"));
        tag.putInt("Paint", crew.paint);
        tag.putString("Finish", crew.finish);
        tag.putUUID("Owner", crew.uuid());
        tag.putInt("Xp", boss ? 750 : 150);
        tag.putInt("XpCombat", boss ? 750 : 150);
        g.addTag(VISITOR);
        g.importData(tag);
        g.getPersistentData().putInt("GGCrew", crew.ordinal());
        g.getPersistentData().putLong("GGLeave", level.getGameTime() + stay);
        if (boss) {
            g.addTag(BOSS);
            g.setCustomName(crew.boss());
            g.setCustomNameVisible(true);
        } else {
            g.setCustomName(crew.title());
        }
        g.moveTo(at.x, at.y, at.z, level.random.nextFloat() * 360, 0);
        level.addFreshEntity(g);
        return g;
    }

    /** One of a crew's rigs. */
    @Nullable
    public static RigEntity rig(ServerLevel level, RivalCrew crew, Vec3 at, float yaw, RigVariant v, int stay) {
        RigEntity r = ModEntities.RIG.get().create(level);
        if (r == null) {
            return null;
        }
        r.moveTo(at.x, at.y, at.z, yaw, 0);
        r.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)), MobSpawnType.EVENT, null);
        r.setVariant(v);
        r.setFinish(crew.finish);
        r.setFuel(RigEntity.MAX_FUEL);
        r.setOwner(crew.uuid());
        r.addTag(VISITOR);
        r.getPersistentData().putInt("GGCrew", crew.ordinal());
        r.getPersistentData().putLong("GGLeave", level.getGameTime() + stay);
        r.getPersistentData().putBoolean("GGParked", true);
        level.addFreshEntity(r);
        return r;
    }

    /** Visitors drive off when their time is up. Returns true if this one has gone. */
    public static boolean leaving(net.minecraft.world.entity.Entity e) {
        if (!(e.level() instanceof ServerLevel level) || e.tickCount % 20 != 0 || !isVisitor(e)
                || level.getGameTime() < e.getPersistentData().getLong("GGLeave") || Race.racing(e) || e instanceof GolemEntity g && Arena.inDuel(g)) {
            return false;
        }
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, e.getX(), e.getY() + 0.8, e.getZ(), 14, 0.8, 0.6, 0.8, 0.03);
        e.discard();
        return true;
    }

    // =================================================================== visits
    /** A crew drives up to a player. Returns false if there's nowhere to park. */
    public static boolean visit(ServerPlayer p, RivalCrew crew) {
        ServerLevel level = p.serverLevel();
        BlockPos at = null;
        for (int i = 0; i < 24 && at == null; i++) {
            double a = level.random.nextDouble() * Math.PI * 2, d = 14 + level.random.nextInt(10);
            BlockPos q = p.blockPosition().offset((int) (Math.cos(a) * d), 0, (int) (Math.sin(a) * d));
            q = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, q);
            if (Math.abs(q.getY() - p.getY()) < 8 && level.getFluidState(q.below()).isEmpty() && level.getBlockState(q.below()).isSolid()
                    && level.noCollision(ModEntities.RIG.get().getDimensions().makeBoundingBox(Vec3.atBottomCenterOf(q)).inflate(1, 0, 1))) {
                at = q;
            }
        }
        if (at == null) {
            return false;
        }
        Vec3 c = Vec3.atBottomCenterOf(at);
        rig(level, crew, c, level.random.nextFloat() * 360, RigVariant.of(crew.ordinal() == 1 ? 2 : crew.ordinal() == 2 ? 1 : 0), STAY);
        Vec3 toward = p.position().subtract(c).multiply(1, 0, 1).normalize();
        Vec3 side = new Vec3(-toward.z, 0, toward.x);
        member(level, crew, c.add(toward.scale(3.2)), true, STAY);
        member(level, crew, c.add(toward.scale(2.4)).add(side.scale(2.6)), false, STAY);
        member(level, crew, c.add(toward.scale(2.4)).add(side.scale(-2.6)), false, STAY);
        level.playSound(null, at, com.xtrip.golemgarage.ModSounds.RIG_HORN.get(), SoundSource.NEUTRAL, 2f, 0.8f);
        int rep = RivalData.get(level.getServer()).rep(p.getUUID(), crew);
        p.sendSystemMessage(Component.translatable(rep <= RivalData.FOE ? "golemgarage.rival.arrive.foe" : rep >= RivalData.FRIEND
                ? "golemgarage.rival.arrive.friend" : "golemgarage.rival.arrive", crew.title(), Raids.dir(p.blockPosition(), at))
                .withStyle(ChatFormatting.GOLD));
        return true;
    }

    /** Talking to the one in charge. */
    public static void talk(ServerPlayer p, GolemEntity boss) {
        RivalCrew crew = crewOf(boss);
        PacketDistributor.sendToPlayer(p, new RivalPayloads.Open(boss.getId(), crew.ordinal(), RivalData.get(p.getServer()).rep(p.getUUID(), crew)));
        ModTriggers.award(p, "rival_met");
    }

    static void choose(ServerPlayer p, int entity, int action) {
        if (!(p.level().getEntity(entity) instanceof GolemEntity boss) || !boss.getTags().contains(BOSS) || boss.isRogue() || boss.distanceTo(p) > 10) {
            return;
        }
        ServerLevel level = p.serverLevel();
        RivalCrew crew = crewOf(boss);
        switch (action) {
            case TRADE -> new RivalMerchant(p, crew).open();
            case RACE -> challengeRace(level, p, crew, boss);
            case RACEWAY -> Raceway.go(List.of(p), crew);
            case DUEL -> challengeDuel(level, p, crew, boss);
            case INSULT -> {
                say(p, crew, "golemgarage.rival.insulted");
                RivalData.get(level.getServer()).change(p.getUUID(), crew, -30);
                turn(level, boss);
            }
            default -> {
            }
        }
    }

    private static void say(ServerPlayer p, RivalCrew crew, String key, Object... args) {
        p.sendSystemMessage(Component.literal("<").append(crew.boss()).append("> ").append(Component.translatable(key, args)));
    }

    static boolean pay(Player p, int emeralds) {
        if (p.getAbilities().instabuild) {
            return true;
        }
        if (p.getInventory().countItem(Items.EMERALD) < emeralds) {
            return false;
        }
        p.getInventory().clearOrCountMatchingItems(s -> s.is(Items.EMERALD), emeralds, p.inventoryMenu.getCraftSlots());
        return true;
    }

    static void give(Player p, ItemStack s) {
        if (!p.getInventory().add(s)) {
            p.drop(s, false);
        }
    }

    private static void challengeDuel(ServerLevel level, ServerPlayer p, RivalCrew crew, GolemEntity boss) {
        GolemEntity mine = level.getEntitiesOfClass(GolemEntity.class, p.getBoundingBox().inflate(12), g -> p.getUUID().equals(g.getOwnerUuid())
                && g.isAlive() && !g.isBroken() && !g.isPassenger() && !Arena.inDuel(g)).stream()
                .min(java.util.Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
        if (mine == null) {
            say(p, crew, "golemgarage.rival.no_golem");
            return;
        }
        if (Arena.inDuel(boss)) {
            return;
        }
        if (!pay(p, STAKE)) {
            say(p, crew, "golemgarage.rival.no_stake", STAKE);
            return;
        }
        say(p, crew, "golemgarage.rival.duel_on");
        boss.setHealth(boss.getMaxHealth());
        Arena.duel(level, mine, boss, boss.blockPosition(), winner -> {
            boolean won = winner == mine;
            if (winner == null) {
                give(p, new ItemStack(Items.EMERALD, STAKE));
                say(p, crew, "golemgarage.rival.draw");
            } else {
                settle(p, crew, won, won ? 8 : 4);
            }
            boss.setHealth(boss.getMaxHealth());
        });
    }

    /** Winner takes the pot. They respect you a little more either way, for turning up. */
    static void settle(ServerPlayer p, RivalCrew crew, boolean won, int respect) {
        if (won) {
            give(p, new ItemStack(Items.EMERALD, STAKE * 2));
            ModTriggers.award(p, "rival_beaten");
        }
        say(p, crew, won ? "golemgarage.rival.you_won" : "golemgarage.rival.you_lost", STAKE * 2);
        int rep = RivalData.get(p.getServer()).change(p.getUUID(), crew, respect);
        if (rep >= RivalData.FRIEND && rep - respect < RivalData.FRIEND) {
            p.sendSystemMessage(Component.translatable("golemgarage.rival.now_friends", crew.title()).withStyle(ChatFormatting.GREEN));
            ModTriggers.award(p, "rival_friend");
        }
    }

    private static void challengeRace(ServerLevel level, ServerPlayer p, RivalCrew crew, GolemEntity boss) {
        RigEntity mine = level.getEntitiesOfClass(RigEntity.class, p.getBoundingBox().inflate(16), r -> r.mayManage(p) && !isVisitor(r) && !r.isRogue()
                && r.getFuel() > 1000).stream().min(java.util.Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
        if (mine == null) {
            say(p, crew, "golemgarage.rival.no_rig");
            return;
        }
        if (Race.running(p)) {
            return;
        }
        List<BlockPos> track = Race.loop(level, mine.blockPosition(), mine.getYRot(), 48, 7);
        if (track.size() < 4) {
            say(p, crew, "golemgarage.rival.no_track");
            return;
        }
        if (!pay(p, STAKE)) {
            say(p, crew, "golemgarage.rival.no_stake", STAKE);
            return;
        }
        if (!mine.hasPassenger(p)) {
            p.startRiding(mine, true);
        }
        say(p, crew, "golemgarage.rival.race_on");
        Race.start(level, track, 1, List.of(p), List.of(crew), mine.position(), (who, place, time) -> settle(p, crew, place == 1, place == 1 ? 10 : 5));
    }

    /** The whole visiting crew turns on you. */
    static void turn(ServerLevel level, GolemEntity boss) {
        RivalCrew crew = crewOf(boss);
        for (GolemEntity g : level.getEntitiesOfClass(GolemEntity.class, boss.getBoundingBox().inflate(32), e -> isVisitor(e) && crewOf(e) == crew)) {
            g.removeTag(VISITOR);
            g.removeTag(BOSS);
            g.addTag("golemgarage_rogue");
            g.refresh();
        }
    }

    /** Hitting a visitor, yourself or through your golems, is as good as an insult. */
    public static void struck(GolemEntity victim, @Nullable Player by) {
        if (!(by instanceof ServerPlayer p) || !isVisitor(victim) || victim.isRogue() || p.isCreative() || Arena.inDuel(victim) || Arena.justFought(victim)) {
            return;
        }
        RivalCrew crew = crewOf(victim);
        RivalData.get(p.getServer()).change(p.getUUID(), crew, -20);
        say(p, crew, "golemgarage.rival.attacked");
        turn(p.serverLevel(), victim);
    }

    // =================================================================== raids
    /** The crew behind a raid on this player: one that hates them, or nobody in particular. */
    @Nullable
    public static RivalCrew raider(ServerPlayer p) {
        RivalData d = RivalData.get(p.getServer());
        List<RivalCrew> foes = java.util.Arrays.stream(RivalCrew.values()).filter(c -> d.rep(p.getUUID(), c) <= RivalData.FOE).toList();
        return foes.isEmpty() ? null : foes.get(p.getRandom().nextInt(foes.size()));
    }

    /** Friendly crews send two golems each to a raid. */
    public static void sendHelp(ServerPlayer p) {
        RivalData d = RivalData.get(p.getServer());
        ServerLevel level = p.serverLevel();
        for (RivalCrew c : RivalCrew.values()) {
            if (d.rep(p.getUUID(), c) < RivalData.FRIEND) {
                continue;
            }
            for (int i = 0; i < 2; i++) {
                double a = level.random.nextDouble() * Math.PI * 2;
                BlockPos q = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.blockPosition().offset((int) (Math.cos(a) * 6), 0, (int) (Math.sin(a) * 6)));
                member(level, c, Vec3.atBottomCenterOf(q), false, 20 * 60 * 5);
            }
            p.sendSystemMessage(Component.translatable("golemgarage.rival.help", c.title()).withStyle(ChatFormatting.GREEN));
        }
    }

    /** The visitors near a place, for tests and commands. */
    public static List<GolemEntity> near(Level level, BlockPos pos) {
        return level.getEntitiesOfClass(GolemEntity.class, new AABB(pos).inflate(40), Rivals::isVisitor);
    }
}
