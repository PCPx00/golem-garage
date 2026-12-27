package com.xtrip.golemgarage.crew;

import com.xtrip.golemgarage.block.ModBlocks;
import com.xtrip.golemgarage.block.entity.ModBlockEntities;
import com.xtrip.golemgarage.item.ModItems;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** The Crew Board and what it registers. */
public final class Crew {
    public static final DeferredBlock<CrewBoardBlock> BOARD = ModBlocks.BLOCKS.register("crew_board",
            () -> new CrewBoardBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5f, 6f)
                    .sound(SoundType.WOOD).noOcclusion()));
    public static final DeferredItem<BlockItem> BOARD_ITEM = ModItems.extraBlock("crew_board", BOARD);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CrewBoardBlockEntity>> BOARD_BE =
            ModBlockEntities.BLOCK_ENTITIES.register("crew_board", () -> BlockEntityType.Builder.of(CrewBoardBlockEntity::new, BOARD.get()).build(null));

    private Crew() {
    }

    public static void init() {
    }
}
