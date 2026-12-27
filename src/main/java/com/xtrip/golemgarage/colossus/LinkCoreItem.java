package com.xtrip.golemgarage.colossus;

import com.xtrip.golemgarage.advancement.ModTriggers;
import com.xtrip.golemgarage.entity.GolemEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Use it with three of your golems close by and they lock together into a Colossus you can climb into. */
public class LinkCoreItem extends Item {
    public LinkCoreItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel sl) {
            String err = combine(sl, player, stack);
            if (err != null) {
                player.displayClientMessage(Component.translatable(err).withStyle(ChatFormatting.RED), true);
                return InteractionResultHolder.fail(stack);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /** Joins the player's three nearest golems. Returns a message key if it can't. */
    public static String combine(ServerLevel level, Player player, ItemStack core) {
        List<GolemEntity> near = new ArrayList<>(level.getEntitiesOfClass(GolemEntity.class, player.getBoundingBox().inflate(10),
                g -> g.isAlive() && !g.isBroken() && !g.isBreakingDown() && !g.isRogue() && g.derelict() == 0 && g.getEquipped().size() >= 4
                        && player.getUUID().equals(g.getOwnerUuid()) && !com.xtrip.golemgarage.world.Arena.inDuel(g)));
        if (near.size() < 3) {
            return "golemgarage.colossus.need_three";
        }
        near.sort(Comparator.comparingDouble(player::distanceToSqr));
        near = new ArrayList<>(near.subList(0, 3));
        // The toughest is the body, the hardest hitter the arms, the last one the legs.
        near.sort(Comparator.comparingDouble((GolemEntity g) -> -g.getMaxHealth()));
        if (near.get(2).stats().attack > near.get(1).stats().attack) {
            java.util.Collections.swap(near, 1, 2);
        }
        ColossusEntity c = Colossus.ENTITY.get().create(level);
        if (c == null) {
            return "golemgarage.colossus.no_room";
        }
        Vec3 at = near.get(0).position().add(near.get(1).position()).add(near.get(2).position()).scale(1 / 3.0);
        BlockPos ground = BlockPos.containing(at);
        for (int dy = 0; dy < 4 && !level.noCollision(c, c.getType().getDimensions().makeBoundingBox(Vec3.atBottomCenterOf(ground))); dy++) {
            ground = ground.above();
        }
        c.moveTo(Vec3.atBottomCenterOf(ground).x, ground.getY(), Vec3.atBottomCenterOf(ground).z, player.getYRot(), 0);
        if (!level.noCollision(c)) {
            return "golemgarage.colossus.no_room";
        }
        c.assemble(player, near, core.copyWithCount(1));
        if (!player.getAbilities().instabuild) {
            core.shrink(1);
        }
        level.addFreshEntity(c);
        ModTriggers.award(player, "colossus");
        return null;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("golemgarage.colossus.tip1").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("golemgarage.colossus.tip2").withStyle(ChatFormatting.DARK_GRAY));
    }
}
