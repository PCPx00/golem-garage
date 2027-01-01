package com.xtrip.golemgarage.block.entity;

import com.xtrip.golemgarage.golem.GolemMaterial;
import com.xtrip.golemgarage.golem.GolemMaterials;
import com.xtrip.golemgarage.golem.PartShape;
import com.xtrip.golemgarage.golem.PartShapes;
import com.xtrip.golemgarage.golem.PartSlot;
import com.xtrip.golemgarage.item.PartItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The Parts Fabricator. Pick a part shape (sneak + right-click), feed it a material (by hand, a hopper or a golem's
 * "deposit" job) and its robot arm welds the part together on the bench. Finished parts pop out of the bottom
 * into a hopper, or right-click to take them. It skips the shape's extra ingredients, so it costs a little more
 * material than crafting by hand.
 */
public class FabricatorBlockEntity extends BlockEntity implements WorldlyContainer {
    public static final int WORK_TICKS = 100;
    /** Three slots of material, then six for finished parts. */
    public static final int IN = 3, OUT = 6;
    private final net.minecraft.core.NonNullList<ItemStack> items = net.minecraft.core.NonNullList.withSize(IN + OUT, ItemStack.EMPTY);
    private int shapeIndex;
    /** The material picked on its screen, or "" for whatever is in the slots. */
    private String materialId = "";
    /** Parts still to make; -1 goes on for as long as there is material. */
    private int left;
    private int progress;
    /** Powered, it welds twice as fast (20 FE/t). */
    private final com.xtrip.golemgarage.power.PowerBuffer power = new com.xtrip.golemgarage.power.PowerBuffer(50_000, 1_000, this::setChanged);

    public com.xtrip.golemgarage.power.PowerBuffer power() {
        return power;
    }

    public FabricatorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FABRICATOR.get(), pos, state);
    }

    public static int cost(PartSlot slot) {
        return switch (slot) {
            case HEAD, CORE -> 6;
            case TORSO -> 9;
            case ARMS -> 8;
            case LEGS -> 7;
        };
    }

    public PartShape shape() {
        List<PartShape> all = PartShapes.ALL;
        return all.get(Math.floorMod(shapeIndex, all.size()));
    }

    /** The material it will use: the one picked, or the first one it finds in its slots. */
    @Nullable
    public GolemMaterial material() {
        for (GolemMaterial m : GolemMaterials.CRAFTABLE) {
            if (m.id().equals(materialId)) {
                return m;
            }
        }
        for (int i = 0; i < IN; i++) {
            GolemMaterial m = of(items.get(i));
            if (m != null) {
                return m;
            }
        }
        return null;
    }

    /** What a part can be made of this item, or null. */
    @Nullable
    public static GolemMaterial of(ItemStack s) {
        if (!s.isEmpty()) {
            for (GolemMaterial m : GolemMaterials.CRAFTABLE) {
                if (m.matches(s)) {
                    return m;
                }
            }
        }
        return null;
    }

    public int shapeIndex() {
        return Math.floorMod(shapeIndex, PartShapes.ALL.size());
    }

    public int left() {
        return left;
    }

    public int progressTicks() {
        return progress;
    }

    private int stock(@Nullable GolemMaterial m) {
        int n = 0;
        for (int i = 0; m != null && i < IN; i++) {
            n += m.matches(items.get(i)) ? items.get(i).getCount() : 0;
        }
        return n;
    }

    public boolean working() {
        return progress > 0;
    }

    public float progress(float partial) {
        return progress <= 0 ? 0f : Math.min(1f, (progress + partial) / WORK_TICKS);
    }

    public ItemStack preview() {
        GolemMaterial m = material();
        return PartItem.create(shape(), m == null ? GolemMaterials.IRON : m);
    }


    // =================================================================== using it
    public void pickShape(int i) {
        if (i >= 0 && i < PartShapes.ALL.size() && i != shapeIndex()) {
            shapeIndex = i;
            progress = 0;
            left = 0;
            changed();
        }
    }

    public void pickMaterial(@Nullable GolemMaterial m) {
        String id = m == null ? "" : m.id();
        if (!id.equals(materialId)) {
            materialId = id;
            progress = 0;
            left = 0;
            changed();
        }
    }

    public void stop() {
        left = 0;
        progress = 0;
        changed();
    }

    /**
     * Makes n of the picked part (or -1: on and on). Material that's missing from the slots comes out of the player's
     * inventory. Starts on as many as there's material for, and returns how many that is.
     */
    public int make(Player player, int n) {
        GolemMaterial m = material();
        if (m == null || m.isBlocked()) {
            return 0;
        }
        int each = cost(shape().slot()), want = (n < 0 ? 64 : n) * each;
        for (ItemStack s : player.getInventory().items) {
            int lacking = want - stock(m);
            if (lacking <= 0) {
                break;
            }
            if (m.matches(s)) {
                insert(s, lacking);
            }
        }
        player.getInventory().setChanged();
        int can = stock(m) / each;
        left = n < 0 ? -1 : Math.min(n, can);
        progress = 0;
        changed();
        return n < 0 ? Math.max(1, can) : left;
    }

    /** Puts material in, as much as fits and no more than n. Takes it off the stack. */
    private void insert(ItemStack from, int n) {
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < IN && n > 0 && !from.isEmpty(); i++) {
                ItemStack s = items.get(i);
                if (pass == 0 && !s.isEmpty() && ItemStack.isSameItemSameComponents(s, from)) {
                    int k = Math.min(Math.min(n, from.getCount()), s.getMaxStackSize() - s.getCount());
                    s.grow(k);
                    from.shrink(k);
                    n -= k;
                } else if (pass == 1 && s.isEmpty()) {
                    int k = Math.min(n, from.getCount());
                    items.set(i, from.split(k));
                    n -= k;
                }
            }
        }
    }

    // =================================================================== ticking
    private int freeOutput() {
        for (int i = IN; i < IN + OUT; i++) {
            if (items.get(i).isEmpty()) {
                return i;
            }
        }
        return -1;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FabricatorBlockEntity fab) {
        GolemMaterial m = fab.left == 0 ? null : fab.material();
        int need = cost(fab.shape().slot()), out = fab.freeOutput();
        if (m == null || fab.stock(m) < need || out < 0) {
            if (fab.progress != 0) {
                fab.progress = 0;
                fab.changed();
            }
            if (fab.left > 0 && m != null && out >= 0) {
                fab.left = 0; // the material was taken out
                fab.changed();
            }
            return;
        }
        if (fab.progress == 0) {
            level.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.4f, 1.4f);
            fab.changed();
        }
        fab.progress++;
        if (fab.power.use(20)) {
            fab.progress++;
        }
        if (fab.progress % 12 == 0) {
            level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.15f, 1.6f + level.random.nextFloat() * 0.3f);
        }
        if (fab.progress >= WORK_TICKS) {
            for (int i = 0; i < IN && need > 0; i++) {
                if (m.matches(fab.items.get(i))) {
                    int k = Math.min(need, fab.items.get(i).getCount());
                    fab.items.get(i).shrink(k);
                    need -= k;
                }
            }
            fab.items.set(out, PartItem.create(fab.shape(), m));
            fab.progress = 0;
            if (fab.left > 0) {
                fab.left--;
            }
            level.playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 0.8f, 1.1f);
            if (level instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.3, pos.getZ() + 0.5, 6, 0.3, 0.2, 0.3, 0);
            }
            fab.changed();
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, FabricatorBlockEntity fab) {
        if (fab.progress > 0) {
            fab.progress = Math.min(WORK_TICKS - 1, fab.progress + 1);
            if (level.random.nextInt(2) == 0) {
                double a = level.getGameTime() * 0.3;
                level.addParticle(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5 + Math.cos(a) * 0.15, pos.getY() + 1.25,
                        pos.getZ() + 0.5 + Math.sin(a) * 0.15, (level.random.nextDouble() - 0.5) * 0.2, 0.12,
                        (level.random.nextDouble() - 0.5) * 0.2);
            }
        }
    }

    private void changed() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    // =================================================================== container (hoppers in, out the bottom)
    private static final int[] INPUTS = {0, 1, 2}, OUTPUTS = {3, 4, 5, 6, 7, 8};

    @Override
    public int getContainerSize() {
        return IN + OUT;
    }

    @Override
    public boolean isEmpty() {
        return items.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(int slot) {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack out = net.minecraft.world.ContainerHelper.removeItem(items, slot, amount);
        if (!out.isEmpty()) {
            changed();
        }
        return out;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack s = net.minecraft.world.ContainerHelper.takeItem(items, slot);
        changed();
        return s;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        changed();
    }

    @Override
    public boolean stillValid(Player player) {
        return net.minecraft.world.Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        items.clear();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot < IN && of(stack) != null;
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == Direction.DOWN ? OUTPUTS : INPUTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot >= IN && side == Direction.DOWN;
    }

    // =================================================================== save and sync
    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        CompoundTag pw = new CompoundTag();
        power.save(pw);
        tag.put("Power", pw);
        net.minecraft.world.ContainerHelper.saveAllItems(tag, items, true, registries);
        tag.putInt("Shape", shapeIndex);
        tag.putString("Material", materialId);
        tag.putInt("Left", left);
        tag.putInt("Progress", progress);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        power.load(tag.getCompound("Power"));
        for (int i = 0; i < items.size(); i++) {
            items.set(i, ItemStack.EMPTY);
        }
        net.minecraft.world.ContainerHelper.loadAllItems(tag, items, registries);
        shapeIndex = tag.getInt("Shape");
        materialId = tag.getString("Material");
        left = tag.getInt("Left");
        progress = tag.getInt("Progress");
        if (!tag.contains("Left")) {
            // From before it had a screen: one slot in, one out. One that was set to a part by hand carries on making it.
            if (tag.contains("Input")) {
                items.set(0, ItemStack.parse(registries, tag.getCompound("Input")).orElse(ItemStack.EMPTY));
            }
            if (tag.contains("Output")) {
                items.set(IN, ItemStack.parse(registries, tag.getCompound("Output")).orElse(ItemStack.EMPTY));
            }
            left = shapeIndex != 0 ? -1 : 0;
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
