package com.xtrip.golemgarage.gametest;

import com.xtrip.golemgarage.GolemGarage;
import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.entity.ModEntities;
import com.xtrip.golemgarage.golem.GolemData;
import com.xtrip.golemgarage.golem.GolemMaterials;
import com.xtrip.golemgarage.item.ModItems;
import com.xtrip.golemgarage.story.Foreman;
import com.xtrip.golemgarage.story.Sites;
import com.xtrip.golemgarage.story.Story;
import com.xtrip.golemgarage.story.StoryContent;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** The Foundry story: waking the buried golem, every site going up, and the boss. */
@GameTestHolder(GolemGarage.MOD_ID)
@PrefixGameTestTemplate(false)
public class StoryTests {
    @GameTest(template = "yard")
    public static void theBuriedGolemWakes(GameTestHelper h) {
        GolemEntity g = ModEntities.GOLEM.get().create(h.getLevel());
        g.importData(GolemData.preset(GolemMaterials.get("copper"), "sentry_head", "plated_chest", "golem_fists", "stub_legs", "redstone_core"));
        g.moveTo(h.absoluteVec(new Vec3(8.5, 2, 8.5)));
        g.setDerelict(Story.BURIED);
        h.getLevel().addFreshEntity(g);
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        for (int i = 0; i < Story.DIGS; i++) {
            g.interact(p, InteractionHand.MAIN_HAND);
        }
        h.assertTrue(g.derelict() == Story.WRECKED, "not dug out: " + g.derelict());
        g.interact(p, InteractionHand.MAIN_HAND);
        h.assertTrue(g.derelict() == Story.WRECKED, "patched for nothing");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SCRAP.get(), 10));
        g.interact(p, InteractionHand.MAIN_HAND);
        h.assertTrue(p.getMainHandItem().getCount() == 10 - Story.SCRAP_NEEDED, "scrap not used");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.REDSTONE, 4));
        g.interact(p, InteractionHand.MAIN_HAND);
        h.assertTrue(g.derelict() == 0 && p.getUUID().equals(g.getOwnerUuid()) && !g.isNoAi(), "didn't wake");
        h.assertTrue(p.getInventory().countItem(StoryContent.FIELD_RADIO.get()) == 1, "no radio");
        h.succeed();
    }

    @GameTest(template = "yard", timeoutTicks = 400, batch = "sites")
    public static void everySiteGoesUp(GameTestHelper h) {
        ServerLevel l = h.getLevel();
        for (int ch = 0; ch <= 5; ch++) {
            BlockPos at = h.absolutePos(new BlockPos(0, 2, 0)).offset(600 + ch * 80, 0, 600);
            l.getChunkSource().addRegionTicket(net.minecraft.server.level.TicketType.PORTAL, new net.minecraft.world.level.ChunkPos(at), 4, at);
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    l.getChunk((at.getX() >> 4) + x, (at.getZ() >> 4) + z);
                }
            }
            BlockPos c = Sites.ground(l, at, Sites.radius(ch), false);
            h.assertTrue(c != null, "no ground for site " + ch);
            Sites.build(l, c, ch, l.random);
            if (ch >= 1 && ch <= 4) {
                h.assertTrue(l.getBlockState(c).is(StoryContent.BLACK_BOX.get()), "no black box at site " + ch);
            }
            h.assertTrue(Sites.ground(l, at, Sites.radius(ch), true) == null, "site " + ch + " could be built on again");
        }
        h.succeed();
    }

    /** Presses armor the Foreman and build its golems; without them it takes full damage. */
    @GameTest(template = "yard", timeoutTicks = 500, batch = "foreman")
    public static void theForemanBuildsUntilItsPressesBreak(GameTestHelper h) {
        BlockPos a = new BlockPos(3, 2, 3), b = new BlockPos(13, 2, 13);
        h.setBlock(a, StoryContent.FOUNDRY_PRESS.get());
        h.setBlock(b, StoryContent.FOUNDRY_PRESS.get());
        GolemEntity f = Foreman.spawn(h.getLevel(), h.absolutePos(new BlockPos(8, 2, 8)), List.of(h.absolutePos(a), h.absolutePos(b)));
        h.assertTrue(f.getMaxHealth() == 420f, "health " + f.getMaxHealth());
        f.setNoAi(false);
        float hp = f.getHealth();
        f.hurt(h.getLevel().damageSources().magic(), 50);
        float soft = hp - f.getHealth();
        h.assertTrue(soft < 21, "presses don't protect it: " + soft);
        h.runAfterDelay(260, () -> {
            int built = h.getLevel().getEntitiesOfClass(GolemEntity.class, new AABB(f.blockPosition()).inflate(20), e -> e.getTags().contains(Foreman.BUILT)).size();
            h.assertTrue(built >= 1, "built nothing");
            h.destroyBlock(a);
            h.destroyBlock(b);
        });
        h.runAfterDelay(300, () -> {
            float before = f.getHealth();
            f.hurt(h.getLevel().damageSources().magic(), 50);
            h.assertTrue(before - f.getHealth() >= 50, "still protected: " + (before - f.getHealth()));
            f.hurt(h.getLevel().damageSources().genericKill(), 100000);
            h.assertTrue(h.getLevel().getEntitiesOfClass(GolemEntity.class, new AABB(h.absolutePos(new BlockPos(8, 2, 8))).inflate(20), e -> e.isAlive() && e.getTags().contains(Foreman.BUILT)).isEmpty(), "its golems live on");
            h.assertItemEntityPresent(StoryContent.FOUNDRY_HEART_ITEM.get());
            h.succeed();
        });
    }

}
