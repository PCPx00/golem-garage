package com.xtrip.golemgarage.gametest;

import com.xtrip.golemgarage.GolemGarage;
import com.xtrip.golemgarage.ModSounds;
import com.xtrip.golemgarage.block.ModBlocks;
import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.entity.ModEntities;
import com.xtrip.golemgarage.entity.RigEntity;
import com.xtrip.golemgarage.entity.RigVariant;
import com.xtrip.golemgarage.golem.GolemRule;
import com.xtrip.golemgarage.entity.Personality;
import com.xtrip.golemgarage.race.ArenaBellBlockEntity;
import com.xtrip.golemgarage.race.Race;
import com.xtrip.golemgarage.race.RaceBoardBlockEntity;
import com.xtrip.golemgarage.race.RaceContent;
import com.xtrip.golemgarage.rival.RivalCrew;
import com.xtrip.golemgarage.rival.RivalData;
import com.xtrip.golemgarage.rival.Rivals;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Rival garages, races, cups and voices. */
@GameTestHolder(GolemGarage.MOD_ID)
@PrefixGameTestTemplate(false)
public class RivalTests {
    private static ServerPlayer player(GameTestHelper h, Vec3 at) {
        // The game's own mock player is always in creative, so log one in ourselves.
        var server = h.getLevel().getServer();
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(
                new com.mojang.authlib.GameProfile(UUID.randomUUID(), "racer" + h.getLevel().random.nextInt(9999)), false);
        ServerPlayer p = new ServerPlayer(server, h.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, p, cookie);
        p.setGameMode(GameType.SURVIVAL);
        Vec3 v = h.absoluteVec(at);
        p.moveTo(v.x, v.y, v.z, 0, 0);
        return p;
    }

    private static void leave(GameTestHelper h, ServerPlayer p) {
        p.stopRiding();
        h.getLevel().getServer().getPlayerList().remove(p);
    }

    /** What a crew thinks of you is kept, stays in range, and survives a save. */
    @GameTest(template = "yard", batch = "rival1")
    public static void crewsRemember(GameTestHelper h) {
        var server = h.getLevel().getServer();
        RivalData d = RivalData.get(server);
        UUID who = UUID.randomUUID();
        h.assertTrue(d.rep(who, RivalCrew.RATS) == 0, "strangers should start at 0");
        d.change(who, RivalCrew.RATS, 30);
        d.change(who, RivalCrew.SAINTS, -500);
        h.assertTrue(d.rep(who, RivalCrew.RATS) == 30 && d.rep(who, RivalCrew.SAINTS) == -100, "reputation not kept in range");
        CompoundTag t = d.save(new CompoundTag(), server.registryAccess());
        h.assertTrue(t.getIntArray(who.toString())[RivalCrew.RATS.ordinal()] == 30, "not saved");
        h.succeed();
    }

    /** Visitors carry their colours, can't be owned or listed, drop nothing when beaten, and leave when their time is up. */
    @GameTest(template = "yard", timeoutTicks = 200, batch = "rival2")
    public static void visitorsComeAndGo(GameTestHelper h) {
        GolemEntity a = Rivals.member(h.getLevel(), RivalCrew.SAINTS, h.absoluteVec(new Vec3(5, 2, 5)), true, 60);
        GolemEntity b = Rivals.member(h.getLevel(), RivalCrew.RATS, h.absoluteVec(new Vec3(12, 2, 12)), false, 6000);
        RigEntity r = Rivals.rig(h.getLevel(), RivalCrew.SAINTS, h.absoluteVec(new Vec3(5, 2, 11)), 0, RigVariant.WAR_RIG, 60);
        h.assertTrue("chrome".equals(a.getFinish()) && Rivals.crewOf(a) == RivalCrew.SAINTS, "wrong colours: " + a.getFinish());
        h.runAfterDelay(10, () -> {
            h.assertTrue(a.isAlive() && r.isAlive(), "left early");
            b.breakDown();
            h.assertTrue(b.isRemoved(), "a beaten visitor stayed as a wreck");
        });
        h.runAfterDelay(110, () -> {
            h.assertTrue(a.isRemoved() && r.isRemoved(), "still here after their time was up");
            h.assertTrue(h.getEntities(net.minecraft.world.entity.EntityType.ITEM).isEmpty(), "visitors dropped items");
            h.succeed();
        });
    }

    /** Hitting one of a crew costs you and turns them all. */
    @GameTest(template = "yard", timeoutTicks = 100, batch = "rival3")
    public static void hittingAVisitorStartsAFight(GameTestHelper h) {
        ServerPlayer p = player(h, new Vec3(8.5, 2, 3.5));
        GolemEntity a = Rivals.member(h.getLevel(), RivalCrew.VULTURES, h.absoluteVec(new Vec3(8.5, 2, 7.5)), true, 6000);
        GolemEntity b = Rivals.member(h.getLevel(), RivalCrew.VULTURES, h.absoluteVec(new Vec3(11, 2, 9)), false, 6000);
        h.runAfterDelay(5, () -> {
            a.hurt(h.getLevel().damageSources().playerAttack(p), 4);
            int rep = RivalData.get(h.getLevel().getServer()).rep(p.getUUID(), RivalCrew.VULTURES);
            boolean rogue = a.isRogue() && b.isRogue();
            RivalData.get(h.getLevel().getServer()).change(p.getUUID(), RivalCrew.VULTURES, -rep);
            leave(h, p);
            a.discard();
            b.discard();
            h.assertTrue(rep == -20, "reputation is " + rep);
            h.assertTrue(rogue, "the crew didn't turn");
            h.succeed();
        });
    }

    /** One rival and one player on a small track: the rival drives it all, the player who skips flags doesn't finish. */
    @GameTest(template = "yard", timeoutTicks = 1500, batch = "race")
    public static void rivalsDriveTheTrack(GameTestHelper h) {
        ServerPlayer p = player(h, new Vec3(8.5, 2, 2.5));
        RigEntity mine = h.spawn(ModEntities.RIG.get(), new BlockPos(3, 2, 8));
        mine.setFuel(RigEntity.MAX_FUEL);
        p.startRiding(mine, true);
        BlockPos board = new BlockPos(8, 2, 15);
        h.setBlock(board, RaceContent.BOARD.get());
        RaceBoardBlockEntity b = h.getBlockEntity(board);
        for (BlockPos f : List.of(new BlockPos(2, 2, 2), new BlockPos(14, 2, 2), new BlockPos(14, 2, 14))) {
            h.setBlock(f, RaceContent.FLAG.get());
            b.addFlag(h.absolutePos(f));
        }
        h.assertTrue(b.flags().size() == 3, "flags: " + b.flags().size());
        p.getInventory().add(new ItemStack(Items.EMERALD, 10));
        b.press(p, RaceBoardBlockEntity.RIVALS, -1);
        for (int i = 0; i < 7; i++) {
            b.press(p, RaceBoardBlockEntity.LAPS, 1);
        }
        b.press(p, RaceBoardBlockEntity.START, 0);
        h.assertTrue(Race.running(p), "the race didn't start");
        h.assertTrue(p.getInventory().countItem(Items.EMERALD) == 6, "stake not taken");
        java.util.function.Supplier<RigEntity> rival = () -> h.getLevel().getEntitiesOfClass(RigEntity.class,
                new net.minecraft.world.phys.AABB(h.absolutePos(board)).inflate(40), Rivals::isVisitor).stream().findFirst().orElse(null);
        double[] drove = new double[1];
        Vec3[] last = new Vec3[1];
        for (int t = 120; t < 180; t++) {
            h.runAfterDelay(t, () -> {
                RigEntity r = rival.get();
                h.assertTrue(r != null && Race.racing(r), "no rival on the track");
                drove[0] += last[0] == null ? 0 : r.position().subtract(last[0]).horizontalDistance();
                last[0] = r.position();
            });
        }
        // Nobody within sight: the rival's rig goes, but it's still in the race and turns up again when the player does.
        h.runAfterDelay(181, () -> mine.teleportTo(mine.getX(), mine.getY() + 90, mine.getZ()));
        h.runAfterDelay(183, () -> {
            h.assertTrue(drove[0] > 15, "the rival only drove " + drove[0] + " blocks in 3 seconds");
            h.assertTrue(rival.get() == null, "the rival is still there with nobody to see it");
        });
        // The player drives round by teleport: every flag in order, nine laps.
        Vec3[] gates = {new Vec3(2.5, 2, 2.5), new Vec3(14.5, 2, 2.5), new Vec3(14.5, 2, 14.5)};
        for (int i = 0; i < 27; i++) {
            int n = i;
            h.runAfterDelay(200 + i * 8, () -> {
                Vec3 v = h.absoluteVec(gates[n % 3]);
                mine.teleportTo(v.x, v.y, v.z);
            });
        }
        h.runAfterDelay(250, () -> h.assertTrue(rival.get() != null, "the rival never came back"));
        h.runAfterDelay(440, () -> {
            boolean still = Race.running(p);
            int best = b.best();
            leave(h, p);
            System.out.println("RACE rival drove " + drove[0]);
            h.assertTrue(!still, "the player drove every flag and is still racing");
            h.assertTrue(best > 250 && best < 440, "time was " + best);
            h.succeed();
        });
    }

    /** One golem and an empty arena: rivals fill the draw, a champion comes out, points are kept, a winning bet pays. */
    @GameTest(template = "yard", timeoutTicks = 9000, batch = "cup")
    public static void aCupRunsToTheEnd(GameTestHelper h) {
        BlockPos bell = new BlockPos(8, 2, 8);
        h.setBlock(bell, ModBlocks.ARENA_BELL.get());
        GolemEntity g = CombatTests.golem(h, "hammer_arms", new BlockPos(6, 2, 6), GolemRule.Action.WAIT);
        ServerPlayer p = player(h, new Vec3(8.5, 2, 1.5));
        p.setInvulnerable(true);
        ArenaBellBlockEntity b = h.getBlockEntity(bell);
        p.getInventory().add(new ItemStack(Items.EMERALD, 20));
        b.press(p, ArenaBellBlockEntity.CUP, 0);
        h.assertTrue(b.phase() == ArenaBellBlockEntity.BETTING && b.entrants().size() == 4, "entrants: " + b.entrants().size());
        for (int i = 0; i < 4; i++) {
            b.press(p, ArenaBellBlockEntity.BET, i); // one on each, so one must win
        }
        h.assertTrue(p.getInventory().countItem(Items.EMERALD) == 4, "bets not taken");
        b.press(p, ArenaBellBlockEntity.BEGIN, 0);
        h.succeedWhen(() -> {
            h.assertTrue(b.phase() == ArenaBellBlockEntity.IDLE, "the cup is still going, phase " + b.phase());
            int points = b.table().getAllKeys().stream().mapToInt(b.table()::getInt).sum();
            int emeralds = p.getInventory().countItem(Items.EMERALD);
            leave(h, p);
            h.setBlock(bell, net.minecraft.world.level.block.Blocks.AIR);
            Rivals.near(h.getLevel(), h.absolutePos(bell)).forEach(GolemEntity::discard);
            h.assertTrue(points == 6, "three wins and a cup should be 6 points, not " + points);
            h.assertTrue(emeralds > 4, "no bet paid");
            h.assertTrue(g.isAlive() && !g.isBroken(), "the player's golem was wrecked: " + g.isAlive() + g.isBroken() + g.getHealth() + g.getRemovalReason() + g.getLastDamageSource());
        });
    }

    /** Every voice and tape is a registered sound, and no two personalities share a voice. */
    @GameTest(template = "yard", batch = "sound")
    public static void voicesAndTapesExist(GameTestHelper h) {
        Set<Object> seen = new HashSet<>();
        for (Personality p : Personality.values()) {
            h.assertTrue(seen.add(ModSounds.voice(p)), p + " shares a voice");
        }
        var songs = h.getLevel().registryAccess().registryOrThrow(Registries.JUKEBOX_SONG).holders()
                .filter(s -> s.key().location().getNamespace().equals(GolemGarage.MOD_ID)).toList();
        h.assertTrue(songs.size() == 4, "tapes: " + songs.size());
        songs.forEach(s -> h.assertTrue(BuiltInRegistries.SOUND_EVENT.containsKey(s.value().soundEvent().value().getLocation()),
                s.key().location() + " has no sound"));
        h.succeed();
    }
}
