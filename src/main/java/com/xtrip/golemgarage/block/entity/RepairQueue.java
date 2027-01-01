package com.xtrip.golemgarage.block.entity;

import com.xtrip.golemgarage.golem.GolemMaterial;
import com.xtrip.golemgarage.golem.Storage;
import com.xtrip.golemgarage.item.GolemItem;
import com.xtrip.golemgarage.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The repair side of a Garage: up to four golems waiting their turn and nine slots of supplies. Repairs are paid from
 * the supplies first, then from any chest within six blocks. Scrap stands in for anything that's missing.
 */
public final class RepairQueue {
    public static final int GOLEMS = 4, SUPPLIES = 9, REACH = 6, SCRAP_EACH = 3;

    private final GarageControllerBlockEntity garage;
    public final SimpleContainer golems;
    public final SimpleContainer supplies;
    /** Why the next golem hasn't started yet, as GolemText; empty if nothing is the matter. */
    private String waiting = "";

    RepairQueue(GarageControllerBlockEntity garage) {
        this.garage = garage;
        this.golems = new SimpleContainer(GOLEMS) {
            @Override
            public void setChanged() {
                super.setChanged();
                garage.setChanged();
            }
        };
        this.supplies = new SimpleContainer(SUPPLIES) {
            @Override
            public void setChanged() {
                super.setChanged();
                garage.setChanged();
            }
        };
    }

    public String waiting() {
        return waiting;
    }

    /** Broken down, or with a worn part. */
    public static boolean needsRepair(ItemStack s) {
        if (!s.is(ModItems.GOLEM.get())) {
            return false;
        }
        CompoundTag tag = GolemItem.data(s);
        return tag.getBoolean("Broken") || !GarageControllerBlockEntity.cost(tag).isEmpty();
    }

    /** Lines a golem up. False if all four places are taken. */
    public boolean add(ItemStack golem) {
        for (int i = 0; i < GOLEMS; i++) {
            if (golems.getItem(i).isEmpty()) {
                golems.setItem(i, golem.copyWithCount(1));
                return true;
            }
        }
        return false;
    }

    /** Once a second while the lift is free: the first golem it can pay for goes up. */
    void tick(ServerLevel level) {
        if (garage.isBusy() || level.getGameTime() % 20 != 0) {
            return;
        }
        String why = "";
        for (int i = 0; i < GOLEMS; i++) {
            ItemStack s = golems.getItem(i);
            if (s.isEmpty()) {
                continue;
            }
            String err = garage.startRepair(GolemItem.data(s), null);
            if (err == null) {
                golems.setItem(i, ItemStack.EMPTY);
                why = "";
                break;
            }
            if (why.isEmpty()) {
                why = err;
            }
        }
        if (!why.equals(waiting)) {
            waiting = why;
            garage.refresh();
        }
    }

    // =================================================================== paying
    /** The supplies, then every storage touching the controller or within reach. */
    List<IItemHandler> sources() {
        List<IItemHandler> out = new ArrayList<>();
        out.add(new InvWrapper(supplies));
        Level level = garage.getLevel();
        BlockPos at = garage.getBlockPos();
        if (level == null) {
            return out;
        }
        for (int cx = at.getX() - REACH >> 4; cx <= at.getX() + REACH >> 4; cx++) {
            for (int cz = at.getZ() - REACH >> 4; cz <= at.getZ() + REACH >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) {
                    continue;
                }
                LevelChunk chunk = level.getChunk(cx, cz);
                for (Map.Entry<BlockPos, BlockEntity> e : Map.copyOf(chunk.getBlockEntities()).entrySet()) {
                    BlockPos p = e.getKey();
                    if (!inReach(p) || e.getValue() instanceof GarageControllerBlockEntity || e.getValue() instanceof FabricatorBlockEntity
                            || e.getValue() instanceof RandomizableContainer r && r.getLootTable() != null || secondHalf(level, p)) {
                        continue;
                    }
                    IItemHandler h = Storage.at(level, p);
                    if (h != null && (h.getSlots() >= 9 || p.distManhattan(at) == 1)) {
                        out.add(h);
                    }
                }
            }
        }
        return out;
    }

    private boolean inReach(BlockPos p) {
        BlockPos at = garage.getBlockPos();
        return Math.abs(p.getX() - at.getX()) <= REACH && Math.abs(p.getZ() - at.getZ()) <= REACH && Math.abs(p.getY() - at.getY()) <= 4;
    }

    /** Either half of a double chest opens the whole thing, so only one half may count. */
    private boolean secondHalf(Level level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        if (!(s.getBlock() instanceof ChestBlock) || s.getValue(ChestBlock.TYPE) != ChestType.RIGHT) {
            return false;
        }
        Direction d = ChestBlock.getConnectedDirection(s);
        return inReach(p.relative(d)) && level.getBlockState(p.relative(d)).is(s.getBlock());
    }

    static int scrap(List<IItemHandler> sources) {
        return count(sources, s -> s.is(ModItems.SCRAP.get()));
    }

    static int count(List<IItemHandler> sources, java.util.function.Predicate<ItemStack> what) {
        int n = 0;
        for (IItemHandler h : sources) {
            for (int i = 0; i < h.getSlots(); i++) {
                if (what.test(h.getStackInSlot(i))) {
                    n += h.extractItem(i, 64, true).getCount();
                }
            }
        }
        return n;
    }

    /** Takes up to n matching items; returns how many it still wants. */
    static int take(List<IItemHandler> sources, java.util.function.Predicate<ItemStack> what, int n) {
        for (IItemHandler h : sources) {
            for (int i = 0; i < h.getSlots() && n > 0; i++) {
                if (what.test(h.getStackInSlot(i))) {
                    n -= h.extractItem(i, n, false).getCount();
                }
            }
        }
        return n;
    }

    /** True if the sources hold everything, with scrap making up for what's missing. */
    static boolean covers(Map<GolemMaterial, Integer> cost, List<IItemHandler> sources) {
        int lacking = 0;
        for (Map.Entry<GolemMaterial, Integer> e : cost.entrySet()) {
            lacking += Math.max(0, e.getValue() - count(sources, e.getKey()::matches));
        }
        return lacking == 0 || scrap(sources) >= lacking * SCRAP_EACH;
    }

    static void pay(Map<GolemMaterial, Integer> cost, List<IItemHandler> sources) {
        int lacking = 0;
        for (Map.Entry<GolemMaterial, Integer> e : cost.entrySet()) {
            lacking += take(sources, e.getKey()::matches, e.getValue());
        }
        take(sources, s -> s.is(ModItems.SCRAP.get()), lacking * SCRAP_EACH);
    }

    // =================================================================== saving
    void drop() {
        Level level = garage.getLevel();
        if (level != null && !level.isClientSide) {
            Containers.dropContents(level, garage.getBlockPos(), golems);
            Containers.dropContents(level, garage.getBlockPos(), supplies);
        }
    }

    void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("Queue", ContainerHelper.saveAllItems(new CompoundTag(), golems.getItems(), true, registries));
        tag.put("Supplies", ContainerHelper.saveAllItems(new CompoundTag(), supplies.getItems(), true, registries));
        tag.putString("Waiting", waiting);
    }

    void load(CompoundTag tag, HolderLookup.Provider registries) {
        read(golems, tag.getCompound("Queue"), registries);
        read(supplies, tag.getCompound("Supplies"), registries);
        waiting = tag.getString("Waiting");
    }

    static void read(SimpleContainer c, CompoundTag tag, HolderLookup.Provider registries) {
        for (int i = 0; i < c.getContainerSize(); i++) {
            c.getItems().set(i, ItemStack.EMPTY);
        }
        ContainerHelper.loadAllItems(tag, c.getItems(), registries);
    }
}
