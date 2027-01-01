package com.xtrip.golemgarage.menu;

import com.xtrip.golemgarage.block.entity.CarLift;
import com.xtrip.golemgarage.block.entity.CarLift.Step;
import com.xtrip.golemgarage.block.entity.GarageControllerBlockEntity;
import com.xtrip.golemgarage.block.entity.RepairQueue;
import com.xtrip.golemgarage.entity.RigEntity;
import com.xtrip.golemgarage.item.RigItem;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** The car lift's screen. Parts are paid for from the supplies, chests nearby and the player's pockets. */
public class CarMenu extends AbstractContainerMenu {
    /** Button numbers. Building adds step * 10 + kind, taking off the step, gadgets their place in the list, paint its number. */
    public static final int INSTALL = 0, PREV = 1, NEXT = 2, RAISE = 3, OUT = 4, PARK = 5, BUILD = 100, STRIP = 200, GADGET = 300, PAINT = 400, COLOR = 0x1000000;
    private static final int OWN = CarLift.PARKED + RepairQueue.SUPPLIES;
    private final BlockPos pos;
    @Nullable
    private final GarageControllerBlockEntity garage;

    public CarMenu(int id, Inventory inv, GarageControllerBlockEntity garage) {
        this(id, inv, garage, garage.car().parked, garage.queue().supplies, garage.getBlockPos());
    }

    private CarMenu(int id, Inventory inv, @Nullable GarageControllerBlockEntity garage, Container parked, Container supplies, BlockPos pos) {
        super(ModMenus.CAR.get(), id);
        this.pos = pos;
        this.garage = garage;
        for (int i = 0; i < CarLift.PARKED; i++) {
            addSlot(new Slot(parked, i, 11, 148 + i * 20) {
                @Override
                public boolean mayPlace(ItemStack s) {
                    return s.getItem() instanceof RigItem;
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }
        for (int i = 0; i < RepairQueue.SUPPLIES; i++) {
            addSlot(new Slot(supplies, i, 37 + i * 18, 126));
        }
        WorkshopSlots.inventory(this::addSlot, inv, 37, 150);
    }

    public static CarMenu fromNetwork(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        return new CarMenu(id, inv, inv.player.level().getBlockEntity(pos) instanceof GarageControllerBlockEntity g ? g : null,
                new SimpleContainer(CarLift.PARKED), new SimpleContainer(RepairQueue.SUPPLIES), pos);
    }

    @Nullable
    public GarageControllerBlockEntity garage() {
        return garage;
    }

    public BlockPos pos() {
        return pos;
    }

    @Override
    public boolean clickMenuButton(Player player, int b) {
        if (!(player instanceof ServerPlayer p) || garage == null || !garage.isFormed()) {
            return false;
        }
        CarLift car = garage.car();
        if (b >= COLOR) {
            car.tint(p, b & 0xFFFFFF);
        } else if (b >= PAINT) {
            car.paint(p, b - PAINT);
        } else if (b >= GADGET) {
            int[] bits = RigEntity.upgradeBits();
            if (b - GADGET < bits.length) {
                car.gadget(p, bits[b - GADGET]);
            }
        } else if (b >= BUILD) {
            boolean build = b < STRIP;
            int s = build ? (b - BUILD) / 10 : b - STRIP;
            if (s < Step.values().length) {
                if (build) {
                    car.build(p, Step.values()[s], (b - BUILD) % 10);
                } else {
                    car.strip(p, Step.values()[s]);
                }
            }
        } else {
            switch (b) {
                case INSTALL -> car.install(p);
                case PREV -> car.pick(p, -1);
                case NEXT -> car.pick(p, 1);
                case RAISE -> car.raise(p);
                case OUT -> car.rollOut(p);
                case PARK -> car.park(p);
                default -> {
                    return false;
                }
            }
        }
        return true;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.distanceToSqr(pos.getCenter()) < 100 && player.level().getBlockEntity(pos) instanceof GarageControllerBlockEntity;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        boolean rig = slots.get(index).getItem().getItem() instanceof RigItem;
        return WorkshopSlots.quickMove(slots.get(index), index, OWN, slots.size(), this::moveItemStackTo,
                rig ? 0 : CarLift.PARKED, rig ? CarLift.PARKED : OWN);
    }
}
