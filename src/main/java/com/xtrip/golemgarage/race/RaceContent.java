package com.xtrip.golemgarage.race;

import com.xtrip.golemgarage.block.ModBlocks;
import com.xtrip.golemgarage.block.entity.ModBlockEntities;
import com.xtrip.golemgarage.deco.DecoBlock;
import com.xtrip.golemgarage.item.ModItems;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** The Race Board, its flags, the cups, and the Arena Bell's block entity. */
public final class RaceContent {
    public static final DeferredBlock<RaceBoardBlock> BOARD = ModBlocks.BLOCKS.register("race_board",
            () -> new RaceBoardBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1.5f, 6f).sound(SoundType.METAL).noOcclusion()));
    public static final DeferredBlock<RaceFlagBlock> FLAG = ModBlocks.BLOCKS.register("race_flag",
            () -> new RaceFlagBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(0.3f).sound(SoundType.WOOD).noOcclusion().noCollission()));
    public static final DeferredBlock<DecoBlock> RACE_CUP = ModBlocks.BLOCKS.register("race_cup", RaceContent::cup);
    public static final DeferredBlock<DecoBlock> ARENA_CUP = ModBlocks.BLOCKS.register("arena_cup", RaceContent::cup);

    public static final DeferredItem<BlockItem> BOARD_ITEM = ModItems.extraBlock("race_board", BOARD);
    public static final DeferredItem<RaceFlagItem> FLAG_ITEM = ModItems.addExtra(ModItems.ITEMS.registerItem("race_flag", p -> new RaceFlagItem(FLAG.get(), p)));
    public static final DeferredItem<BlockItem> RACE_CUP_ITEM = ModItems.addExtra(ModItems.ITEMS.registerSimpleBlockItem("race_cup", RACE_CUP,
            new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<BlockItem> ARENA_CUP_ITEM = ModItems.addExtra(ModItems.ITEMS.registerSimpleBlockItem("arena_cup", ARENA_CUP,
            new Item.Properties().rarity(Rarity.RARE)));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RaceBoardBlockEntity>> BOARD_BE = ModBlockEntities.BLOCK_ENTITIES.register(
            "race_board", () -> BlockEntityType.Builder.of(RaceBoardBlockEntity::new, BOARD.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ArenaBellBlockEntity>> BELL_BE = ModBlockEntities.BLOCK_ENTITIES.register(
            "arena_bell", () -> BlockEntityType.Builder.of(ArenaBellBlockEntity::new, ModBlocks.ARENA_BELL.get()).build(null));

    private static DecoBlock cup() {
        return new DecoBlock(BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(0.8f, 6f).sound(SoundType.METAL).noOcclusion(), 4, 0, 4, 12, 14, 12);
    }

    private RaceContent() {
    }

    public static void init() {
    }
}
