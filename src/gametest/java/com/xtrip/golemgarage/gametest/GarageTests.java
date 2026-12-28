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
