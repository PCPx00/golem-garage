package com.xtrip.golemgarage.menu;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.function.Consumer;

/** What the workshop screens have in common: the player's slots, and shift-clicking. */
final class WorkshopSlots {
    interface Mover {
        boolean move(ItemStack s, int from, int to, boolean back);
    }

    private WorkshopSlots() {
    }

    static void inventory(Consumer<Slot> add, Inventory inv, int x, int y) {
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                add.accept(new Slot(inv, 9 + r * 9 + c, x + c * 18, y + r * 18));
            }
        }
        for (int c = 0; c < 9; c++) {
            add.accept(new Slot(inv, c, x + c * 18, y + 58));
        }
    }

    /** From the block's slots to the player; from the player into the block's slots inFrom to inTo that will take it. */
    static ItemStack quickMove(Slot slot, int index, int own, int all, Mover mover, int inFrom, int inTo) {
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem(), copy = stack.copy();
        if (!(index < own ? mover.move(stack, own, all, true) : mover.move(stack, inFrom, inTo, false))) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }
}
