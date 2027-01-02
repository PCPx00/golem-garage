package com.xtrip.golemgarage.gametest;

import com.xtrip.golemgarage.GolemGarage;
import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.golem.GolemRule;
import com.xtrip.golemgarage.golem.JobPoint;
import com.xtrip.golemgarage.golem.Storage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/** Modded beehives. The Productive Bees ones only do anything when that mod is there (-Pbees). */
@GameTestHolder(GolemGarage.MOD_ID)
@PrefixGameTestTemplate(false)
public class HiveTests {
    private static final BlockPos CHEST = new BlockPos(3, 2, 12), HIVE = new BlockPos(12, 2, 5);

    private static int in(GameTestHelper h, Item item) {
        ChestBlockEntity c = h.getBlockEntity(CHEST);
        int n = 0;
        for (int i = 0; i < c.getContainerSize(); i++) {
            n += c.getItem(i).is(item) ? c.getItem(i).getCount() : 0;
        }
        return n;
    }

    private static int at(GameTestHelper h, BlockPos p, Item item) {
        IItemHandler s = Storage.at(h.getLevel(), h.absolutePos(p));
        int n = 0;
        for (int i = 0; s != null && i < s.getSlots(); i++) {
            n += s.getStackInSlot(i).is(item) ? s.getStackInSlot(i).getCount() : 0;
        }
        return n;
    }

    private static GolemEntity keeper(GameTestHelper h, BlockPos pointAt) {
        GolemEntity g = CombatTests.golem(h, "golem_fists", new BlockPos(8, 2, 8), GolemRule.Action.WAIT);
        JobPoint.Meaning m = JobPoint.apply(g, h.makeMockPlayer(GameType.SURVIVAL), JobPoint.Kind.ANY, h.absolutePos(pointAt), Direction.UP);
        h.assertTrue(m == JobPoint.Meaning.BEES, "pointing at a hive meant " + m);
        return g;
    }

    /** A hive with slots (a tagged dispenser stands in for one): no tools needed, and the bottles in it stay put. */
    @GameTest(template = "yard", timeoutTicks = 1600, batch = "hive_slots")
    public static void aHiveWithSlotsIsEmptied(GameTestHelper h) {
        h.setBlock(CHEST, Blocks.CHEST);
        h.setBlock(HIVE, Blocks.DISPENSER);
        net.minecraft.world.level.block.entity.DispenserBlockEntity d = h.getBlockEntity(HIVE);
        d.setItem(0, new ItemStack(Items.GLASS_BOTTLE, 5));
        d.setItem(2, new ItemStack(Items.HONEYCOMB, 20));
        d.setItem(5, new ItemStack(Items.RAW_IRON, 3));
        GolemEntity g = keeper(h, HIVE);
        h.succeedWhen(() -> {
            h.assertTrue(in(h, Items.HONEYCOMB) == 20 && in(h, Items.RAW_IRON) == 3, "not in the chest, " + g.readSyncedStatus());
            h.assertTrue(at(h, HIVE, Items.GLASS_BOTTLE) == 5 && in(h, Items.GLASS_BOTTLE) == 0, "it took the hive's bottles");
            h.assertTrue(g.isInventoryEmpty(), "it kept some");
        });
    }

    private static Block bees(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("productivebees", id));
    }

    private static void fill(GameTestHelper h, Item item, int count) {
        // Slot 0 is for bottles and 11 for cages; bees fill the rest.
        IItemHandlerModifiable s = (IItemHandlerModifiable) Storage.at(h.getLevel(), h.absolutePos(HIVE));
        s.setStackInSlot(3, new ItemStack(item, count));
    }

    /** Productive Bees: combs out of an advanced hive, honey with bottles, and nothing put into it. */
    @GameTest(template = "yard", timeoutTicks = 1600, batch = "hive_productive")
    public static void aProductiveHiveIsEmptied(GameTestHelper h) {
        if (!ModList.get().isLoaded("productivebees")) {
            h.succeed();
            return;
        }
        Item comb = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("productivebees", "configurable_honeycomb"));
        Block hive = bees("advanced_oak_beehive");
        h.assertTrue(hive != Blocks.AIR && comb != Items.AIR, "ids changed");
        h.setBlock(CHEST, Blocks.CHEST);
        ((ChestBlockEntity) h.getBlockEntity(CHEST)).setItem(0, new ItemStack(Items.GLASS_BOTTLE, 2));
        h.setBlock(HIVE, hive.defaultBlockState().setValue(BeehiveBlock.HONEY_LEVEL, 5));
        fill(h, comb, 24);
        GolemEntity g = keeper(h, HIVE);
        h.succeedWhen(() -> {
            h.assertTrue(in(h, comb) == 24, in(h, comb) + " combs in the chest, " + g.readSyncedStatus());
            h.assertTrue(in(h, Items.HONEY_BOTTLE) == 1, "no honey, " + g.readSyncedStatus());
            h.assertTrue(h.getBlockState(HIVE).getValue(BeehiveBlock.HONEY_LEVEL) == 0 && at(h, HIVE, comb) == 0, "the hive isn't empty");
        });
    }

    /** With no bottles or shears the combs still come, from a hive with an expansion box, pointing at the box; a golem's own chest is never the hive. */
    @GameTest(template = "yard", timeoutTicks = 1600, batch = "hive_expanded")
    public static void anExpandedHiveIsEmptiedWithoutTools(GameTestHelper h) {
        if (!ModList.get().isLoaded("productivebees")) {
            h.succeed();
            return;
        }
        Item comb = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("productivebees", "configurable_honeycomb"));
        h.setBlock(CHEST, Blocks.CHEST);
        h.setBlock(HIVE, bees("advanced_oak_beehive").defaultBlockState().setValue(BeehiveBlock.HONEY_LEVEL, 5));
        h.setBlock(HIVE.above(), bees("expansion_box_oak"));
        h.assertTrue(!h.getBlockState(HIVE.above()).isAir(), "ids changed");
        fill(h, comb, 30);
        ((IItemHandlerModifiable) Storage.at(h.getLevel(), h.absolutePos(HIVE))).setStackInSlot(0, ItemStack.EMPTY);
        GolemEntity g = keeper(h, HIVE.above());
        h.succeedWhen(() -> {
            h.assertTrue(in(h, comb) == 30, in(h, comb) + " combs in the chest, " + g.readSyncedStatus());
            h.assertTrue(h.getBlockState(HIVE).getValue(BeehiveBlock.HONEY_LEVEL) == 5, "honey without a bottle");
            h.assertTrue(g.isInventoryEmpty(), "it kept some");
        });
    }

    /** The whole way round: an iron bee comes home with nectar, makes its comb, and the golem takes it to the chest. */
    @GameTest(template = "yard", timeoutTicks = 9000, batch = "hive_live")
    public static void aBeesCombReachesTheChest(GameTestHelper h) {
        if (!ModList.get().isLoaded("productivebees")) {
            h.succeed();
            return;
        }
        Item comb = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("productivebees", "configurable_honeycomb"));
        h.getLevel().setDayTime(1000);
        h.setBlock(CHEST, Blocks.CHEST);
        h.setBlock(HIVE, bees("advanced_oak_beehive"));
        CompoundTag tag = new CompoundTag();
        tag.putString("id", "productivebees:configurable_bee");
        tag.putString("type", "productivebees:iron");
        tag.putBoolean("HasNectar", true);
        Bee bee = (Bee) EntityType.loadEntityRecursive(tag, h.getLevel(), e -> e);
        h.assertTrue(bee != null && bee.hasNectar(), "no bee");
        ((BeehiveBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(HIVE))).addOccupant(bee);
        GolemEntity g = keeper(h, HIVE);
        h.succeedWhen(() -> {
            h.assertTrue(in(h, comb) >= 1, "no comb yet, " + at(h, HIVE, comb) + " in the hive, " + g.readSyncedStatus());
            GolemGarage.LOGGER.info("The bee's comb arrived: {} x {}", in(h, comb), ((ChestBlockEntity) h.getBlockEntity(CHEST)).getItem(0).getHoverName().getString());
        });
    }
}
