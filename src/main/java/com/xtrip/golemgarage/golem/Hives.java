package com.xtrip.golemgarage.golem;

import com.xtrip.golemgarage.GolemGarage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.function.UnaryOperator;

/**
 * Beehives, vanilla and modded. Two things can be collected from one: honey, from any hive with vanilla's honey level,
 * and whatever a modded hive has put in its own slots (Productive Bees' combs and so on). Packs can add hives this
 * doesn't know with the golemgarage:beehives block tag.
 */
public final class Hives {
    private static final TagKey<Block> EXTRA = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(GolemGarage.MOD_ID, "beehives"));
    /** Bottles, cages and the like, which a player put in a hive on purpose. */
    private static final TagKey<Item> LEAVE = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(GolemGarage.MOD_ID, "left_in_beehives"));

    private Hives() {
    }

    public static boolean is(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return s.is(BlockTags.BEEHIVES) || s.is(EXTRA) || s.getBlock() instanceof BeehiveBlock
                || s.hasBlockEntity() && level.getBlockEntity(pos) instanceof BeehiveBlockEntity;
    }

    /** Whether there's honey to bottle or comb to shear, the vanilla way. */
    public static boolean honey(BlockState s) {
        return s.hasProperty(BeehiveBlock.HONEY_LEVEL) && s.getValue(BeehiveBlock.HONEY_LEVEL) >= 5;
    }

    /** How many items the hive has ready in its slots. */
    public static int produce(Level level, BlockPos pos) {
        IItemHandler h = Storage.at(level, pos);
        int n = 0;
        for (int i = 0; h != null && i < h.getSlots(); i++) {
            ItemStack s = h.extractItem(i, 64, true);
            n += s.is(LEAVE) ? 0 : s.getCount();
        }
        return n;
    }

    /** Empties the hive's slots into a receiver, which returns what didn't fit. Returns how many items moved. */
    public static int collect(Level level, BlockPos pos, UnaryOperator<ItemStack> receive) {
        IItemHandler h = Storage.at(level, pos);
        int moved = 0;
        for (int i = 0; h != null && i < h.getSlots(); i++) {
            ItemStack s = h.extractItem(i, 64, true);
            if (s.isEmpty() || s.is(LEAVE)) {
                continue;
            }
            int n = s.getCount() - receive.apply(s.copy()).getCount();
            if (n > 0) {
                h.extractItem(i, n, false);
                moved += n;
            }
        }
        return moved;
    }
}
