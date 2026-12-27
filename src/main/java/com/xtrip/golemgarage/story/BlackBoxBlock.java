package com.xtrip.golemgarage.story;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A recorder at the end of a signal. Play it once the raiders around it are gone to hear its tape. */
public class BlackBoxBlock extends Block {
    public static final IntegerProperty CHAPTER = IntegerProperty.create("chapter", 1, 5);
    private static final VoxelShape SHAPE = Block.box(2, 0, 3, 14, 10, 13);

    public BlackBoxBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(CHAPTER, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CHAPTER);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
            Story.play(sl, sp, pos, state.getValue(CHAPTER));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
