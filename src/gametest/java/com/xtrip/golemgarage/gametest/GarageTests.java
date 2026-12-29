package com.xtrip.golemgarage.gametest;

import com.xtrip.golemgarage.GolemGarage;
import com.xtrip.golemgarage.block.GarageControllerBlock;
import com.xtrip.golemgarage.block.GaragePlan;
import com.xtrip.golemgarage.block.GarageStyle;
import com.xtrip.golemgarage.block.ModBlocks;
import com.xtrip.golemgarage.block.entity.GarageControllerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Auto build, with and without Garage Doors. */
@GameTestHolder(GolemGarage.MOD_ID)
@PrefixGameTestTemplate(false)
public class GarageTests {
    private static GarageControllerBlockEntity controller(GameTestHelper h, GarageStyle style) {
        BlockPos at = new BlockPos(8, 2, 3);
        h.setBlock(at, ModBlocks.GARAGE_CONTROLLER.get().defaultBlockState().setValue(GarageControllerBlock.FACING, Direction.SOUTH));
        GarageControllerBlockEntity g = h.getBlockEntity(at);
        g.setStyle(style);
        g.setPlan(5, 5, 4, false);
        return g;
    }

    private static int doors(GameTestHelper h) {
        int n = 0;
        for (int x = 7; x <= 9; x++) {
            for (int y = 2; y <= 4; y++) {
                n += h.getBlockState(new BlockPos(x, y, 9)).is(ModBlocks.GARAGE_DOOR.get()) ? 1 : 0;
            }
        }
        return n;
    }

    @GameTest(template = "yard", timeoutTicks = 400, batch = "garage_creative")
    public static void creativeAutoBuildMakesAWorkingGarageWithDoors(GameTestHelper h) {
        GarageControllerBlockEntity g = controller(h, GarageStyle.BARN);
        Player p = h.makeMockPlayer(GameType.CREATIVE);
        p.getAbilities().instabuild = true;
        String err = g.autoBuild(p);
        h.assertTrue(err == null, "auto build said " + err);
        h.succeedWhen(() -> {
            h.assertTrue(g.isFormed(), "the garage isn't finished");
            h.assertTrue(doors(h) == 9, "doors: " + doors(h));
        });
    }

    /** A meadow is no obstacle: flowers, tall flowers, saplings, mushrooms and snow go, and drop. Crops still stop it. */
    @GameTest(template = "yard", timeoutTicks = 500, batch = "garage_flowers")
    public static void flowersDontBlockAutoBuild(GameTestHelper h) {
        GarageControllerBlockEntity g = controller(h, GarageStyle.BARN);
        Block[] plants = {Blocks.DANDELION, Blocks.POPPY, Blocks.OAK_SAPLING, Blocks.PINK_PETALS, Blocks.SHORT_GRASS, Blocks.AZURE_BLUET};
        for (int x = 5; x <= 11; x++) {
            for (int z = 4; z <= 9; z++) {
                BlockPos p = new BlockPos(x, 2, z);
                h.setBlock(p.below(), Blocks.GRASS_BLOCK);
                h.setBlock(p, plants[(x + z) % plants.length]);
            }
        }
        BlockPos tall = new BlockPos(8, 2, 6);
        DoublePlantBlock.placeAt(h.getLevel(), Blocks.PEONY.defaultBlockState(), h.absolutePos(tall), 3);
        h.setBlock(new BlockPos(7, 2, 6), Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 3));
        Player p = h.makeMockPlayer(GameType.CREATIVE);
        p.getAbilities().instabuild = true;
        BlockPos crop = new BlockPos(9, 2, 6);
        h.setBlock(crop.below(), Blocks.FARMLAND);
        h.setBlock(crop, Blocks.WHEAT);
        h.assertTrue("golemgarage.planner.err.blocked".equals(g.autoBuild(p)), "it would flatten a crop");
        h.setBlock(crop.below(), Blocks.GRASS_BLOCK);
        h.setBlock(crop, Blocks.POPPY);
        String err = g.autoBuild(p);
        h.assertTrue(err == null, "auto build said " + err);
        h.succeedWhen(() -> {
            h.assertTrue(g.isFormed() && doors(h) == 9, "the garage isn't finished");
            h.assertItemEntityPresent(Items.PEONY, tall, 8);
            h.assertItemEntityPresent(Items.POPPY, tall, 8);
        });
    }

    /** Too few doors: the doorway is walled up, and the doors stay with the player. A full set gets used. */
    @GameTest(template = "yard", timeoutTicks = 400, batch = "garage_survival")
    public static void doorsAreUsedOnlyAsAFullSet(GameTestHelper h) {
        GarageControllerBlockEntity g = controller(h, GarageStyle.WASTELAND);
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        for (int i = 0; i < 4; i++) {
            p.getInventory().add(new ItemStack(Items.STONE_BRICKS, 64));
        }
        p.getInventory().add(new ItemStack(ModBlocks.LASER_EMITTER.get(), 3));
        p.getInventory().add(new ItemStack(ModBlocks.GARAGE_DOOR.get(), 8));
        int walled = GaragePlan.needs(g.plan(), p).walls();
        p.getInventory().add(new ItemStack(ModBlocks.GARAGE_DOOR.get(), 1));
        GaragePlan.Needs full = GaragePlan.needs(g.plan(), p);
        h.assertTrue(full.fitDoors() && full.walls() == walled - 9, "walls " + walled + " then " + full.walls());
        int bricks = p.getInventory().countItem(Items.STONE_BRICKS);
        h.assertTrue(g.autoBuild(p) == null, "couldn't build");
        h.assertTrue(GaragePlan.garageDoors(p) == 0, "doors left: " + GaragePlan.garageDoors(p));
        h.assertTrue(bricks - p.getInventory().countItem(Items.STONE_BRICKS) == full.walls() + full.solid(), "took the wrong number of bricks");
        h.succeedWhen(() -> h.assertTrue(g.isFormed() && doors(h) == 9, "not finished with doors"));
    }
}
