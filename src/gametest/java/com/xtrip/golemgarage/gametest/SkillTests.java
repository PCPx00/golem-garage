package com.xtrip.golemgarage.gametest;

import com.xtrip.golemgarage.GolemGarage;
import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.entity.ModEntities;
import com.xtrip.golemgarage.entity.RigEntity;
import com.xtrip.golemgarage.entity.RigVariant;
import com.xtrip.golemgarage.golem.GolemJob;
import com.xtrip.golemgarage.golem.GolemRule;
import com.xtrip.golemgarage.golem.JobOrder;
import com.xtrip.golemgarage.golem.JobSkill;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.36: getting better at jobs, mastering them, and the seats of a rig. */
@GameTestHolder(GolemGarage.MOD_ID)
@PrefixGameTestTemplate(false)
public class SkillTests {
    private static GolemEntity golem(GameTestHelper h, String arms, BlockPos at) {
        return CombatTests.golem(h, arms, at, GolemRule.Action.WAIT);
    }

    @GameTest(template = "yard", timeoutTicks = 100, batch = "skill_levels")
    public static void jobsAreLearnedAndKept(GameTestHelper h) {
        GolemEntity g = golem(h, "golem_fists", new BlockPos(8, 2, 8));
        h.assertTrue(g.skill(GolemJob.FISH) == 0, "born knowing how to fish");
        g.learn(GolemJob.FISH, 39);
        h.assertTrue(g.skill(GolemJob.FISH) == 0, "too soon");
        g.learn(GolemJob.FISH, 1);
        h.assertTrue(g.skill(GolemJob.FISH) == 1 && g.skill(GolemJob.FARM) == 0, "fishing taught it farming, or nothing");
        g.learn(GolemJob.FISH, 5000);
        h.assertTrue(g.skill(GolemJob.FISH) == JobSkill.MASTER && g.jobPoints(GolemJob.FISH) == JobSkill.FULL && g.masteries() == 1 && !g.grandmaster(), "not a master");
        CompoundTag t = new CompoundTag();
        g.exportData(t);
        h.assertTrue(t.getInt("SkillsOwed") == 1 << JobSkill.JOBS.indexOf(GolemJob.FISH), "forgot to tell its owner later: " + t.getInt("SkillsOwed"));
        GolemEntity o = golem(h, "golem_fists", new BlockPos(5, 2, 5));
        o.importData(t);
        h.assertTrue(o.skill(GolemJob.FISH) == JobSkill.MASTER, "forgot how to fish when it was picked up");
        float before = (float) o.stats().vision;
        for (GolemJob j : JobSkill.JOBS) {
            o.learn(j, JobSkill.FULL);
        }
        h.assertTrue(o.grandmaster() && o.rank() == 4, "mastered everything and nobody noticed");
        h.assertTrue(o.stats().vision > before, "a master guard sees no further");
        h.succeed();
    }

    /** One swing of a skilled farmer takes the whole patch, and teaches it farming. */
    @GameTest(template = "yard", timeoutTicks = 400, batch = "skill_farm")
    public static void aSkilledFarmerReapsAllRound(GameTestHelper h) {
        BlockPos mid = new BlockPos(8, 2, 8);
        for (BlockPos p : BlockPos.betweenClosed(mid.offset(-1, 0, -1), mid.offset(1, 0, 1))) {
            h.setBlock(p.below(), Blocks.FARMLAND);
            h.setBlock(p, ((CropBlock) Blocks.WHEAT).getStateForAge(7));
        }
        GolemEntity g = golem(h, "grabber_claws", new BlockPos(8, 2, 5));
        g.learn(GolemJob.FARM, JobSkill.LEVELS[2]);
        g.takeJob(JobOrder.of(GolemJob.FARM));
        g.setLink(com.xtrip.golemgarage.item.GolemLinkerItem.Mode.POST, h.absolutePos(mid));
        h.succeedWhen(() -> {
            for (BlockPos p : BlockPos.betweenClosed(mid.offset(-1, 0, -1), mid.offset(1, 0, 1))) {
                h.assertTrue(h.getBlockState(p).is(Blocks.WHEAT) && h.getBlockState(p).getValue(CropBlock.AGE) < 7, "left a ripe one at " + p);
            }
            h.assertTrue(g.jobPoints(GolemJob.FARM) >= JobSkill.LEVELS[2] + 9, "learned nothing: " + g.jobPoints(GolemJob.FARM));
        });
    }

    @GameTest(template = "yard", timeoutTicks = 1400, batch = "skill_fish")
    public static void fishingTeachesFishing(GameTestHelper h) {
        for (BlockPos p : BlockPos.betweenClosed(new BlockPos(6, 0, 9), new BlockPos(10, 1, 12))) {
            h.setBlock(p, p.getY() == 0 || p.getX() == 6 || p.getX() == 10 || p.getZ() == 9 || p.getZ() == 12 ? Blocks.STONE : Blocks.WATER);
        }
        for (BlockPos p : BlockPos.betweenClosed(new BlockPos(7, 0, 10), new BlockPos(9, 1, 11))) {
            h.setBlock(p, Blocks.WATER);
        }
        GolemEntity g = golem(h, "golem_fists", new BlockPos(8, 2, 7));
        g.takeJob(JobOrder.of(GolemJob.FISH));
        g.setLink(com.xtrip.golemgarage.item.GolemLinkerItem.Mode.POST, h.absolutePos(new BlockPos(8, 2, 7)));
        h.succeedWhen(() -> h.assertTrue(g.jobPoints(GolemJob.FISH) >= JobSkill.CATCH && !g.isInventoryEmpty(), "caught nothing: " + g.readSyncedStatus()));
    }

    /** A guard's kills make it a better guard. */
    @GameTest(template = "yard", timeoutTicks = 600, batch = "skill_guard")
    public static void killsTeachGuarding(GameTestHelper h) {
        GolemEntity g = golem(h, "golem_fists", new BlockPos(8, 2, 8));
        g.takeJob(JobOrder.of(GolemJob.GUARD));
        g.setLink(com.xtrip.golemgarage.item.GolemLinkerItem.Mode.POST, h.absolutePos(new BlockPos(8, 2, 8)));
        var z = h.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(8, 2, 11));
        z.setHealth(4);
        h.succeedWhen(() -> h.assertTrue(!z.isAlive() && g.jobPoints(GolemJob.GUARD) >= JobSkill.KILL, "learned nothing: " + g.jobPoints(GolemJob.GUARD)));
    }

    /** People sit in the front seats, side by side and inside the car; golems ride behind. */
    @GameTest(template = "yard", timeoutTicks = 100, batch = "rig_seats")
    public static void everyoneHasASeat(GameTestHelper h) {
        for (RigVariant v : RigVariant.values()) {
            RigEntity r = h.spawn(ModEntities.RIG.get(), new BlockPos(8, 2, 8));
            r.setVariant(v);
            r.setYRot(0);
            Player a = h.makeMockPlayer(GameType.SURVIVAL), b = h.makeMockPlayer(GameType.SURVIVAL);
            GolemEntity g = golem(h, "golem_fists", new BlockPos(3, 2, 3));
            h.assertTrue(a.startRiding(r, true) && g.startRiding(r, true) && b.startRiding(r, true), "no room in the " + v);
            r.positionRider(a);
            r.positionRider(b);
            r.positionRider(g);
            Vec3 d = a.position().subtract(b.position()), back = g.position().subtract(a.position());
            h.assertTrue(r.getControllingPassenger() == a && Math.abs(d.x - RigVariant.SEAT_Z * 2 * RigEntity.SCALE) < 0.05 && Math.abs(d.z) < 0.01, "seats of the " + v + ": " + d);
            h.assertTrue(back.z < -0.8, "the golem sits in the front of the " + v + ": " + back);
            r.ejectPassengers();
            r.discard();
            g.discard();
        }
        h.succeed();
    }
}
