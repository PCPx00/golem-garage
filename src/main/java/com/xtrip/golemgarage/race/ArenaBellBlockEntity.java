package com.xtrip.golemgarage.race;

import com.xtrip.golemgarage.advancement.ModTriggers;
import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.golem.GolemMemory;
import com.xtrip.golemgarage.network.BoardPayload;
import com.xtrip.golemgarage.rival.RivalCrew;
import com.xtrip.golemgarage.rival.Rivals;
import com.xtrip.golemgarage.world.Arena;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Runs cups at an Arena Bell. Every golem within 16 blocks enters (up to eight; rival crews make up the numbers), there
 * is half a minute to bet, then they duel their way down to a champion. Points go up on the bell's league table.
 */
public class ArenaBellBlockEntity extends BlockEntity implements BoardPayload.Board {
    public static final int SPAR = 0, CUP = 1, BET = 2, BEGIN = 3;
    public static final int IDLE = 0, BETTING = 1, RUNNING = 2;
    public static final int BET_SIZE = 4, BET_TIME = 600;

    private int phase, timer, round;
    /** Everyone in the cup: Id, N (name), P (strength), Out. */
    private ListTag entrants = new ListTag();
    private final List<Integer> queue = new ArrayList<>(), through = new ArrayList<>();
    private ListTag bets = new ListTag();
    /** Points by golem name. */
    private CompoundTag table = new CompoundTag();
    private boolean fighting;

    public ArenaBellBlockEntity(BlockPos pos, BlockState state) {
        super(RaceContent.BELL_BE.get(), pos, state);
    }

    public int phase() {
        return phase;
    }

    public int timer() {
        return timer;
    }

    public ListTag entrants() {
        return entrants;
    }

    public ListTag bets() {
        return bets;
    }

    public CompoundTag table() {
        return table;
    }

    /** What a one-emerald bet on this entrant pays. */
    public float odds(int i) {
        double sum = 0;
        for (Tag t : entrants) {
            sum += ((CompoundTag) t).getDouble("P");
        }
        return (float) Math.max(1.2, Math.min(8, 0.9 * sum / Math.max(1, entrants.getCompound(i).getDouble("P"))));
    }

    @Override
    public void press(ServerPlayer p, int action, int arg) {
        ServerLevel sl = (ServerLevel) level;
        String err = null;
        switch (action) {
            case SPAR -> err = phase != IDLE ? "golemgarage.arena.busy" : Arena.ring(sl, worldPosition, p);
            case CUP -> err = open(sl, p);
            case BET -> err = bet(p, arg);
            case BEGIN -> {
                if (phase == BETTING) {
                    timer = 1;
                }
            }
            default -> {
            }
        }
        if (err != null) {
            p.displayClientMessage(Component.translatable(err).withStyle(ChatFormatting.RED), false);
        }
    }

    /** Opens a cup. Returns a message key if it can't. */
    @Nullable
    public String open(ServerLevel sl, @Nullable Player by) {
        if (phase != IDLE) {
            return "golemgarage.arena.busy";
        }
        Vec3 c = Vec3.atCenterOf(worldPosition);
        List<GolemEntity> in = new ArrayList<>(sl.getEntitiesOfClass(GolemEntity.class, new AABB(worldPosition).inflate(16), g -> g.isAlive() && !g.isBroken()
                && !g.isRogue() && g.derelict() == 0 && !g.isPassenger() && !Arena.inDuel(g)));
        if (in.isEmpty()) {
            return "golemgarage.arena.need_one";
        }
        in.sort(Comparator.comparingDouble(g -> g.distanceToSqr(c)));
        in = new ArrayList<>(in.subList(0, Math.min(8, in.size())));
        for (int i = 0; in.size() < 4; i++) {
            double a = Math.PI * 2 * i / 3;
            GolemEntity g = Rivals.member(sl, RivalCrew.of(i), Vec3.atBottomCenterOf(worldPosition).add(Math.cos(a) * 9, 0.1, Math.sin(a) * 9), false, 20 * 60 * 15);
            if (g == null) {
                break;
            }
            in.add(g);
        }
        entrants = new ListTag();
        for (GolemEntity g : in) {
            CompoundTag t = new CompoundTag();
            t.putUUID("Id", g.getUUID());
            t.putString("N", GolemMemory.nameOf(g));
            t.putDouble("P", g.getMaxHealth() * (1 + g.getArmorValue() / 25.0) * g.getAttributeValue(Attributes.ATTACK_DAMAGE));
            entrants.add(t);
        }
        bets = new ListTag();
        phase = BETTING;
        timer = BET_TIME;
        round = 0;
        call(sl, Component.translatable("golemgarage.cup.open", entrants.size()).withStyle(ChatFormatting.GOLD));
        sl.playSound(null, worldPosition, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 2f, 0.7f);
        if (by != null) {
            ModTriggers.award(by, "cup");
        }
        changed();
        return null;
    }

    @Nullable
    private String bet(ServerPlayer p, int i) {
        if (phase != BETTING || i < 0 || i >= entrants.size()) {
            return "golemgarage.cup.closed";
        }
        if (!p.isCreative()) {
            if (p.getInventory().countItem(Items.EMERALD) < BET_SIZE) {
                return "golemgarage.cup.poor";
            }
            p.getInventory().clearOrCountMatchingItems(s -> s.is(Items.EMERALD), BET_SIZE, p.inventoryMenu.getCraftSlots());
        }
        for (Tag t : bets) {
            CompoundTag b = (CompoundTag) t;
            if (b.getUUID("Who").equals(p.getUUID()) && b.getInt("On") == i) {
                b.putInt("N", b.getInt("N") + BET_SIZE);
                changed();
                return null;
            }
        }
        CompoundTag b = new CompoundTag();
        b.putUUID("Who", p.getUUID());
        b.putInt("On", i);
        b.putInt("N", BET_SIZE);
        bets.add(b);
        changed();
        return null;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ArenaBellBlockEntity b) {
        if (level instanceof ServerLevel sl && b.phase != IDLE) {
            b.tick(sl);
        }
    }

    private void tick(ServerLevel sl) {
        if (phase == BETTING) {
            if (--timer <= 0) {
                phase = RUNNING;
                queue.clear();
                through.clear();
                for (int i = 0; i < entrants.size(); i++) {
                    queue.add(i);
                }
                java.util.Collections.shuffle(queue, new java.util.Random(sl.random.nextLong()));
                timer = 40;
                changed();
            } else if (timer % 20 == 0) {
                changed();
            }
            return;
        }
        if (fighting || --timer > 0) {
            return;
        }
        // The next bout, the next round, or a champion.
        if (queue.size() >= 2) {
            int a = queue.remove(0), b = queue.remove(0);
            fight(sl, a, b);
        } else if (queue.size() == 1) {
            through.add(queue.remove(0)); // an odd one out goes straight through
        } else if (through.size() >= 2) {
            queue.addAll(through);
            through.clear();
            round++;
            call(sl, Component.translatable(queue.size() == 2 ? "golemgarage.cup.final" : "golemgarage.cup.round", round + 1).withStyle(ChatFormatting.GOLD));
        } else {
            crown(sl, through.isEmpty() ? -1 : through.get(0));
        }
    }

    @Nullable
    private GolemEntity golem(ServerLevel sl, int i) {
        return sl.getEntity(entrants.getCompound(i).getUUID("Id")) instanceof GolemEntity g && g.isAlive() && !g.isBroken() && !g.isRogue()
                && g.distanceToSqr(Vec3.atCenterOf(worldPosition)) < 40 * 40 ? g : null;
    }

    private void fight(ServerLevel sl, int a, int b) {
        GolemEntity ga = golem(sl, a), gb = golem(sl, b);
        timer = 60;
        if (ga == null || gb == null) {
            if (ga != null || gb != null) {
                pass(sl, ga != null ? a : b, ga != null ? b : a);
            }
            return;
        }
        place(ga, -3.5);
        place(gb, 3.5);
        fighting = true;
        call(sl, Component.translatable("golemgarage.cup.bout", entrants.getCompound(a).getString("N"), entrants.getCompound(b).getString("N")).withStyle(ChatFormatting.YELLOW));
        Arena.duel(sl, ga, gb, worldPosition, winner -> {
            fighting = false;
            boolean first = winner == null ? ga.getHealth() / ga.getMaxHealth() >= gb.getHealth() / gb.getMaxHealth() : winner == ga;
            pass(sl, first ? a : b, first ? b : a);
        });
    }

    private void place(GolemEntity g, double dx) {
        g.stopRiding();
        g.setHealth(g.getMaxHealth());
        g.teleportTo(worldPosition.getX() + 0.5 + dx, worldPosition.getY(), worldPosition.getZ() + 0.5);
        g.getNavigation().stop();
    }

    private void pass(ServerLevel sl, int winner, int loser) {
        through.add(winner);
        entrants.getCompound(loser).putBoolean("Out", true);
        if (golem(sl, loser) instanceof GolemEntity g) {
            g.setHealth(g.getMaxHealth());
        }
        String n = entrants.getCompound(winner).getString("N");
        table.putInt(n, table.getInt(n) + 1);
        changed();
    }

    private void crown(ServerLevel sl, int i) {
        phase = IDLE;
        GolemEntity g = i < 0 ? null : golem(sl, i);
        if (i >= 0) {
            CompoundTag t = entrants.getCompound(i);
            String n = t.getString("N");
            table.putInt(n, table.getInt(n) + 3);
            call(sl, Component.translatable("golemgarage.cup.champion", n).withStyle(ChatFormatting.GOLD));
            for (Tag x : bets) {
                CompoundTag b = (CompoundTag) x;
                ServerPlayer p = sl.getServer().getPlayerList().getPlayer(b.getUUID("Who"));
                if (b.getInt("On") == i && p != null) {
                    int win = Math.max(1, Math.round(b.getInt("N") * odds(i)));
                    for (int left = win; left > 0; left -= 64) {
                        ItemStack s = new ItemStack(Items.EMERALD, Math.min(64, left));
                        if (!p.getInventory().add(s)) {
                            p.drop(s, false);
                        }
                    }
                    p.sendSystemMessage(Component.translatable("golemgarage.cup.paid", win).withStyle(ChatFormatting.GREEN));
                    ModTriggers.award(p, "bet_won");
                }
            }
            if (g != null && !Rivals.isVisitor(g)) {
                g.addXp(60, true);
                g.memory().count("cups", g);
                g.setHealth(g.getMaxHealth());
                ItemStack cup = new ItemStack(RaceContent.ARENA_CUP_ITEM.get());
                cup.set(DataComponents.LORE, new ItemLore(List.of(Component.translatable("golemgarage.cup.lore", n)
                        .withStyle(s -> s.withColor(ChatFormatting.GRAY).withItalic(false)))));
                Player owner = g.getOwner();
                if (owner == null || !owner.getInventory().add(cup)) {
                    g.spawnAtLocation(cup);
                }
                ModTriggers.award(owner, "cup_won");
            }
            if (g != null) {
                sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, g.getX(), g.getY() + 2, g.getZ(), 80, 0.6, 0.9, 0.6, 0.4);
            }
            sl.playSound(null, worldPosition, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.BLOCKS, 1f, 1f);
        }
        entrants = new ListTag();
        bets = new ListTag();
        trim();
        changed();
    }

    /** Keeps the league table to the ten best. */
    private void trim() {
        if (table.size() > 10) {
            table.getAllKeys().stream().min(Comparator.comparingInt(table::getInt)).ifPresent(table::remove);
        }
    }

    private void call(ServerLevel sl, Component c) {
        for (ServerPlayer p : sl.players()) {
            if (p.distanceToSqr(Vec3.atCenterOf(worldPosition)) < 48 * 48) {
                p.sendSystemMessage(c);
            }
        }
    }

    private void changed() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Table", table.copy());
        // After a restart a cup in progress is drawn again with the same golems and bets.
        tag.put("Entrants", entrants.copy());
        tag.put("Bets", bets.copy());
        tag.putInt("Phase", phase);
        tag.putInt("Timer", timer);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        table = tag.getCompound("Table").copy();
        boolean client = level != null && level.isClientSide;
        entrants = tag.getList("Entrants", 10).copy();
        bets = tag.getList("Bets", 10).copy();
        phase = tag.getInt("Phase");
        timer = tag.getInt("Timer");
        if (!client && phase == RUNNING) {
            // Start the draw again with whoever is still in.
            phase = BETTING;
            timer = 100;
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

    /** Emeralds this player has on entrant i. */
    public int betOf(UUID who, int i) {
        for (Tag t : bets) {
            CompoundTag b = (CompoundTag) t;
            if (b.getUUID("Who").equals(who) && b.getInt("On") == i) {
                return b.getInt("N");
            }
        }
        return 0;
    }
}
