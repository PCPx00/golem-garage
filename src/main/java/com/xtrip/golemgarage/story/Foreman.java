package com.xtrip.golemgarage.story;

import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.world.Raids;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The Foreman, boss of the Foundry. It sleeps until someone walks in, then builds rogue golems on its four presses
 * while it fights. Presses also armor it; break them all and it reels, unprotected. It builds faster as it weakens
 * and slams the ground when you stay close.
 */
public final class Foreman {
    public static final String TAG = "golemgarage_foreman", BUILT = "golemgarage_built";
    private static final int MAX_BUILT = 5, SLAM_REACH = 6;

    private static final class State {
        int nextBuild = 60, building, slam = 100, winding, stunned;
        BlockPos press;
        int presses = -1;
    }

    private static final Map<GolemEntity, State> STATES = new WeakHashMap<>();

    private Foreman() {
    }

    public static GolemEntity spawn(ServerLevel level, BlockPos at, List<BlockPos> presses) {
        GolemEntity g = Raids.rogue(level, at, level.random, false);
        if (g == null) {
            return null;
        }
        var steel = com.xtrip.golemgarage.golem.GolemMaterials.get("steel");
        for (String s : new String[]{"visor_head", "furnace_chest", "hammer_arms", "strider_legs", "furnace_core"}) {
            g.equipPart(new com.xtrip.golemgarage.golem.PartInstance(com.xtrip.golemgarage.golem.PartShapes.get(s), steel));
        }
        g.setPaint(1);
        g.addTag(TAG);
        g.setCustomName(Component.translatable("entity.golemgarage.foreman").withStyle(ChatFormatting.GOLD));
        g.setCustomNameVisible(true);
        g.getAttribute(Attributes.SCALE).setBaseValue(1.9);
        g.getPersistentData().putLongArray("GGPresses", presses.stream().mapToLong(BlockPos::asLong).toArray());
        g.refresh();
        g.setHealth(g.getMaxHealth());
        g.setNoAi(true);
        return g;
    }

    private static State state(GolemEntity g) {
        return STATES.computeIfAbsent(g, k -> new State());
    }

    @Nullable
    private static BlockPos randomPress(GolemEntity g) {
        List<BlockPos> up = presses(g);
        return up.isEmpty() ? null : up.get(g.getRandom().nextInt(up.size()));
    }

    /** The presses still standing. */
    public static List<BlockPos> presses(GolemEntity g) {
        return java.util.Arrays.stream(g.getPersistentData().getLongArray("GGPresses")).mapToObj(BlockPos::of)
                .filter(p -> g.level().getBlockState(p).is(StoryContent.FOUNDRY_PRESS.get())).toList();
    }

    /** Hits do 40% while any press stands. */
    public static float soften(GolemEntity g, float amount) {
        if (presses(g).isEmpty()) {
            return state(g).stunned > 0 ? amount * 1.5f : amount;
        }
        if (g.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.ENCHANTED_HIT, g.getX(), g.getY(0.6), g.getZ(), 10, 0.8, 0.9, 0.8, 0.1);
        }
        return amount * 0.4f;
    }

    public static void tick(GolemEntity g) {
        ServerLevel level = (ServerLevel) g.level();
        if (g.isNoAi()) {
            if (g.tickCount % 10 == 0) {
                Player p = level.getNearestPlayer(g, 13);
                if (p != null && !p.isSpectator()) {
                    wake(level, g);
                }
            }
            return;
        }
        State s = state(g);
        if (g.tickCount % 10 == 0) {
            int n = presses(g).size();
            if (s.presses > 0 && n < s.presses) {
                say(level, g, n == 0 ? "golemgarage.foreman.no_presses" : "golemgarage.foreman.press_down", n);
                if (n == 0) {
                    s.stunned = 120;
                    s.building = 0;
                    g.playSound(com.xtrip.golemgarage.ModSounds.GOLEM_BREAKDOWN.get(), 2f, 0.7f);
                }
            }
            s.presses = n;
        }
        if (s.stunned > 0) {
            s.stunned--;
            g.getNavigation().stop();
            g.setTarget(null);
            if (s.stunned % 4 == 0) {
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, g.getX(), g.getY(0.8), g.getZ(), 8, 0.8, 0.8, 0.8, 0.2);
            }
            return;
        }
        float hp = g.getHealth() / g.getMaxHealth();
        buildTick(level, g, s, hp);
        slamTick(level, g, s, hp);
    }

    private static void wake(ServerLevel level, GolemEntity g) {
        g.setNoAi(false);
        g.playSound(SoundEvents.RAID_HORN.value(), 32f, 0.6f);
        g.playSound(com.xtrip.golemgarage.ModSounds.GARAGE_START.get(), 2f, 0.6f);
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(g) < 40 * 40) {
                Story.title(p, Component.translatable("entity.golemgarage.foreman").withStyle(ChatFormatting.GOLD),
                        Component.translatable("golemgarage.foreman.wake").withStyle(ChatFormatting.GRAY));
            }
        }
        say(level, g, "golemgarage.foreman.hint");
    }

    private static void say(ServerLevel level, GolemEntity g, String key, Object... args) {
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(g) < 40 * 40) {
                p.sendSystemMessage(Component.translatable(key, args).withStyle(ChatFormatting.YELLOW));
            }
        }
    }

    private static void buildTick(ServerLevel level, GolemEntity g, State s, float hp) {
        if (s.building > 0) {
            Vec3 c = Vec3.atCenterOf(s.press);
            level.sendParticles(ParticleTypes.LAVA, c.x, c.y + 1, c.z, 1, 0.3, 0.2, 0.3, 0);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y + 1, c.z, 4, 0.3, 0.6, 0.3, 0.1);
            if (s.building % 10 == 0) {
                level.playSound(null, s.press, SoundEvents.ANVIL_USE, g.getSoundSource(), 0.7f, 0.7f);
            }
            if (--s.building == 0 && level.getBlockState(s.press).is(StoryContent.FOUNDRY_PRESS.get())) {
                Vec3 in = g.position().subtract(c).multiply(1, 0, 1).normalize().scale(2);
                GolemEntity r = Raids.rogue(level, BlockPos.containing(c.add(in)).atY(s.press.getY()), level.random, false);
                if (r != null) {
                    r.addTag(BUILT);
                    r.setTarget(g.getTarget());
                }
                level.playSound(null, s.press, com.xtrip.golemgarage.ModSounds.GARAGE_DONE.get(), g.getSoundSource(), 1f, 0.6f);
            }
            return;
        }
        if (--s.nextBuild > 0) {
            return;
        }
        s.nextBuild = hp < 0.33f ? 90 : hp < 0.66f ? 140 : 200;
        int have = level.getEntitiesOfClass(GolemEntity.class, g.getBoundingBox().inflate(30), e -> e.getTags().contains(BUILT)).size();
        s.press = randomPress(g);
        if (s.press != null && have < MAX_BUILT) {
            s.building = 40;
        }
    }

    private static void slamTick(ServerLevel level, GolemEntity g, State s, float hp) {
        if (s.winding > 0) {
            g.getNavigation().stop();
            for (int i = 0; i < 10; i++) {
                double a = g.getRandom().nextDouble() * Math.PI * 2;
                level.sendParticles(ParticleTypes.CRIT, g.getX() + Math.cos(a) * SLAM_REACH, g.getY() + 0.2,
                        g.getZ() + Math.sin(a) * SLAM_REACH, 1, 0, 0, 0, 0);
            }
            if (--s.winding == 0) {
                g.playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.5f, 0.6f);
                level.sendParticles(ParticleTypes.EXPLOSION, g.getX(), g.getY() + 0.3, g.getZ(), 14, 3, 0.2, 3, 0);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(g.position(), g.position()).inflate(SLAM_REACH, 3, SLAM_REACH),
                        e -> e != g && g.distanceToSqr(e) < SLAM_REACH * SLAM_REACH && !(e instanceof GolemEntity o && o.isRogue()))) {
                    if (e.hurt(level.damageSources().mobAttack(g), hp < 0.33f ? 14 : 10)) {
                        Vec3 out = e.position().subtract(g.position()).multiply(1, 0, 1).normalize();
                        e.push(out.x * 0.9, 0.5, out.z * 0.9);
                        e.hurtMarked = true;
                    }
                }
            }
            return;
        }
        if (--s.slam <= 0) {
            LivingEntity t = g.getTarget();
            if (t != null && g.distanceToSqr(t) < 5.5 * 5.5) {
                s.winding = 24;
                s.slam = hp < 0.33f ? 100 : 160;
                g.playSound(SoundEvents.IRON_GOLEM_REPAIR, 2f, 0.5f);
            } else {
                s.slam = 10;
            }
        }
    }

    /** Its golems fall apart with it, and it leaves its heart behind. */
    public static void down(ServerLevel level, GolemEntity g) {
        for (GolemEntity r : level.getEntitiesOfClass(GolemEntity.class, g.getBoundingBox().inflate(40), e -> e != g && e.getTags().contains(BUILT))) {
            r.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
        }
        Story.foremanDown(level, g);
    }

    public static void loot(GolemEntity g) {
        g.spawnAtLocation(new ItemStack(StoryContent.FOUNDRY_HEART_ITEM.get()));
        g.spawnAtLocation(new ItemStack(Items.NETHERITE_INGOT, 2));
        g.spawnAtLocation(new ItemStack(com.xtrip.golemgarage.item.ModItems.STEEL_INGOT.get(), 24));
        var netherite = com.xtrip.golemgarage.golem.GolemMaterials.get("netherite");
        g.spawnAtLocation(com.xtrip.golemgarage.item.PartItem.create(com.xtrip.golemgarage.golem.PartShapes.get("hammer_arms"), netherite));
    }
}
