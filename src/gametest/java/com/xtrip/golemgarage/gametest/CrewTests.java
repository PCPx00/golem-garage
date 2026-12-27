package com.xtrip.golemgarage.gametest;

import com.xtrip.golemgarage.GolemGarage;
import com.xtrip.golemgarage.colossus.Colossus;
import com.xtrip.golemgarage.colossus.ColossusEntity;
import com.xtrip.golemgarage.colossus.LinkCoreItem;
import com.xtrip.golemgarage.crew.Crew;
import com.xtrip.golemgarage.crew.CrewBoardBlockEntity;
import com.xtrip.golemgarage.crew.CrewBoardBlockEntity.Role;
import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.entity.ModEntities;
import com.xtrip.golemgarage.golem.GolemRule;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Crews sharing a yard, and three golems becoming one. */
@GameTestHolder(GolemGarage.MOD_ID)
@PrefixGameTestTemplate(false)
public class CrewTests {
    /** One board, three golems: the crop comes in, the litter is picked up, both end up in the chest, and a husk is dealt with. */
    @GameTest(template = "yard", timeoutTicks = 2400, batch = "crew")
    public static void aCrewRunsAYard(GameTestHelper h) {
        BlockPos board = new BlockPos(8, 2, 14), chest = new BlockPos(9, 2, 14);
        h.setBlock(chest, Blocks.CHEST);
        for (int x = 4; x < 10; x++) {
            h.setBlock(new BlockPos(x, 1, 5), Blocks.FARMLAND);
            h.setBlock(new BlockPos(x, 2, 5), ((CropBlock) Blocks.WHEAT).getStateForAge(7));
        }
        GolemEntity farmer = CombatTests.golem(h, "scythe_arms", new BlockPos(5, 2, 9), GolemRule.Action.WAIT);
        GolemEntity hauler = CombatTests.golem(h, "shield_arms", new BlockPos(8, 2, 9), GolemRule.Action.WAIT);
        GolemEntity fighter = CombatTests.golem(h, "hammer_arms", new BlockPos(11, 2, 9), GolemRule.Action.WAIT);
        for (GolemEntity g : List.of(farmer, hauler, fighter)) {
            g.setGroup(3);
        }
        for (int i = 0; i < 4; i++) {
            h.spawnItem(Items.COBBLESTONE, new BlockPos(11 + i % 2, 2, 5 + i)).setDeltaMovement(Vec3.ZERO);
        }
        // One hangs out of reach right by it; it has to give up on that and fetch the rest.
        net.minecraft.world.entity.item.ItemEntity high = h.spawnItem(Items.DIAMOND, new BlockPos(8, 7, 9));
        high.setNoGravity(true);
        high.setDeltaMovement(Vec3.ZERO);
        h.setBlock(board, Crew.BOARD.get());
        CrewBoardBlockEntity b = h.getBlockEntity(board);
        CompoundTag t = b.saveWithoutMetadata(h.getLevel().registryAccess());
        t.putUUID("Owner", new UUID(8, 8));
        t.putInt("Group", 3);
        t.putInt("Reach", 8 + 4);
        b.loadWithComponents(t, h.getLevel().registryAccess());
        h.runAfterDelay(5, () -> {
            b.plan(h.getLevel());
            h.assertTrue(farmer.crewRole() == Role.FARMER, "scythes are " + farmer.crewRole());
            h.assertTrue(fighter.crewRole() == Role.GUARD, "hammers are " + fighter.crewRole());
            h.assertTrue(hauler.crewRole() == Role.HAULER, "the third is " + hauler.crewRole());
            h.assertTrue(farmer.getRules().get(0).action() == GolemRule.Action.WAIT, "its own rules were overwritten");
        });
        Husk[] husk = new Husk[1];
        h.runAfterDelay(300, () -> husk[0] = h.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(14, 2, 11)));
        h.succeedWhen(() -> {
            ChestBlockEntity c = h.getBlockEntity(chest);
            h.assertTrue(c.countItem(Items.WHEAT) >= 5, "wheat in the chest: " + c.countItem(Items.WHEAT) + " / " + farmer.crewRole() + farmer.readSyncedStatus() + farmer.blockPosition().subtract(h.absolutePos(BlockPos.ZERO)) + farmer.getInventory().getItems() + " / " + hauler.crewRole() + hauler.readSyncedStatus() + hauler.getInventory().getItems() + " / " + fighter.readSyncedStatus() + h.getBlockState(new BlockPos(5,2,5)));
            h.assertTrue(c.countItem(Items.COBBLESTONE) == 4, "litter in the chest: " + c.countItem(Items.COBBLESTONE));
            h.assertTrue(husk[0] != null && !husk[0].isAlive(), "the husk still stands");
            h.setBlock(board, Blocks.AIR);
            h.assertTrue(farmer.crewRole() == null && farmer.workRules() == farmer.getRules(), "still in the crew without a board");
        });
    }

    @GameTest(template = "yard", timeoutTicks = 300, batch = "colossus")
    public static void threeGolemsBecomeOneAndBack(GameTestHelper h) {
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        p.setPos(h.absoluteVec(new Vec3(8.5, 2, 8.5)));
        List<GolemEntity> three = new ArrayList<>();
        ItemStack core = new ItemStack(Colossus.LINK_CORE.get());
        for (int i = 0; i < 2; i++) {
            three.add(CombatTests.golem(h, i == 0 ? "hammer_arms" : "golem_fists", new BlockPos(5 + i * 3, 2, 6), GolemRule.Action.WAIT));
        }
        three.forEach(g -> g.setOwnerUuid(p.getUUID()));
        h.assertTrue(LinkCoreItem.combine(h.getLevel(), p, core) != null, "two were enough");
        GolemEntity last = CombatTests.golem(h, "scythe_arms", new BlockPos(11, 2, 6), GolemRule.Action.WAIT);
        last.setOwnerUuid(p.getUUID());
        last.getInventory().setItem(0, new ItemStack(Items.EMERALD, 7));
        three.add(last);
        float sum = 0;
        for (GolemEntity g : three) {
            sum += g.getMaxHealth();
        }
        String err = LinkCoreItem.combine(h.getLevel(), p, core);
        h.assertTrue(err == null && core.isEmpty(), "didn't combine: " + err);
        ColossusEntity c = h.findOneEntity(Colossus.ENTITY.get());
        h.assertTrue(three.stream().allMatch(GolemEntity::isRemoved), "the golems are still there");
        h.assertTrue(c.getMaxHealth() > sum * 1.2f, "health " + c.getMaxHealth() + " from " + sum);
        Husk z = h.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(8, 2, 13));
        CompoundTag saved = new CompoundTag();
        c.saveWithoutId(saved);
        h.assertTrue(saved.getList("Golems", 10).size() == 3 && saved.contains("Core"), "wouldn't survive a save");
        h.runAfterDelay(ColossusEntity.ASSEMBLY + 160, () -> {
            h.assertFalse(z.isAlive(), "it doesn't guard on its own");
            c.hurt(h.getLevel().damageSources().magic(), 10000);
            h.assertTrue(c.isRemoved(), "still standing");
            List<GolemEntity> back = h.getEntities(ModEntities.GOLEM.get());
            h.assertTrue(back.size() == 3, back.size() + " golems came back");
            h.assertTrue(back.stream().anyMatch(g -> g.getInventory().countItem(Items.EMERALD) == 7), "the emeralds are gone");
            h.succeed();
        });
    }
}
