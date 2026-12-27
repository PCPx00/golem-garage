package com.xtrip.golemgarage.gametest;

import com.xtrip.golemgarage.GolemGarage;
import com.xtrip.golemgarage.entity.CubEntity;
import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.entity.ModEntities;
import com.xtrip.golemgarage.entity.RigEntity;
import com.xtrip.golemgarage.golem.GolemData;
import com.xtrip.golemgarage.golem.GolemMaterials;
import com.xtrip.golemgarage.golem.GolemRule;
import com.xtrip.golemgarage.golem.PartInstance;
import com.xtrip.golemgarage.golem.PartShapes;
import com.xtrip.golemgarage.item.GolemItem;
import com.xtrip.golemgarage.item.GolemLinkerItem;
import com.xtrip.golemgarage.item.ModItems;
import com.xtrip.golemgarage.item.PartItem;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** Regression tests, run in a real server world: gradle runGameTestServer. */
@GameTestHolder(GolemGarage.MOD_ID)
@PrefixGameTestTemplate(false)
public class GolemTests {
    private static final UUID OWNER = new UUID(7, 7);

    /** A golem of one material standing in the yard, with one rule. */
    private static GolemEntity golem(GameTestHelper h, String material, BlockPos at, GolemRule.Action action, java.util.function.Consumer<CompoundTag> more) {
        CompoundTag tag = GolemData.preset(GolemMaterials.get(material), "sentry_head", "cargo_barrel", "grabber_claws", "stub_legs", "redstone_core");
        tag.put("Rules", GolemRule.toTag(List.of(new GolemRule(GolemRule.Trigger.ALWAYS, 0, action))).get("Rules"));
        tag.putUUID("Owner", OWNER);
        tag.putInt("Personality", 1);
        more.accept(tag);
        GolemEntity g = ModEntities.GOLEM.get().create(h.getLevel());
        g.importData(tag);
        Vec3 p = Vec3.atBottomCenterOf(h.absolutePos(at));
        g.moveTo(p.x, p.y, p.z, 0, 0);
        h.getLevel().addFreshEntity(g);
        return g;
    }

    private static RigEntity rig(GameTestHelper h, UUID owner) {
        RigEntity r = ModEntities.RIG.get().create(h.getLevel());
        Vec3 p = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(8, 2, 8)));
        r.moveTo(p.x, p.y, p.z, 0, 0);
        r.setOwner(owner);
        r.setFuel(3000);
        h.getLevel().addFreshEntity(r);
        return r;
    }

    private static BlockPos mid() {
        return new BlockPos(8, 2, 8);
    }

    @GameTest(template = "yard", timeoutTicks = 200)
    public static void rankAndPersonalityBonusesApplyOnce(GameTestHelper h) {
        GolemEntity g = golem(h, "iron", mid(), GolemRule.Action.WAIT, t -> {
            t.putInt("Personality", 3); // Brave
            t.putInt("Xp", 700);
        });
        double atk = g.getAttributeBaseValue(Attributes.ATTACK_DAMAGE), hp = g.getAttributeBaseValue(Attributes.MAX_HEALTH);
        h.runAfterDelay(150, () -> {
            double a = g.getAttributeBaseValue(Attributes.ATTACK_DAMAGE), m = g.getAttributeBaseValue(Attributes.MAX_HEALTH);
            h.assertTrue(Math.abs(a - atk) < 0.01 && Math.abs(m - hp) < 0.01,
                    "stats drift: attack " + atk + " -> " + a + ", health " + hp + " -> " + m);
            h.succeed();
        });
    }

    @GameTest(template = "yard")
    public static void armorCountsAgainstALethalHit(GameTestHelper h) {
        GolemEntity g = golem(h, "netherite", mid(), GolemRule.Action.WAIT, t -> { });
        g.setHealth(10);
        g.hurt(h.getLevel().damageSources().mobAttack(h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(2, 2, 2))), 14);
        h.assertTrue(!g.isBreakingDown() && g.getHealth() > 1, "broke down although armor " + g.getArmorValue() + " should have saved it");
        h.succeed();
    }

    @GameTest(template = "yard")
    public static void aLethalHitBreaksItDownIntoAnItem(GameTestHelper h) {
        GolemEntity g = golem(h, "iron", mid(), GolemRule.Action.WAIT, t -> { });
        g.hurt(h.getLevel().damageSources().mobAttack(h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(2, 2, 2))), 5000);
        h.assertTrue(g.isAlive() && g.isBreakingDown(), "should be breaking down");
        h.succeedWhen(() -> {
            h.assertTrue(g.isRemoved(), "still there");
            h.assertItemEntityPresent(ModItems.GOLEM.get());
        });
    }

    @GameTest(template = "yard", timeoutTicks = 300)
    public static void oneTradeUsesOneStock(GameTestHelper h) {
        Villager v = h.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(10, 2, 8));
        MerchantOffers offers = new MerchantOffers();
        MerchantOffer o = new MerchantOffer(new ItemCost(Items.WHEAT, 20), new ItemStack(Items.EMERALD), 16, 2, 0.05f);
        offers.add(o);
        v.setOffers(offers);
        GolemEntity g = golem(h, "iron", mid(), GolemRule.Action.TRADE, t -> { });
        g.getInventory().setItem(0, new ItemStack(Items.WHEAT, 40));
        h.runAfterDelay(250, () -> {
            h.assertTrue(g.getInventory().countItem(Items.EMERALD) == 2, "emeralds " + g.getInventory().countItem(Items.EMERALD));
            h.assertTrue(o.getUses() == 2, "2 trades used " + o.getUses() + " stock");
            h.succeed();
        });
    }

    @GameTest(template = "yard", timeoutTicks = 200)
    public static void blastFurnaceGetsOreNotFood(GameTestHelper h) {
        BlockPos f = new BlockPos(9, 2, 8);
        h.setBlock(f, Blocks.BLAST_FURNACE);
        GolemEntity g = golem(h, "iron", mid(), GolemRule.Action.SMELT_AT_FURNACE, t -> { });
        g.getInventory().setItem(0, new ItemStack(Items.BEEF, 8));
        g.getInventory().setItem(1, new ItemStack(Items.RAW_IRON, 8));
        h.runAfterDelay(150, () -> {
            ItemStack in = ((AbstractFurnaceBlockEntity) h.getBlockEntity(f)).getItem(0);
            h.assertTrue(in.is(Items.RAW_IRON), "furnace holds " + in);
            h.succeed();
        });
    }

    @GameTest(template = "yard")
    public static void strangersCantSendYourRigAway(GameTestHelper h) {
        RigEntity r = rig(h, OWNER);
        golem(h, "iron", new BlockPos(4, 2, 4), GolemRule.Action.WAIT, t -> { }).startRiding(r, true);
        Player thief = h.makeMockPlayer(GameType.SURVIVAL);
        thief.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.MAP));
        r.interact(thief, InteractionHand.MAIN_HAND);
        h.assertFalse(r.isRemoved(), "a stranger sent the rig on a trip (and would own it on return)");
        h.succeed();
    }

    @GameTest(template = "yard")
    public static void lavaBucketFuelGivesTheBucketBack(GameTestHelper h) {
        RigEntity r = rig(h, OWNER);
        r.setFuel(0);
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LAVA_BUCKET));
        r.interact(p, InteractionHand.MAIN_HAND);
        h.assertTrue(r.getFuel() > 0, "not fuelled");
        h.assertTrue(p.getInventory().countItem(Items.BUCKET) == 1, "bucket lost");
        h.succeed();
    }

    @GameTest(template = "yard")
    public static void rigSeatsTurnWithTheRig(GameTestHelper h) {
        RigEntity r = rig(h, OWNER);
        GolemEntity g = golem(h, "iron", new BlockPos(4, 2, 4), GolemRule.Action.WAIT, t -> { });
        g.startRiding(r, true);
        Vec3 south = r.getPassengerRidingPosition(g).subtract(r.position());
        r.setYRot(90);
        r.yBodyRot = 90;
        Vec3 west = r.getPassengerRidingPosition(g).subtract(r.position());
        // Turned a quarter clockwise, (x, z) must become (-z, x).
        h.assertTrue(Math.abs(west.x + south.z) < 0.01 && Math.abs(west.z - south.x) < 0.01, "seat " + south + " became " + west);
        h.succeed();
    }

    @GameTest(template = "yard")
    public static void shoulderSeatTurnsWithTheGolem(GameTestHelper h) {
        GolemEntity g = golem(h, "iron", mid(), GolemRule.Action.WAIT, t -> { });
        CubEntity c = h.spawn(ModEntities.CUB.get(), new BlockPos(4, 2, 4));
        c.startRiding(g, true);
        g.yBodyRot = 0;
        Vec3 a = g.getPassengerRidingPosition(c).subtract(g.position());
        g.yBodyRot = 90;
        Vec3 b = g.getPassengerRidingPosition(c).subtract(g.position());
        h.assertTrue(Math.abs(b.x + a.z) < 0.01 && Math.abs(b.z - a.x) < 0.01, "shoulder " + a + " became " + b);
        h.succeed();
    }

    @GameTest(template = "yard")
    public static void leftoverRaidersCanDespawn(GameTestHelper h) {
        GolemEntity g = com.xtrip.golemgarage.world.Raids.rogue(h.getLevel(), h.absolutePos(mid()), h.getLevel().random, false);
        h.assertFalse(g.isPersistenceRequired(), "raiders never despawn");
        GolemEntity mine = golem(h, "iron", new BlockPos(3, 2, 3), GolemRule.Action.WAIT, t -> { });
        h.assertTrue(mine.isPersistenceRequired(), "owned golems must never despawn");
        g.discard();
        h.succeed();
    }

    @GameTest(template = "yard")
    public static void feedingTheSamePartTwiceGivesTheOldOneBack(GameTestHelper h) {
        CubEntity c = h.spawn(ModEntities.CUB.get(), mid());
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        for (String m : new String[]{"diamond", "stone"}) {
            p.setItemInHand(InteractionHand.MAIN_HAND, PartItem.create(PartShapes.get("sentry_head"), GolemMaterials.get(m)));
            c.interact(p, InteractionHand.MAIN_HAND);
        }
        boolean back = false;
        for (ItemStack s : p.getInventory().items) {
            PartInstance part = PartInstance.fromStack(s);
            back |= part != null && part.materialId().equals("diamond");
        }
        h.assertTrue(back, "the diamond head was destroyed");
        h.succeed();
    }

    @GameTest(template = "yard")
    public static void aNamedGolemKeepsItsNameAsAnItem(GameTestHelper h) {
        GolemEntity g = golem(h, "iron", mid(), GolemRule.Action.WAIT, t -> { });
        g.setCustomName(Component.literal("Rusty"));
        h.assertTrue(GolemItem.createStack(g, false).getHoverName().getString().contains("Rusty"), "item doesn't show the name");
        h.succeed();
    }

    /** A fast worker used to give up for good a few seconds after its chest ran out. */
    @GameTest(template = "yard", timeoutTicks = 1200)
    public static void aStoppedGolemTriesAgain(GameTestHelper h) {
        BlockPos chest = new BlockPos(10, 2, 8);
        h.setBlock(chest, Blocks.CHEST);
        GolemEntity g = golem(h, "iron", mid(), GolemRule.Action.TAKE_FROM_A, t -> { });
        // No chest where the link points: five failed checks, then it stops.
        g.setLink(GolemLinkerItem.Mode.CHEST_A, h.absolutePos(new BlockPos(10, 2, 9)));
        h.runAfterDelay(100, () -> {
            h.assertTrue(g.readSyncedStatus().contains("stopped"), "expected it to stop, status " + g.readSyncedStatus());
            h.setBlock(new BlockPos(10, 2, 9), Blocks.CHEST);
            ((ChestBlockEntity) h.getBlockEntity(new BlockPos(10, 2, 9))).setItem(0, new ItemStack(Items.DIRT, 5));
        });
        h.runAfterDelay(900, () -> {
            h.assertTrue(g.getInventory().countItem(Items.DIRT) == 5, "never tried again, status " + g.readSyncedStatus());
            h.succeed();
        });
    }

    /** The rig used to come back on the roof, and its barrel replaced whatever block was beside it. */
    @GameTest(template = "yard", batch = "trips")
    public static void tripsReturnHomeWithoutBreakingBlocks(GameTestHelper h) {
        h.setBlock(new BlockPos(10, 2, 8), Blocks.DIAMOND_BLOCK);
        for (int x = 0; x < 17; x++) {
            for (int z = 0; z < 17; z++) {
                h.setBlock(new BlockPos(x, 8, z), Blocks.STONE); // a roof
            }
        }
        RigEntity r = rig(h, OWNER);
        r.setCustomName(Component.literal("Bertha"));
        golem(h, "iron", new BlockPos(4, 2, 4), GolemRule.Action.WAIT, t -> { }).startRiding(r, true);
        Player friend = h.makeMockPlayer(GameType.SURVIVAL);
        h.assertTrue(com.xtrip.golemgarage.world.Scavenging.depart(r, friend) == null && r.isRemoved(), "didn't leave");
        com.xtrip.golemgarage.world.Scavenging.get(h.getLevel().getServer()).returnAll(h.getLevel().getServer());
        h.assertBlockPresent(Blocks.DIAMOND_BLOCK, new BlockPos(10, 2, 8));
        RigEntity back = h.findOneEntity(ModEntities.RIG.get());
        h.assertTrue(OWNER.equals(back.getOwnerUuid()), "the rig changed hands");
        h.assertTrue(back.hasCustomName() && back.getCustomName().getString().equals("Bertha"), "the rig lost its name");
        h.assertTrue(Math.abs(h.relativeVec(back.position()).y - 2) < 0.6, "came back at height " + h.relativeVec(back.position()).y);
        h.findOneEntity(ModEntities.GOLEM.get());
        boolean barrel = false;
        for (BlockPos p : BlockPos.betweenClosed(new BlockPos(0, 2, 0), new BlockPos(16, 4, 16))) {
            barrel |= h.getBlockState(p).is(Blocks.BARREL);
        }
        h.assertTrue(barrel, "no salvage barrel");
        h.succeed();
    }

    @GameTest(template = "yard")
    public static void raidsRollOncePerNight(GameTestHelper h) {
        h.assertTrue(com.xtrip.golemgarage.world.Raids.passed(12999, 13000, 13000), "nightfall missed");
        h.assertTrue(com.xtrip.golemgarage.world.Raids.passed(1000, 13000, 13000), "/time set night missed");
        h.assertFalse(com.xtrip.golemgarage.world.Raids.passed(13000, 13000, 13000), "a stopped clock rolls every tick");
        h.assertFalse(com.xtrip.golemgarage.world.Raids.passed(-1, 13000, 13000), "rolls again on every server start");
        h.succeed();
    }

    /** Leaving a world mid-storm used to keep the storm going in the next world for as long as the first had existed. */
    @GameTest(template = "yard", batch = "storm")
    public static void aStormDoesntFollowYouToAnotherWorld(GameTestHelper h) {
        com.xtrip.golemgarage.world.DustStorms.start(h.getLevel(), 600);
        h.assertTrue(com.xtrip.golemgarage.world.DustStorms.active(h.getLevel()), "no storm");
        com.xtrip.golemgarage.ModEvents.onServerStopped(new net.neoforged.neoforge.event.server.ServerStoppedEvent(h.getLevel().getServer()));
        h.assertFalse(com.xtrip.golemgarage.world.DustStorms.active(h.getLevel()), "still blowing");
        h.succeed();
    }

    /** Beating up two golems in the ring: the loser yields at a quarter health and nobody breaks down. */
    @GameTest(template = "yard", timeoutTicks = 1300, batch = "arena")
    public static void duelsEndWithoutABreakdown(GameTestHelper h) {
        GolemEntity a = golem(h, "netherite", new BlockPos(6, 2, 8), GolemRule.Action.WAIT, t -> { });
        GolemEntity b = golem(h, "stone", new BlockPos(10, 2, 8), GolemRule.Action.WAIT, t -> { });
        h.assertTrue(com.xtrip.golemgarage.world.Arena.ring(h.getLevel(), h.absolutePos(mid()), null) == null, "no duel");
        h.succeedWhen(() -> {
            h.assertTrue(a.getXp() == 40 && b.getXp() == 15, "xp " + a.getXp() + " / " + b.getXp());
            h.assertTrue(b.isAlive() && !b.isBreakingDown() && b.getHealth() / b.getMaxHealth() > 0.25f, "loser at " + b.getHealth());
        });
    }

    @GameTest(template = "yard", timeoutTicks = 200)
    public static void theHornRalliesWithoutConstantPathfinding(GameTestHelper h) {
        GolemEntity g = golem(h, "iron", new BlockPos(3, 2, 3), GolemRule.Action.WAIT, t -> { });
        BlockPos hold = g.blockPosition();
        g.giveOrder(GolemEntity.Order.HOLD, 150, null);
        g.moveTo(h.absoluteVec(new Vec3(12.5, 2, 12.5)));
        h.runAfterDelay(140, () -> {
            h.assertTrue(g.blockPosition().distSqr(hold) <= 6, "didn't walk back to its post, " + Math.sqrt(g.blockPosition().distSqr(hold)) + " away");
            h.succeed();
        });
    }

    /** A rig used to measure its first tick's speed from the middle of the world, and rammed whatever stood by it into orbit. */
    @GameTest(template = "yard")
    public static void aParkedRigRamsNobody(GameTestHelper h) {
        var husk = h.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(8, 2, 10));
        RigEntity r = rig(h, OWNER);
        r.fit(RigEntity.RAM);
        h.runAfterDelay(10, () -> {
            h.assertTrue(husk.isAlive() && husk.getHealth() == husk.getMaxHealth(), "rammed for " + (husk.getMaxHealth() - husk.getHealth()));
            h.succeed();
        });
    }
}
