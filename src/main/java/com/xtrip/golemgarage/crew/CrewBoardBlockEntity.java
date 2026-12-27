package com.xtrip.golemgarage.crew;

import com.xtrip.golemgarage.advancement.ModTriggers;
import com.xtrip.golemgarage.block.GolemDockBlock;
import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.golem.GolemMemory;
import com.xtrip.golemgarage.golem.GolemMode;
import com.xtrip.golemgarage.golem.GolemRule;
import com.xtrip.golemgarage.golem.GolemRule.Action;
import com.xtrip.golemgarage.golem.GolemRule.Trigger;
import com.xtrip.golemgarage.golem.Storage;
import com.xtrip.golemgarage.golem.Trust;
import com.xtrip.golemgarage.item.GolemLinkerItem.Mode;
import com.xtrip.golemgarage.network.BoardPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Runs a crew. Every five seconds it looks at the yard (ripe crops, items on the ground, monsters, how full its golems
 * are) and at what each golem is built for, and gives everyone a role. A golem keeps its own rules: they're set aside
 * while the board has it, and come back when it leaves the crew.
 */
public class CrewBoardBlockEntity extends BlockEntity implements BoardPayload.Board {
    public enum Role { FARMER, HAULER, GUARD, REST }

    public static final int FARM = 1, HAUL = 2, GUARD = 4;
    /** Buttons: arg is a job bit, or +1/-1. */
    public static final int TOGGLE = 0, GROUP = 1, REACH = 2;
    private static final int PERIOD = 100;

    @Nullable
    private UUID owner;
    private int group = 1, reach = 12, jobs = FARM | HAUL | GUARD;
    /** What the screen shows: each golem's name and role, and any problem. */
    private ListTag roster = new ListTag();
    private String problem = "";
    private final java.util.Set<UUID> crew = new java.util.HashSet<>();

    public CrewBoardBlockEntity(BlockPos pos, BlockState state) {
        super(Crew.BOARD_BE.get(), pos, state);
    }

    public void setOwner(UUID id) {
        owner = id;
        setChanged();
    }

    public int group() {
        return group;
    }

    public int reach() {
        return reach;
    }

    public boolean does(int job) {
        return (jobs & job) != 0;
    }

    public ListTag roster() {
        return roster;
    }

    public String problem() {
        return problem;
    }

    public AABB area() {
        return new AABB(worldPosition).inflate(reach, 4, reach);
    }

    @Override
    public void press(ServerPlayer player, int action, int arg) {
        if (owner != null && !Trust.trusts(player, owner) && !player.hasPermissions(2)) {
            return;
        }
        switch (action) {
            case TOGGLE -> jobs ^= arg & 7;
            case GROUP -> {
                dismiss();
                group = Math.floorMod(group - 1 + Integer.signum(arg), 9) + 1;
            }
            case REACH -> reach = Math.max(6, Math.min(24, reach + 2 * Integer.signum(arg)));
            default -> {
                return;
            }
        }
        if (level instanceof ServerLevel sl) {
            plan(sl);
        }
        setChanged();
        sync();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CrewBoardBlockEntity b) {
        if (level instanceof ServerLevel sl && (level.getGameTime() + (pos.asLong() & 63)) % PERIOD == 0) {
            b.plan(sl);
        }
    }

    /** Lets every golem go back to its own rules. */
    public void dismiss() {
        if (level instanceof ServerLevel sl) {
            for (UUID id : crew) {
                if (sl.getEntity(id) instanceof GolemEntity g) {
                    g.leaveCrew();
                }
            }
        }
        crew.clear();
    }

    private List<GolemEntity> find(ServerLevel sl) {
        return sl.getEntitiesOfClass(GolemEntity.class, new AABB(worldPosition).inflate(48), g -> g.isAlive() && !g.isRogue() && !g.isBroken()
                && g.derelict() == 0 && g.getGroup() == group && g.getMode() == GolemMode.RULES && !g.isPassenger()
                && java.util.Objects.equals(g.getOwnerUuid(), owner));
    }

    /** The storage the crew delivers to: one touching the board, or the nearest within 4 blocks. */
    @Nullable
    private BlockPos store() {
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(worldPosition.offset(-4, -2, -4), worldPosition.offset(4, 2, 4))) {
            if (!p.equals(worldPosition) && Storage.at(level, p) != null) {
                double d = p.distSqr(worldPosition);
                if (d < bestD) {
                    bestD = d;
                    best = p.immutable();
                }
            }
        }
        return best;
    }

    private static boolean ripe(BlockState s) {
        return s.getBlock() instanceof CropBlock c && c.isMaxAge(s) || s.getBlock() instanceof NetherWartBlock && s.getValue(NetherWartBlock.AGE) >= 3;
    }

    /** Looks at the yard and gives everyone a role. */
    public void plan(ServerLevel sl) {
        List<GolemEntity> golems = find(sl);
        for (UUID id : new ArrayList<>(crew)) {
            if (golems.stream().noneMatch(g -> g.getUUID().equals(id))) {
                if (sl.getEntity(id) instanceof GolemEntity g) {
                    g.leaveCrew();
                }
                crew.remove(id);
            }
        }
        BlockPos store = store();
        AABB area = area();
        int crops = 0;
        List<BlockPos> docks = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(worldPosition.offset(-reach, -3, -reach), worldPosition.offset(reach, 3, reach))) {
            BlockState s = sl.getBlockState(p);
            if (does(FARM) && ripe(s)) {
                crops++;
            } else if (s.getBlock() instanceof GolemDockBlock) {
                docks.add(p.immutable());
            }
        }
        int litter = does(HAUL) ? sl.getEntitiesOfClass(ItemEntity.class, area, e -> e.isAlive() && !e.hasPickUpDelay()).size() : 0;
        int foes = does(GUARD) ? sl.getEntitiesOfClass(Mob.class, area.inflate(6), GolemEntity::isHostile).size() : 0;

        Map<GolemEntity, Role> roles = new HashMap<>();
        List<GolemEntity> free = new ArrayList<>(golems);
        // Guards first: one in four on a quiet day, everyone who can fight when there's trouble.
        if (does(GUARD)) {
            int want = foes > 0 ? Math.max(1, Math.min(golems.size(), foes)) : (golems.size() + 3) / 4;
            if (foes == 0 && golems.size() == 1 && (crops > 0 || litter > 0)) {
                want = 0; // a lone golem gets on with the work until something turns up
            }
            free.sort(Comparator.comparingDouble((GolemEntity g) -> -g.stats().attack - (g.crewRole() == Role.GUARD ? 1 : 0)));
            for (int i = 0; i < want && !free.isEmpty(); i++) {
                roles.put(free.remove(0), Role.GUARD);
            }
        }
        if (crops > 0) {
            int want = Math.max(1, crops / 12 + 1);
            free.sort(Comparator.comparingDouble(g -> -g.stats().work - (g.stats().scytheHarvest ? 1 : 0)));
            for (GolemEntity g : new ArrayList<>(free)) {
                if (want > 0 && g.stats().harvest) {
                    roles.put(g, Role.FARMER);
                    free.remove(g);
                    want--;
                }
            }
        }
        int haulers = litter > 0 ? 1 + litter / 6 : 0;
        free.sort(Comparator.comparingInt((GolemEntity g) -> -g.getCarrySlots()));
        for (GolemEntity g : free) {
            boolean carrying = !g.isInventoryEmpty();
            if (does(HAUL) && (haulers > 0 || carrying)) {
                roles.put(g, Role.HAULER);
                haulers--;
            } else {
                roles.put(g, Role.REST);
            }
        }

        problem = store == null && (does(FARM) || does(HAUL)) ? "no_store" : golems.isEmpty() ? "no_golems"
                : does(FARM) && crops > 0 && !roles.containsValue(Role.FARMER) ? "no_harvester" : "";
        roster = new ListTag();
        int dock = 0;
        for (GolemEntity g : golems) {
            Role role = roles.get(g);
            BlockPos home = docks.isEmpty() ? null : docks.get(dock++ % docks.size());
            Map<Mode, BlockPos> links = new EnumMap<>(Mode.class);
            links.put(Mode.AREA_1, worldPosition.offset(-reach, 0, -reach));
            links.put(Mode.AREA_2, worldPosition.offset(reach, 0, reach));
            links.put(Mode.POST, stand(sl, golems.indexOf(g)));
            if (store != null) {
                links.put(Mode.CHEST_B, store);
            }
            if (home != null) {
                links.put(Mode.HOME, home);
            }
            g.joinCrew(role, rules(g, role, store != null, home != null, litter > 0), links);
            crew.add(g.getUUID());
            CompoundTag t = new CompoundTag();
            t.putString("N", GolemMemory.nameOf(g));
            t.putString("R", role.name().toLowerCase(java.util.Locale.ROOT));
            roster.add(t);
        }
        if (golems.size() >= 3 && owner != null && roles.values().stream().distinct().count() >= 2) {
            ModTriggers.award(sl.getPlayerByUUID(owner), "crew");
        }
        sync();
    }

    /** Resting golems line up in front of the board. */
    private BlockPos stand(ServerLevel sl, int i) {
        var f = getBlockState().getValue(CrewBoardBlock.FACING);
        return worldPosition.relative(f, 2 + i / 4 * 2).relative(f.getClockWise(), (i % 4) * 2 - 3);
    }

    private List<GolemRule> rules(GolemEntity g, Role role, boolean store, boolean dock, boolean litter) {
        List<GolemRule> r = new ArrayList<>();
        r.add(new GolemRule(Trigger.POWER_BELOW, 20, dock ? Action.GO_HOME : Action.RECHARGE));
        if (role != Role.GUARD && does(GUARD)) {
            r.add(new GolemRule(Trigger.HOSTILE_WITHIN, 4, Action.ATTACK_HOSTILE));
        }
        switch (role) {
            case GUARD -> {
                r.add(new GolemRule(Trigger.HOSTILE_WITHIN, 24, Action.ATTACK_HOSTILE));
                r.add(new GolemRule(Trigger.ALWAYS, 0, Action.PATROL));
            }
            case FARMER -> {
                if (store) {
                    r.add(new GolemRule(Trigger.INVENTORY_FULL, 0, Action.DEPOSIT_TO_B));
                }
                r.add(new GolemRule(Trigger.CROP_READY, 16, Action.HARVEST_CROPS));
                if (store) {
                    r.add(new GolemRule(Trigger.ALWAYS, 0, Action.DEPOSIT_TO_B, 0, Trigger.INVENTORY_EMPTY, 0));
                }
                r.add(new GolemRule(Trigger.ALWAYS, 0, Action.PATROL));
            }
            case HAULER -> {
                boolean loaded = g.readUsedSlots() * 2 >= g.getCarrySlots() || !litter || g.nothingToFetch;
                if (store) {
                    r.add(new GolemRule(loaded ? Trigger.ALWAYS : Trigger.INVENTORY_FULL, 0, Action.DEPOSIT_TO_B, 0, Trigger.INVENTORY_EMPTY, 0));
                }
                r.add(new GolemRule(Trigger.ALWAYS, 0, Action.PICK_UP_ITEMS));
            }
            default -> {
                if (dock) {
                    r.add(new GolemRule(Trigger.POWER_BELOW, 90, Action.GO_HOME));
                }
                r.add(new GolemRule(Trigger.ALWAYS, 0, Action.GO_TO_POST));
            }
        }
        return r;
    }

    // =================================================================== saving
    private void sync() {
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (owner != null) {
            tag.putUUID("Owner", owner);
        }
        tag.putInt("Group", group);
        tag.putInt("Reach", reach);
        tag.putInt("Jobs", jobs);
        tag.put("Roster", roster.copy());
        tag.putString("Problem", problem);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        group = Math.max(1, tag.getInt("Group"));
        reach = tag.contains("Reach") ? tag.getInt("Reach") : 12;
        jobs = tag.contains("Jobs") ? tag.getInt("Jobs") : 7;
        roster = tag.getList("Roster", 10);
        problem = tag.getString("Problem");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    public Vec3 center() {
        return Vec3.atCenterOf(worldPosition);
    }
}
