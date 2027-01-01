package com.xtrip.golemgarage.race;

import com.xtrip.golemgarage.Config;
import com.xtrip.golemgarage.GolemGarage;
import com.xtrip.golemgarage.ModEvents;
import com.xtrip.golemgarage.ModSounds;
import com.xtrip.golemgarage.advancement.ModTriggers;
import com.xtrip.golemgarage.entity.ModEntities;
import com.xtrip.golemgarage.entity.RigEntity;
import com.xtrip.golemgarage.entity.RigVariant;
import com.xtrip.golemgarage.rival.RivalCrew;
import com.xtrip.golemgarage.rival.RivalData;
import com.xtrip.golemgarage.rival.Rivals;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Trips to the Badlands Raceway. A rival crew sends a challenge; a player who accepts is taken there with their rig (or
 * a loaned one), races all three crews for two laps, and is brought back to where they were. Where that was, and the
 * rig, are saved for the length of the trip, so a crash or a logout halfway doesn't lose either.
 */
@EventBusSubscriber(modid = GolemGarage.MOD_ID)
public final class Raceway {
    public static final ResourceKey<Level> WORLD = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(GolemGarage.MOD_ID, "raceway"));
    private static final int LAPS = 2, INVITE_TICKS = 20 * 60 * 3;
    private static final int[] PRIZE = {16, 6, 2};
    private static final String LOANER = "golemgarage_loaner";

    private record Invite(RivalCrew crew, long until) {
    }

    private static final Map<UUID, Invite> INVITES = new HashMap<>();

    private Raceway() {
    }

    public static void reset() {
        INVITES.clear();
    }

    public static boolean at(Entity e) {
        return e.level().dimension() == WORLD;
    }

    /** The ground a wheel stands on: in the Raceway that's the track, never a roof or an arch over it. */
    public static BlockPos ground(ServerLevel level, BlockPos p) {
        return level.dimension() == WORLD ? new BlockPos(p.getX(), RacewayTrack.ground(p.getX(), p.getZ()), p.getZ())
                : level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p);
    }

    // =================================================================== the challenge
    public static void invite(ServerPlayer p, RivalCrew crew) {
        INVITES.put(p.getUUID(), new Invite(crew, p.serverLevel().getGameTime() + INVITE_TICKS));
        p.sendSystemMessage(Component.literal("<").append(crew.boss()).append("> ").append(Component.translatable("golemgarage.raceway.invite")));
        p.sendSystemMessage(button("accept", ChatFormatting.GREEN).append("   ").append(button("decline", ChatFormatting.GRAY)));
        p.playNotifySound(ModSounds.RIG_HORN.get(), SoundSource.NEUTRAL, 0.7f, 0.8f);
    }

    private static net.minecraft.network.chat.MutableComponent button(String what, ChatFormatting color) {
        return Component.literal("[").append(Component.translatable("golemgarage.raceway." + what)).append("]").withStyle(Style.EMPTY.withColor(color).withBold(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/golemgarage raceway " + what))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("golemgarage.raceway." + what + ".tip"))));
    }

    /** Some mornings a crew calls. */
    public static boolean morning(ServerPlayer p) {
        if (!Config.get(Config.RACEWAY_INVITES::get, true) || at(p) || Race.running(p) || p.getRandom().nextInt(5) != 0) {
            return false;
        }
        invite(p, RivalCrew.of(p.getRandom().nextInt(3)));
        return true;
    }

    public static int answer(ServerPlayer p, boolean yes) {
        Invite i = INVITES.remove(p.getUUID());
        if (i == null || p.serverLevel().getGameTime() > i.until) {
            p.sendSystemMessage(Component.translatable("golemgarage.raceway.no_invite").withStyle(ChatFormatting.RED));
            return 0;
        }
        if (!yes) {
            p.sendSystemMessage(Component.literal("<").append(i.crew.boss()).append("> ").append(Component.translatable("golemgarage.raceway.declined")));
            return 1;
        }
        return go(List.of(p), i.crew) ? 1 : 0;
    }

    // =================================================================== there
    /** Takes these players to the Raceway and lines them up. Each brings their rig if it's close by. */
    public static boolean go(List<ServerPlayer> all, @Nullable RivalCrew host) {
        MinecraftServer server = all.get(0).getServer();
        ServerLevel track = server == null ? null : server.getLevel(WORLD);
        List<ServerPlayer> players = all.stream().filter(p -> p.isAlive() && !p.isSpectator() && !at(p) && !Race.running(p)).limit(4).toList();
        if (track == null || players.isEmpty()) {
            return false;
        }
        Trips trips = Trips.get(server);
        int lane = 0;
        Set<Integer> taken = new HashSet<>();
        trips.all.values().forEach(t -> taken.add(t.lane));
        while (taken.contains(lane)) {
            lane++;
        }
        final int where = lane;
        List<UUID> ids = new ArrayList<>();
        for (int i = 0; i < players.size(); i++) {
            ServerPlayer p = players.get(i);
            Trip t = new Trip();
            t.lane = lane;
            t.dimension = p.level().dimension();
            t.pos = p.position();
            t.yaw = p.getYRot();
            RigEntity rig = p.getVehicle() instanceof RigEntity r && mine(r, p) ? r : p.serverLevel().getEntitiesOfClass(RigEntity.class,
                    p.getBoundingBox().inflate(16), r -> mine(r, p) && r.getPassengers().isEmpty() && r.getFuel() > 2400).stream()
                    .min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
            p.stopRiding();
            if (rig != null) {
                rig.ejectPassengers();
                t.rig = rig.toItem();
                t.rigPos = rig.position();
                rig.discard();
            }
            trips.all.put(p.getUUID(), t);
            trips.setDirty();
            ids.add(p.getUUID());
            Vec3 at = grid(lane, i);
            p.teleportTo(track, at.x, at.y + 0.2, at.z, heading(), 0);
            p.sendSystemMessage(Component.translatable(rig != null ? "golemgarage.raceway.welcome" : "golemgarage.raceway.welcome_loaner", LAPS).withStyle(ChatFormatting.GOLD));
        }
        ModTriggers.award(players.get(0), "raceway");
        // A moment for the world to appear, then everyone into their rigs.
        int[] wait = {0};
        ModEvents.later(server, 200, tick -> {
            if (++wait[0] < 30) {
                return false;
            }
            lineUp(server, track, where, ids, host);
            return true;
        });
        return true;
    }

    private static boolean mine(RigEntity r, Player p) {
        return r.mayManage(p) && !r.isRogue() && !Rivals.isVisitor(r);
    }

    /** Places on the grid: one behind the other down the middle, the rivals to either side of the first. */
    private static Vec3 grid(int lane, int i) {
        int at = RacewayTrack.START - 6 - 8 * i;
        return RacewayTrack.at(at, lane);
    }

    private static float heading() {
        Vec3 d = RacewayTrack.at(RacewayTrack.START + 4, 0).subtract(RacewayTrack.at(RacewayTrack.START - 4, 0));
        return (float) (net.minecraft.util.Mth.atan2(d.z, d.x) * net.minecraft.util.Mth.RAD_TO_DEG) - 90;
    }

    private static void lineUp(MinecraftServer server, ServerLevel track, int lane, List<UUID> ids, @Nullable RivalCrew host) {
        List<ServerPlayer> in = new ArrayList<>();
        for (int i = 0; i < ids.size(); i++) {
            ServerPlayer p = server.getPlayerList().getPlayer(ids.get(i));
            Trip t = Trips.get(server).all.get(ids.get(i));
            if (p == null || t == null || p.level() != track) {
                continue;
            }
            RigEntity rig = ModEntities.RIG.get().create(track);
            if (rig == null) {
                continue;
            }
            Vec3 at = grid(lane, i);
            rig.moveTo(at.x, at.y, at.z, heading(), 0);
            rig.finalizeSpawn(track, track.getCurrentDifficultyAt(rig.blockPosition()), MobSpawnType.EVENT, null);
            if (t.rig.isEmpty()) {
                rig.setVariant(RigVariant.INTERCEPTOR);
                rig.setFinish("hazard");
                rig.setFuel(RigEntity.MAX_FUEL);
                rig.addTag(LOANER);
            } else {
                rig.fromItem(t.rig);
            }
            rig.setOwner(p.getUUID());
            rig.setYBodyRot(heading());
            rig.setYHeadRot(heading());
            track.addFreshEntity(rig);
            p.startRiding(rig, true);
            in.add(p);
        }
        if (in.isEmpty()) {
            return;
        }
        List<RivalCrew> crews = new ArrayList<>(List.of(RivalCrew.values()));
        String err = Race.start(track, RacewayTrack.gates(lane), LAPS, in, crews, RacewayTrack.at(RacewayTrack.START - 6, lane),
                (p, place, ticks) -> finished(p, host, place, ticks));
        if (err != null) {
            in.forEach(p -> home(p, true));
        }
    }

    // =================================================================== and back
    private static void finished(ServerPlayer p, @Nullable RivalCrew host, int place, int ticks) {
        MinecraftServer server = p.getServer();
        Trips trips = Trips.get(server);
        long day = server.overworld().getDayTime() / 24000;
        if (place >= 1) {
            boolean paid = trips.paid.getOrDefault(p.getUUID(), -1L) == day;
            if (place <= PRIZE.length && !paid) {
                trips.paid.put(p.getUUID(), day);
                give(p, new ItemStack(Items.EMERALD, PRIZE[place - 1]));
            }
            if (place == 1) {
                if (!paid) {
                    give(p, new ItemStack(RaceContent.RACE_CUP_ITEM.get()));
                }
                ModTriggers.award(p, "rival_beaten");
            }
            p.sendSystemMessage(Component.translatable(paid ? "golemgarage.raceway.result" : place > PRIZE.length ? "golemgarage.raceway.result_none" : "golemgarage.raceway.result_prize", place, Race.time(ticks),
                    place <= PRIZE.length ? PRIZE[place - 1] : 0).withStyle(ChatFormatting.GOLD));
            int best = trips.best.getOrDefault(p.getUUID(), 0);
            if (best == 0 || ticks < best) {
                trips.best.put(p.getUUID(), ticks);
                p.sendSystemMessage(Component.translatable("golemgarage.race.record", Race.time(ticks)).withStyle(ChatFormatting.AQUA));
            }
            if (host != null) {
                RivalData.get(server).change(p.getUUID(), host, place == 1 ? 10 : 5);
            }
            trips.setDirty();
        }
        p.sendSystemMessage(Component.translatable("golemgarage.raceway.leaving").withStyle(ChatFormatting.GRAY));
        UUID id = p.getUUID();
        int[] wait = {0};
        ModEvents.later(server, 400, tick -> {
            if (++wait[0] < 120) {
                return false;
            }
            ServerPlayer q = server.getPlayerList().getPlayer(id);
            if (q != null) {
                home(q, true);
            }
            return true;
        });
    }

    private static void give(ServerPlayer p, ItemStack s) {
        if (!p.getInventory().add(s)) {
            p.drop(s, false);
        }
    }

    /** Ends a player's trip: back to where they were, the rig too. */
    public static void home(ServerPlayer p, boolean move) {
        MinecraftServer server = p.getServer();
        Trips trips = Trips.get(server);
        Trip t = trips.all.remove(p.getUUID());
        if (t == null) {
            return;
        }
        trips.setDirty();
        ServerLevel to = server.getLevel(t.dimension), track = server.getLevel(WORLD);
        if (to == null) {
            to = server.overworld();
        }
        ItemStack rig = t.rig;
        if (track != null) {
            for (RigEntity r : track.getEntities(ModEntities.RIG.get(), r -> p.getUUID().equals(r.getOwnerUuid()))) {
                if (!rig.isEmpty() && !r.getTags().contains(LOANER) && r.isAlive()) {
                    rig = r.toItem(); // as it came off the track, scratches and all
                }
                r.ejectPassengers();
                r.discard();
            }
        }
        if (move) {
            p.stopRiding();
            p.teleportTo(to, t.pos.x, t.pos.y, t.pos.z, t.yaw, 0);
            p.resetFallDistance();
        }
        if (!rig.isEmpty()) {
            RigEntity back = ModEntities.RIG.get().create(to);
            if (back == null || t.rigPos == null) {
                give(p, rig);
                return;
            }
            to.getChunk(BlockPos.containing(t.rigPos));
            back.moveTo(t.rigPos.x, t.rigPos.y, t.rigPos.z, t.yaw, 0);
            back.finalizeSpawn(to, to.getCurrentDifficultyAt(back.blockPosition()), MobSpawnType.EVENT, null);
            back.fromItem(rig);
            back.setOwner(p.getUUID());
            back.setYBodyRot(t.yaw);
            to.addFreshEntity(back);
        }
    }

    // =================================================================== keeping it tidy
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && Trips.get(p.getServer()).all.containsKey(p.getUUID())) {
            UUID id = p.getUUID();
            int[] wait = {0};
            ModEvents.later(p.getServer(), 100, tick -> {
                ServerPlayer q = p.getServer().getPlayerList().getPlayer(id);
                if (++wait[0] < 20) {
                    return false;
                }
                if (q != null && !Race.running(q)) {
                    home(q, true);
                }
                return true;
            });
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            home(p, false);
        }
    }

    /** Nobody gets hurt at the Raceway. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onDamage(LivingIncomingDamageEvent event) {
        if (at(event.getEntity()) && !event.getEntity().level().isClientSide && !event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (at(event.getPlayer()) && !event.getPlayer().isCreative()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() != null && at(event.getEntity()) && !(event.getEntity() instanceof Player p && p.isCreative())) {
            event.setCanceled(true);
        }
    }

    // =================================================================== saved
    private static final class Trip {
        ResourceKey<Level> dimension = Level.OVERWORLD;
        Vec3 pos = Vec3.ZERO;
        float yaw;
        ItemStack rig = ItemStack.EMPTY;
        @Nullable
        Vec3 rigPos;
        int lane;
    }

    private static final class Trips extends SavedData {
        final Map<UUID, Trip> all = new HashMap<>();
        final Map<UUID, Integer> best = new HashMap<>();
        /** The last day each player won something, so the prize is once a day. */
        final Map<UUID, Long> paid = new HashMap<>();

        static Trips get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Trips::new, Trips::load, null), "golemgarage_raceway");
        }

        private static ListTag vec(Vec3 v) {
            ListTag l = new ListTag();
            for (double d : new double[]{v.x, v.y, v.z}) {
                l.add(net.minecraft.nbt.DoubleTag.valueOf(d));
            }
            return l;
        }

        private static Vec3 vec(ListTag l) {
            return new Vec3(l.getDouble(0), l.getDouble(1), l.getDouble(2));
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag list = new ListTag();
            all.forEach((id, t) -> {
                CompoundTag c = new CompoundTag();
                c.putUUID("Player", id);
                c.putString("Dim", t.dimension.location().toString());
                c.put("Pos", vec(t.pos));
                c.putFloat("Yaw", t.yaw);
                c.putInt("Lane", t.lane);
                if (!t.rig.isEmpty() && t.rigPos != null) {
                    c.put("Rig", t.rig.save(registries));
                    c.put("RigPos", vec(t.rigPos));
                }
                list.add(c);
            });
            tag.put("Trips", list);
            ListTag scores = new ListTag();
            Set<UUID> known = new HashSet<>(best.keySet());
            known.addAll(paid.keySet());
            for (UUID id : known) {
                CompoundTag c = new CompoundTag();
                c.putUUID("Player", id);
                c.putInt("Best", best.getOrDefault(id, 0));
                c.putLong("Paid", paid.getOrDefault(id, -1L));
                scores.add(c);
            }
            tag.put("Scores", scores);
            return tag;
        }

        private static Trips load(CompoundTag tag, HolderLookup.Provider registries) {
            Trips r = new Trips();
            for (Tag raw : tag.getList("Trips", Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) raw;
                Trip t = new Trip();
                t.dimension = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(c.getString("Dim")));
                t.pos = vec(c.getList("Pos", Tag.TAG_DOUBLE));
                t.yaw = c.getFloat("Yaw");
                t.lane = c.getInt("Lane");
                if (c.contains("Rig")) {
                    t.rig = ItemStack.parse(registries, c.getCompound("Rig")).orElse(ItemStack.EMPTY);
                    t.rigPos = vec(c.getList("RigPos", Tag.TAG_DOUBLE));
                }
                r.all.put(c.getUUID("Player"), t);
            }
            for (Tag raw : tag.getList("Scores", Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) raw;
                if (c.getInt("Best") > 0) {
                    r.best.put(c.getUUID("Player"), c.getInt("Best"));
                }
                r.paid.put(c.getUUID("Player"), c.getLong("Paid"));
            }
            return r;
        }
    }
}
