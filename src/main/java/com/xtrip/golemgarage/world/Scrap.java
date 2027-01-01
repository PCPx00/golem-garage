package com.xtrip.golemgarage.world;

import com.xtrip.golemgarage.deco.DecoBlocks;
import com.xtrip.golemgarage.deco.OilDrumBlock;
import com.xtrip.golemgarage.deco.TyreStackBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.state.BlockState;

/** What people out here build with: rusted plate, old timber, drums, tyres, pikes and bones. */
public final class Scrap {
    private static final Block[] PLATE = {Blocks.WAXED_EXPOSED_CUT_COPPER, Blocks.WAXED_EXPOSED_COPPER, Blocks.BROWN_TERRACOTTA, Blocks.WAXED_EXPOSED_CUT_COPPER,
            Blocks.STRIPPED_DARK_OAK_LOG, Blocks.SPRUCE_PLANKS, Blocks.POLISHED_BASALT, Blocks.WAXED_WEATHERED_CUT_COPPER, Blocks.BLACK_TERRACOTTA, Blocks.DARK_OAK_PLANKS};

    private Scrap() {
    }

    /** A solid wall block: no two walls come out the same. */
    public static BlockState plate(RandomSource rnd) {
        return PLATE[rnd.nextInt(PLATE.length)].defaultBlockState();
    }

    public static BlockState drum(boolean lit) {
        return DecoBlocks.OIL_DRUMS.get("rust").get().defaultBlockState().setValue(OilDrumBlock.LIT, lit);
    }

    public static BlockState tyres(int n) {
        return DecoBlocks.TYRE_STACK.get().defaultBlockState().setValue(TyreStackBlock.TYRES, n);
    }

    private static void put(LevelAccessor l, BlockPos p, BlockState s) {
        BlockState was = l.getBlockState(p);
        if (was.isAir() || was.canBeReplaced() && was.getFluidState().isEmpty()) {
            l.setBlock(p, s, 3);
        }
    }

    /** A tall post with a skull on top and a rag or two flying off it. */
    public static void pike(LevelAccessor l, BlockPos p, int tall, RandomSource rnd) {
        for (int y = 0; y < tall; y++) {
            put(l, p.above(y), Blocks.DARK_OAK_FENCE.defaultBlockState());
        }
        put(l, p.above(tall), Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, rnd.nextInt(16)));
        Direction d = Direction.Plane.HORIZONTAL.getRandomDirection(rnd);
        BlockState rag = (rnd.nextInt(3) == 0 ? Blocks.BLACK_WOOL : Blocks.RED_WOOL).defaultBlockState();
        put(l, p.above(tall - 1).relative(d), rag);
        if (rnd.nextBoolean()) {
            put(l, p.above(tall - 2).relative(d), rag);
        }
    }

    /** A horned skull on a wall, looking along d; p is the block between its eyes. */
    public static void skull(LevelAccessor l, BlockPos p, Direction d) {
        Direction r = d.getClockWise();
        BlockState bone = Blocks.BONE_BLOCK.defaultBlockState();
        put(l, p, bone);
        put(l, p.above(), bone);
        for (int s = -1; s <= 1; s += 2) {
            Direction o = s < 0 ? r.getOpposite() : r;
            put(l, p.above().relative(o), bone.setValue(RotatedPillarBlock.AXIS, r.getAxis()));
            put(l, p.above().relative(o, 2), bone.setValue(RotatedPillarBlock.AXIS, r.getAxis()));
            put(l, p.above(2).relative(o, 2), bone);
        }
    }

    /** The ribs of something big, half buried, lying along an axis. */
    public static void ribs(LevelAccessor l, BlockPos p, Direction d, int pairs) {
        Direction r = d.getClockWise();
        for (int i = 0; i < pairs; i++) {
            BlockPos at = p.relative(d, i * 2);
            int tall = i == 0 || i == pairs - 1 ? 2 : 3;
            for (int s = -1; s <= 1; s += 2) {
                for (int y = 0; y < tall; y++) {
                    put(l, at.relative(r, s * 2).above(y), Blocks.BONE_BLOCK.defaultBlockState());
                }
                put(l, at.relative(r, s).above(tall), Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, r.getAxis()));
            }
        }
    }
}
