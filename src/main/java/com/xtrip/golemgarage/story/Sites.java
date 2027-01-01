package com.xtrip.golemgarage.story;

import com.xtrip.golemgarage.block.ModBlocks;
import com.xtrip.golemgarage.deco.DecoBlocks;
import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.entity.ModEntities;
import com.xtrip.golemgarage.entity.RigEntity;
import com.xtrip.golemgarage.entity.RigVariant;
import com.xtrip.golemgarage.golem.GolemData;
import com.xtrip.golemgarage.golem.GolemMaterials;
import com.xtrip.golemgarage.item.ModItems;
import com.xtrip.golemgarage.world.Raids;
import com.xtrip.golemgarage.world.Salvage;
import com.xtrip.golemgarage.world.Scrap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Puts up the story's places when a player gets near them: the buried golem, four signal sites and the Foundry. */
public final class Sites {
    private static final int[] RADIUS = {5, 5, 11, 7, 11, 15};

    private Sites() {
    }

    public static int radius(int chapter) {
        return RADIUS[Math.max(0, Math.min(5, chapter))];
    }

    /**
     * The middle of a dry, fairly level square of this radius with nobody's things in it, or null. When forced it
     * takes water and hills too (the site then stands on a platform) but still never touches a place with containers,
     * beds or machines.
     */
    @Nullable
    public static BlockPos ground(ServerLevel level, BlockPos c, int r, boolean force) {
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE, sum = 0, n = 0;
        for (int dx = -r; dx <= r; dx += Math.max(1, r / 3)) {
            for (int dz = -r; dz <= r; dz += Math.max(1, r / 3)) {
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX() + dx, c.getZ() + dz);
                if (!force && !level.getFluidState(new BlockPos(c.getX() + dx, y - 1, c.getZ() + dz)).isEmpty()) {
                    return null;
                }
                min = Math.min(min, y);
                max = Math.max(max, y);
                sum += y;
                n++;
            }
        }
        int y = Math.round(sum / (float) n);
        if (!force && max - min > 4 || y <= level.getMinBuildHeight() + 2) {
            return null;
        }
        for (int cx = c.getX() - r - 2 >> 4; cx <= c.getX() + r + 2 >> 4; cx++) {
            for (int cz = c.getZ() - r - 2 >> 4; cz <= c.getZ() + r + 2 >> 4; cz++) {
                for (BlockPos p : level.getChunk(cx, cz).getBlockEntities().keySet()) {
                    if (Math.abs(p.getX() - c.getX()) <= r + 2 && Math.abs(p.getZ() - c.getZ()) <= r + 2 && Math.abs(p.getY() - y) < 24) {
                        return null;
                    }
                }
            }
        }
        return new BlockPos(c.getX(), y, c.getZ());
    }

    public static void build(ServerLevel level, BlockPos c, int chapter, RandomSource rnd) {
        switch (chapter) {
            case 0 -> buried(level, c, rnd);
            case 1 -> relay(level, c, rnd);
            case 2 -> convoy(level, c, rnd);
            case 3 -> lab(level, c, rnd);
            case 4 -> graveyard(level, c, rnd);
            default -> foundry(level, c, rnd);
        }
    }

    // =================================================================== helpers
    private static void set(ServerLevel l, BlockPos p, Block b) {
        l.setBlock(p, b.defaultBlockState(), 2);
    }

    private static void set(ServerLevel l, BlockPos p, BlockState s) {
        l.setBlock(p, s, 3);
    }

    private static Block any(RandomSource rnd, Block... of) {
        return of[rnd.nextInt(of.length)];
    }

    /** Levels a round (or square) yard: ground at c.y - 1, air above, a footing under any drop. */
    private static void level(ServerLevel l, BlockPos c, int r, int height, boolean round, RandomSource rnd, Block... floor) {
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (round && dx * dx + dz * dz > r * r + r) {
                    continue;
                }
                for (int dy = height; dy >= 0; dy--) {
                    BlockPos p = c.offset(dx, dy, dz);
                    if (!l.getBlockState(p).isAir()) {
                        set(l, p, Blocks.AIR);
                    }
                }
                set(l, c.offset(dx, -1, dz), any(rnd, floor));
                for (int dy = 2; dy < 14; dy++) {
                    BlockPos p = c.offset(dx, -dy, dz);
                    if (l.getBlockState(p).isSolid()) {
                        break;
                    }
                    set(l, p, dy < 4 ? Blocks.DIRT : Blocks.COBBLESTONE);
                }
            }
        }
    }

    private static void crate(ServerLevel l, BlockPos p, RandomSource rnd, List<ItemStack> items) {
        set(l, p, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        if (l.getBlockEntity(p) instanceof Container box) {
            int slot = 0;
            for (ItemStack s : items) {
                if (slot < box.getContainerSize()) {
                    box.setItem(slot, s);
                    slot += 1 + rnd.nextInt(2);
                }
            }
        }
    }

    private static void box(ServerLevel l, BlockPos p, int chapter) {
        set(l, p, StoryContent.BLACK_BOX.get().defaultBlockState().setValue(BlackBoxBlock.CHAPTER, chapter));
    }

    private static void guards(ServerLevel l, BlockPos c, int n, int r, RandomSource rnd) {
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n + rnd.nextDouble();
            BlockPos p = c.offset((int) Math.round(Math.cos(a) * r), 0, (int) Math.round(Math.sin(a) * r));
            GolemEntity g = Raids.rogue(l, p, rnd, false);
            if (g != null) {
                g.addTag("golemgarage_guard");
            }
        }
    }

    private static void wreck(ServerLevel l, BlockPos p, float yaw, RigVariant v, RandomSource rnd) {
        RigEntity rig = ModEntities.RIG.get().create(l);
        if (rig != null) {
            rig.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, yaw, 0);
            rig.finalizeSpawn(l, l.getCurrentDifficultyAt(p), MobSpawnType.STRUCTURE, null);
            rig.setVariant(v);
            rig.setFuel(0);
            rig.setHealth(8 + rnd.nextInt(12));
            l.addFreshEntity(rig);
        }
    }

    /** Pikes standing in a ring, spikes and rags against the sky, with a fire by every other one. */
    private static void pikes(ServerLevel l, BlockPos c, int n, double r, RandomSource rnd) {
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * (i + 0.5) / n;
            BlockPos p = c.offset((int) Math.round(Math.cos(a) * r), 0, (int) Math.round(Math.sin(a) * r));
            if (l.getBlockState(p).isAir() && l.getBlockState(p.below()).isSolid()) {
                Scrap.pike(l, p, 3 + rnd.nextInt(3), rnd);
                BlockPos f = p.offset(p.getX() < c.getX() ? 1 : -1, 0, 0);
                if (i % 2 == 0 && l.getBlockState(f).isAir()) {
                    set(l, f, Scrap.drum(true));
                }
            }
        }
    }

    // =================================================================== the opening
    /** A shallow crater with a golem sunk to its chest, a supply barrel with what it takes, and a fire that smokes. */
    private static void buried(ServerLevel l, BlockPos c, RandomSource rnd) {
        level(l, c, 4, 6, true, rnd, Blocks.COARSE_DIRT, Blocks.COARSE_DIRT, Blocks.ROOTED_DIRT, Blocks.GRAVEL);
        CompoundTag tag = GolemData.preset(GolemMaterials.get("copper"), "sentry_head", "plated_chest", "golem_fists", "stub_legs", "redstone_core");
        GolemEntity g = ModEntities.GOLEM.get().create(l);
        if (g != null) {
            g.importData(tag);
            for (var part : g.getEquipped().values()) {
                part.wear(part.maxDurability() * 8 / 10);
                for (int i = 0; i < 3; i++) {
                    part.oxidize();
                }
            }
            g.refresh();
            Vec3 at = Vec3.atBottomCenterOf(c);
            g.moveTo(at.x, at.y, at.z, rnd.nextFloat() * 360, 0);
            g.setYBodyRot(g.getYRot());
            g.setYHeadRot(g.getYRot());
            g.setDerelict(Story.BURIED);
            l.addFreshEntity(g);
        }
        set(l, c.offset(3, -1, 0), Blocks.HAY_BLOCK);
        set(l, c.offset(3, 0, 0), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, true));
        crate(l, c.offset(-2, 0, 2), rnd, List.of(new ItemStack(ModItems.SCRAP.get(), Story.SCRAP_NEEDED + 4),
                new ItemStack(Items.REDSTONE, Story.DUST_NEEDED + 4), new ItemStack(Items.IRON_SHOVEL), new ItemStack(Items.BREAD, 5),
                new ItemStack(ModItems.REPAIR_KIT.get(), 1)));
        BlockPos sign = c.offset(-1, 0, 3);
        set(l, sign, Blocks.SPRUCE_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, 0));
        if (l.getBlockEntity(sign) instanceof SignBlockEntity s) {
            s.updateText(t -> t.setMessage(0, Component.translatable("golemgarage.story.sign.1"))
                    .setMessage(1, Component.translatable("golemgarage.story.sign.2"))
                    .setMessage(2, Component.translatable("golemgarage.story.sign.3"))
                    .setMessage(3, Component.literal("- M.")), true);
        }
        set(l, c.offset(2, 0, -2), DecoBlocks.OIL_DRUMS.get("rust").get());
        set(l, c.offset(-3, 0, -1), DecoBlocks.TYRE_STACK.get());
    }

    // =================================================================== signal sites
    private static void relay(ServerLevel l, BlockPos c, RandomSource rnd) {
        level(l, c, 5, 18, false, rnd, Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.GRAVEL);
        for (int y = 0; y < 15; y++) {
            int w = y < 5 ? 2 : y < 10 ? 1 : 0;
            for (int sx = -1; sx <= 1; sx += 2) {
                for (int sz = -1; sz <= 1; sz += 2) {
                    set(l, c.offset(sx * w, y, sz * w), y % 5 == 0 ? Blocks.IRON_BLOCK : w == 0 ? Blocks.CHAIN : Blocks.IRON_BARS);
                }
            }
            if (w > 0 && y % 5 == 4) {
                for (int d = -w; d <= w; d++) {
                    set(l, c.offset(d, y, -w), Blocks.IRON_BARS);
                    set(l, c.offset(d, y, w), Blocks.IRON_BARS);
                    set(l, c.offset(-w, y, d), Blocks.IRON_BARS);
                    set(l, c.offset(w, y, d), Blocks.IRON_BARS);
                }
            }
        }
        set(l, c.above(15), Blocks.REDSTONE_BLOCK);
        set(l, c.above(16), Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, true));
        set(l, c.above(17), Blocks.LIGHTNING_ROD);
        pikes(l, c, 4, 6.4, rnd);
        box(l, c, 1);
        crate(l, c.offset(4, 0, 4), rnd, Salvage.crate(rnd, false));
        crate(l, c.offset(-4, 0, 4), rnd, List.of(new ItemStack(ModItems.REPAIR_KIT.get(), 2), new ItemStack(Items.REDSTONE, 12), new ItemStack(Items.COAL, 8)));
        guards(l, c, 3, 4, rnd);
    }

    private static void convoy(ServerLevel l, BlockPos c, RandomSource rnd) {
        level(l, c, 11, 7, true, rnd, Blocks.GRAVEL, Blocks.COARSE_DIRT, Blocks.COARSE_DIRT, Blocks.PACKED_MUD);
        for (int x = -11; x <= 11; x++) {
            for (int z = -2; z <= 2; z++) {
                set(l, c.offset(x, -1, z), z == 0 && x % 3 != 0 ? Blocks.YELLOW_CONCRETE_POWDER : any(rnd, Blocks.GRAY_CONCRETE_POWDER, Blocks.GRAVEL, Blocks.GRAY_CONCRETE_POWDER));
            }
        }
        wreck(l, c.offset(-7, 0, 1), 70, RigVariant.WAR_RIG, rnd);
        wreck(l, c.offset(1, 0, -5), 160, RigVariant.JUGGERNAUT, rnd);
        wreck(l, c.offset(7, 0, 3), 250, RigVariant.INTERCEPTOR, rnd);
        for (int i = 0; i < 6; i++) {
            BlockPos p = c.offset(rnd.nextInt(17) - 8, 0, (rnd.nextBoolean() ? 1 : -1) * (4 + rnd.nextInt(4)));
            if (l.getBlockState(p).isAir()) {
                set(l, p, any(rnd, DecoBlocks.OIL_DRUMS.get("red").get(), DecoBlocks.OIL_DRUMS.get("blue").get(), DecoBlocks.TYRE_STACK.get(), Blocks.CAMPFIRE));
            }
        }
        pikes(l, c, 7, 10, rnd);
        Scrap.ribs(l, c.offset(-2, 0, 6), Direction.EAST, 3);
        box(l, c, 2);
        crate(l, c.offset(4, 0, -2), rnd, Salvage.crate(rnd, true));
        crate(l, c.offset(-4, 0, 3), rnd, List.of(new ItemStack(DecoBlocks.JERRY_CAN.get()), new ItemStack(ModItems.TYRE.get(), 6),
                new ItemStack(ModItems.SCRAP.get(), 20), new ItemStack(ModItems.RIG_RAM.get())));
        guards(l, c, 4, 7, rnd);
    }

    private static void lab(ServerLevel l, BlockPos c, RandomSource rnd) {
        level(l, c, 7, 8, false, rnd, Blocks.SMOOTH_STONE, Blocks.SMOOTH_STONE, Blocks.POLISHED_ANDESITE);
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                boolean wall = Math.abs(dx) == 5 || Math.abs(dz) == 5;
                for (int y = 0; y <= 4; y++) {
                    if (y == 4) {
                        set(l, c.offset(dx, y, dz), (dx + 20) % 4 == 0 && (dz + 20) % 4 == 0 ? Blocks.SEA_LANTERN : any(rnd, Blocks.DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_TILES));
                    } else if (wall && !(dz == 5 && Math.abs(dx) <= 1 && y < 3)) {
                        set(l, c.offset(dx, y, dz), y == 2 && Math.abs(dx) != 5 && dx % 2 == 0 ? ModBlocks.GARAGE_WINDOW.get()
                                : rnd.nextInt(4) == 0 ? Scrap.plate(rnd).getBlock() : any(rnd, Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS));
                    }
                }
            }
        }
        // Three golem cradles in a row, one test stand, and the workbenches.
        for (int i = -1; i <= 1; i++) {
            set(l, c.offset(i * 3, 0, -4), ModBlocks.GOLEM_DOCK.get());
            set(l, c.offset(i * 3, 3, -4), Blocks.CHAIN);
        }
        set(l, c.offset(-4, 0, 0), ModBlocks.FABRICATOR.get());
        set(l, c.offset(4, 0, 0), DecoBlocks.WORKBENCH.get());
        set(l, c.offset(4, 0, 1), Blocks.SMITHING_TABLE);
        Scrap.skull(l, c.offset(0, 3, 6), Direction.SOUTH);
        pikes(l, c, 4, 9, rnd);
        box(l, c, 3);
        crate(l, c.offset(-4, 0, 3), rnd, List.of(new ItemStack(com.xtrip.golemgarage.colossus.Colossus.LINK_CORE.get()), Salvage.brokenGolem(rnd, true), new ItemStack(ModItems.MODULE_CASING.get(), 3),
                new ItemStack(ModItems.STEEL_INGOT.get(), 12), new ItemStack(Items.DIAMOND, 2)));
        crate(l, c.offset(4, 0, 3), rnd, Salvage.crate(rnd, true));
        guards(l, c, 5, 6, rnd);
    }

    private static void graveyard(ServerLevel l, BlockPos c, RandomSource rnd) {
        level(l, c, 11, 12, true, rnd, Blocks.SOUL_SOIL, Blocks.COARSE_DIRT, Blocks.BASALT, Blocks.GRAVEL);
        // Two dead titans: a ribcage of iron and one reaching arm each.
        for (int side = -1; side <= 1; side += 2) {
            BlockPos o = c.offset(side * 6, 0, 0);
            for (int z = -4; z <= 4; z += 2) {
                for (int y = 0; y < 4; y++) {
                    set(l, o.offset(-2, y, z), any(rnd, Blocks.WEATHERED_COPPER, Blocks.OXIDIZED_COPPER, Blocks.IRON_BLOCK));
                    set(l, o.offset(2, y, z), any(rnd, Blocks.WEATHERED_COPPER, Blocks.OXIDIZED_COPPER, Blocks.IRON_BLOCK));
                }
                set(l, o.offset(-1, 4, z), Blocks.OXIDIZED_CUT_COPPER);
                set(l, o.offset(0, 4, z), Blocks.OXIDIZED_CUT_COPPER);
                set(l, o.offset(1, 4, z), Blocks.OXIDIZED_CUT_COPPER);
            }
            for (int z = -4; z <= 4; z++) {
                set(l, o.offset(0, 0, z), Blocks.OXIDIZED_COPPER);
            }
            set(l, o.offset(0, 0, -6), DecoBlocks.TITAN_HEAD.get());
            for (int y = 0; y < 6; y++) {
                set(l, o.offset(0, y, 7), y == 5 ? Blocks.IRON_BLOCK : Blocks.OXIDIZED_COPPER);
            }
        }
        for (int i = 0; i < 6; i++) {
            BlockPos p = c.offset(rnd.nextInt(7) - 3, 0, rnd.nextInt(17) - 8);
            if (l.getBlockState(p).isAir() && !p.equals(c)) {
                set(l, p.below(), Blocks.SOUL_SOIL);
                set(l, p, Blocks.SOUL_LANTERN);
            }
        }
        pikes(l, c, 6, 10, rnd);
        box(l, c, 4);
        crate(l, c.offset(3, 0, 3), rnd, Salvage.crate(rnd, true));
        crate(l, c.offset(-3, 0, -3), rnd, List.of(new ItemStack(Items.GOLDEN_APPLE, 2), new ItemStack(ModItems.REPAIR_KIT.get(), 6),
                new ItemStack(ModItems.STEEL_INGOT.get(), 16), new ItemStack(ModItems.RIG_PLATING.get())));
        Raids.rogue(l, c.offset(0, 0, -4), rnd, true);
        guards(l, c, 2, 5, rnd);
    }

    private static void foundry(ServerLevel l, BlockPos c, RandomSource rnd) {
        int r = 14;
        level(l, c, r + 1, 12, false, rnd, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS, Blocks.POLISHED_DEEPSLATE);
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                boolean wall = Math.abs(dx) == r || Math.abs(dz) == r;
                boolean gate = dz == r && Math.abs(dx) <= 2;
                for (int y = 0; y < 9; y++) {
                    if (wall && !(gate && y < 5)) {
                        boolean pillar = (dx + 28) % 7 == 0 && (dz + 28) % 7 == 0;
                        set(l, c.offset(dx, y, dz), pillar ? Blocks.WAXED_EXPOSED_COPPER : y == 6 && (dx + dz) % 3 != 0 ? Blocks.ORANGE_STAINED_GLASS
                                : rnd.nextInt(4) == 0 ? Scrap.plate(rnd).getBlock() : any(rnd, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS, Blocks.DEEPSLATE_BRICKS));
                    }
                }
                // Roof girders, open to the sky between them.
                if (!wall && (dx % 7 == 0 || dz % 7 == 0)) {
                    set(l, c.offset(dx, 9, dz), Blocks.DEEPSLATE_TILES);
                }
            }
        }
        // Spikes of chain and iron along the walls, a skull over the gate.
        for (int d = -r; d <= r; d += 4) {
            for (BlockPos p : new BlockPos[]{c.offset(d, 9, -r), c.offset(d, 9, r), c.offset(-r, 9, d), c.offset(r, 9, d)}) {
                set(l, p, Blocks.IRON_BARS);
                set(l, p.above(), Blocks.LIGHTNING_ROD);
            }
        }
        Scrap.skull(l, c.offset(0, 6, r + 1), Direction.SOUTH);
        for (int s = -1; s <= 1; s += 2) {
            Scrap.pike(l, c.offset(s * 4, 0, r + 1), 5, rnd);
        }
        // Molten channels under gratings, crossing in front of the presses.
        for (int d = -12; d <= 12; d++) {
            for (int s = -1; s <= 1; s += 2) {
                for (BlockPos p : new BlockPos[]{c.offset(d, -1, s * 9), c.offset(s * 9, -1, d)}) {
                    set(l, p.below(), Blocks.POLISHED_BLACKSTONE);
                    set(l, p, d % 4 == 0 ? Blocks.MAGMA_BLOCK : Blocks.SHROOMLIGHT);
                }
            }
        }
        List<BlockPos> presses = new ArrayList<>();
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                BlockPos p = c.offset(sx * 9, 0, sz * 9);
                set(l, p, StoryContent.FOUNDRY_PRESS.get());
                presses.add(p);
                for (int y = 5; y < 9; y++) {
                    set(l, p.above(y), y == 5 ? Blocks.PISTON.defaultBlockState().setValue(net.minecraft.world.level.block.piston.PistonBaseBlock.FACING, Direction.DOWN)
                            : Blocks.CHAIN.defaultBlockState());
                }
            }
        }
        for (int x = -12; x <= 12; x += 6) {
            set(l, c.offset(x, 0, -12), any(rnd, DecoBlocks.OIL_DRUMS.get("rust").get(), Blocks.BLAST_FURNACE, Blocks.ANVIL));
        }
        crate(l, c.offset(-12, 0, 12), rnd, Salvage.crate(rnd, true));
        crate(l, c.offset(12, 0, 12), rnd, List.of(new ItemStack(Items.GOLDEN_APPLE, 3), new ItemStack(ModItems.REPAIR_KIT.get(), 8), new ItemStack(Items.ARROW, 48)));
        Foreman.spawn(l, c.offset(0, 0, -5), presses);
    }
}
