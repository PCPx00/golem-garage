package com.xtrip.golemgarage.race;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Use flags on a Race Board, then place them along the track in the order they should be driven. */
public class RaceFlagItem extends BlockItem {
    public RaceFlagItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Nullable
    private static BlockPos board(ItemStack stack) {
        CustomData d = stack.get(DataComponents.CUSTOM_DATA);
        return d == null || !d.contains("Board") ? null : BlockPos.of(d.copyTag().getLong("Board"));
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (ctx.getLevel().getBlockEntity(ctx.getClickedPos()) instanceof RaceBoardBlockEntity) {
            if (!ctx.getLevel().isClientSide) {
                CompoundTag t = new CompoundTag();
                t.putLong("Board", ctx.getClickedPos().asLong());
                ctx.getItemInHand().set(DataComponents.CUSTOM_DATA, CustomData.of(t));
                if (ctx.getPlayer() != null) {
                    ctx.getPlayer().displayClientMessage(Component.translatable("golemgarage.race.bound").withStyle(ChatFormatting.GOLD), true);
                }
            }
            return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
        }
        return super.useOn(ctx);
    }

    @Override
    protected boolean updateCustomBlockEntityTag(BlockPos pos, Level level, @Nullable Player player, ItemStack stack, BlockState state) {
        BlockPos b = board(stack);
        if (!level.isClientSide && player != null) {
            if (b != null && level.isLoaded(b) && level.getBlockEntity(b) instanceof RaceBoardBlockEntity board && b.distSqr(pos) < 256 * 256) {
                player.displayClientMessage(Component.translatable("golemgarage.race.flag", board.addFlag(pos)).withStyle(ChatFormatting.GOLD), true);
            } else {
                player.displayClientMessage(Component.translatable("golemgarage.race.unbound").withStyle(ChatFormatting.RED), true);
            }
        }
        return super.updateCustomBlockEntityTag(pos, level, player, stack, state);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        BlockPos b = board(stack);
        tooltip.add((b == null ? Component.translatable("golemgarage.race.flag.tip") : Component.translatable("golemgarage.race.flag.for", b.toShortString()))
                .withStyle(ChatFormatting.GRAY));
    }
}
