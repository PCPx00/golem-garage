package com.xtrip.golemgarage.gametest;

import com.xtrip.golemgarage.Config;
import com.xtrip.golemgarage.GolemGarage;
import com.xtrip.golemgarage.block.GarageControllerBlock;
import com.xtrip.golemgarage.block.GarageRadioBlock;
import com.xtrip.golemgarage.block.GarageStyle;
import com.xtrip.golemgarage.block.ModBlocks;
import com.xtrip.golemgarage.block.entity.CarLift;
import com.xtrip.golemgarage.block.entity.FabricatorBlockEntity;
import com.xtrip.golemgarage.block.entity.GarageControllerBlockEntity;
import com.xtrip.golemgarage.block.entity.GarageRadioBlockEntity;
import com.xtrip.golemgarage.entity.CarEngine;
import com.xtrip.golemgarage.entity.CarWheels;
import com.xtrip.golemgarage.entity.CubEntity;
import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.entity.ModEntities;
import com.xtrip.golemgarage.entity.RigEntity;
import com.xtrip.golemgarage.entity.RigVariant;
import com.xtrip.golemgarage.golem.GolemData;
import com.xtrip.golemgarage.golem.GolemJob;
import com.xtrip.golemgarage.golem.GolemMaterials;
import com.xtrip.golemgarage.golem.GolemRule;
import com.xtrip.golemgarage.golem.JobOrder;
import com.xtrip.golemgarage.golem.JobSwitch;
import com.xtrip.golemgarage.golem.PartInstance;
import com.xtrip.golemgarage.golem.PartShapes;
import com.xtrip.golemgarage.golem.PartSlot;
import com.xtrip.golemgarage.item.GolemItem;
import com.xtrip.golemgarage.item.GolemLinkerItem;
import com.xtrip.golemgarage.item.ModItems;
import com.xtrip.golemgarage.race.RacewayTrack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;

/** 0.35: jobs that stay put, the repair bay, the car lift, the Fabricator, cubs that stay, the radio and the Raceway. */
@GameTestHolder(GolemGarage.MOD_ID)
@PrefixGameTestTemplate(false)
public class WorkshopTests {
    private static GarageControllerBlockEntity garage(GameTestHelper h) {
        BlockPos at = new BlockPos(8, 2, 3);
        h.setBlock(at, ModBlocks.GARAGE_CONTROLLER.get().defaultBlockState().setValue(GarageControllerBlock.FACING, Direction.SOUTH));
        GarageControllerBlockEntity g = h.getBlockEntity(at);
        g.setStyle(GarageStyle.BARN);
        g.setPlan(5, 5, 4, false);
        Player p = h.makeMockPlayer(GameType.CREATIVE);
        p.getAbilities().instabuild = true;
        String err = g.autoBuild(p);
        h.assertTrue(err == null, "auto build said " + err);
        return g;
    }

    private static ItemStack broken(String material) {
        CompoundTag tag = GolemData.preset(GolemMaterials.get(material), "visor_head", "plated_chest", "golem_fists", "stub_legs", "redstone_core");
        Map<PartSlot, PartInstance> parts = GolemData.readParts(tag);
        parts.get(PartSlot.HEAD).wear(1_000_000);
        parts.get(PartSlot.ARMS).wear(1_000_000);
        tag.put("Parts", GolemData.writeParts(parts));
        tag.putBoolean("Broken", true);
        return GolemItem.stackFromTag(tag);
    }

    // =================================================================== jobs
    /** Changing the steps of a job must never change the job: it used to end up following its owner. */
    @GameTest(template = "yard", timeoutTicks = 200, batch = "job_adjust")
    public static void changingStepsKeepsTheJob(GameTestHelper h) {
        GolemEntity g = CombatTests.golem(h, "scythe_arms", new BlockPos(5, 2, 5), GolemRule.Action.WAIT);
        g.takeJob(JobOrder.of(GolemJob.FARM));
        List<GolemRule> plain = g.plainJobRules();
        h.assertTrue(plain.stream().noneMatch(r -> r.action() == GolemRule.Action.FOLLOW_OWNER), "a farmer that follows");
        List<GolemRule> mine = new java.util.ArrayList<>(plain);
        mine.add(0, new GolemRule(GolemRule.Trigger.THUNDER, 0, GolemRule.Action.GO_TO_POST));
        g.adjustRules(mine);
        h.assertTrue(g.jobOrder().job() == GolemJob.FARM && g.ownRules() && g.workRules().equals(mine), "job " + g.jobOrder() + ", rules " + g.workRules());
        CompoundTag tag = new CompoundTag();
        g.exportData(tag);
        g.importData(tag);
        h.assertTrue(g.jobOrder().job() == GolemJob.FARM && g.ownRules() && g.workRules().equals(mine), "lost when saved: " + g.jobOrder() + " " + g.ownRules());
        g.takeJob(JobOrder.of(GolemJob.FARM));
        h.assertTrue(!g.ownRules() && g.workRules().equals(plain), "couldn't go back to normal");
        for (GolemJob j : GolemJob.PICKS) {
            JobOrder o = JobOrder.of(j);
            for (JobSwitch s : j.extras) {
                o = o.flip(s).flip(s);
                h.assertTrue(JobOrder.unpack(o.pack()).equals(o) && o.rules(true, true, true, true).size() <= GolemRule.MAX_RULES, j + " with " + s);
            }
        }
        h.succeed();
    }

    @GameTest(template = "yard", timeoutTicks = 100, batch = "linker")
    public static void oneLinkCanBeCleared(GameTestHelper h) {
        GolemEntity g = CombatTests.golem(h, "golem_fists", new BlockPos(5, 2, 5), GolemRule.Action.WAIT);
        g.setLink(GolemLinkerItem.Mode.CHEST_A, h.absolutePos(new BlockPos(1, 2, 1)));
        g.setLink(GolemLinkerItem.Mode.CHEST_B, h.absolutePos(new BlockPos(2, 2, 1)));
        g.setLink(GolemLinkerItem.Mode.CHEST_A, null);
        h.assertTrue(g.readSyncedLink(GolemLinkerItem.Mode.CHEST_A) == null && g.readSyncedLink(GolemLinkerItem.Mode.CHEST_B) != null, "cleared the wrong link");
        ItemStack s = new ItemStack(ModItems.GOLEM_LINKER.get());
        GolemLinkerItem.setMode(s, GolemLinkerItem.Mode.GARAGE);
        h.assertTrue(GolemLinkerItem.mode(s) == GolemLinkerItem.Mode.GARAGE, "mode not set");
        h.succeed();
    }

    // =================================================================== the garage
    /** Grass coming up inside, a chest by the wall, a grass block floor: none of that is a reason to stop being a Garage. */
    @GameTest(template = "yard", timeoutTicks = 700, batch = "garage_grass")
    public static void grassDoesntRuinTheGarage(GameTestHelper h) {
        GarageControllerBlockEntity g = garage(h);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(g.isFormed(), "not finished")).thenExecute(() -> {
            for (int x = 6; x <= 10; x++) {
                h.setBlock(new BlockPos(x, 1, 6), Blocks.GRASS_BLOCK);
                h.setBlock(new BlockPos(x, 2, 6), x % 2 == 0 ? Blocks.SHORT_GRASS : Blocks.DANDELION);
            }
            h.setBlock(new BlockPos(7, 1, 5), Blocks.DIRT_PATH);
            h.setBlock(new BlockPos(6, 2, 8), Blocks.CHEST);
            h.setBlock(new BlockPos(10, 2, 8), Blocks.CRAFTING_TABLE);
            h.setBlock(new BlockPos(9, 2, 8), Blocks.RED_CARPET);
        }).thenExecuteFor(100, () -> h.assertTrue(g.isFormed(), "the garage fell apart")).thenExecute(() -> {
            h.assertBlockPresent(Blocks.AIR, new BlockPos(8, 2, 6));
            h.assertBlockPresent(Blocks.CHEST, new BlockPos(6, 2, 8));
        }).thenSucceed();
    }

    /** Two broken golems in line, paid for from a chest nearby and then with scrap: fixed one after the other. */
    @GameTest(template = "yard", timeoutTicks = 1600, batch = "garage_queue")
    public static void queuedGolemsAreFixedInTurn(GameTestHelper h) {
        int was = Config.REPAIR_SECONDS.get();
        Config.REPAIR_SECONDS.set(5);
        GarageControllerBlockEntity g = garage(h);
        BlockPos chest = new BlockPos(3, 2, 3);
        h.setBlock(chest, Blocks.CHEST);
        ((ChestBlockEntity) h.getBlockEntity(chest)).setItem(4, new ItemStack(Items.IRON_INGOT, 2));
        h.startSequence().thenWaitUntil(() -> h.assertTrue(g.isFormed(), "not finished")).thenExecute(() -> {
            h.assertTrue(g.queue().add(broken("iron")) && g.queue().add(broken("gold")), "no room in line");
        }).thenWaitUntil(() -> h.assertTrue(g.isBusy(), "nothing started")).thenExecute(() -> {
            h.assertTrue(((ChestBlockEntity) h.getBlockEntity(chest)).getItem(4).isEmpty(), "the chest wasn't used");
            h.assertTrue(!g.queue().golems.getItem(1).isEmpty() && g.queue().golems.getItem(0).isEmpty(), "both went up at once");
        }).thenWaitUntil(() -> h.assertTrue(!g.isBusy() && !g.queue().waiting().isEmpty(), "should be waiting for gold")).thenExecute(() ->
                g.queue().supplies.setItem(0, new ItemStack(ModItems.SCRAP.get(), 7))
        ).thenWaitUntil(() -> {
            List<GolemEntity> out = h.getLevel().getEntitiesOfClass(GolemEntity.class, h.getBounds());
            h.assertTrue(out.size() == 2 && out.stream().noneMatch(GolemEntity::isBroken), "golems out: " + out.size());
            h.assertTrue(g.queue().supplies.getItem(0).getCount() == 1, "scrap left " + g.queue().supplies.getItem(0).getCount());
        }).thenExecute(() -> Config.REPAIR_SECONDS.set(was)).thenSucceed();
    }

    /** A worn-out golem finds the Garage by itself. */
    @GameTest(template = "yard", timeoutTicks = 1400, batch = "garage_walkin")
    public static void hurtGolemsWalkIn(GameTestHelper h) {
        GarageControllerBlockEntity g = garage(h);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(g.isFormed(), "not finished")).thenExecute(() -> {
            g.queue().supplies.setItem(0, new ItemStack(Items.IRON_INGOT, 16));
            GolemEntity e = CombatTests.golem(h, "golem_fists", new BlockPos(14, 2, 14), GolemRule.Action.WAIT);
            e.setOwnerUuid(java.util.UUID.randomUUID());
            e.takeJob(JobOrder.of(GolemJob.STAY));
            e.getPart(PartSlot.ARMS).wear(1_000_000);
            e.refresh();
        }).thenWaitUntil(() -> h.assertTrue(g.isBusy(), "it didn't come")).thenSucceed();
    }

    // =================================================================== the fabricator
    @GameTest(template = "yard", timeoutTicks = 600, batch = "fabricator")
    public static void fabricatorMakesWhatYouAskFor(GameTestHelper h) {
        BlockPos at = new BlockPos(5, 2, 5);
        h.setBlock(at, ModBlocks.FABRICATOR.get());
        FabricatorBlockEntity f = h.getBlockEntity(at);
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        p.getInventory().add(new ItemStack(Items.GOLD_INGOT, 40));
        p.getInventory().add(new ItemStack(Items.IRON_INGOT, 64));
        f.setItem(0, new ItemStack(Items.IRON_INGOT, 20));
        h.runAfterDelay(30, () -> {
            h.assertTrue(f.getItem(0).getCount() == 20 && !f.working(), "it started without being asked");
            h.assertTrue(f.removeItem(0, 20).getCount() == 20, "the ingots can't be taken back");
            f.pickShape(PartShapes.ALL.indexOf(PartShapes.get("hammer_arms")));
            f.pickMaterial(GolemMaterials.get("gold"));
            h.assertTrue(f.make(p, 2) == 2, "can't make two");
            h.assertTrue(p.getInventory().countItem(Items.GOLD_INGOT) == 24 && p.getInventory().countItem(Items.IRON_INGOT) == 64, "took the wrong material");
        });
        h.succeedWhen(() -> {
            h.assertTrue(f.left() == 0 && !f.getItem(4).isEmpty() && h.getTick() > 40, "not finished");
            PartInstance a = PartInstance.fromStack(f.getItem(3)), b = PartInstance.fromStack(f.getItem(4));
            h.assertTrue(a != null && b != null && a.shape().id().equals("hammer_arms") && b.materialId().equals("gold"), "made the wrong thing");
            h.assertTrue(f.getItem(5).isEmpty() && f.getItem(0).isEmpty(), "made too many, or material left over");
        });
    }

    // =================================================================== the car lift
    @GameTest(template = "yard", timeoutTicks = 700, batch = "car_lift")
    public static void aRigIsBuiltPieceByPiece(GameTestHelper h) {
        GarageControllerBlockEntity g = garage(h);
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.moveTo(h.absolutePos(new BlockPos(8, 2, 13)).getCenter());
        h.startSequence().thenWaitUntil(() -> h.assertTrue(g.isFormed(), "not finished")).thenExecute(() -> {
            CarLift c = g.car();
            c.install(p);
            h.assertTrue(!c.installed(), "the lift was free");
            for (ItemStack s : new ItemStack[]{new ItemStack(Items.IRON_INGOT, 64), new ItemStack(Items.PISTON, 2), new ItemStack(Items.REDSTONE, 20),
                    new ItemStack(ModItems.SCRAP.get(), 20), new ItemStack(ModItems.TYRE.get(), 4), new ItemStack(Items.GOLD_INGOT, 4), new ItemStack(Items.IRON_NUGGET, 16)}) {
                p.getInventory().add(s);
            }
            c.install(p);
            h.assertTrue(c.installed(), "no lift");
            c.build(p, CarLift.Step.BODY, 0);
            h.assertTrue(!c.hasBody(), "a body without a frame");
            c.build(p, CarLift.Step.FRAME, 0);
            c.build(p, CarLift.Step.ENGINE, CarEngine.STOCK.ordinal());
            int iron = p.getInventory().countItem(Items.IRON_INGOT);
            c.build(p, CarLift.Step.ENGINE, CarEngine.V8.ordinal());
            h.assertTrue(c.engine() == CarEngine.V8 && p.getInventory().countItem(Items.IRON_INGOT) == iron - 10 + 6, "swapping the engine cost " + (iron - p.getInventory().countItem(Items.IRON_INGOT)));
            for (int i = 1; i <= 4; i++) {
                h.assertTrue(!c.complete(), "complete too early");
                c.build(p, CarLift.Step.WHEELS, CarWheels.SPIKED.ordinal());
                h.assertTrue(c.wheels() == i, "wheels " + c.wheels());
            }
            c.build(p, CarLift.Step.BODY, 0);
            h.assertTrue(c.complete(), "still not complete");
            c.paint(p, 3);
            CompoundTag saved = g.saveWithoutMetadata(h.getLevel().registryAccess());
            g.loadWithComponents(saved, h.getLevel().registryAccess());
            h.assertTrue(g.car().complete() && g.car().engine() == CarEngine.V8 && g.car().finish().equals("flames"), "lost when saved");
            c.rollOut(p);
            List<RigEntity> out = h.getLevel().getEntitiesOfClass(RigEntity.class, h.getBounds().inflate(8));
            h.assertTrue(out.size() == 1, "rigs out: " + out.size());
            RigEntity r = out.get(0);
            h.assertTrue(r.engine() == CarEngine.V8 && r.wheels() == CarWheels.SPIKED && r.finish().equals("flames") && r.variant() == RigVariant.WAR_RIG, "not the rig that was built");
            h.assertTrue(r.getAttributeBaseValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) > RigVariant.WAR_RIG.speed * 1.1, "no faster");
            p.moveTo(r.position());
            c.raise(p);
            // Any color, for nothing, and it stays on when the rig leaves.
            int scrap = p.getInventory().countItem(ModItems.SCRAP.get());
            c.tint(p, 0x2A7FBC);
            h.assertTrue(c.finish().equals("#2a7fbc") && p.getInventory().countItem(ModItems.SCRAP.get()) == scrap, "painted " + c.finish());
            c.park(p);
            c.raise(p);
            h.assertTrue(c.finish().equals("#2a7fbc"), "the color came off: " + c.finish());
            h.assertTrue(r.isRemoved() && c.complete() && c.engine() == CarEngine.V8, "couldn't put it back on the lift");
            // A ready-made rig gives scrap back, not the price of a new one.
            int had = p.getInventory().countItem(Items.IRON_INGOT);
            c.strip(p, CarLift.Step.BODY);
            h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT) == had && !c.hasBody(), "free iron");
            c.park(p);
            h.assertTrue(c.parked.isEmpty(), "parked half a rig");
        }).thenExecute(p::discard).thenSucceed();
    }

    // =================================================================== cubs and the radio
    @GameTest(template = "yard", timeoutTicks = 400, batch = "cub_stay")
    public static void aCubStaysWhenTold(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        CubEntity c = h.spawn(ModEntities.CUB.get(), new BlockPos(3, 2, 3));
        CompoundTag tag = new CompoundTag();
        c.exportData(tag);
        tag.putUUID("Owner", p.getUUID());
        c.importData(tag);
        p.moveTo(h.absolutePos(new BlockPos(3, 2, 4)).getCenter());
        p.getInventory().clearContent();
        c.mobInteract(p, net.minecraft.world.InteractionHand.MAIN_HAND);
        h.assertTrue(c.isStaying(), "a right-click should make it stay");
        CompoundTag again = new CompoundTag();
        c.exportData(again);
        c.importData(again);
        var spot = c.position();
        p.moveTo(h.absolutePos(new BlockPos(14, 2, 14)).getCenter());
        h.startSequence().thenExecuteFor(160, () -> h.assertTrue(c.isStaying() && c.position().distanceTo(spot) < 1.2, "it wandered off"))
                .thenExecute(() -> c.mobInteract(p, net.minecraft.world.InteractionHand.MAIN_HAND))
                .thenWaitUntil(() -> h.assertTrue(c.distanceTo(p) < 7, "it didn't come along again: " + c.distanceTo(p)))
                .thenExecute(p::discard).thenSucceed();
    }

    /** The radio goes on to another song at the end of each one, for as long as it's switched on. */
    @GameTest(template = "yard", timeoutTicks = 200, batch = "radio")
    public static void theRadioKeepsPlaying(GameTestHelper h) {
        BlockPos at = new BlockPos(5, 2, 5);
        h.setBlock(at, ModBlocks.GARAGE_RADIO.get());
        GarageRadioBlockEntity r = h.getBlockEntity(at);
        r.next(null);
        for (int i = 0; i < 20; i++) {
            int serial = r.serial();
            CompoundTag t = r.saveWithoutMetadata(h.getLevel().registryAccess());
            t.putLong("EndsAt", 0);
            r.loadWithComponents(t, h.getLevel().registryAccess());
            for (int k = 0; k < 20; k++) {
                h.getLevel().setDayTime(h.getLevel().getDayTime());
            }
            r.next(null);
            h.assertTrue(r.serial() == serial + 1 && r.song() >= 0 && r.left() > 20 * 20 && h.getBlockState(at).getValue(GarageRadioBlock.PLAYING), "silent after " + i + " songs");
        }
        h.succeed();
    }

    // =================================================================== the Raceway
    /** The whole lap is drivable: tarmac under the middle of it, nothing in the way, no step higher than a block. */
    @GameTest(template = "yard", timeoutTicks = 200, batch = "raceway")
    public static void theRacewayIsDrivable(GameTestHelper h) {
        var gen = new com.xtrip.golemgarage.race.RacewayGenerator(new net.minecraft.world.level.biome.FixedBiomeSource(
                h.getLevel().getBiome(h.absolutePos(BlockPos.ZERO))));
        int last = RacewayTrack.height(0);
        for (int i = 0; i < RacewayTrack.points(); i++) {
            var c = RacewayTrack.at(i, 1);
            for (int side = -4; side <= 4; side += 4) {
                var q = RacewayTrack.at(i + 2, 1).subtract(c).normalize();
                BlockPos at = BlockPos.containing(c.add(-q.z * side, 0, q.x * side));
                int top = RacewayTrack.ground(at.getX(), at.getZ()) - 1;
                h.assertTrue(Math.abs(top - last) <= 1, "a cliff at " + i);
                h.assertTrue(gen.getBaseHeight(at.getX(), at.getZ(), null, h.getLevel(), null) == top + 1, "the way isn't on the ground at " + i);
                for (int y = top; y < top + 5; y++) {
                    var s = gen.block(at.getX(), y, at.getZ());
                    h.assertTrue(y == top ? s.isSolidRender(h.getLevel(), at) : s.isAir(), "at " + i + ", " + (y - top) + " up: " + s);
                }
            }
            last = RacewayTrack.height(i);
        }
        var gates = RacewayTrack.gates(0);
        h.assertTrue(gates.get(gates.size() - 1).closerThan(BlockPos.containing(RacewayTrack.at(RacewayTrack.START, 0)), 2), "the lap doesn't end at the line");
        h.succeed();
    }
}
