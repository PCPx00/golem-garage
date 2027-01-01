package com.xtrip.golemgarage.block.entity;

import com.xtrip.golemgarage.ModSounds;
import com.xtrip.golemgarage.entity.CarEngine;
import com.xtrip.golemgarage.entity.CarWheels;
import com.xtrip.golemgarage.entity.ModEntities;
import com.xtrip.golemgarage.entity.RigEntity;
import com.xtrip.golemgarage.entity.RigVariant;
import com.xtrip.golemgarage.item.ModDataComponents;
import com.xtrip.golemgarage.item.ModItems;
import com.xtrip.golemgarage.item.RigItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.PlayerMainInvWrapper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The Garage's car lift, an upgrade for rooms of 5 x 5 and up. A rig is put together on it piece by piece: frame, engine,
 * wheels one at a time, body, then gadgets and paint. Whatever is missing is missing on the lift, too. A rig that's
 * already built can be driven up to swap its parts. Three more can be kept packed away.
 */
public final class CarLift {
    public static final int PARKED = 3;
    public static final String[] PAINTS = {"", "camo", "chrome", "flames", "hazard", "rust", "tiger"};
    /** Steps, in order: each needs the ones before it. */
    public enum Step {
        FRAME, ENGINE, WHEELS, BODY
    }

    /** One thing a part is made of. */
    public record Need(Ingredient what, int count) {
        public ItemStack icon() {
            ItemStack[] all = what.getItems();
            return all.length == 0 ? ItemStack.EMPTY : all[0];
        }
    }

    private final GarageControllerBlockEntity garage;
    public final SimpleContainer parked;
    private boolean installed;
    private RigVariant type = RigVariant.WAR_RIG;
    private boolean frame, body;
    private CarEngine engine;
    private CarWheels wheelKind = CarWheels.STOCK;
    private int wheels, upgrades;
    /** Steps that came with a rig that was driven in: taken off, they only make scrap. */
    private int used;
    private String finish = "";
    /** Fuel, health, rack and name of a rig that was driven in. */
    private CompoundTag rest = new CompoundTag();
    private String name = "";

    CarLift(GarageControllerBlockEntity garage) {
        this.garage = garage;
        this.parked = new SimpleContainer(PARKED) {
            @Override
            public void setChanged() {
                super.setChanged();
                garage.setChanged();
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        };
    }

    // =================================================================== what's on it
    public boolean installed() {
        return installed;
    }

    public RigVariant type() {
        return type;
    }

    public boolean hasFrame() {
        return frame;
    }

    public boolean hasBody() {
        return body;
    }

    @Nullable
    public CarEngine engine() {
        return engine;
    }

    public CarWheels wheelKind() {
        return wheelKind;
    }

    public int wheels() {
        return wheels;
    }

    public int upgrades() {
        return upgrades;
    }

    public String finish() {
        return finish;
    }

    /** Four wheels; the Juggernaut runs on two tracks and the Skimmer on one skirt. */
    public static int wheelCount(RigVariant v) {
        return v == RigVariant.JUGGERNAUT ? 2 : v == RigVariant.SKIMMER ? 1 : 4;
    }

    public boolean complete() {
        return frame && engine != null && wheels >= wheelCount(type) && body;
    }

    public boolean has(Step s) {
        return switch (s) {
            case FRAME -> frame;
            case ENGINE -> engine != null;
            case WHEELS -> wheels >= wheelCount(type);
            case BODY -> body;
        };
    }

    // =================================================================== what it costs
    private static Need need(net.minecraft.tags.TagKey<net.minecraft.world.item.Item> t, int n) {
        return new Need(Ingredient.of(t), n);
    }

    private static Need need(net.minecraft.world.level.ItemLike i, int n) {
        return new Need(Ingredient.of(i), n);
    }

    public static List<Need> installCost() {
        return List.of(need(Tags.Items.INGOTS_IRON, 12), need(Items.PISTON, 2), need(Tags.Items.DUSTS_REDSTONE, 4));
    }

    /** What one piece costs. For wheels that's one wheel. */
    public static List<Need> cost(Step s, RigVariant v, CarEngine e, CarWheels w) {
        boolean tank = v == RigVariant.JUGGERNAUT;
        return switch (s) {
            case FRAME -> List.of(need(Tags.Items.INGOTS_IRON, tank ? 14 : 8), need(ModItems.SCRAP.get(), tank ? 8 : 4));
            case ENGINE -> switch (e) {
                case STOCK -> List.of(need(Tags.Items.INGOTS_IRON, 6), need(Tags.Items.DUSTS_REDSTONE, 4));
                case V8 -> List.of(need(Tags.Items.INGOTS_IRON, 10), need(Tags.Items.DUSTS_REDSTONE, 6), need(Tags.Items.INGOTS_GOLD, 4));
                case NITRO -> List.of(need(Tags.Items.INGOTS_IRON, 10), need(Items.BLAZE_POWDER, 6), need(Tags.Items.GEMS_DIAMOND, 2));
            };
            case WHEELS -> {
                List<Need> out = new ArrayList<>();
                out.add(need(ModItems.TYRE.get(), tank ? 2 : v == RigVariant.SKIMMER ? 3 : 1));
                switch (w) {
                    case SLICKS -> out.add(need(Items.COAL, 2));
                    case OFFROAD -> out.add(need(Tags.Items.LEATHERS, 1));
                    case SPIKED -> out.add(need(Tags.Items.NUGGETS_IRON, 4));
                    default -> {
                    }
                }
                yield out;
            }
            case BODY -> switch (v) {
                case WAR_RIG -> List.of(need(Tags.Items.INGOTS_IRON, 6), need(ModItems.SCRAP.get(), 6));
                case INTERCEPTOR -> List.of(need(Tags.Items.INGOTS_IRON, 8), need(Items.GLASS_PANE, 4), need(Tags.Items.DYES_BLACK, 2));
                case JUGGERNAUT -> List.of(need(Tags.Items.INGOTS_IRON, 20), need(ModItems.SCRAP.get(), 12), need(Items.IRON_BARS, 4));
                case SKIMMER -> List.of(need(Tags.Items.INGOTS_IRON, 6), need(net.minecraft.tags.ItemTags.PLANKS, 8), need(Items.IRON_BARS, 6));
            };
        };
    }

    private List<IItemHandler> purse(ServerPlayer p) {
        List<IItemHandler> out = new ArrayList<>(garage.queue().sources());
        out.add(new PlayerMainInvWrapper(p.getInventory()));
        return out;
    }

    /** How much of this the supplies, the chests nearby and the player have between them. */
    public int have(ServerPlayer p, Need n) {
        return RepairQueue.count(purse(p), n.what());
    }

    private boolean pay(ServerPlayer p, List<Need> cost) {
        if (p.getAbilities().instabuild) {
            return true;
        }
        List<IItemHandler> from = purse(p);
        for (Need n : cost) {
            int have = RepairQueue.count(from, n.what());
            if (have < n.count()) {
                tell(p, Component.translatable("golemgarage.car.needs", n.count() - have, n.icon().getHoverName()), ChatFormatting.RED);
                return false;
            }
        }
        for (Need n : cost) {
            RepairQueue.take(from, n.what(), n.count());
        }
        return true;
    }

    /** What a piece gives back when it comes off: all of it if it was built here, less from a rig that came ready-made. */
    private List<ItemStack> refund(Step s, int times) {
        if ((used & 1 << s.ordinal()) != 0) {
            if (s == Step.FRAME || s == Step.BODY) {
                return List.of(new ItemStack(ModItems.SCRAP.get(), 3));
            }
            if (s == Step.ENGINE && engine == CarEngine.STOCK) {
                return List.of(new ItemStack(Items.IRON_INGOT, 2));
            }
            if (s == Step.WHEELS && wheelKind == CarWheels.STOCK) {
                return List.of(new ItemStack(ModItems.TYRE.get(), times));
            }
        }
        return cost(s, type, engine, wheelKind).stream().map(n -> n.icon().copyWithCount(n.count() * times)).toList();
    }

    private void giveBack(ServerPlayer p, Step s, int times) {
        if (times > 0 && !p.getAbilities().instabuild) {
            refund(s, times).forEach(i -> give(p, i));
        }
    }

    private static void give(ServerPlayer p, ItemStack s) {
        if (!s.isEmpty() && !p.getInventory().add(s)) {
            p.drop(s, false);
        }
    }

    private static void tell(ServerPlayer p, Component c, ChatFormatting color) {
        p.displayClientMessage(c.copy().withStyle(color), true);
    }

    // =================================================================== working on it
    public void install(ServerPlayer p) {
        if (installed) {
            return;
        }
        if (!garage.roomyEnough()) {
            tell(p, Component.translatable("golemgarage.car.too_small"), ChatFormatting.RED);
            return;
        }
        if (pay(p, installCost())) {
            installed = true;
            clank(SoundEvents.PISTON_EXTEND, 0.7f);
            clank(SoundEvents.ANVIL_USE, 0.8f);
            tell(p, Component.translatable("golemgarage.car.installed"), ChatFormatting.GREEN);
            changed();
        }
    }

    /** Which rig to build: free to change until the body is on. */
    public void pick(ServerPlayer p, int dir) {
        if (!installed) {
            return;
        }
        if (frame) {
            tell(p, Component.translatable("golemgarage.car.strip_first"), ChatFormatting.RED);
            return;
        }
        type = RigVariant.of(type.ordinal() + dir);
        changed();
    }

    /** Builds a piece, or swaps the engine or wheels for another kind. Pieces taken off come back as what they were made of. */
    public void build(ServerPlayer p, Step s, int kind) {
        if (!installed) {
            return;
        }
        for (Step before : Step.values()) {
            boolean anyOrder = before == Step.WHEELS && s == Step.BODY || before == Step.ENGINE && s == Step.WHEELS;
            if (before.ordinal() < s.ordinal() && !has(before) && !anyOrder) {
                tell(p, Component.translatable("golemgarage.car.first." + before.name().toLowerCase(java.util.Locale.ROOT)), ChatFormatting.RED);
                return;
            }
        }
        switch (s) {
            case FRAME -> {
                if (frame || !pay(p, cost(s, type, null, null))) {
                    return;
                }
                frame = true;
            }
            case ENGINE -> {
                CarEngine e = CarEngine.of(kind);
                if (e == engine || !pay(p, cost(s, type, e, null))) {
                    return;
                }
                if (engine != null) {
                    giveBack(p, s, 1);
                }
                engine = e;
            }
            case WHEELS -> {
                CarWheels w = CarWheels.of(kind);
                if (w == wheelKind && has(s) || !pay(p, cost(s, type, null, w))) {
                    return;
                }
                if (w != wheelKind) {
                    giveBack(p, s, wheels);
                    wheelKind = w;
                    wheels = 0;
                }
                wheels++;
            }
            case BODY -> {
                if (body || !pay(p, cost(s, type, null, null))) {
                    return;
                }
                body = true;
            }
        }
        if (s != Step.WHEELS || wheels == 1) {
            used &= ~(1 << s.ordinal());
        }
        clank(s == Step.WHEELS ? SoundEvents.SMITHING_TABLE_USE : SoundEvents.ANVIL_USE, 1f);
        sparks();
        if (complete()) {
            clank(ModSounds.GARAGE_DONE.get(), 1f);
            tell(p, Component.translatable("golemgarage.car.done"), ChatFormatting.GREEN);
            com.xtrip.golemgarage.advancement.ModTriggers.award(p, "car_built");
        }
        changed();
    }

    /** Takes a piece off. The frame comes last, and gadgets go with the body. */
    public void strip(ServerPlayer p, Step s) {
        if (!installed || !(s == Step.WHEELS ? wheels > 0 : has(s))) {
            return;
        }
        if (s == Step.FRAME && (engine != null || wheels > 0 || body) || s == Step.ENGINE && body) {
            tell(p, Component.translatable("golemgarage.car.strip_first"), ChatFormatting.RED);
            return;
        }
        switch (s) {
            case FRAME -> {
                frame = false;
                giveBack(p, s, 1);
                rest = new CompoundTag();
                name = "";
            }
            case ENGINE -> {
                giveBack(p, s, 1);
                engine = null;
            }
            case WHEELS -> {
                giveBack(p, s, 1);
                wheels--;
            }
            case BODY -> {
                for (int u : RigEntity.upgradeBits()) {
                    if ((upgrades & u) != 0) {
                        give(p, new ItemStack(RigEntity.upgradeItem(u)));
                    }
                }
                if (rest.contains("Rack")) {
                    SimpleContainer rack = new SimpleContainer(9);
                    rack.fromTag(rest.getList("Rack", net.minecraft.nbt.Tag.TAG_COMPOUND), p.registryAccess());
                    rack.removeAllItems().forEach(i -> give(p, i));
                    rest.remove("Rack");
                }
                upgrades = 0;
                finish = "";
                body = false;
                giveBack(p, s, 1);
            }
        }
        clank(SoundEvents.CHAIN_PLACE, 0.7f);
        changed();
    }

    /** Bolts a gadget on, or takes it off again. */
    public void gadget(ServerPlayer p, int bit) {
        if (!installed || !body || bit == RigEntity.TURRET && type == RigVariant.JUGGERNAUT) {
            tell(p, Component.translatable(body ? "golemgarage.rig.has_cannon" : "golemgarage.car.first.body"), ChatFormatting.RED);
            return;
        }
        net.minecraft.world.item.Item item = RigEntity.upgradeItem(bit);
        if ((upgrades & bit) != 0) {
            if (bit == RigEntity.RACK && rest.contains("Rack")) {
                tell(p, Component.translatable("golemgarage.car.rack_full"), ChatFormatting.RED);
                return;
            }
            upgrades &= ~bit;
            give(p, new ItemStack(item));
        } else if (pay(p, List.of(need(item, 1)))) {
            upgrades |= bit;
        } else {
            return;
        }
        clank(SoundEvents.SMITHING_TABLE_USE, 0.9f);
        sparks();
        changed();
    }

    public void paint(ServerPlayer p, int i) {
        if (!installed || !body || i < 0 || i >= PAINTS.length || PAINTS[i].equals(finish)) {
            return;
        }
        if (PAINTS[i].isEmpty() || pay(p, List.of(need(ModItems.SCRAP.get(), 2)))) {
            finish = PAINTS[i];
            clank(SoundEvents.FIRE_EXTINGUISH, 1.6f);
            changed();
        }
    }

    /** Any color at all, for nothing. */
    public void tint(ServerPlayer p, int rgb) {
        String color = String.format(java.util.Locale.ROOT, "#%06x", rgb & 0xFFFFFF);
        if (!installed || color.equals(finish)) {
            return;
        }
        if (!body) {
            tell(p, Component.translatable("golemgarage.car.first.body"), ChatFormatting.RED);
            return;
        }
        finish = color;
        clank(SoundEvents.FIRE_EXTINGUISH, 1.6f);
        changed();
    }

    // =================================================================== in and out
    private boolean empty() {
        return !frame;
    }

    /** Puts the player's nearest rig on the lift, or the first one packed away. */
    public void raise(ServerPlayer p) {
        if (!installed) {
            return;
        }
        if (!empty()) {
            tell(p, Component.translatable("golemgarage.car.lift_taken"), ChatFormatting.RED);
            return;
        }
        RigEntity rig = p.serverLevel().getEntitiesOfClass(RigEntity.class, p.getBoundingBox().inflate(14), r -> r.mayManage(p) && !r.isRogue()
                && !com.xtrip.golemgarage.rival.Rivals.isVisitor(r) && !com.xtrip.golemgarage.race.Race.running(p)).stream()
                .min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
        if (rig != null) {
            rig.ejectPassengers();
            load(rig.toItem());
            rig.discard();
        } else {
            for (int i = 0; i < PARKED && empty(); i++) {
                if (parked.getItem(i).getItem() instanceof RigItem) {
                    load(parked.removeItemNoUpdate(i));
                }
            }
        }
        if (empty()) {
            tell(p, Component.translatable("golemgarage.car.no_rig"), ChatFormatting.RED);
            return;
        }
        clank(SoundEvents.PISTON_EXTEND, 0.6f);
        changed();
    }

    /** A packed rig onto the lift, every part in its place. */
    public void load(ItemStack rig) {
        if (!(rig.getItem() instanceof RigItem ri)) {
            return;
        }
        CustomData d = rig.get(ModDataComponents.RIG_DATA.get());
        CompoundTag t = d == null ? new CompoundTag() : d.copyTag();
        type = ri.variant();
        frame = body = true;
        used = 15;
        engine = CarEngine.of(t.getByte("Engine"));
        wheelKind = CarWheels.of(t.getByte("Wheels"));
        wheels = wheelCount(type);
        upgrades = t.getByte("Upgrades") & 0xFF;
        finish = t.getString("Finish");
        rest = t;
        name = rig.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME) ? rig.getHoverName().getString() : "";
    }

    private ItemStack packed() {
        ItemStack s = new ItemStack(type.item());
        CompoundTag t = rest.copy();
        if (!t.contains("Fuel")) {
            t.putInt("Fuel", 20 * 60 * 2);
        }
        t.putByte("Engine", (byte) engine.ordinal());
        t.putByte("Wheels", (byte) wheelKind.ordinal());
        t.putByte("Upgrades", (byte) upgrades);
        t.putString("Finish", finish);
        t.remove("Health"); // the Garage sends it out in one piece
        s.set(ModDataComponents.RIG_DATA.get(), CustomData.of(t));
        if (!name.isEmpty()) {
            s.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal(name));
        }
        return s;
    }

    private void clear() {
        frame = body = false;
        engine = null;
        wheels = upgrades = used = 0;
        wheelKind = CarWheels.STOCK;
        finish = name = "";
        rest = new CompoundTag();
    }

    /** Packs the finished rig away in the Garage. */
    public void park(ServerPlayer p) {
        if (!ready(p)) {
            return;
        }
        for (int i = 0; i < PARKED; i++) {
            if (parked.getItem(i).isEmpty()) {
                parked.setItem(i, packed());
                clear();
                clank(SoundEvents.PISTON_CONTRACT, 0.7f);
                changed();
                return;
            }
        }
        tell(p, Component.translatable("golemgarage.car.parking_full"), ChatFormatting.RED);
    }

    private boolean ready(ServerPlayer p) {
        if (!installed || !complete()) {
            tell(p, Component.translatable("golemgarage.car.unfinished"), ChatFormatting.RED);
            return false;
        }
        return true;
    }

    /** Drives the finished rig out through the doorway; if there's no room outside, it comes packed up. */
    public void rollOut(ServerPlayer p) {
        if (!ready(p) || !(garage.getLevel() instanceof ServerLevel level)) {
            return;
        }
        ItemStack s = packed();
        RigEntity rig = ModEntities.RIG.get().create(level);
        boolean out = false;
        Direction in = garage.inward();
        BlockPos min = garage.getBayMin(), max = garage.getBayMax();
        if (rig != null && min != null && max != null) {
            float yaw = in.toYRot();
            Vec3 mid = new Vec3((min.getX() + max.getX() + 1) / 2.0, min.getY(), (min.getZ() + max.getZ() + 1) / 2.0);
            double half = (in.getAxis() == Direction.Axis.X ? max.getX() - min.getX() : max.getZ() - min.getZ()) / 2.0;
            rig.finalizeSpawn(level, level.getCurrentDifficultyAt(garage.getBlockPos()), MobSpawnType.SPAWN_EGG, null);
            rig.fromItem(s);
            rig.setHealth(rig.getMaxHealth());
            rig.setOwner(p.getUUID());
            search:
            for (double d = half + 3.5; d <= half + 7; d += 1) {
                for (int dy : new int[]{0, 1, -1, 2, -2}) {
                    rig.moveTo(mid.x + in.getStepX() * d, mid.y + dy, mid.z + in.getStepZ() * d, yaw, 0);
                    if (level.noCollision(rig) && !level.noCollision(rig, rig.getBoundingBox().move(0, -1, 0))) {
                        out = true;
                        break search;
                    }
                }
            }
        }
        if (out) {
            rig.setYBodyRot(rig.getYRot());
            rig.setYHeadRot(rig.getYRot());
            level.addFreshEntity(rig);
            level.playSound(null, rig.blockPosition(), ModSounds.RIG_HORN.get(), SoundSource.NEUTRAL, 1f, 1f);
            level.sendParticles(ParticleTypes.CLOUD, rig.getX(), rig.getY() + 0.3, rig.getZ(), 20, 0.8, 0.2, 0.8, 0.03);
            tell(p, Component.translatable("golemgarage.car.out"), ChatFormatting.GREEN);
        } else {
            give(p, s);
            tell(p, Component.translatable("golemgarage.car.out_packed"), ChatFormatting.YELLOW);
        }
        clear();
        changed();
    }

    // =================================================================== plumbing
    private void clank(net.minecraft.sounds.SoundEvent s, float pitch) {
        if (garage.getLevel() != null) {
            garage.getLevel().playSound(null, garage.getBlockPos(), s, SoundSource.BLOCKS, 0.8f, pitch);
        }
    }

    private void sparks() {
        if (garage.getLevel() instanceof ServerLevel sl && garage.carCenter() != null) {
            Vec3 c = garage.carCenter();
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y + 1.3, c.z, 24, 0.5, 0.3, 0.5, 0.15);
            sl.sendParticles(ParticleTypes.LAVA, c.x, c.y + 1.2, c.z, 4, 0.3, 0.1, 0.3, 0);
        }
    }

    private void changed() {
        garage.setChanged();
        garage.refresh();
    }

    void drop() {
        Level level = garage.getLevel();
        if (level == null || level.isClientSide) {
            return;
        }
        Containers.dropContents(level, garage.getBlockPos(), parked);
        List<ItemStack> out = new ArrayList<>();
        if (complete()) {
            out.add(packed());
        } else {
            if (frame) {
                out.addAll(refund(Step.FRAME, 1));
            }
            if (engine != null) {
                out.addAll(refund(Step.ENGINE, 1));
            }
            if (wheels > 0) {
                out.addAll(refund(Step.WHEELS, wheels));
            }
            if (body) {
                out.addAll(refund(Step.BODY, 1));
                for (int u : RigEntity.upgradeBits()) {
                    if ((upgrades & u) != 0) {
                        out.add(new ItemStack(RigEntity.upgradeItem(u)));
                    }
                }
            }
        }
        if (installed) {
            installCost().forEach(n -> out.add(n.icon().copyWithCount(n.count())));
        }
        out.forEach(s -> net.minecraft.world.level.block.Block.popResource(level, garage.getBlockPos(), s));
        clear();
        installed = false;
    }

    void save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag t = new CompoundTag();
        t.putBoolean("Installed", installed);
        t.putString("Type", type.id());
        t.putBoolean("Frame", frame);
        t.putBoolean("Body", body);
        t.putInt("Engine", engine == null ? -1 : engine.ordinal());
        t.putInt("WheelKind", wheelKind.ordinal());
        t.putInt("Wheels", wheels);
        t.putInt("Upgrades", upgrades);
        t.putInt("Used", used);
        t.putString("Finish", finish);
        t.put("Rest", rest);
        t.putString("Name", name);
        t.put("Parked", ContainerHelper.saveAllItems(new CompoundTag(), parked.getItems(), true, registries));
        tag.put("CarLift", t);
    }

    void load(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag t = tag.getCompound("CarLift");
        installed = t.getBoolean("Installed");
        for (RigVariant v : RigVariant.values()) {
            if (v.id().equals(t.getString("Type"))) {
                type = v;
            }
        }
        frame = t.getBoolean("Frame");
        body = t.getBoolean("Body");
        int e = t.contains("Engine") ? t.getInt("Engine") : -1;
        engine = e < 0 ? null : CarEngine.of(e);
        wheelKind = CarWheels.of(t.getInt("WheelKind"));
        wheels = t.getInt("Wheels");
        upgrades = t.getInt("Upgrades");
        used = t.getInt("Used");
        finish = t.getString("Finish");
        rest = t.getCompound("Rest");
        name = t.getString("Name");
        RepairQueue.read(parked, t.getCompound("Parked"), registries);
    }
}
