package com.xtrip.golemgarage.story;

import com.xtrip.golemgarage.block.ModBlocks;
import com.xtrip.golemgarage.deco.DecoBlock;
import com.xtrip.golemgarage.item.ModItems;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/** Blocks and items of the Foundry story: the field radio, the black boxes, the Foreman's presses and its heart. */
public final class StoryContent {
    public static final DeferredBlock<BlackBoxBlock> BLACK_BOX = ModBlocks.BLOCKS.register("black_box",
            () -> new BlackBoxBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE)
                    .strength(50f, 1200f).sound(SoundType.METAL).noOcclusion().noLootTable().lightLevel(s -> 9)));
    /** The Foreman builds golems on these. Break all four and it can't. */
    public static final DeferredBlock<Block> FOUNDRY_PRESS = ModBlocks.BLOCKS.register("foundry_press",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(6f, 1200f)
                    .sound(SoundType.NETHERITE_BLOCK).noOcclusion().lightLevel(s -> 11)));
    public static final DeferredBlock<DecoBlock> FOUNDRY_HEART = ModBlocks.BLOCKS.register("foundry_heart",
            () -> new DecoBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(3f, 1200f)
                    .sound(SoundType.NETHERITE_BLOCK).noOcclusion().lightLevel(s -> 15), 2, 0, 2, 14, 15, 14));

    public static final DeferredItem<BlockItem> FOUNDRY_HEART_ITEM = ModItems.addExtra(ModItems.ITEMS.registerSimpleBlockItem(
            "foundry_heart", FOUNDRY_HEART, new Item.Properties().rarity(Rarity.EPIC).fireResistant()));
    public static final DeferredItem<FieldRadioItem> FIELD_RADIO = ModItems.addExtra(ModItems.ITEMS.registerItem("field_radio",
            FieldRadioItem::new, new Item.Properties().stacksTo(1)));

    private StoryContent() {
    }

    public static void init() {
    }
}
