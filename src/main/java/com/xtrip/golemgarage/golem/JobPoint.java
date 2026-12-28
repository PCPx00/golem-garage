package com.xtrip.golemgarage.golem;

import com.xtrip.golemgarage.block.GarageControllerBlock;
import com.xtrip.golemgarage.block.GolemDockBlock;
import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.item.GolemLinkerItem.Mode;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Locale;

/**
 * Giving a golem orders by pointing at things: a chest means "put things here", a field "farm here", the ground "guard
 * this spot". The client shows the meaning while you aim; the server works it out again and does it.
 */
public final class JobPoint {
    /** What the player is showing the golem: anything, or one place asked for on the job screen. */
    public enum Kind {
        ANY, SPOT, PUT, TAKE
    }

    public enum Meaning {
        PUT(0xFFAA55), TAKE(0x77AAFF), FARM(0x9BE86B), FISH(0x5AB4FF), BEES(0xFFC94A), GUARD(0xFF7777), SPOT(0x77DD77),
        DOCK(0x7AF0D8), GARAGE(0xFF7777), FOLLOW(0x6FD3FF), NEED_CHEST(0x8C96A8), NOTHING(0x8C96A8);

        public final int color;

        Meaning(int color) {
            this.color = color;
        }

        public boolean works() {
            return this != NEED_CHEST && this != NOTHING;
        }

        public Component title() {
            return Component.translatable("golemgarage.point." + name().toLowerCase(Locale.ROOT));
        }
    }

    /** What pointing at this block would mean for a golem doing this job. */
    public static Meaning of(Level level, BlockPos pos, Kind kind, GolemJob job) {
        BlockState s = level.getBlockState(pos);
        if (s.isAir()) {
            return Meaning.NOTHING;
        }
        boolean garage = s.getBlock() instanceof GarageControllerBlock;
        boolean hive = s.is(BlockTags.BEEHIVES);
        boolean chest = !garage && !hive && Storage.at(level, pos) != null;
        if (kind == Kind.PUT || kind == Kind.TAKE) {
            return !chest ? Meaning.NEED_CHEST : kind == Kind.PUT ? Meaning.PUT : Meaning.TAKE;
        }
        if (kind == Kind.SPOT) {
            return Meaning.SPOT;
        }
        if (garage) {
            return Meaning.GARAGE;
        }
        if (s.getBlock() instanceof GolemDockBlock) {
            return Meaning.DOCK;
        }
        if (hive) {
            return Meaning.BEES;
        }
        if (chest) {
            return Meaning.PUT;
        }
        if (s.getBlock() instanceof CropBlock || s.getBlock() instanceof FarmBlock || s.getBlock() instanceof NetherWartBlock
                || s.getBlock() instanceof StemBlock || s.getBlock() instanceof AttachedStemBlock) {
            return Meaning.FARM;
        }
        if (level.getFluidState(pos).is(FluidTags.WATER)) {
            return Meaning.FISH;
        }
        return job.spot ? Meaning.SPOT : Meaning.GUARD;
    }

    /** Carries out what the player pointed at. A null position is the player pointing at themselves: follow me. */
    public static Meaning apply(GolemEntity g, Player player, Kind kind, BlockPos pos, Direction face) {
        JobOrder order = g.jobOrder();
        Meaning m = pos == null ? Meaning.FOLLOW : of(g.level(), pos, kind, order.job());
        switch (m) {
            case FOLLOW -> g.setJobOrder(order.with(GolemJob.FOLLOW));
            case FARM -> station(g, GolemJob.FARM, pos.above(g.level().getBlockState(pos).getBlock() instanceof FarmBlock ? 1 : 0));
            case FISH -> station(g, GolemJob.FISH, pos);
            case BEES -> station(g, GolemJob.BEES, pos);
            case GUARD -> station(g, GolemJob.GUARD, pos.relative(face));
            case SPOT -> station(g, order.job(), pos.relative(face));
            case DOCK -> {
                g.setLink(Mode.HOME, pos);
                if (order.job().switches.contains(JobSwitch.NIGHT) && !order.on(JobSwitch.NIGHT)) {
                    g.setJobOrder(order.flip(JobSwitch.NIGHT)); // a bed is for the night
                }
            }
            case GARAGE -> g.setLink(Mode.GARAGE, pos);
            case PUT, TAKE -> {
                boolean put = m == Meaning.PUT;
                if (put ? !order.job().puts : !order.job().takes) {
                    station(g, GolemJob.HAUL, stand(g.level(), pos));
                }
                Mode here = put ? Mode.CHEST_B : Mode.CHEST_A, other = put ? Mode.CHEST_A : Mode.CHEST_B;
                if (pos.equals(g.getLink(other))) {
                    g.setLink(other, null);
                }
                g.setLink(here, pos);
            }
            default -> {
                player.displayClientMessage(m.title().copy().withStyle(ChatFormatting.RED), true);
                return m;
            }
        }
        g.playSound(SoundEvents.NOTE_BLOCK_BIT.value(), 0.8f, 1.4f);
        player.displayClientMessage(Component.translatable("golemgarage.point.done", GolemMemory.nameOf(g), m.title())
                .withStyle(s -> s.withColor(m.color)), true);
        com.xtrip.golemgarage.advancement.ModTriggers.award(player, "linked");
        com.xtrip.golemgarage.advancement.ModTriggers.award(player, "rules_set");
        return m;
    }

    private static void station(GolemEntity g, GolemJob job, BlockPos at) {
        if (job.isOff()) {
            return;
        }
        JobOrder o = g.jobOrder();
        if (o.job() != job) {
            o = o.with(job);
        }
        if (o.on(JobSwitch.WITH_ME)) {
            o = o.flip(JobSwitch.WITH_ME); // shown a spot: stay at it
        }
        g.setLink(Mode.POST, at);
        g.setJobOrder(o);
    }

    /** A free place to stand right by a block. */
    public static BlockPos stand(Level level, BlockPos by) {
        BlockPos best = by.above();
        double bestD = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(by.offset(-3, -1, -3), by.offset(3, 1, 3))) {
            double d = p.distSqr(by);
            if (d >= 2 && d < bestD && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)
                    && level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getFluidState(p).isEmpty()
                    && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()) {
                bestD = d;
                best = p.immutable();
            }
        }
        return best;
    }

    private JobPoint() {
    }
}
