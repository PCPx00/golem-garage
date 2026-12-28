package com.xtrip.golemgarage.gametest;

import com.xtrip.golemgarage.GolemGarage;
import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.entity.ModEntities;
import com.xtrip.golemgarage.golem.GolemData;
import com.xtrip.golemgarage.golem.GolemMaterials;
import com.xtrip.golemgarage.golem.JobOrder;
import com.xtrip.golemgarage.golem.GolemRule;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Every way of charging a golem. */
@GameTestHolder(GolemGarage.MOD_ID)
@PrefixGameTestTemplate(false)
public class ChargeTests {
    private static GolemEntity golem(GameTestHelper h, String core, String legs, UUID owner, BlockPos at) {
        CompoundTag tag = GolemData.preset(GolemMaterials.get("iron"), "sentry_head", "plated_chest", "hammer_arms", legs, core);
        tag.put("Rules", GolemRule.toTag(List.of(new GolemRule(GolemRule.Trigger.ALWAYS, 0, GolemRule.Action.WAIT))).get("Rules"));
        tag.putUUID("Owner", owner);
        GolemEntity g = ModEntities.GOLEM.get().create(h.getLevel());
        g.importData(tag);
        g.moveTo(h.absoluteVec(Vec3.atBottomCenterOf(at)));
        h.getLevel().addFreshEntity(g);
        g.addPower(-100000);
        return g;
    }

    /** Solar and Soul Cores charge on every golem, whatever id it happens to get. */
    @GameTest(template = "yard", timeoutTicks = 300, skyAccess = true, batch = "charge_sun")
    public static void everySolarAndSoulCoreCharges(GameTestHelper h) {
        h.getLevel().setDayTime(6000);
        h.getLevel().setWeatherParameters(6000, 0, false, false);
        List<GolemEntity> sun = new ArrayList<>(), soul = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            sun.add(golem(h, "solar_core", "stub_legs", UUID.randomUUID(), new BlockPos(2 + i * 3, 2, 4)));
            soul.add(golem(h, "soul_core", "stub_legs", UUID.randomUUID(), new BlockPos(2 + i * 3, 2, 12)));
        }
        h.runAfterDelay(200, () -> {
            sun.forEach(g -> h.assertTrue(g.getPower() >= 10, "solar golem " + g.getId() + " has " + g.getPower() + " after 10 s of sun"));
            soul.forEach(g -> h.assertTrue(g.getPower() >= 3, "soul golem " + g.getId() + " has " + g.getPower() + " after 10 s"));
            h.succeed();
        });
    }

    /** Four redstone or one block fill any core by hand, and no more than that is taken. */
    @GameTest(template = "yard", batch = "charge_hand")
    public static void redstoneAndCoalChargeByHand(GameTestHelper h) {
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        String[] cores = {"redstone_core", "solar_core", "furnace_core", "soul_core", "lightning_core", "medic_core"};
        for (int i = 0; i < cores.length; i++) {
            GolemEntity g = golem(h, cores[i], "stub_legs", p.getUUID(), new BlockPos(2 + i * 2, 2, 8));
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(i % 2 == 0 ? Items.REDSTONE : Items.COAL, 10));
            g.interact(p, InteractionHand.MAIN_HAND);
            h.assertTrue(g.getPowerPercent() == 100, cores[i] + " is at " + g.getPowerPercent() + "%");
            h.assertTrue(p.getMainHandItem().getCount() == 6, cores[i] + " took " + (10 - p.getMainHandItem().getCount()));
            g.interact(p, InteractionHand.MAIN_HAND);
            h.assertTrue(p.getMainHandItem().getCount() == 6, "a full golem took more");
            g.addPower(-100000);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.REDSTONE_BLOCK, 2));
            g.interact(p, InteractionHand.MAIN_HAND);
            h.assertTrue(g.getPowerPercent() == 100 && p.getMainHandItem().getCount() == 1, "one block should fill it");
        }
        h.succeed();
    }

    /** An empty golem with wide legs walks to a redstone block and fills up, with no rule for it, in any mode. */
    @GameTest(template = "yard", timeoutTicks = 1200, batch = "charge_walk")
    public static void anEmptyGolemFindsItsOwnPower(GameTestHelper h) {
        h.setBlock(new BlockPos(14, 2, 8), Blocks.REDSTONE_BLOCK);
        GolemEntity a = golem(h, "solar_core", "tread_legs", UUID.randomUUID(), new BlockPos(3, 2, 5));
        GolemEntity b = golem(h, "furnace_core", "strider_legs", UUID.randomUUID(), new BlockPos(3, 2, 11));
        b.setJobOrder(JobOrder.DEFAULT);
        h.succeedWhen(() -> {
            h.assertTrue(a.getPowerPercent() >= 95, "rules golem at " + a.getPowerPercent() + "%");
            h.assertTrue(b.getPowerPercent() >= 95, "guard golem at " + b.getPowerPercent() + "%");
        });
    }
}
