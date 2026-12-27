package com.xtrip.golemgarage.gametest;

import com.xtrip.golemgarage.GolemGarage;
import com.xtrip.golemgarage.combat.PartDebris;
import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.entity.ModEntities;
import com.xtrip.golemgarage.golem.GolemData;
import com.xtrip.golemgarage.golem.GolemMaterials;
import com.xtrip.golemgarage.golem.GolemMemory;
import com.xtrip.golemgarage.golem.GolemRule;
import com.xtrip.golemgarage.golem.PartSlot;
import com.xtrip.golemgarage.item.GolemItem;
import com.xtrip.golemgarage.world.Raids;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** Wind-ups, finishing moves, flying parts, and what golems remember. */
@GameTestHolder(GolemGarage.MOD_ID)
@PrefixGameTestTemplate(false)
public class CombatTests {
    static GolemEntity golem(GameTestHelper h, String arms, BlockPos at, GolemRule.Action action) {
        CompoundTag tag = GolemData.preset(GolemMaterials.get("iron"), "sentry_head", "plated_chest", arms, "stub_legs", "redstone_core");
        tag.put("Rules", GolemRule.toTag(List.of(new GolemRule(GolemRule.Trigger.ALWAYS, 0, action))).get("Rules"));
        tag.putUUID("Owner", new UUID(8, 8));
        GolemEntity g = ModEntities.GOLEM.get().create(h.getLevel());
        g.importData(tag);
        g.moveTo(h.absoluteVec(Vec3.atBottomCenterOf(at)));
        h.getLevel().addFreshEntity(g);
        return g;
    }

    @GameTest(template = "yard", timeoutTicks = 200)
    public static void everyKindOfArmsWinsAFight(GameTestHelper h) {
        String[] arms = {"golem_fists", "grabber_claws", "hammer_arms", "scythe_arms", "shield_arms"};
        GolemEntity[] g = new GolemEntity[5];
        Husk[] z = new Husk[5];
        for (int i = 0; i < 5; i++) {
            g[i] = golem(h, arms[i], new BlockPos(2 + i * 3, 2, 5), GolemRule.Action.ATTACK_HOSTILE);
            z[i] = h.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(2 + i * 3, 2, 8));
        }
        h.succeedWhen(() -> {
            for (Husk k : z) {
                h.assertFalse(k.isAlive(), "a husk still stands");
            }
            int kills = 0, fin = 0;
            for (GolemEntity x : g) {
                kills += x.memory().count("kills");
                fin += x.memory().count("finishers");
            }
            h.assertTrue(kills == 5, "kills remembered: " + kills);
            h.assertTrue(fin > 0, "no finishing moves");
        });
    }

    @GameTest(template = "yard")
    public static void raidersComeApart(GameTestHelper h) {
        GolemEntity r = Raids.rogue(h.getLevel(), h.absolutePos(new BlockPos(8, 2, 8)), h.getLevel().random, false);
        r.hurt(h.getLevel().damageSources().magic(), r.getHealth() * 0.8f);
        h.assertTrue(r.getPart(PartSlot.ARMS) == null || r.getPart(PartSlot.HEAD) == null, "nothing came off");
        h.assertFalse(h.getLevel().getEntitiesOfClass(PartDebris.class, new AABB(r.blockPosition()).inflate(4)).isEmpty(), "no debris");
        r.discard();
        h.succeed();
    }

    @GameTest(template = "yard")
    public static void memoriesTravelWithTheGolem(GameTestHelper h) {
        GolemEntity a = golem(h, "golem_fists", new BlockPos(6, 2, 8), GolemRule.Action.WAIT);
        GolemEntity b = golem(h, "golem_fists", new BlockPos(9, 2, 8), GolemRule.Action.WAIT);
        h.assertFalse(a.memory().nick().isEmpty(), "no nickname");
        a.memory().feel(a, b, 40);
        a.setHealth(a.getMaxHealth() * 0.3f);
        a.tickCount = 5000;
        a.hurt(h.getLevel().damageSources().mobAttack(h.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(3, 2, 3))), 25);
        h.assertTrue(a.memory().scars() == 1, "no scar at " + a.getHealth() + "/" + a.getMaxHealth());
        GolemEntity c = ModEntities.GOLEM.get().create(h.getLevel());
        c.importData(GolemItem.data(GolemItem.createStack(a, false)));
        h.assertTrue(c.memory().scars() == 1 && c.memory().bond(b.getUUID()) == 40 && c.memory().nick().equals(a.memory().nick()), "forgot itself");
        CompoundTag page = c.memory().page();
        h.assertTrue(page.getList("Diary", 10).size() >= 3 && page.getList("Bonds", 10).size() == 1, "diary: " + page);
        h.assertTrue(a.memory().courage(a) > 1f, "friends don't help");
        h.assertTrue(GolemMemory.nameOf(c).equals(a.memory().nick()), "name");
        h.succeed();
    }
}
