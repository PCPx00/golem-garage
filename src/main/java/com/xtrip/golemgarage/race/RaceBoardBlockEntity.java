package com.xtrip.golemgarage.race;

import com.xtrip.golemgarage.entity.RigEntity;
import com.xtrip.golemgarage.network.BoardPayload;
import com.xtrip.golemgarage.rival.RivalCrew;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** A track: its flags in order, laps, how many rivals line up, the stake, and the best time so far. */
public class RaceBoardBlockEntity extends BlockEntity implements BoardPayload.Board {
    public static final int LAPS = 0, RIVALS = 1, STAKE = 2, START = 3, CLEAR = 4, RACEWAY = 5;
    private final List<BlockPos> flags = new ArrayList<>();
    private int laps = 2, rivals = 2, stake = 4, best;
    private String bestName = "";

    public RaceBoardBlockEntity(BlockPos pos, BlockState state) {
        super(RaceContent.BOARD_BE.get(), pos, state);
    }

    public int laps() {
        return laps;
    }

    public int rivals() {
        return rivals;
    }

    public int stake() {
        return stake;
    }

    public int best() {
        return best;
    }

    public String bestName() {
        return bestName;
    }

    public List<BlockPos> flags() {
        return flags;
    }

    /** Adds a checkpoint at the end of the track; returns its number. */
    public int addFlag(BlockPos pos) {
        tidy();
        flags.remove(pos);
        flags.add(pos.immutable());
        best = 0;
        bestName = "";
        changed();
        return flags.size();
    }

    /** Forgets flags that have been dug up. */
    private void tidy() {
        flags.removeIf(p -> level != null && level.isLoaded(p) && !level.getBlockState(p).is(RaceContent.FLAG.get()));
    }

    private void changed() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
        }
    }

    @Override
    public void press(ServerPlayer player, int action, int arg) {
        int d = Integer.signum(arg);
        switch (action) {
            case LAPS -> laps = Math.max(1, Math.min(9, laps + d));
            case RIVALS -> rivals = Math.max(0, Math.min(3, rivals + d));
            case STAKE -> stake = Math.max(0, Math.min(32, stake + 4 * d));
            case CLEAR -> flags.clear();
            case RACEWAY -> {
                // The one who asked, and any friends waiting in their rigs by the board.
                List<ServerPlayer> party = new ArrayList<>(List.of(player));
                ((ServerLevel) level).players().stream().filter(p -> p != player && p.getVehicle() instanceof RigEntity
                        && p.distanceToSqr(Vec3.atCenterOf(worldPosition)) < 16 * 16).forEach(party::add);
                Raceway.go(party, null);
                return;
            }
            case START -> {
                String err = start((ServerLevel) level, player);
                if (err != null) {
                    player.displayClientMessage(Component.translatable(err, stake).withStyle(ChatFormatting.RED), false);
                }
            }
            default -> {
            }
        }
        changed();
    }

    /** Everyone sitting in a rig within 16 blocks races. Each puts in the stake; each rival matches it. First takes all. */
    private String start(ServerLevel level, ServerPlayer by) {
        tidy();
        if (flags.size() < 3) {
            return "golemgarage.race.need_flags";
        }
        if (Race.running(by)) {
            return "golemgarage.race.busy";
        }
        List<ServerPlayer> in = level.players().stream().filter(p -> p.getVehicle() instanceof RigEntity
                && p.distanceToSqr(Vec3.atCenterOf(worldPosition)) < 16 * 16 && !Race.running(p)).toList();
        if (!in.contains(by)) {
            return "golemgarage.race.need_rig";
        }
        for (ServerPlayer p : in) {
            if (!p.isCreative() && p.getInventory().countItem(Items.EMERALD) < stake) {
                return "golemgarage.race.need_stake";
            }
        }
        for (ServerPlayer p : in) {
            if (!p.isCreative()) {
                p.getInventory().clearOrCountMatchingItems(s -> s.is(Items.EMERALD), stake, p.inventoryMenu.getCraftSlots());
            }
        }
        int pot = stake * (in.size() + rivals);
        List<RivalCrew> crews = new ArrayList<>(List.of(RivalCrew.values())).subList(0, rivals);
        return Race.start(level, flags, laps, in, crews, in.get(0).position(), (p, place, ticks) -> finish(p, in.size(), pot, place, ticks));
    }

    private void finish(ServerPlayer p, int players, int pot, int place, int ticks) {
        if (place < 1) {
            return;
        }
        if (place == 1) {
            if (pot > 0) {
                give(p, new ItemStack(Items.EMERALD, Math.min(64, pot)));
            }
            ItemStack cup = new ItemStack(RaceContent.RACE_CUP_ITEM.get());
            cup.set(DataComponents.LORE, new ItemLore(List.of(Component.translatable("golemgarage.race.cup", p.getGameProfile().getName(), Race.time(ticks))
                    .withStyle(s -> s.withColor(ChatFormatting.GRAY).withItalic(false)))));
            if (rivals > 0 || players > 1) {
                give(p, cup);
            }
        }
        if (best == 0 || ticks < best) {
            best = ticks;
            bestName = p.getGameProfile().getName();
            p.sendSystemMessage(Component.translatable("golemgarage.race.record", Race.time(ticks)).withStyle(ChatFormatting.AQUA));
            changed();
        }
    }

    private static void give(ServerPlayer p, ItemStack s) {
        if (!p.getInventory().add(s)) {
            p.drop(s, false);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLongArray("Flags", flags.stream().mapToLong(BlockPos::asLong).toArray());
        tag.putInt("Laps", laps);
        tag.putInt("Rivals", rivals);
        tag.putInt("Stake", stake);
        tag.putInt("Best", best);
        tag.putString("BestName", bestName);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        flags.clear();
        for (long l : tag.getLongArray("Flags")) {
            flags.add(BlockPos.of(l));
        }
        laps = Math.max(1, tag.getInt("Laps"));
        rivals = tag.getInt("Rivals");
        stake = tag.getInt("Stake");
        best = tag.getInt("Best");
        bestName = tag.getString("BestName");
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
