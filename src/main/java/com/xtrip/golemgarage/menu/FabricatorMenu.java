package com.xtrip.golemgarage.menu;

import com.xtrip.golemgarage.block.entity.FabricatorBlockEntity;
import com.xtrip.golemgarage.golem.GolemMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** The Parts Fabricator's screen: pick a part, a material and how many. Material goes in and comes out freely. */
public class FabricatorMenu extends AbstractContainerMenu {
    /** Button numbers: stop, nonstop, then a shape, a material (the first means "any") or an amount to make. */
    public static final int STOP = 0, NONSTOP = 1, SHAPE = 1000, MATERIAL = 2000, MAKE = 4000;
    private static final int IN = FabricatorBlockEntity.IN, ALL = IN + FabricatorBlockEntity.OUT;
    @Nullable
    private final FabricatorBlockEntity fab;
    private final BlockPos pos;

    public FabricatorMenu(int id, Inventory inv, FabricatorBlockEntity fab) {
        this(id, inv, fab, fab, fab.getBlockPos());
    }

    private FabricatorMenu(int id, Inventory inv, @Nullable FabricatorBlockEntity fab, Container c, BlockPos pos) {
        super(ModMenus.FABRICATOR.get(), id);
        this.fab = fab;
        this.pos = pos;
        for (int i = 0; i < IN; i++) {
            addSlot(new Slot(c, i, 10 + i * 18, 117) {
                @Override
                public boolean mayPlace(ItemStack s) {
                    return FabricatorBlockEntity.of(s) != null;
                }
            });
        }
        for (int i = IN; i < ALL; i++) {
            addSlot(new Slot(c, i, 118 + (i - IN) * 18, 117) {
                @Override
                public boolean mayPlace(ItemStack s) {
                    return false;
                }
            });
        }
        WorkshopSlots.inventory(this::addSlot, inv, 37, 144);
    }

    public static FabricatorMenu fromNetwork(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        FabricatorBlockEntity fab = inv.player.level().getBlockEntity(pos) instanceof FabricatorBlockEntity f ? f : null;
        return new FabricatorMenu(id, inv, fab, new net.minecraft.world.SimpleContainer(ALL), pos);
    }

    @Nullable
    public FabricatorBlockEntity fab() {
        return fab;
    }

    @Override
    public boolean clickMenuButton(Player player, int b) {
        if (fab == null || player.level().isClientSide) {
            return false;
        }
        if (b >= MAKE || b == NONSTOP) {
            int n = b == NONSTOP ? -1 : Math.min(64, b - MAKE);
            int made = n == 0 ? 0 : fab.make(player, n);
            if (made < 1 && n != 0) {
                player.displayClientMessage(Component.translatable("golemgarage.fab.need"), true);
            }
        } else if (b >= MATERIAL) {
            int i = b - MATERIAL - 1;
            fab.pickMaterial(i < 0 || i >= GolemMaterials.CRAFTABLE.size() ? null : GolemMaterials.CRAFTABLE.get(i));
        } else if (b >= SHAPE) {
            fab.pickShape(b - SHAPE);
        } else {
            fab.stop();
        }
        return true;
    }

    @Override
    public boolean stillValid(Player player) {
        return fab == null || fab.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return WorkshopSlots.quickMove(slots.get(index), index, ALL, slots.size(), (s, from, to, back) -> moveItemStackTo(s, from, to, back), 0, IN);
    }
}
