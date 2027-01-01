package com.xtrip.golemgarage.menu;

import com.xtrip.golemgarage.block.entity.GarageControllerBlockEntity;
import com.xtrip.golemgarage.block.entity.RepairQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Repairs: four golems waiting, and the ingots or scrap to fix them with. They go up one at a time, by themselves. */
public class RepairMenu extends AbstractContainerMenu {
    private static final int OWN = RepairQueue.GOLEMS + RepairQueue.SUPPLIES;
    private final BlockPos pos;
    @Nullable
    private final GarageControllerBlockEntity garage;

    public RepairMenu(int id, Inventory inv, GarageControllerBlockEntity garage) {
        this(id, inv, garage, garage.queue().golems, garage.queue().supplies, garage.getBlockPos());
    }

    private RepairMenu(int id, Inventory inv, @Nullable GarageControllerBlockEntity garage, Container golems, Container supplies, BlockPos pos) {
        super(ModMenus.REPAIR.get(), id);
        this.pos = pos;
        this.garage = garage;
        for (int i = 0; i < RepairQueue.GOLEMS; i++) {
            addSlot(new Slot(golems, i, 92, 27 + i * 19) {
                @Override
                public boolean mayPlace(ItemStack s) {
                    return RepairQueue.needsRepair(s);
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }
        for (int i = 0; i < RepairQueue.SUPPLIES; i++) {
            addSlot(new Slot(supplies, i, 37 + i * 18, 118));
        }
        WorkshopSlots.inventory(this::addSlot, inv, 37, 144);
    }

    public static RepairMenu fromNetwork(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        return new RepairMenu(id, inv, inv.player.level().getBlockEntity(pos) instanceof GarageControllerBlockEntity g ? g : null,
                new SimpleContainer(RepairQueue.GOLEMS), new SimpleContainer(RepairQueue.SUPPLIES), pos);
    }

    @Nullable
    public GarageControllerBlockEntity garage() {
        return garage;
    }

    public BlockPos pos() {
        return pos;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.distanceToSqr(pos.getCenter()) < 100 && player.level().getBlockEntity(pos) instanceof GarageControllerBlockEntity;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        boolean golem = RepairQueue.needsRepair(slots.get(index).getItem());
        return WorkshopSlots.quickMove(slots.get(index), index, OWN, slots.size(), this::moveItemStackTo,
                golem ? 0 : RepairQueue.GOLEMS, golem ? RepairQueue.GOLEMS : OWN);
    }
}
