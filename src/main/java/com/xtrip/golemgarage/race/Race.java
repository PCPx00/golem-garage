package com.xtrip.golemgarage.race;

import com.xtrip.golemgarage.GolemGarage;
import com.xtrip.golemgarage.advancement.ModTriggers;
import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.entity.RigEntity;
import com.xtrip.golemgarage.entity.RigVariant;
import com.xtrip.golemgarage.golem.RogueMarchGoal;
import com.xtrip.golemgarage.rival.RivalCrew;
import com.xtrip.golemgarage.rival.Rivals;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * A rig race through checkpoints, for a set number of laps. Players drive their own rigs; rival crews line up with
 * theirs. A pillar of light stands over your next checkpoint, and the action bar shows your place, lap and time.
 */
@EventBusSubscriber(modid = GolemGarage.MOD_ID)
public final class Race {
    /** Called for each player who finishes, or drops out (place 0). */
    public interface Result {
        void done(ServerPlayer player, int place, int ticks);
    }

    private static final int COUNTDOWN = 100, GATE = 7, TIME_LIMIT = 20 * 60 * 8;
    private static final double GHOST_SPEED = 0.55;
    private static final String[] ARROWS = {"\u2191", "\u2197", "\u2192", "\u2198", "\u2193", "\u2199", "\u2190", "\u2196"};
    private static final List<Race> ACTIVE = new ArrayList<>();

    private static final class Racer {
        @Nullable
        UUID player;
        @Nullable
        RigEntity rig;
        Component name;
        float skill = 1;
        /** Gates passed in all, and the finishing place and time (0 while racing, -1 out). */
        int gates, place, time;
        int stuck;
        /** Where a rival is while nobody is near enough to see it: it drives on without a rig until someone is. */
        @Nullable
        Vec3 ghost;
        @Nullable
        RivalCrew crew;
        double best = Double.MAX_VALUE;
        Result result;
    }

    private final ServerLevel level;
    private final List<BlockPos> track;
    private final int laps;
    private final List<Racer> racers = new ArrayList<>();
    private int ticks = -COUNTDOWN, finished;
    private boolean over;

    private Race(ServerLevel level, List<BlockPos> track, int laps) {
        this.level = level;
        this.track = track;
        this.laps = laps;
    }

    public static void reset() {
        ACTIVE.clear();
    }

    public static boolean running(ServerPlayer p) {
        return ACTIVE.stream().anyMatch(r -> r.racers.stream().anyMatch(x -> p.getUUID().equals(x.player) && x.place == 0));
    }

    public static boolean racing(Entity rig) {
        for (Race r : ACTIVE) {
            for (Racer x : r.racers) {
                if (x.player == null && (x.rig == rig || x.rig != null && x.rig.hasPassenger(rig))) {
                    return true;
                }
            }
        }
        return false;
    }

    /** A ring of checkpoints around a spot, on ground a rig can drive. */
    public static List<BlockPos> loop(ServerLevel level, BlockPos c, float yaw, int radius, int n) {
        List<BlockPos> out = new ArrayList<>();
        double turn = (yaw + 90) * Mth.DEG_TO_RAD; // the first one is straight ahead
        for (int i = 0; i < n; i++) {
            double a = turn + Math.PI * 2 * i / n;
            for (int tries = 0; tries < 9; tries++) {
                double r = radius * (0.7 + level.random.nextDouble() * 0.45) - tries * 3;
                BlockPos q = c.offset((int) (Math.cos(a) * r), 0, (int) (Math.sin(a) * r));
                if (!level.isLoaded(q)) {
                    continue;
                }
                q = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, q);
                if (level.getFluidState(q.below()).isEmpty()) {
                    out.add(q);
                    break;
                }
            }
        }
        out.add(c); // back where it started
        return out;
    }

    /** Lines everyone up and starts the countdown. Returns a message key if it can't. */
    @Nullable
    public static String start(ServerLevel level, List<BlockPos> track, int laps, List<ServerPlayer> players, List<RivalCrew> rivals,
                               Vec3 line, Result result) {
        Race race = new Race(level, List.copyOf(track), Math.max(1, laps));
        for (ServerPlayer p : players) {
            if (!(p.getVehicle() instanceof RigEntity rig)) {
                return "golemgarage.race.need_rig";
            }
            Racer x = new Racer();
            x.player = p.getUUID();
            x.rig = rig;
            x.name = p.getDisplayName();
            x.result = result;
            race.racers.add(x);
        }
        Vec3 ahead = Vec3.atBottomCenterOf(track.get(0)).subtract(line).multiply(1, 0, 1).normalize();
        Vec3 side = new Vec3(-ahead.z, 0, ahead.x);
        float yaw = (float) (Mth.atan2(ahead.z, ahead.x) * Mth.RAD_TO_DEG) - 90;
        for (int i = 0; i < rivals.size(); i++) {
            RivalCrew c = rivals.get(i);
            Vec3 at = line.add(side.scale((i % 2 == 0 ? 1 : -1) * (4 + i / 2 * 4.0)));
            at = Vec3.atBottomCenterOf(Raceway.ground(level, BlockPos.containing(at)));
            Racer x = new Racer();
            x.name = c.title();
            x.crew = c;
            x.skill = 0.92f + level.random.nextFloat() * 0.14f;
            if (race.lineUp(x, at, yaw)) {
                race.racers.add(x);
            }
        }
        ACTIVE.add(race);
        return null;
    }

    /** Puts a rival's rig and driver on the track. */
    private boolean lineUp(Racer x, Vec3 at, float yaw) {
        RigEntity rig = Rivals.rig(level, x.crew, at, yaw, x.crew == RivalCrew.RATS ? RigVariant.INTERCEPTOR : RigVariant.WAR_RIG, TIME_LIMIT);
        GolemEntity driver = rig == null ? null : Rivals.member(level, x.crew, at, false, TIME_LIMIT);
        if (driver == null) {
            return false;
        }
        driver.startRiding(rig, true);
        x.rig = rig;
        return true;
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        for (Race r : new ArrayList<>(ACTIVE)) {
            r.tick();
            if (r.over) {
                ACTIVE.remove(r);
            }
        }
    }

    private int total() {
        return track.size() * laps;
    }

    private BlockPos next(Racer x) {
        return track.get(x.gates % track.size());
    }

    private double left(Racer x) {
        return x.place > 0 ? x.place - 1000 : (total() - x.gates) * 10000.0 + Math.sqrt(where(x).distanceToSqr(Vec3.atCenterOf(next(x))));
    }

    private Vec3 where(Racer x) {
        return x.ghost != null ? x.ghost : x.rig == null ? Vec3.ZERO : x.rig.position();
    }

    /** The nearest player still racing, in blocks. */
    private double audience(Vec3 at) {
        return racers.stream().filter(o -> o.place == 0).map(this::player).filter(java.util.Objects::nonNull)
                .mapToDouble(p -> p.position().distanceTo(at)).min().orElse(1e9);
    }

    @Nullable
    private ServerPlayer player(Racer x) {
        return x.player == null ? null : level.getServer().getPlayerList().getPlayer(x.player);
    }

    private void tick() {
        ticks++;
        if (ticks <= 0) {
            if (ticks % 20 == 0) {
                int n = -ticks / 20;
                for (Racer x : racers) {
                    ServerPlayer p = player(x);
                    if (p != null && n <= 3) {
                        p.connection.send(new ClientboundSetTitleTextPacket(n == 0 ? Component.translatable("golemgarage.race.go").withStyle(ChatFormatting.GREEN)
                                : Component.literal(String.valueOf(n)).withStyle(ChatFormatting.GOLD)));
                        p.playNotifySound(SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 1f, n == 0 ? 2f : 1f);
                    }
                }
            }
            for (Racer x : racers) {
                if (x.rig != null) {
                    x.rig.setDeltaMovement(x.rig.getDeltaMovement().multiply(0, 1, 0));
                    x.rig.hurtMarked |= x.player != null && ticks % 5 == 0;
                }
            }
            return;
        }
        for (Racer x : racers) {
            if (x.place == 0) {
                step(x);
            } else if (x.place > 0 && x.player == null && x.ghost == null && x.rig != null && !x.rig.isDeadOrDying()) {
                // Done: it drives on round the track, out of everyone's way.
                Vec3 to = Vec3.atBottomCenterOf(next(x)).subtract(x.rig.position()).multiply(1, 0, 1);
                if (to.length() < gate()) {
                    x.gates++;
                    x.best = Double.MAX_VALUE;
                }
                drive(x, to.length());
            }
        }
        boolean waiting = racers.stream().anyMatch(x -> x.player != null && x.place == 0);
        if (!waiting || ticks > TIME_LIMIT) {
            end();
            return;
        }
        if (ticks % 5 == 0) {
            show();
        }
    }

    private boolean raceway() {
        return level.dimension() == Raceway.WORLD;
    }

    private int gate() {
        return raceway() ? 16 : GATE;
    }

    private void step(Racer x) {
        ServerPlayer p = player(x);
        Vec3 at = p != null && x.player != null ? p.position() : where(x);
        boolean out = x.player != null ? p == null || p.level() != level || !(p.getVehicle() instanceof RigEntity) && ++x.stuck > 200
                : x.ghost == null && (x.rig == null || x.rig.isDeadOrDying());
        if (out) {
            x.place = -1;
            if (x.result != null && p != null) {
                p.sendSystemMessage(Component.translatable("golemgarage.race.out").withStyle(ChatFormatting.RED));
                x.result.done(p, 0, ticks);
            }
            return;
        }
        BlockPos g = next(x);
        double dx = at.x - g.getX() - 0.5, dz = at.z - g.getZ() - 0.5;
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d < gate() && Math.abs(at.y - g.getY()) < 14) {
            x.gates++;
            x.best = Double.MAX_VALUE;
            x.stuck = 0;
            if (p != null) {
                p.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 0.8f, 1f + 0.5f * x.gates / total());
            }
            if (x.gates >= total()) {
                x.place = ++finished;
                x.time = ticks;
                announce(Component.translatable("golemgarage.race.finish", x.name, x.place, time(ticks)).withStyle(ChatFormatting.GOLD));
                if (p != null) {
                    if (x.place == 1) {
                        ModTriggers.award(p, "race_won");
                    }
                    x.result.done(p, x.place, ticks);
                }
                return;
            }
        }
        if (x.player == null) {
            drive(x, d);
        }
    }

    /** A rival's driver: heads for the next gate, a little faster when it's behind the leading player and slower when far ahead. */
    private void drive(Racer x, double d) {
        double crowd = audience(where(x));
        if (x.ghost == null && (crowd > 72 || x.rig.isRemoved())) {
            x.ghost = x.rig.position();
            x.rig.getPassengers().forEach(Entity::discard);
            x.rig.discard();
            x.rig = null;
        }
        if (x.ghost != null) {
            Vec3 to = (raceway() ? RacewayTrack.ahead(x.ghost, x.gates, 10) : Vec3.atBottomCenterOf(next(x))).subtract(x.ghost).multiply(1, 0, 1);
            x.ghost = x.ghost.add(to.normalize().scale((raceway() ? 0.8 : GHOST_SPEED) * x.skill));
            BlockPos at = BlockPos.containing(x.ghost);
            if (crowd > 56 || !level.isLoaded(at) || ticks % 10 != 0) {
                return;
            }
            Vec3 land = Vec3.atBottomCenterOf(Raceway.ground(level, at));
            if (!lineUp(x, land, (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90)) {
                return;
            }
            x.ghost = null;
        }
        RigEntity rig = x.rig;
        rig.getPersistentData().putBoolean("GGParked", false);
        double behind = racers.stream().filter(o -> o.player != null).mapToDouble(this::left).min().orElse(left(x)) - left(x);
        float pace = (raceway() ? 1.4f : 1.12f) * x.skill * (behind < -9000 ? 1.12f : behind > 15000 ? 0.8f : 1f);
        if (ticks % 5 == 0 || rig.getNavigation().isDone()) {
            Vec3 step = RogueMarchGoal.hop(rig, raceway() ? BlockPos.containing(RacewayTrack.ahead(rig.position(), x.gates, 15)) : next(x), 16);
            rig.getNavigation().moveTo(step.x, step.y, step.z, pace);
        }
        Vec3 v = rig.getDeltaMovement();
        if (v.horizontalDistanceSqr() > 0.002) {
            float yaw = (float) (Mth.atan2(v.z, v.x) * Mth.RAD_TO_DEG) - 90f;
            rig.setYRot(Mth.approachDegrees(rig.getYRot(), yaw, 9f));
            rig.yBodyRot = rig.getYRot();
        }
        // Wedged against something: skip past it.
        if (d < x.best - 1) {
            x.best = d;
            x.stuck = 0;
        } else if (++x.stuck > 60) {
            x.stuck = 0;
            Vec3 to = (raceway() ? RacewayTrack.ahead(rig.position(), x.gates, 8) : Vec3.atBottomCenterOf(next(x))).subtract(rig.position()).multiply(1, 0, 1).normalize().scale(7).add(rig.position());
            BlockPos q = Raceway.ground(level, BlockPos.containing(to));
            rig.teleportTo(q.getX() + 0.5, q.getY(), q.getZ() + 0.5);
        }
    }

    private void show() {
        List<Racer> order = racers.stream().filter(x -> x.place >= 0).sorted(Comparator.comparingDouble(this::left)).toList();
        for (Racer x : racers) {
            ServerPlayer p = player(x);
            if (p == null || x.place != 0) {
                continue;
            }
            BlockPos g = next(x);
            boolean last = x.gates == total() - 1;
            if (raceway()) {
                // Out here it's a flare: a column of red smoke over a fire.
                var flare = new DustParticleOptions(last ? new Vector3f(1f, 0.75f, 0.15f) : new Vector3f(0.9f, 0.05f, 0.05f), 4f);
                for (int y = 0; y < 34; y += 2) {
                    level.sendParticles(p, flare, true, g.getX() + 0.5 + Math.sin(ticks * 0.03 + y * 0.12) * y * 0.05, g.getY() + y, g.getZ() + 0.5 + y * 0.04, 2, 0.3 + y * 0.03, 0.6, 0.3 + y * 0.03, 0);
                }
                level.sendParticles(p, ParticleTypes.FLAME, true, g.getX() + 0.5, g.getY() + 0.3, g.getZ() + 0.5, 6, 0.3, 0.2, 0.3, 0.02);
                level.sendParticles(p, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, g.getX() + 0.5, g.getY() + 0.8, g.getZ() + 0.5, 1, 0.2, 0.2, 0.2, 0.01);
                pointer(p, x, g, order);
                continue;
            }
            var dust = new DustParticleOptions(last ? new Vector3f(1f, 0.8f, 0.2f) : new Vector3f(0.3f, 1f, 0.9f), 3f);
            for (int y = 0; y < 26; y += 2) {
                level.sendParticles(p, dust, true, g.getX() + 0.5, g.getY() + y, g.getZ() + 0.5, 2, 0.25, 0.4, 0.25, 0);
            }
            for (int i = 0; i < 10; i++) {
                double a = Math.PI * 2 * i / 10 + ticks * 0.05;
                level.sendParticles(p, ParticleTypes.END_ROD, true, g.getX() + 0.5 + Math.cos(a) * GATE * 0.8, g.getY() + 0.6,
                        g.getZ() + 0.5 + Math.sin(a) * GATE * 0.8, 1, 0, 0, 0, 0);
            }
            pointer(p, x, g, order);
        }
    }

    /** The line over the hotbar: which way, your place, and how long it's been. */
    private void pointer(ServerPlayer p, Racer x, BlockPos g, List<Racer> order) {
        float turn = (float) (Mth.atan2(g.getZ() + 0.5 - p.getZ(), g.getX() + 0.5 - p.getX()) * Mth.RAD_TO_DEG) - 90 - p.getYRot();
        String arrow = ARROWS[Math.floorMod(Math.round(Mth.wrapDegrees(turn) / 45f), 8)];
        p.displayClientMessage(Component.literal(arrow + "  ").append(Component.translatable(raceway() ? "golemgarage.race.status_run" : "golemgarage.race.status", order.indexOf(x) + 1, order.size(), x.gates / track.size() + 1, laps,
                x.gates % track.size() + 1, track.size(), (int) Math.sqrt(p.distanceToSqr(Vec3.atCenterOf(g))), time(ticks))).withStyle(ChatFormatting.GOLD), true);
    }

    private void announce(Component c) {
        for (Racer x : racers) {
            ServerPlayer p = player(x);
            if (p != null) {
                p.sendSystemMessage(c);
            }
        }
    }

    private void end() {
        over = true;
        for (Racer x : racers) {
            if (x.player == null && x.rig != null) {
                // The rivals hang about for a moment, then leave.
                long leave = level.getGameTime() + 200;
                x.rig.getNavigation().stop();
                x.rig.getPersistentData().putBoolean("GGParked", true);
                x.rig.getPersistentData().putLong("GGLeave", leave);
                x.rig.getPassengers().forEach(e -> e.getPersistentData().putLong("GGLeave", leave));
            } else if (x.place == 0 && x.result != null && player(x) != null) {
                x.result.done(player(x), 0, ticks);
            }
        }
    }

    public static String time(int ticks) {
        return String.format(java.util.Locale.ROOT, "%d:%04.1f", ticks / 1200, ticks % 1200 / 20f);
    }
}
