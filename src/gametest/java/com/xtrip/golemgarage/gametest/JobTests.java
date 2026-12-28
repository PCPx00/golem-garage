package com.xtrip.golemgarage.gametest;

import com.xtrip.golemgarage.GolemGarage;
import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.entity.ModEntities;
import com.xtrip.golemgarage.golem.GolemJob;
import com.xtrip.golemgarage.golem.GolemRule;
import com.xtrip.golemgarage.golem.JobOrder;
import com.xtrip.golemgarage.golem.JobPoint;
import com.xtrip.golemgarage.golem.JobSwitch;
import com.xtrip.golemgarage.item.GolemLinkerItem.Mode;
import com.xtrip.golemgarage.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** The ready-made jobs: one click, or pointing at something, and the golem gets on with it. */
@GameTestHolder(GolemGarage.MOD_ID)
@PrefixGameTestTemplate(false)
public class JobTests {
    private static GolemEntity golem(GameTestHelper h, String arms, BlockPos at) {
        return CombatTests.golem(h, arms, at, GolemRule.Action.WAIT);
    }

    private static int in(GameTestHelper h, BlockPos chest, Item item) {
        ChestBlockEntity c = h.getBlockEntity(chest);
        int n = 0;
        for (int i = 0; i < c.getContainerSize(); i++) {
            n += c.getItem(i).is(item) ? c.getItem(i).getCount() : 0;
        }
        return n;
    }

    private static void point(GameTestHelper h, GolemEntity g, BlockPos at, JobPoint.Kind kind, JobPoint.Meaning expected) {
        JobPoint.Meaning m = JobPoint.apply(g, h.makeMockPlayer(GameType.SURVIVAL), kind, at == null ? null : h.absolutePos(at), Direction.UP);
        h.assertTrue(m == expected, "pointing meant " + m + ", not " + expected);
    }

    /** Pointed at a field, nothing else: it harvests, replants and finds the chest by itself. */
    @GameTest(template = "yard", timeoutTicks = 2000, batch = "job_farm")
    public static void pointAtAFieldAndItFarms(GameTestHelper h) {
        BlockPos chest = new BlockPos(13, 2, 12);
        h.setBlock(chest, Blocks.CHEST);
        for (int x = 3; x < 11; x++) {
            h.setBlock(new BlockPos(x, 1, 4), Blocks.FARMLAND);
            h.setBlock(new BlockPos(x, 2, 4), ((CropBlock) Blocks.WHEAT).getStateForAge(7));
        }
        GolemEntity g = golem(h, "scythe_arms", new BlockPos(12, 2, 9));
        point(h, g, new BlockPos(6, 2, 4), JobPoint.Kind.ANY, JobPoint.Meaning.FARM);
        h.assertTrue(g.jobOrder().job() == GolemJob.FARM, "its job is " + g.jobOrder());
        h.succeedWhen(() -> {
            h.assertTrue(in(h, chest, Items.WHEAT) >= 8, in(h, chest, Items.WHEAT) + " wheat in the chest, " + g.readSyncedStatus());
            for (int x = 3; x < 11; x++) {
                h.assertBlockPresent(Blocks.WHEAT, new BlockPos(x, 2, 4));
            }
            h.assertTrue(g.isInventoryEmpty(), "it kept some");
        });
    }

    /** Two chests: everything moves over, and it empties its pockets in one visit rather than a stack at a time. */
    @GameTest(template = "yard", timeoutTicks = 2400, batch = "job_haul")
    public static void aHaulerEmptiesItsPocketsInOneTrip(GameTestHelper h) {
        BlockPos from = new BlockPos(3, 2, 3), to = new BlockPos(14, 2, 14);
        h.setBlock(from, Blocks.CHEST);
        h.setBlock(to, Blocks.CHEST);
        ChestBlockEntity a = h.getBlockEntity(from);
        for (int i = 0; i < 20; i++) {
            a.setItem(i, new ItemStack(Items.COBBLESTONE, 64));
        }
        GolemEntity g = golem(h, "grabber_claws", new BlockPos(8, 2, 8));
        point(h, g, to, JobPoint.Kind.ANY, JobPoint.Meaning.PUT);
        h.assertTrue(g.jobOrder().job() == GolemJob.HAUL, "a chest should make it a hauler");
        point(h, g, from, JobPoint.Kind.TAKE, JobPoint.Meaning.TAKE);
        boolean[] leaving = new boolean[1];
        int[] trips = new int[1];
        h.onEachTick(() -> {
            boolean near = g.blockPosition().closerThan(h.absolutePos(to), 4);
            if (near && !leaving[0]) {
                trips[0]++;
            }
            leaving[0] = near;
        });
        int slots = g.getCarrySlots();
        h.succeedWhen(() -> {
            h.assertTrue(in(h, to, Items.COBBLESTONE) == 20 * 64, in(h, to, Items.COBBLESTONE) + " moved, " + g.readSyncedStatus());
            h.assertTrue(trips[0] <= 20 / slots + 2, trips[0] + " trips carrying " + slots + " stacks");
        });
    }

    /** With no chest to take from it clears the ground. */
    @GameTest(template = "yard", timeoutTicks = 1600, batch = "job_tidy")
    public static void aHaulerClearsTheGround(GameTestHelper h) {
        BlockPos chest = new BlockPos(13, 2, 8);
        h.setBlock(chest, Blocks.CHEST);
        GolemEntity g = golem(h, "golem_fists", new BlockPos(8, 2, 8));
        g.takeJob(JobOrder.of(GolemJob.HAUL));
        for (int i = 0; i < 5; i++) {
            h.spawnItem(Items.DIRT, new BlockPos(3 + i, 2, 3 + i * 2)).setDeltaMovement(Vec3.ZERO);
        }
        h.succeedWhen(() -> h.assertTrue(in(h, chest, Items.DIRT) == 5, in(h, chest, Items.DIRT) + " dirt, " + g.readSyncedStatus()));
    }

    /** A guard fights what comes near and goes back to its spot; a peaceful follower doesn't lift a finger. */
    @GameTest(template = "yard", timeoutTicks = 1600, batch = "job_guard")
    public static void aGuardHoldsItsSpot(GameTestHelper h) {
        GolemEntity g = golem(h, "hammer_arms", new BlockPos(4, 2, 4));
        point(h, g, new BlockPos(8, 1, 8), JobPoint.Kind.ANY, JobPoint.Meaning.GUARD);
        GolemEntity calm = golem(h, "hammer_arms", new BlockPos(14, 2, 14));
        calm.setJobOrder(new JobOrder(GolemJob.FOLLOW, 0, 1));
        Husk husk = h.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(11, 2, 5));
        h.assertTrue(!calm.canAttack(husk), "the peaceful one would fight");
        h.succeedWhen(() -> {
            h.assertTrue(!husk.isAlive(), "the husk lives, " + g.readSyncedStatus());
            h.assertTrue(g.distanceToSqr(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(8, 2, 8)))) < 9, "not back at its spot");
        });
    }

    /** A medic takes kits from a chest and mends the others. */
    @GameTest(template = "yard", timeoutTicks = 1600, batch = "job_medic")
    public static void aMedicMendsTheOthers(GameTestHelper h) {
        BlockPos chest = new BlockPos(3, 2, 12);
        h.setBlock(chest, Blocks.CHEST);
        ChestBlockEntity c = h.getBlockEntity(chest);
        c.setItem(3, new ItemStack(ModItems.REPAIR_KIT.get(), 5));
        GolemEntity medic = golem(h, "golem_fists", new BlockPos(8, 2, 8)), hurt = golem(h, "golem_fists", new BlockPos(13, 2, 4));
        point(h, medic, new BlockPos(8, 1, 8), JobPoint.Kind.ANY, JobPoint.Meaning.GUARD);
        medic.takeJob(new JobOrder(GolemJob.MEDIC, 0, 1));
        hurt.setHealth(hurt.getMaxHealth() * 0.2f);
        h.succeedWhen(() -> h.assertTrue(hurt.getHealth() >= hurt.getMaxHealth() * 0.7f,
                "still at " + hurt.getHealth() + ", " + medic.readSyncedStatus()));
    }

    /** Bees: takes bottles from the chest, empties the hive, and brings the honey (not the spare bottles) back. */
    @GameTest(template = "yard", timeoutTicks = 1600, batch = "job_bees")
    public static void aBeekeeperFetchesItsOwnBottles(GameTestHelper h) {
        BlockPos chest = new BlockPos(3, 2, 12), hive = new BlockPos(12, 2, 5);
        h.setBlock(chest, Blocks.CHEST);
        h.setBlock(hive, Blocks.BEEHIVE.defaultBlockState().setValue(BeehiveBlock.HONEY_LEVEL, 5));
        ChestBlockEntity c = h.getBlockEntity(chest);
        c.setItem(0, new ItemStack(Items.GLASS_BOTTLE, 3));
        GolemEntity g = golem(h, "golem_fists", new BlockPos(8, 2, 8));
        point(h, g, hive, JobPoint.Kind.ANY, JobPoint.Meaning.BEES);
        h.succeedWhen(() -> {
            h.assertTrue(in(h, chest, Items.HONEY_BOTTLE) == 1, "no honey yet, " + g.readSyncedStatus());
            h.assertTrue(in(h, chest, Items.GLASS_BOTTLE) == 0, "it put its bottles back");
        });
    }

    /** A trader takes only what the villager buys, and brings back emeralds. */
    @GameTest(template = "yard", timeoutTicks = 2000, batch = "job_trade")
    public static void aTraderSellsFromItsChest(GameTestHelper h) {
        BlockPos stock = new BlockPos(3, 2, 12), till = new BlockPos(5, 2, 14);
        h.setBlock(stock, Blocks.CHEST);
        h.setBlock(till, Blocks.CHEST);
        ChestBlockEntity c = h.getBlockEntity(stock);
        c.setItem(0, new ItemStack(Items.DIAMOND, 7));
        c.setItem(1, new ItemStack(Items.WHEAT, 60));
        Villager v = h.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(13, 2, 5));
        v.setVillagerData(new VillagerData(VillagerType.PLAINS, VillagerProfession.FARMER, 1));
        MerchantOffers offers = new MerchantOffers();
        offers.add(new MerchantOffer(new ItemCost(Items.WHEAT, 20), new ItemStack(Items.EMERALD), 16, 2, 0.05f));
        v.setOffers(offers);
        GolemEntity g = golem(h, "golem_fists", new BlockPos(8, 2, 8));
        g.takeJob(JobOrder.of(GolemJob.TRADE));
        point(h, g, stock, JobPoint.Kind.TAKE, JobPoint.Meaning.TAKE);
        point(h, g, till, JobPoint.Kind.PUT, JobPoint.Meaning.PUT);
        h.succeedWhen(() -> {
            h.assertTrue(in(h, till, Items.EMERALD) == 3, in(h, till, Items.EMERALD) + " emeralds, " + g.readSyncedStatus());
            h.assertTrue(in(h, stock, Items.DIAMOND) == 7, "it took the diamonds");
        });
    }

    /** Golems from before jobs existed keep doing what they did, and jobs survive being saved. */
    @GameTest(template = "yard", timeoutTicks = 100, batch = "job_save")
    public static void olderGolemsKeepTheirRules(GameTestHelper h) {
        GolemEntity g = golem(h, "golem_fists", new BlockPos(8, 2, 8));
        CompoundTag t = new CompoundTag();
        g.exportData(t);
        for (String k : List.of("Job", "JobSwitches", "JobSize")) {
            t.remove(k);
        }
        t.putString("Mode", "rules");
        g.importData(t);
        h.assertTrue(g.jobOrder().job() == GolemJob.CUSTOM && g.workRules().get(0).action() == GolemRule.Action.WAIT, "own rules became " + g.jobOrder());
        t.putString("Mode", "aggressive");
        g.importData(t);
        h.assertTrue(g.jobOrder().job() == GolemJob.FOLLOW && g.jobOrder().on(JobSwitch.FIGHT), "aggressive became " + g.jobOrder());
        t.putString("Mode", "peaceful");
        g.importData(t);
        h.assertTrue(g.isPeaceful(), "peaceful became " + g.jobOrder());
        t.putString("Mode", "rules");
        t.put("Rules", GolemRule.toTag(GolemRule.followerPreset()).get("Rules"));
        g.importData(t);
        h.assertTrue(g.jobOrder().equals(JobOrder.DEFAULT), "a new golem became " + g.jobOrder());
        g.takeJob(new JobOrder(GolemJob.FISH, JobSwitch.NIGHT.bit(), 2));
        CompoundTag u = new CompoundTag();
        g.exportData(u);
        JobOrder was = g.jobOrder();
        g.takeJob(JobOrder.DEFAULT);
        g.importData(u);
        h.assertTrue(g.jobOrder().equals(was) && g.getLink(Mode.POST) != null, "fishing became " + g.jobOrder());
        point(h, g, null, JobPoint.Kind.ANY, JobPoint.Meaning.FOLLOW);
        for (GolemJob j : GolemJob.values()) {
            for (int s = 0; s < 64; s++) {
                JobOrder o = new JobOrder(j, s, s % 3);
                h.assertTrue(JobOrder.unpack(o.pack()).equals(o), "lost in packing: " + o);
            }
        }
        h.succeed();
    }

    /** A follower stays with its owner's companions; a golem set down with a job works where it's put. */
    @GameTest(template = "yard", timeoutTicks = 200, batch = "job_settle")
    public static void aCarriedGolemSettlesWhereItsPut(GameTestHelper h) {
        GolemEntity g = golem(h, "golem_fists", new BlockPos(8, 2, 8));
        g.takeJob(JobOrder.of(GolemJob.GUARD));
        g.setLink(Mode.POST, h.absolutePos(new BlockPos(8, 2, 8)).offset(500, 0, 0));
        h.succeedWhen(() -> h.assertTrue(g.getLink(Mode.POST).closerThan(g.blockPosition(), 3), "its spot is " + g.getLink(Mode.POST)));
    }
}
