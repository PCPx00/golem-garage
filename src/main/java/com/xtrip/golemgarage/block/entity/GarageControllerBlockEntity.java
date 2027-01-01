package com.xtrip.golemgarage.block.entity;

import com.xtrip.golemgarage.block.GarageBay;
import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.entity.ModEntities;
import com.xtrip.golemgarage.golem.GolemData;
import com.xtrip.golemgarage.golem.GolemMaterial;
import com.xtrip.golemgarage.golem.GolemStats;
import com.xtrip.golemgarage.golem.PartInstance;
import com.xtrip.golemgarage.golem.PartSlot;
import com.xtrip.golemgarage.item.GolemItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.neoforged.neoforge.items.IItemHandler;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Holds one golem during repair. The golem is lifted on a platform in the middle of the bay,
 * the emitters lock on and sweep it with beams, then it is lowered and walks out repaired.
 *
 * Cost: one unit of each damaged part's own material (iron parts need iron ingots, gold parts
 * gold ingots, and so on), taken from the player, a chest next to the controller, or the golem.
 */
public class GarageControllerBlockEntity extends BlockEntity {
    public static final int REPAIR_TICKS = 2400;
    public static final int LIFT_TICKS = 50;

    private CompoundTag repairData;
    private int progress;
    private int required = REPAIR_TICKS;
    private BlockPos bayCenter;
    private final List<BlockPos> emitters = new ArrayList<>();

    /** Whether the room around the controller is a complete Garage (checked every 2 seconds, synced). */
    private boolean formed;

    // Planner: the room size the player chose, whether its outline shows in the world, and the auto-build queue.
    private int planW = 5, planD = 5, planH = 4;
    /** The build outline in the world. Off until switched on in the Planner (or while auto-building). */
    private boolean showPlan = false, configured;
    /** Power from cables or generators: while it lasts, repairs run at double speed (40 FE/t). */
    private final com.xtrip.golemgarage.power.PowerBuffer power = new com.xtrip.golemgarage.power.PowerBuffer(200_000, 2_000, this::setChanged);
    public static final int REPAIR_FE = 40;
    private boolean powered;
    private com.xtrip.golemgarage.block.GarageStyle style = com.xtrip.golemgarage.block.GarageStyle.WASTELAND;
    /** Golems on show in the Garage: up to six, how many depends on the room size. */
    private final net.minecraft.world.SimpleContainer showcase = new net.minecraft.world.SimpleContainer(SHOWCASE_MAX) {
        @Override
        public void setChanged() {
            super.setChanged();
            GarageControllerBlockEntity.this.setChanged();
            showcaseChanged = true;
        }
    };
    public static final int SHOWCASE_MAX = 6;
    private boolean showcaseChanged;
    private final GolemEntity[] showcaseGolems = new GolemEntity[SHOWCASE_MAX];
    private final ItemStack[] showcaseShown = new ItemStack[SHOWCASE_MAX];
    private final List<BlockPos> buildPos = new ArrayList<>();
    private final List<BlockState> buildState = new ArrayList<>();
    private int buildTotal, buildDone;
    private int tier = 1;
    private BlockPos bayMin;
    private BlockPos bayMax;
    private final List<BlockPos> litEmitters = new ArrayList<>();
    /** Hidden light blocks this Garage placed under its roof, by the lanterns. */
    private final List<BlockPos> lights = new ArrayList<>();

    /** Client only: the golem model shown during repair. */
    private GolemEntity displayGolem;
    /** Client only: when the Garage was last seen to become complete, for the sign's switch-on flicker. */
    private long formedAt = Long.MIN_VALUE / 2;

    private final RepairQueue queue = new RepairQueue(this);
    private final CarLift car = new CarLift(this);
    /** Who placed it. Golems only come by themselves to a Garage of their owner's, or a friend's. */
    @Nullable
    private java.util.UUID owner;
    /** Finished Garages that are loaded, by world. */
    private static final Map<net.minecraft.resources.ResourceKey<Level>, java.util.Set<BlockPos>> READY = new java.util.HashMap<>();

    public static void reset() {
        READY.clear();
    }

    /** The nearest finished Garage this player's golems may use, or null. */
    @Nullable
    public static BlockPos nearest(Level level, BlockPos from, int range, java.util.UUID who) {
        BlockPos best = null;
        for (BlockPos p : READY.getOrDefault(level.dimension(), java.util.Set.of())) {
            if (p.closerThan(from, range) && (best == null || p.distSqr(from) < best.distSqr(from)) && level.isLoaded(p)
                    && level.getBlockEntity(p) instanceof GarageControllerBlockEntity g && g.formed && g.welcomes(who)) {
                best = p;
            }
        }
        return best;
    }

    /** The finished Garage this spot is inside of, or null. */
    @Nullable
    public static GarageControllerBlockEntity around(Level level, BlockPos spot) {
        for (BlockPos p : READY.getOrDefault(level.dimension(), java.util.Set.of())) {
            if (p.closerThan(spot, 20) && level.isLoaded(p) && level.getBlockEntity(p) instanceof GarageControllerBlockEntity g && g.formed
                    && g.bayMin != null && g.bayMax != null && spot.getX() >= g.bayMin.getX() && spot.getX() <= g.bayMax.getX()
                    && spot.getZ() >= g.bayMin.getZ() && spot.getZ() <= g.bayMax.getZ() && spot.getY() >= g.bayMin.getY() - 1 && spot.getY() <= g.bayMax.getY()) {
                return g;
            }
        }
        return null;
    }

    private boolean welcomes(java.util.UUID who) {
        return owner == null || owner.equals(who) || level != null && level.getServer() != null
                && com.xtrip.golemgarage.golem.Trust.get(level.getServer()).of(owner).contains(who);
    }

    public void setOwner(java.util.UUID who) {
        owner = who;
        setChanged();
    }

    private void listed(boolean ready) {
        if (level instanceof ServerLevel) {
            var set = READY.computeIfAbsent(level.dimension(), k -> new java.util.HashSet<>());
            if (ready) {
                set.add(worldPosition.immutable());
            } else {
                set.remove(worldPosition);
            }
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        listed(formed);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        listed(false);
    }

    public RepairQueue queue() {
        return queue;
    }

    public CarLift car() {
        return car;
    }

    /** A player brings a golem in, by hand or by setting it down inside: it goes on the lift, or waits its turn. */
    public boolean bring(ItemStack golem, Player player) {
        CompoundTag tag = GolemItem.data(golem);
        String error = startRepair(tag, player);
        if (error == null) {
            player.displayClientMessage(Component.translatable("golemgarage.msg.repair_started").withStyle(ChatFormatting.AQUA), true);
        } else if (formed && queue.add(golem)) {
            player.displayClientMessage(Component.translatable("golemgarage.msg.repair_queued", com.xtrip.golemgarage.golem.GolemText.show(error))
                    .withStyle(ChatFormatting.YELLOW), true);
        } else {
            player.displayClientMessage(com.xtrip.golemgarage.golem.GolemText.show(formed ? com.xtrip.golemgarage.golem.GolemText.of("garage_full") : error)
                    .copy().withStyle(ChatFormatting.RED), true);
            return false;
        }
        if (!player.getAbilities().instabuild) {
            golem.shrink(1);
        }
        return true;
    }

    public void openWorkshop(net.minecraft.server.level.ServerPlayer player, boolean cars) {
        if (owner == null) {
            setOwner(player.getUUID());
        }
        player.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, p) -> cars
                        ? new com.xtrip.golemgarage.menu.CarMenu(id, inv, this) : new com.xtrip.golemgarage.menu.RepairMenu(id, inv, this),
                Component.translatable(cars ? "golemgarage.car.title" : "golemgarage.repair.title")), buf -> buf.writeBlockPos(worldPosition));
    }

    public GarageControllerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GARAGE_CONTROLLER.get(), pos, state);
    }

    public boolean isBusy() {
        return repairData != null;
    }

    public int getProgress() {
        return progress;
    }

    public int getRequired() {
        return required;
    }

    @Nullable
    public BlockPos getBayCenter() {
        return bayCenter;
    }

    public List<BlockPos> getEmitters() {
        return emitters;
    }

    public com.xtrip.golemgarage.power.PowerBuffer power() {
        return power;
    }

    /** Client: whether the last repair tick ran on power. */
    public boolean powered() {
        return powered;
    }

    public int planW() {
        return planW;
    }

    public int planD() {
        return planD;
    }

    public int planH() {
        return planH;
    }

    public boolean showPlan() {
        return showPlan;
    }

    /** False until someone picks a size (the placing player's preview size is sent right after placing). */
    public boolean configured() {
        return configured;
    }

    /** Auto-build progress 0..1, or -1 when not building. */
    public float buildProgress() {
        return buildTotal <= 0 ? -1 : buildDone / (float) buildTotal;
    }

    public com.xtrip.golemgarage.block.GarageStyle style() {
        return style;
    }

    public net.minecraft.world.SimpleContainer showcase() {
        return showcase;
    }

    /**
     * Showcase slots this Garage has room for: 1 in the smallest, 2 at 5 x 5, 4 at 7 x 7, 6 at 9 x 9 (about one per
     * 13 blocks of floor). Uses the finished room's size, or the planned size before then.
     */
    public int showcaseSlots() {
        int w, d;
        if (formed && bayMin != null && bayMax != null) {
            w = bayMax.getX() - bayMin.getX() + 1;
            d = bayMax.getZ() - bayMin.getZ() + 1;
        } else {
            w = planW;
            d = planD;
        }
        return Math.max(1, Math.min(SHOWCASE_MAX, Math.round(w * d / 13f)));
    }

    /** Client: a golem to draw for showcase slot i, kept until the item in that slot changes. */
    @Nullable
    public GolemEntity showcaseGolem(int i) {
        ItemStack st = showcase.getItem(i);
        if (st.isEmpty() || level == null) {
            showcaseGolems[i] = null;
            showcaseShown[i] = null;
            return null;
        }
        if (showcaseGolems[i] == null || showcaseShown[i] == null || !ItemStack.isSameItemSameComponents(showcaseShown[i], st)) {
            GolemEntity g = ModEntities.GOLEM.get().create(level);
            if (g != null) {
                CompoundTag data = GolemItem.data(st).copy();
                data.remove("Broken");
                g.importData(data);
            }
            showcaseGolems[i] = g;
            showcaseShown[i] = st.copy();
        }
        return showcaseGolems[i];
    }

    /** Opens the showcase slots for a player. */
    public void openShowcase(net.minecraft.server.level.ServerPlayer player) {
        var data = new net.minecraft.world.inventory.ContainerData() {
            @Override
            public int get(int i) {
                return showcaseSlots();
            }

            @Override
            public void set(int i, int v) {
            }

            @Override
            public int getCount() {
                return 1;
            }
        };
        player.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, p) ->
                        new com.xtrip.golemgarage.menu.ShowcaseMenu(id, inv, showcase, data, worldPosition),
                Component.translatable("golemgarage.showcase.title")), buf -> buf.writeBlockPos(worldPosition));
    }

    public void dropShowcase() {
        queue.drop();
        car.drop();
        if (level != null && !level.isClientSide) {
            net.minecraft.world.Containers.dropContents(level, worldPosition, showcase);
        }
    }

    /** Sends clients the latest numbers, for the garage's status page. */
    public void refresh() {
        sync();
    }

    public void setStyle(com.xtrip.golemgarage.block.GarageStyle s) {
        style = s;
        setChanged();
        sync();
    }

    public void setPlan(int w, int d, int h, boolean show) {
        planW = com.xtrip.golemgarage.block.GaragePlan.clampWidth(w);
        planD = com.xtrip.golemgarage.block.GaragePlan.clampDepth(d);
        planH = com.xtrip.golemgarage.block.GaragePlan.clampHeight(h);
        showPlan = show;
        configured = true;
        setChanged();
        sync();
    }

    /** The plan for the chosen size, checked against the world. */
    public List<com.xtrip.golemgarage.block.GaragePlan.Cell> plan() {
        Direction f = getBlockState().getValue(com.xtrip.golemgarage.block.GarageControllerBlock.FACING);
        return com.xtrip.golemgarage.block.GaragePlan.plan(level, worldPosition, f, planW, planD, planH, style);
    }

    /**
     * Starts building the planned room from the player's inventory (or for free in creative). Returns a message key
     * if it can't.
     */
    @Nullable
    public String autoBuild(Player player) {
        if (!(level instanceof ServerLevel)) {
            return null;
        }
        if (buildTotal > 0) {
            return "golemgarage.planner.err.busy";
        }
        if (formed) {
            return "golemgarage.planner.err.formed";
        }
        var cells = plan();
        var needs = com.xtrip.golemgarage.block.GaragePlan.needs(cells, player);
        if (needs.blocked() > 0) {
            return "golemgarage.planner.err.blocked";
        }
        var supply = player.getAbilities().instabuild
                ? com.xtrip.golemgarage.block.GaragePlan.creative(style, needs.walls(), needs.windows(), needs.solid(), needs.emitters())
                : com.xtrip.golemgarage.block.GaragePlan.allocate(player, needs.walls(), needs.windows(), needs.solid(),
                        needs.emitters(), false);
        if (supply == null) {
            return "golemgarage.planner.err.materials";
        }
        if (needs.fitDoors() && !player.getAbilities().instabuild) {
            com.xtrip.golemgarage.block.GaragePlan.takeDoors(player, needs.doors());
        }
        BlockState door = com.xtrip.golemgarage.block.ModBlocks.GARAGE_DOOR.get().defaultBlockState()
                .setValue(com.xtrip.golemgarage.block.GarageDoorBlock.FACING, inward());
        // Order: clear the room, lay the floor, raise the walls course by course, close the roof, fit the emitters.
        List<com.xtrip.golemgarage.block.GaragePlan.Cell> todo = new ArrayList<>(cells.stream().filter(c -> !c.done()
                && c.kind() != com.xtrip.golemgarage.block.GaragePlan.Kind.CONTROLLER).toList());
        todo.sort(java.util.Comparator.<com.xtrip.golemgarage.block.GaragePlan.Cell>comparingInt(c -> switch (c.kind()) {
                    case CLEAR -> 0;
                    case FLOOR -> 1;
                    case WALL, DOOR, WINDOW -> 2;
                    case CEILING -> 3;
                    default -> 4;
                }).thenComparingInt(c -> c.pos().getY())
                .thenComparingDouble(c -> c.pos().distSqr(worldPosition)));
        var walls = supply.walls().iterator();
        var glass = supply.windows().iterator();
        var solid = supply.solid().iterator();
        var emit = supply.emitters().iterator();
        buildPos.clear();
        buildState.clear();
        for (var c : todo) {
            BlockState st = switch (c.kind()) {
                case CLEAR -> Blocks.AIR.defaultBlockState();
                case FLOOR, CEILING -> solid.next();
                case WALL -> walls.next();
                case DOOR -> needs.fitDoors() ? door : walls.next();
                case WINDOW -> glass.next();
                default -> emit.next();
            };
            buildPos.add(c.pos());
            buildState.add(st);
        }
        buildTotal = buildPos.size();
        buildDone = 0;
        showPlan = true;
        level.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1f, 1.4f);
        setChanged();
        sync();
        return null;
    }

    /** Places the next few blocks of an auto-build, each one shot in on a beam from the controller. */
    private void tickBuild(ServerLevel sl) {
        if (buildTotal <= 0) {
            return;
        }
        int per = Math.max(1, (int) Math.ceil(buildTotal / 110.0));
        Vec3 from = Vec3.atCenterOf(worldPosition).add(0, 0.6, 0);
        for (int k = 0; k < per && buildDone < buildPos.size(); k++, buildDone++) {
            BlockPos p = buildPos.get(buildDone);
            BlockState st = buildState.get(buildDone);
            BlockState here = sl.getBlockState(p);
            Vec3 to = Vec3.atCenterOf(p);
            // Flowers and saplings in the way drop as items; plain grass just goes.
            if (!here.isAir() && !here.canBeReplaced() && com.xtrip.golemgarage.block.GaragePlan.clearable(here)) {
                sl.destroyBlock(p, true);
                here = sl.getBlockState(p);
            }
            if (st.isAir()) {
                if (here.canBeReplaced() && !here.isAir()) {
                    sl.destroyBlock(p, false);
                }
                sl.sendParticles(ParticleTypes.POOF, to.x, to.y, to.z, 3, 0.2, 0.2, 0.2, 0.01);
                continue;
            }
            if (here.isAir() || here.canBeReplaced()) {
                sl.setBlock(p, st, 3);
            } else {
                Block.popResource(sl, worldPosition.above(), new ItemStack(st.getBlock()));
                continue;
            }
            // The beam: a line of light from the controller to the new block, and sparks where it lands.
            Vec3 step = to.subtract(from);
            int n = Math.max(4, (int) (step.length() * 2));
            for (int i = 1; i <= n; i += 2) {
                Vec3 q = from.add(step.scale(i / (double) n));
                sl.sendParticles(ParticleTypes.END_ROD, q.x, q.y, q.z, 1, 0, 0, 0, 0);
            }
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, to.x, to.y, to.z, 6, 0.35, 0.35, 0.35, 0.08);
            sl.sendParticles(ParticleTypes.WAX_ON, to.x, to.y, to.z, 2, 0.3, 0.3, 0.3, 0.5);
            if (buildDone % 2 == 0) {
                float pitch = 0.7f + 0.8f * buildDone / (float) buildTotal;
                sl.playSound(null, p, st.getSoundType(sl, p, null).getPlaceSound(), SoundSource.BLOCKS, 0.5f, pitch);
            }
        }
        if (buildDone >= buildPos.size()) {
            buildPos.clear();
            buildState.clear();
            buildTotal = 0;
            buildDone = 0;
            Vec3 c = Vec3.atCenterOf(worldPosition);
            sl.playSound(null, worldPosition, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.2f, 1.2f);
            sl.playSound(null, worldPosition, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.7f, 0.8f);
            sl.sendParticles(ParticleTypes.FIREWORK, c.x, c.y + 1, c.z, 40, 0.6, 0.6, 0.6, 0.15);
            checkFormed(sl);
            setChanged();
            sync();
        } else if (sl.getGameTime() % 5 == 0) {
            setChanged();
            sync();
        }
    }

    /** Sends showcase changes to clients so the statues update. */
    private void tickShowcase() {
        if (showcaseChanged) {
            showcaseChanged = false;
            sync();
        }
    }

    /** Gives back whatever an unfinished auto-build hadn't placed yet. */
    public void refundBuild() {
        if (level == null || level.isClientSide) {
            return;
        }
        for (int i = buildDone; i < buildState.size(); i++) {
            if (!buildState.get(i).isAir()) {
                Block.popResource(level, worldPosition, new ItemStack(buildState.get(i).getBlock()));
            }
        }
        buildPos.clear();
        buildState.clear();
        buildTotal = 0;
    }

    public boolean isFormed() {
        return formed;
    }

    public int tier() {
        return tier;
    }

    @Nullable
    public BlockPos getBayMin() {
        return bayMin;
    }

    @Nullable
    public BlockPos getBayMax() {
        return bayMax;
    }

    /** Client: game ticks since the Garage became complete. */
    public long formedFor(long gameTime) {
        return gameTime - formedAt;
    }

    /** The way out of the room through the controller's wall. */
    public Direction outside() {
        return getBlockState().getValue(com.xtrip.golemgarage.block.GarageControllerBlock.FACING).getOpposite();
    }

    /** Where the idle lift pad sits: the busy center, or the middle of the formed room. */
    @Nullable
    public BlockPos padCenter() {
        if (bayCenter != null && isBusy()) {
            return bayCenter;
        }
        if (bayMin == null || bayMax == null) {
            return null;
        }
        return new BlockPos((bayMin.getX() + bayMax.getX()) / 2, bayMin.getY(), (bayMin.getZ() + bayMax.getZ()) / 2);
    }

    // =================================================================== starting a repair
    /** Starts repairing a golem from its saved data. Returns an error message, or null on success. */
    @Nullable
    public String startRepair(CompoundTag golemTag, @Nullable Player payer) {
        return start(golemTag, payer, null);
    }

    /** A golem walked in on its own (Go to Garage rule). Returns an error, or null if it entered. */
    @Nullable
    public String acceptGolem(GolemEntity golem) {
        CompoundTag tag = new CompoundTag();
        golem.exportData(tag);
        String error = start(tag, null, golem);
        if (error != null && isBusy() && formed) {
            // Someone's on the lift: it waits its turn in the Garage, if it can be paid for.
            List<IItemHandler> from = queue.sources();
            from.add(new net.neoforged.neoforge.items.wrapper.InvWrapper(golem.getInventory()));
            if (RepairQueue.covers(cost(tag), from) && queue.add(GolemItem.stackFromTag(tag))) {
                error = null;
            }
        }
        if (error == null) {
            golem.discard();
        }
        return error;
    }

    @Nullable
    private String start(CompoundTag golemTag, @Nullable Player payer, @Nullable GolemEntity golem) {
        if (level == null || isBusy()) {
            return com.xtrip.golemgarage.golem.GolemText.of("garage_busy");
        }
        GarageBay bay = GarageBay.find(level, worldPosition);
        if (bay == null) {
            return com.xtrip.golemgarage.golem.GolemText.of("garage_invalid");
        }
        Map<GolemMaterial, Integer> cost = cost(golemTag);
        List<IItemHandler> sources = new ArrayList<>();
        if (payer != null && payer.getAbilities().instabuild) {
            cost.clear();
        } else if (payer != null) {
            sources.add(new net.neoforged.neoforge.items.wrapper.PlayerMainInvWrapper(payer.getInventory()));
        }
        if (golem != null) {
            sources.add(new net.neoforged.neoforge.items.wrapper.InvWrapper(golem.getInventory()));
        }
        sources.addAll(0, queue.sources());
        if (!RepairQueue.covers(cost, sources)) {
            return missing(cost, sources);
        }
        RepairQueue.pay(cost, sources);

        GolemStats stats = GolemStats.compute(GolemData.readParts(golemTag));
        float speed = 1f;
        if (stats.matchedSet) {
            speed *= 0.8f;
        }
        if (stats.garageKit) {
            speed *= 0.8f;
        }
        this.repairData = golemTag.copy();
        this.progress = 0;
        this.required = Math.max(20, Math.round(com.xtrip.golemgarage.Config.REPAIR_SECONDS.get() * 20 * speed));
        this.bayCenter = bay.center();
        this.emitters.clear();
        this.emitters.addAll(bay.emitters());
        level.playSound(null, worldPosition, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 1f, 0.7f);
        if (GolemEntity.DEBUG) {
            com.xtrip.golemgarage.GolemGarage.LOGGER.info("[garage {}] repair started, {} ticks, paid {}",
                    worldPosition.toShortString(), required, cost);
        }
        setChanged();
        sync();
        return null;
    }

    /** What each damaged part costs to fix: one unit of its own material. */
    public static Map<GolemMaterial, Integer> cost(CompoundTag golemTag) {
        Map<GolemMaterial, Integer> cost = new LinkedHashMap<>();
        for (PartInstance p : GolemData.readParts(golemTag).values()) {
            int per = com.xtrip.golemgarage.Config.REPAIR_COST_PER_PART.get();
            if ((p.damage() > 0 || p.oxidation() > 0) && per > 0) {
                cost.merge(p.material(), per, Integer::sum);
            }
        }
        return cost;
    }

    @Nullable
    private static String missing(Map<GolemMaterial, Integer> cost, List<IItemHandler> sources) {
        List<String> lacking = new ArrayList<>();
        for (Map.Entry<GolemMaterial, Integer> e : cost.entrySet()) {
            int have = 0;
            for (IItemHandler c : sources) {
                for (int i = 0; i < c.getSlots(); i++) {
                    ItemStack s = c.getStackInSlot(i);
                    if (e.getKey().matches(s)) {
                        have += s.getCount();
                    }
                }
            }
            if (have < e.getValue()) {
                String what = net.minecraft.core.registries.BuiltInRegistries.ITEM.getTag(e.getKey().tagKey())
                        .flatMap(t -> t.stream().findFirst())
                        .map(h -> com.xtrip.golemgarage.golem.GolemText.key(h.value().getDescriptionId()))
                        .orElse(e.getKey().id());
                lacking.add(com.xtrip.golemgarage.golem.GolemText.of("garage_needs", e.getValue() - have, what));
            }
        }
        if (lacking.isEmpty()) {
            return null;
        }
        return lacking.size() == 1 ? lacking.get(0)
                : com.xtrip.golemgarage.golem.GolemText.of("garage_needs_more", lacking.get(0), lacking.size() - 1);
    }

    // =================================================================== ticking
    public static void serverTick(Level level, BlockPos pos, BlockState state, GarageControllerBlockEntity garage) {
        if (level instanceof ServerLevel sl) {
            if ((level.getGameTime() + pos.asLong()) % 40 == 0) {
                garage.checkFormed(sl);
            }
            garage.tickRepair(sl);
            garage.tickBuild(sl);
            garage.tickShowcase();
            if (garage.formed) {
                garage.queue.tick(sl);
            }
        }
    }

    /** Re-checks the room, lights or dims its emitters, and tells players when it changes. */
    private void checkFormed(ServerLevel level) {
        GarageBay bay = GarageBay.find(level, worldPosition);
        if (bay != null) {
            // Rigs parked in a finished Garage get patched up.
            net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(Vec3.atLowerCornerOf(bay.min()),
                    Vec3.atLowerCornerOf(bay.max()).add(1, 1, 1));
            for (com.xtrip.golemgarage.entity.RigEntity rig : level.getEntitiesOfClass(
                    com.xtrip.golemgarage.entity.RigEntity.class, box)) {
                rig.garageRepair(6f);
            }
        }
        if (bay != null) {
            weed(level, bay);
        }
        boolean nowFormed = bay != null;
        BlockPos min = bay == null ? null : bay.min();
        BlockPos max = bay == null ? null : bay.max();
        List<BlockPos> lit = bay == null ? List.of() : bay.emitters();
        if (bay != null) {
            placeLights(level, bay);
        } else {
            removeLights(level);
        }
        int newTier = bay == null ? 1 : bay.tier(level);
        boolean changed = newTier != tier || nowFormed != formed || !java.util.Objects.equals(min, bayMin) || !java.util.Objects.equals(max, bayMax)
                || !litEmitters.equals(lit);
        if (!changed) {
            return;
        }
        for (BlockPos e : litEmitters) {
            if (!lit.contains(e)) {
                setLit(level, e, false);
            }
        }
        for (BlockPos e : lit) {
            setLit(level, e, true);
        }
        if (nowFormed && !formed) {
            level.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.6f, 1.3f);
            // The clank of the room being bolted into a garage.
            BlockPos mid = bay.center().above();
            level.playSound(null, mid, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.35f, 0.6f);
            level.playSound(null, mid, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 0.8f, 0.8f);
            level.playSound(null, mid, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8f, 0.7f);
        } else if (!nowFormed && formed) {
            level.playSound(null, worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.6f, 1.3f);
        }
        formed = nowFormed;
        listed(formed);
        tier = newTier;
        bayMin = min;
        bayMax = max;
        litEmitters.clear();
        litEmitters.addAll(lit);
        setChanged();
        sync();
    }

    /** Grass and flowers don't grow in a Garage: whatever comes up is pulled out. */
    private static void weed(ServerLevel level, GarageBay bay) {
        for (BlockPos p : BlockPos.betweenClosed(bay.min(), new BlockPos(bay.max().getX(), bay.min().getY() + 1, bay.max().getZ()))) {
            BlockState s = level.getBlockState(p);
            if (!s.isAir() && s.getFluidState().isEmpty() && com.xtrip.golemgarage.block.GaragePlan.clearable(s)) {
                level.destroyBlock(p, !s.canBeReplaced());
            }
        }
    }

    /**
     * Lights the finished room: an invisible light block in each top corner (where the lanterns hang) and one
     * over the lift, so golems, players and the workshop are all lit, day or night.
     */
    private void placeLights(Level level, GarageBay bay) {
        BlockPos min = bay.min();
        BlockPos max = bay.max();
        int y = max.getY();
        List<BlockPos> want = new ArrayList<>(List.of(new BlockPos(min.getX(), y, min.getZ()), new BlockPos(max.getX(), y, min.getZ()),
                new BlockPos(min.getX(), y, max.getZ()), new BlockPos(max.getX(), y, max.getZ())));
        if (max.getY() - min.getY() >= 3) {
            BlockPos c = bay.center();
            want.add(new BlockPos(c.getX(), y, c.getZ()));
        }
        for (BlockPos p : lights) {
            if (!want.contains(p) && level.getBlockState(p).is(net.minecraft.world.level.block.Blocks.LIGHT)) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            }
        }
        lights.retainAll(want);
        for (int i = 0; i < want.size(); i++) {
            BlockPos p = want.get(i);
            BlockState s = level.getBlockState(p);
            int lvl = i < 4 ? 15 : 13;
            if (s.isAir()) {
                level.setBlock(p, net.minecraft.world.level.block.Blocks.LIGHT.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.LightBlock.LEVEL, lvl), 3);
            }
            if (level.getBlockState(p).is(net.minecraft.world.level.block.Blocks.LIGHT) && !lights.contains(p)) {
                lights.add(p);
                setChanged();
            }
        }
    }

    /** Takes the hidden lights down again (the room was broken, or the controller removed). */
    public void removeLights(Level level) {
        if (lights.isEmpty()) {
            return;
        }
        for (BlockPos p : lights) {
            if (level.getBlockState(p).is(net.minecraft.world.level.block.Blocks.LIGHT)) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            }
        }
        lights.clear();
        setChanged();
    }

    private static void setLit(Level level, BlockPos pos, boolean lit) {
        BlockState s = level.getBlockState(pos);
        if (s.hasProperty(com.xtrip.golemgarage.block.LaserEmitterBlock.LIT)
                && s.getValue(com.xtrip.golemgarage.block.LaserEmitterBlock.LIT) != lit) {
            level.setBlock(pos, s.setValue(com.xtrip.golemgarage.block.LaserEmitterBlock.LIT, lit), 3);
        }
    }

    /** The controller is being removed: its emitters go dim. */
    public void unlightEmitters() {
        if (level == null || level.isClientSide) {
            return;
        }
        for (BlockPos e : litEmitters) {
            setLit(level, e, false);
        }
        litEmitters.clear();
        removeLights(level);
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, GarageControllerBlockEntity garage) {
        if (garage.buildTotal > 0) {
            // While it builds, the controller's core swirls with light.
            double a = level.getGameTime() * 0.5;
            for (int k = 0; k < 2; k++) {
                double ang = a + k * Math.PI;
                level.addParticle(ParticleTypes.END_ROD, pos.getX() + 0.5 + Math.cos(ang) * 0.7, pos.getY() + 1.1,
                        pos.getZ() + 0.5 + Math.sin(ang) * 0.7, 0, 0.03, 0);
            }
        }
        if (garage.formed) {
            garage.formedParticles(level);
        }
        if (!garage.isBusy() || garage.bayCenter == null) {
            return;
        }
        if (garage.progress < garage.required) {
            garage.progress++;
        }
        long time = level.getGameTime();
        if (!garage.isWorking()) {
            return;
        }
        var rnd = level.random;
        for (int i = 0; i < garage.emitters.size(); i++) {
            if (garage.firePower(i, time) < 0.5f) {
                continue;
            }
            Vec3 t = garage.beamTarget(i, time);
            // Sparks spray off where the bolt hits, with the odd glowing ember.
            for (int k = 0; k < 2; k++) {
                level.addParticle(ParticleTypes.ELECTRIC_SPARK, t.x, t.y, t.z,
                        (rnd.nextDouble() - 0.5) * 0.5, rnd.nextDouble() * 0.3, (rnd.nextDouble() - 0.5) * 0.5);
            }
            if (rnd.nextInt(3) == 0) {
                level.addParticle(ParticleTypes.CRIT, t.x, t.y, t.z,
                        (rnd.nextDouble() - 0.5) * 0.6, rnd.nextDouble() * 0.3, (rnd.nextDouble() - 0.5) * 0.6);
            }
            if (rnd.nextInt(7) == 0) {
                level.addParticle(ParticleTypes.LAVA, t.x, t.y, t.z, 0, 0, 0);
            }
        }
        // Smoke drifts up off the golem's hot plating.
        if (time % 4 == 0) {
            Vec3 c = garage.golemBase(0);
            level.addParticle(ParticleTypes.SMOKE, c.x + (rnd.nextDouble() - 0.5) * 1.2,
                    c.y + 0.5 + rnd.nextDouble() * 2, c.z + (rnd.nextDouble() - 0.5) * 1.2, 0, 0.03, 0);
        }
        if (time % 15 == 0) {
            Vec3 c = garage.golemBase(0);
            level.addParticle(ParticleTypes.LARGE_SMOKE, c.x + (rnd.nextDouble() - 0.5), c.y + 0.3,
                    c.z + (rnd.nextDouble() - 0.5), 0, 0.02, 0);
        }
    }

    /** The roof corner of the finished Garage farthest from the controller, where the exhaust stack stands. */
    @Nullable
    public BlockPos exhaustBase() {
        if (!formed || bayMin == null || bayMax == null) {
            return null;
        }
        BlockPos best = null;
        double bestD = -1;
        for (int x : new int[]{bayMin.getX() - 1, bayMax.getX() + 1}) {
            for (int z : new int[]{bayMin.getZ() - 1, bayMax.getZ() + 1}) {
                BlockPos p = new BlockPos(x, bayMax.getY() + 2, z);
                double d = p.distSqr(worldPosition);
                if (d > bestD) {
                    bestD = d;
                    best = p;
                }
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ workshop layout (shared by renderer and particles)
    /** The way into the room from the controller. */
    public Direction inward() {
        return outside().getOpposite();
    }

    /** True when the room is big enough (5 x 5 or more) for the car and the corner props. */
    public boolean roomyEnough() {
        return formed && bayMin != null && bayMax != null
                && bayMax.getX() - bayMin.getX() >= 4 && bayMax.getZ() - bayMin.getZ() >= 4;
    }

    /** Interior corner cell centres at floor height, nearest to the controller first. */
    public List<Vec3> corners() {
        List<Vec3> out = new ArrayList<>();
        if (bayMin == null || bayMax == null) {
            return out;
        }
        double y = bayMin.getY();
        out.add(new Vec3(bayMin.getX() + 0.5, y, bayMin.getZ() + 0.5));
        out.add(new Vec3(bayMax.getX() + 0.5, y, bayMin.getZ() + 0.5));
        out.add(new Vec3(bayMin.getX() + 0.5, y, bayMax.getZ() + 0.5));
        out.add(new Vec3(bayMax.getX() + 0.5, y, bayMax.getZ() + 0.5));
        Vec3 c = Vec3.atCenterOf(worldPosition);
        out.sort(java.util.Comparator.comparingDouble(v -> (v.x - c.x) * (v.x - c.x) + (v.z - c.z) * (v.z - c.z)));
        return out;
    }

    /** The side wall the car is parked against. */
    public Direction carSide() {
        return inward().getClockWise();
    }

    /** Where the car stands: centre of its footprint at floor height, alongside the lift, facing the back wall. */
    @Nullable
    public Vec3 carCenter() {
        if (!roomyEnough()) {
            return null;
        }
        Direction side = carSide();
        double cx = (bayMin.getX() + bayMax.getX() + 1) / 2.0;
        double cz = (bayMin.getZ() + bayMax.getZ() + 1) / 2.0;
        double half = (side.getAxis() == Direction.Axis.X ? bayMax.getX() - bayMin.getX() + 1 : bayMax.getZ() - bayMin.getZ() + 1) / 2.0;
        double off = half - 0.78;
        return new Vec3(cx + side.getStepX() * off, bayMin.getY(), cz + side.getStepZ() * off);
    }

    /** A point on the car, from car-local coordinates (x forward towards the back wall, z towards the wall). */
    public Vec3 onCar(double lx, double ly, double lz) {
        Vec3 c = carCenter();
        Direction f = inward();
        Direction s = carSide();
        return new Vec3(c.x + f.getStepX() * lx + s.getStepX() * lz, c.y + ly, c.z + f.getStepZ() * lx + s.getStepZ() * lz);
    }

    /** The bench grinder runs in bursts: on for a second and a half, then off for a while. */
    public static boolean grinding(float time) {
        return time % 90 < 30;
    }

    /** The grinder wheel on the workbench, in world space. */
    @Nullable
    public Vec3 grinderPos() {
        if (!roomyEnough()) {
            return null;
        }
        Vec3 c = corners().get(0);
        return new Vec3(c.x + 0.18, c.y + 1.08, c.z + 0.2);
    }

    /** Height of the exhaust stack above its base block. */
    public static final double EXHAUST_HEIGHT = 1.8;

    /** Client: sparks and smoke while the room transforms, then a smoking exhaust stack on the roof. */
    private void formedParticles(Level level) {
        var rnd = level.random;
        long since = formedFor(level.getGameTime());
        if (since < 50 && bayMin != null && bayMax != null) {
            for (int k = 0; k < 4; k++) {
                double x = bayMin.getX() + rnd.nextDouble() * (bayMax.getX() + 1 - bayMin.getX());
                double y = bayMin.getY() + rnd.nextDouble() * (bayMax.getY() + 1 - bayMin.getY());
                double z = bayMin.getZ() + rnd.nextDouble() * (bayMax.getZ() + 1 - bayMin.getZ());
                // Snap to the nearest wall so it looks like the panels are being welded on.
                switch (rnd.nextInt(3)) {
                    case 0 -> x = rnd.nextBoolean() ? bayMin.getX() + 0.05 : bayMax.getX() + 0.95;
                    case 1 -> z = rnd.nextBoolean() ? bayMin.getZ() + 0.05 : bayMax.getZ() + 0.95;
                    default -> y = rnd.nextBoolean() ? bayMin.getY() + 0.05 : bayMax.getY() + 0.95;
                }
                level.addParticle(rnd.nextInt(3) == 0 ? ParticleTypes.SMOKE : ParticleTypes.ELECTRIC_SPARK, x, y, z,
                        (rnd.nextDouble() - 0.5) * 0.2, rnd.nextDouble() * 0.1, (rnd.nextDouble() - 0.5) * 0.2);
            }
        }
        // The car idles: its twin stacks puff smoke. The bench grinder throws sparks while it runs.
        if (carCenter() != null) {
            long t = level.getGameTime();
            for (int side = -1; side <= 1 && !car.installed(); side += 2) {
                Vec3 top = onCar(-0.62, 1.5, 0.36 * side);
                if ((t + side) % 5 == 0) {
                    level.addParticle(ParticleTypes.SMOKE, top.x, top.y, top.z, 0, 0.06, 0);
                }
                if ((t + side * 7) % 37 == 0) {
                    level.addParticle(ParticleTypes.LARGE_SMOKE, top.x, top.y, top.z, 0, 0.03, 0);
                }
            }
            // Now and then the engine backfires out of the side pipes.
            if (t % 140 < 3 && !car.installed()) {
                for (int side = -1; side <= 1; side += 2) {
                    Vec3 pipe = onCar(-0.32, 0.34, 0.56 * side);
                    Vec3 back = onCar(-1, 0, 0).subtract(onCar(0, 0, 0)).scale(0.12);
                    level.addParticle(ParticleTypes.FLAME, pipe.x, pipe.y, pipe.z, back.x, 0.01, back.z);
                    level.addParticle(ParticleTypes.SMOKE, pipe.x, pipe.y, pipe.z, back.x * 0.5, 0.02, back.z * 0.5);
                }
                if (t % 140 == 0) {
                    Vec3 c = carCenter();
                    level.playLocalSound(c.x, c.y + 0.5, c.z, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.25f, 0.6f, false);
                }
            }
            Vec3 g = grinderPos();
            if (g != null && t % 90 == 0) {
                level.playLocalSound(g.x, g.y, g.z, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.3f, 1.3f, false);
            }
            if (g != null && grinding(t)) {
                for (int k = 0; k < 2; k++) {
                    level.addParticle(rnd.nextInt(4) == 0 ? ParticleTypes.CRIT : ParticleTypes.ELECTRIC_SPARK,
                            g.x, g.y, g.z, (rnd.nextDouble() - 0.2) * 0.25, rnd.nextDouble() * 0.15, (rnd.nextDouble() - 0.5) * 0.25);
                }
            }
        }
        BlockPos stack = exhaustBase();
        if (stack != null && level.getBlockState(stack).isAir()) {
            double top = stack.getY() + EXHAUST_HEIGHT + 0.1;
            if (level.getGameTime() % 3 == 0) {
                level.addParticle(ParticleTypes.SMOKE, stack.getX() + 0.5, top, stack.getZ() + 0.5,
                        (rnd.nextDouble() - 0.5) * 0.02, 0.08, (rnd.nextDouble() - 0.5) * 0.02);
            }
            if (level.getGameTime() % (isBusy() ? 8 : 20) == 0) {
                level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, stack.getX() + 0.5, top, stack.getZ() + 0.5,
                        0, 0.04, 0);
            }
        }
    }

    /** Bolt colours, one per emitter: red-orange, electric blue, hot pink, amber. */
    public static final float[][] BOLT_COLORS = {
            {1.0f, 0.32f, 0.12f}, {0.35f, 0.55f, 1.0f}, {1.0f, 0.25f, 0.6f}, {1.0f, 0.62f, 0.15f}};
    private static final int FIRE_CYCLE = 34;

    /**
     * How hard emitter i is firing right now, 0..1. Each emitter fires in bursts (a quick flare, about a second
     * of crackling bolt, then a short pause), staggered so the lasers take turns.
     */
    public float firePower(int i, float time) {
        if (!isWorking()) {
            return 0f;
        }
        float phase = (time + i * 11) % FIRE_CYCLE;
        if (phase < 2) {
            return phase / 2f;
        }
        if (phase < 22) {
            return 1f;
        }
        if (phase < 25) {
            return (25 - phase) / 3f;
        }
        return 0f;
    }

    @Nullable
    private GarageBay repairBay;

    private void tickRepair(ServerLevel level) {
        if (repairData == null) {
            return;
        }
        // Checking the whole room is a few hundred block lookups: twice a second, not every tick.
        if (repairBay == null || level.getGameTime() % 10 == 0) {
            repairBay = GarageBay.find(level, worldPosition);
        }
        GarageBay bay = repairBay;
        if (bay == null) {
            if (level.getGameTime() % 100 == 0) {
                level.playSound(null, worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.5f, 0.8f);
            }
            return;
        }
        progress++;
        boolean nowPowered = power.use(REPAIR_FE);
        if (nowPowered) {
            progress++;
            if (level.getGameTime() % 6 == 0 && bayCenter != null) {
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, bayCenter.getX() + 0.5, bayCenter.getY() + 1.5,
                        bayCenter.getZ() + 0.5, 3, 0.4, 0.6, 0.4, 0.1);
            }
        }
        if (nowPowered != powered) {
            powered = nowPowered;
            sync();
        }
        if (progress % 5 == 0 && bay.hasSteelEmitter(level)) {
            progress++;
        }
        // Workshops work a quarter faster, Industrial Bays half again as fast.
        if (tier >= 2 && progress % (tier >= 3 ? 2 : 4) == 0) {
            progress++;
        }
        if (progress == LIFT_TICKS) {
            level.playSound(null, worldPosition, com.xtrip.golemgarage.ModSounds.GARAGE_START.get(), SoundSource.BLOCKS, 1f, 1f);
        }
        if (isWorking()) {
            long now = level.getGameTime();
            for (int i = 0; i < emitters.size(); i++) {
                if ((now + i * 11) % FIRE_CYCLE == 0) {
                    level.playSound(null, emitters.get(i), com.xtrip.golemgarage.ModSounds.GARAGE_LASER.get(),
                            SoundSource.BLOCKS, 0.5f, 0.85f + 0.1f * i);
                }
            }
        }
        if (isWorking() && progress % 23 == 0) {
            level.playSound(null, bayCenter, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.15f, 1.8f);
        }
        if (progress % 100 == 0) {
            sync();
        }
        if (progress >= required) {
            finish(level);
        }
    }

    public boolean isWorking() {
        return progress > LIFT_TICKS && progress < required - LIFT_TICKS;
    }

    /** Height of the lift platform, 0..0.6 blocks: rises at the start, lowers at the end. */
    public float liftHeight(float partial) {
        float p = progress + partial;
        float up = Mth.clamp(p / LIFT_TICKS, 0f, 1f);
        float down = Mth.clamp((required - p) / LIFT_TICKS, 0f, 1f);
        float t = Math.min(up, down);
        return 0.6f * (t * t * (3 - 2 * t));
    }

    /** Where the golem's feet are during repair, in world space. */
    public Vec3 golemBase(float partial) {
        return new Vec3(bayCenter.getX() + 0.5, bayCenter.getY() + liftHeight(partial) + 0.125, bayCenter.getZ() + 0.5);
    }

    /** Where emitter i's beam hits at this time: sweeps up and down the golem and around it. */
    public Vec3 beamTarget(int i, float time) {
        Vec3 base = golemBase(0);
        double phase = time * 0.045 + i * 1.7;
        double y = base.y + 0.3 + (Math.sin(phase) * 0.5 + 0.5) * 2.2;
        double ang = time * 0.03 + i * (Math.PI * 2 / Math.max(1, emitters.size()));
        double r = 0.5;
        return new Vec3(base.x + Math.cos(ang) * r, y, base.z + Math.sin(ang) * r);
    }

    private void finish(ServerLevel level) {
        CompoundTag tag = repairData.copy();
        Map<PartSlot, PartInstance> parts = GolemData.readParts(tag);
        for (PartInstance p : parts.values()) {
            p.repairFully();
            p.polish();
        }
        tag.put("Parts", GolemData.writeParts(parts));
        tag.putBoolean("Broken", false);
        tag.remove("HealthLeft");
        tag.putInt("Power", Integer.MAX_VALUE);

        GolemEntity golem = ModEntities.GOLEM.get().create(level);
        Player owner = tag.hasUUID("Owner") ? level.getPlayerByUUID(tag.getUUID("Owner")) : null;
        com.xtrip.golemgarage.advancement.ModTriggers.award(owner, "garage_repair");
        if (golem != null) {
            golem.importData(tag);
            golem.memory().count("repairs", golem);
            Vec3 c = Vec3.atBottomCenterOf(bayCenter);
            float yaw = (float) (Mth.atan2(worldPosition.getZ() + 0.5 - c.z, worldPosition.getX() + 0.5 - c.x)
                    * Mth.RAD_TO_DEG) - 90f;
            golem.moveTo(c.x, c.y, c.z, yaw, 0);
            golem.setYHeadRot(yaw);
            golem.setYBodyRot(yaw);
            level.addFreshEntity(golem);
            level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, c.x, c.y + 1.4, c.z, 40, 0.6, 1.0, 0.6, 0.3);
            if (owner != null) {
                owner.displayClientMessage(Component.translatable("golemgarage.msg.repaired")
                        .withStyle(ChatFormatting.GREEN), false);
            }
        } else {
            ItemStack fixed = GolemItem.stackFromTag(tag);
            if (owner == null || !owner.getInventory().add(fixed)) {
                Block.popResource(level, worldPosition.above(), fixed);
            }
        }
        if (GolemEntity.DEBUG) {
            com.xtrip.golemgarage.GolemGarage.LOGGER.info("[garage {}] repair finished", worldPosition.toShortString());
        }
        level.playSound(null, worldPosition, com.xtrip.golemgarage.ModSounds.GARAGE_DONE.get(), SoundSource.BLOCKS, 1f, 1f);
        level.playSound(null, worldPosition, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 1f, 0.7f);
        repairData = null;
        progress = 0;
        required = REPAIR_TICKS;
        setChanged();
        sync();
    }

    /** Drops the golem being repaired, still broken, when the controller is removed. */
    public void dropGolem() {
        if (repairData == null || level == null || level.isClientSide) {
            return;
        }
        CompoundTag tag = repairData.copy();
        tag.putBoolean("Broken", true);
        Block.popResource(level, worldPosition, GolemItem.stackFromTag(tag));
        repairData = null;
    }

    public MutableComponent describe() {
        GarageBay bay = level == null ? null : GarageBay.find(level, worldPosition);
        MutableComponent msg;
        if (bay == null) {
            msg = Component.translatable("golemgarage.msg.garage_bad").withStyle(ChatFormatting.RED);
        } else {
            msg = Component.translatable(bay.hasSteelEmitter(level) ? "golemgarage.msg.garage_ok_steel" : "golemgarage.msg.garage_ok",
                    bay.emitters().size()).withStyle(ChatFormatting.GREEN);
            msg.append(" ").append(Component.translatable("golemgarage.tier." + bay.tier(level)).withStyle(ChatFormatting.GOLD));
            if (bay.tier(level) < 3) {
                msg.append(" ").append(Component.translatable("golemgarage.tier.next." + bay.tier(level)).withStyle(ChatFormatting.GRAY));
            }
        }
        if (isBusy()) {
            int pct = Math.round(100f * progress / Math.max(1, required));
            msg.append(" ").append(Component.translatable("golemgarage.msg.garage_progress", pct, Math.max(0, (required - progress) / 20))
                    .withStyle(ChatFormatting.AQUA));
        } else if (bay != null) {
            msg.append(" ").append(Component.translatable("golemgarage.msg.garage_hint").withStyle(ChatFormatting.GRAY));
        }
        if (power.getEnergyStored() >= REPAIR_FE) {
            msg.append(" ").append(Component.translatable("golemgarage.garage.power",
                    com.xtrip.golemgarage.block.GeneratorInfo.fe(power.getEnergyStored())).withStyle(ChatFormatting.AQUA));
        }
        return msg;
    }

    // =================================================================== client display
    /** Client only: the golem shown on the lift during repair, rebuilt from the synced data. */
    @Nullable
    public GolemEntity displayGolem() {
        if (repairData == null || level == null) {
            displayGolem = null;
            return null;
        }
        if (displayGolem == null) {
            displayGolem = ModEntities.GOLEM.get().create(level);
            if (displayGolem != null) {
                displayGolem.importData(repairData);
            }
        }
        return displayGolem;
    }

    // =================================================================== sync and save
    private void sync() {
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        tag.remove("BuildQueue");
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        queue.save(tag, registries);
        car.save(tag, registries);
        if (owner != null) {
            tag.putUUID("Owner", owner);
        }
        tag.putInt("Progress", progress);
        tag.putInt("Required", required);
        if (repairData != null) {
            tag.put("Golem", repairData);
        }
        if (bayCenter != null) {
            tag.putLong("Center", bayCenter.asLong());
        }
        ListTag list = new ListTag();
        for (BlockPos e : emitters) {
            list.add(LongTag.valueOf(e.asLong()));
        }
        tag.put("Emitters", list);
        tag.putBoolean("Formed", formed);
        tag.putInt("Tier", tier);
        if (bayMin != null && bayMax != null) {
            tag.putLong("BayMin", bayMin.asLong());
            tag.putLong("BayMax", bayMax.asLong());
        }
        ListTag lit = new ListTag();
        for (BlockPos e : litEmitters) {
            lit.add(LongTag.valueOf(e.asLong()));
        }
        tag.put("Lit", lit);
        ListTag lightList = new ListTag();
        for (BlockPos p : lights) {
            lightList.add(LongTag.valueOf(p.asLong()));
        }
        tag.put("Lights", lightList);
        tag.putInt("PlanW", planW);
        tag.putInt("PlanD", planD);
        tag.putInt("PlanH", planH);
        tag.putBoolean("ShowPlan", showPlan);
        tag.putInt("PlanVersion", 2);
        tag.putBoolean("Configured", configured);
        tag.putString("Style", style.id());
        CompoundTag pw = new CompoundTag();
        power.save(pw);
        tag.put("Power", pw);
        tag.putBoolean("Powered", powered);
        tag.put("Showcase", net.minecraft.world.ContainerHelper.saveAllItems(new CompoundTag(),
                showcase.getItems(), true, registries));
        tag.putInt("BuildTotal", buildTotal);
        tag.putInt("BuildDone", buildDone);
        if (!buildPos.isEmpty()) {
            ListTag q = new ListTag();
            for (int i = 0; i < buildPos.size(); i++) {
                CompoundTag e = new CompoundTag();
                e.putLong("P", buildPos.get(i).asLong());
                e.put("S", net.minecraft.nbt.NbtUtils.writeBlockState(buildState.get(i)));
                q.add(e);
            }
            tag.put("BuildQueue", q);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        queue.load(tag, registries);
        car.load(tag, registries);
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        progress = tag.getInt("Progress");
        required = tag.contains("Required") ? tag.getInt("Required") : REPAIR_TICKS;
        CompoundTag newData = tag.contains("Golem") ? tag.getCompound("Golem") : null;
        if (newData == null || !newData.equals(repairData)) {
            displayGolem = null;
        }
        repairData = newData;
        bayCenter = tag.contains("Center") ? BlockPos.of(tag.getLong("Center")) : null;
        emitters.clear();
        for (Tag t : tag.getList("Emitters", Tag.TAG_LONG)) {
            emitters.add(BlockPos.of(((LongTag) t).getAsLong()));
        }
        boolean nowFormed = tag.getBoolean("Formed");
        if (nowFormed && !formed && level != null && level.isClientSide) {
            formedAt = level.getGameTime();
        }
        formed = nowFormed;
        tier = Math.max(1, tag.getInt("Tier"));
        bayMin = tag.contains("BayMin") ? BlockPos.of(tag.getLong("BayMin")) : null;
        bayMax = tag.contains("BayMax") ? BlockPos.of(tag.getLong("BayMax")) : null;
        litEmitters.clear();
        for (Tag t : tag.getList("Lit", Tag.TAG_LONG)) {
            litEmitters.add(BlockPos.of(((LongTag) t).getAsLong()));
        }
        lights.clear();
        for (Tag t : tag.getList("Lights", Tag.TAG_LONG)) {
            lights.add(BlockPos.of(((LongTag) t).getAsLong()));
        }
        if (tag.contains("PlanW")) {
            planW = tag.getInt("PlanW");
            planD = tag.getInt("PlanD");
            planH = tag.getInt("PlanH");
            // Before 0.30 the outline started on, so ruined garages showed it; old controllers start hidden.
            showPlan = tag.getInt("PlanVersion") >= 2 && tag.getBoolean("ShowPlan");
            configured = tag.getBoolean("Configured");
        }
        power.load(tag.getCompound("Power"));
        powered = tag.getBoolean("Powered");
        for (var st : com.xtrip.golemgarage.block.GarageStyle.values()) {
            if (st.id().equals(tag.getString("Style"))) {
                style = st;
            }
        }
        if (tag.contains("Showcase")) {
            showcase.getItems().clear();
            for (int i = 0; i < SHOWCASE_MAX; i++) {
                showcase.getItems().set(i, ItemStack.EMPTY);
            }
            net.minecraft.world.ContainerHelper.loadAllItems(tag.getCompound("Showcase"), showcase.getItems(), registries);
        }
        buildTotal = tag.getInt("BuildTotal");
        buildDone = tag.getInt("BuildDone");
        if (tag.contains("BuildQueue")) {
            buildPos.clear();
            buildState.clear();
            var blocks = registries.lookupOrThrow(net.minecraft.core.registries.Registries.BLOCK);
            for (Tag t : tag.getList("BuildQueue", Tag.TAG_COMPOUND)) {
                CompoundTag e = (CompoundTag) t;
                buildPos.add(BlockPos.of(e.getLong("P")));
                buildState.add(net.minecraft.nbt.NbtUtils.readBlockState(blocks, e.getCompound("S")));
            }
        } else if (level != null && !level.isClientSide) {
            buildTotal = 0;
        }
    }
}
