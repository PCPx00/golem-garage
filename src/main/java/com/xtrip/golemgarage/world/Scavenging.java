package com.xtrip.golemgarage.world;

import com.xtrip.golemgarage.GolemGarage;
import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.entity.ModEntities;
import com.xtrip.golemgarage.entity.RigEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Scavenging trips. Use a map on a rig with golems aboard and it drives off into the wasteland. A few minutes later
 * it rolls back to where it left with the crew a little worn, some experience, and a salvage barrel of loot. The
 * bigger the crew, the better the haul; a Juggernaut's armour brings back more, an Interceptor comes back sooner.
 */
@EventBusSubscriber(modid = GolemGarage.MOD_ID)
public final class Scavenging extends SavedData {
    private static final String ID = "golemgarage_trips";
    public static final int TRIP_TICKS = 20 * 60 * 4;

    private record Trip(UUID owner, BlockPos home, String dim, long back, CompoundTag rig, List<CompoundTag> crew) {
    }

    private final List<Trip> trips = new ArrayList<>();

    public static Scavenging get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Scavenging::new, Scavenging::load, null), ID);
    }

    /** Sends the rig off. Returns a message key if it can't go. */
    public static String depart(RigEntity rig, Player player) {
        if (!(rig.level() instanceof ServerLevel level)) {
            return null;
        }
        List<GolemEntity> crew = new ArrayList<>();
        for (Entity e : rig.getPassengers()) {
            if (e instanceof GolemEntity g && !g.isRogue()) {
                crew.add(g);
            }
        }
        if (crew.isEmpty()) {
            return "golemgarage.trip.no_crew";
        }
        if (rig.getFuel() < RigEntity.MAX_FUEL / 8) {
            return "golemgarage.trip.no_fuel";
        }
        if (rig.getPassengers().stream().anyMatch(e -> e instanceof Player)) {
            return "golemgarage.trip.get_out";
        }
        List<CompoundTag> crewTags = new ArrayList<>();
        for (GolemEntity g : crew) {
            CompoundTag t = new CompoundTag();
            g.exportData(t);
            crewTags.add(t);
        }
        CompoundTag rigTag = (CompoundTag) rig.toItem().save(level.registryAccess());
        long time = rig.variant() == com.xtrip.golemgarage.entity.RigVariant.INTERCEPTOR ? TRIP_TICKS * 2 / 3 : TRIP_TICKS;
        get(level.getServer()).add(new Trip(rig.getOwnerUuid() != null ? rig.getOwnerUuid() : player.getUUID(), rig.blockPosition(), level.dimension().location().toString(),
                level.getGameTime() + time, rigTag, crewTags));
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, rig.getX(), rig.getY() + 0.5, rig.getZ(), 30, 1.2, 0.3, 1.2, 0.04);
        level.playSound(null, rig.blockPosition(), com.xtrip.golemgarage.ModSounds.RIG_HORN.get(), SoundSource.NEUTRAL, 1.2f, 1f);
        level.playSound(null, rig.blockPosition(), com.xtrip.golemgarage.ModSounds.RIG_START.get(), SoundSource.NEUTRAL, 1.2f, 1.1f);
        for (GolemEntity g : crew) {
            g.discard();
        }
        rig.discard();
        com.xtrip.golemgarage.advancement.ModTriggers.award(player, "scavenge");
        player.displayClientMessage(Component.translatable("golemgarage.trip.left", time / 1200).withStyle(ChatFormatting.GOLD), false);
        return null;
    }

    private void add(Trip t) {
        trips.add(t);
        setDirty();
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.overworld().getGameTime() % 20 != 0) {
            return;
        }
        Scavenging data = get(server);
        for (Trip t : new ArrayList<>(data.trips)) {
            ServerLevel level = null;
            for (ServerLevel l : server.getAllLevels()) {
                if (l.dimension().location().toString().equals(t.dim())) {
                    level = l;
                }
            }
            if (level == null || level.getGameTime() < t.back() || !level.isLoaded(t.home())) {
                continue;
            }
            data.trips.remove(t);
            data.setDirty();
            data.arrive(level, t);
        }
    }

    private void arrive(ServerLevel level, Trip t) {
        var rnd = level.random;
        BlockPos at = t.home();
        ItemStack rigItem = ItemStack.parseOptional(level.registryAccess(), t.rig());
        RigEntity rig = ModEntities.RIG.get().create(level);
        if (rig != null) {
            rig.fromItem(rigItem);
            rig.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, rnd.nextFloat() * 360, 0);
            if (!level.noCollision(rig)) {
                // Something was built where it stood: park on top.
                at = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
                rig.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, rig.getYRot(), 0);
            }
            rig.setOwner(t.owner());
            rig.setFuel(Math.max(0, rig.getFuel() - RigEntity.MAX_FUEL / 8));
            rig.setHealth(Math.max(4, rig.getHealth() - rnd.nextInt(20)));
            level.addFreshEntity(rig);
        }
        int crew = 0;
        for (CompoundTag ct : t.crew()) {
            GolemEntity g = ModEntities.GOLEM.get().create(level);
            if (g == null) {
                continue;
            }
            g.importData(ct);
            stand(level, g, at, rnd);
            level.addFreshEntity(g);
            g.addXp(25, false);
            g.memory().count("trips", g);
            g.wearAll(rnd.nextInt(30) + 10);
            crew++;
        }
        // The haul: a barrel of salvage beside the rig, more with a bigger crew or a Juggernaut.
        int rolls = Math.min(4, crew) + (rig != null && rig.variant() == com.xtrip.golemgarage.entity.RigVariant.JUGGERNAUT ? 1 : 0);
        // It only ever goes in an empty space; with none around, the loot is left on the ground.
        BlockPos barrel = barrelSpot(level, at, rig);
        net.minecraft.world.Container c = null;
        if (barrel != null) {
            level.setBlock(barrel, Blocks.BARREL.defaultBlockState(), 3);
            c = level.getBlockEntity(barrel) instanceof net.minecraft.world.Container bc ? bc : null;
        }
        int slot = 0;
        for (int r = 0; r < rolls; r++) {
            for (ItemStack s : com.xtrip.golemgarage.world.Salvage.crate(rnd, r == rolls - 1)) {
                if (c != null && slot < c.getContainerSize()) {
                    c.setItem(slot++, s);
                } else {
                    net.minecraft.world.level.block.Block.popResource(level, at.above(), s);
                }
            }
        }
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 30, 1.2, 0.3, 1.2, 0.04);
        level.playSound(null, at, com.xtrip.golemgarage.ModSounds.RIG_HORN.get(), SoundSource.NEUTRAL, 1.5f, 1f);
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(t.owner());
        if (owner != null) {
            owner.sendSystemMessage(Component.translatable("golemgarage.trip.back", at.getX(), at.getY(), at.getZ())
                    .withStyle(ChatFormatting.GOLD));
            owner.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 1f, 1.2f);
        }
    }

    /** Stands a returning golem in a free spot around the rig, or on the rig's own spot if there's none. */
    private static void stand(ServerLevel level, GolemEntity g, BlockPos at, net.minecraft.util.RandomSource rnd) {
        for (int i = 0; i < 24; i++) {
            double a = rnd.nextDouble() * Math.PI * 2, d = 2.5 + i * 0.1;
            BlockPos p = BlockPos.containing(at.getX() + 0.5 + Math.cos(a) * d, at.getY(), at.getZ() + 0.5 + Math.sin(a) * d);
            g.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0, 0);
            if (level.noCollision(g) && level.getBlockState(p.below()).isSolid()) {
                return;
            }
        }
        g.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
    }

    @org.jetbrains.annotations.Nullable
    private static BlockPos barrelSpot(ServerLevel level, BlockPos at, @org.jetbrains.annotations.Nullable RigEntity rig) {
        for (int ring = 2; ring <= 4; ring++) {
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-ring, -1, -ring), at.offset(ring, 1, ring))) {
                var s = level.getBlockState(p);
                if ((s.isAir() || s.canBeReplaced() && s.getFluidState().isEmpty()) && level.getBlockState(p.below()).isSolid()
                        && (rig == null || !rig.getBoundingBox().intersects(new net.minecraft.world.phys.AABB(p)))) {
                    return p.immutable();
                }
            }
        }
        return null;
    }

    /** Brings every trip that is out in a loaded place back at once (for tests). */
    public void returnAll(MinecraftServer server) {
        for (Trip t : new ArrayList<>(trips)) {
            for (ServerLevel l : server.getAllLevels()) {
                if (l.dimension().location().toString().equals(t.dim()) && l.isLoaded(t.home())) {
                    trips.remove(t);
                    arrive(l, t);
                }
            }
        }
        setDirty();
    }

    // =================================================================== saving
    private static Scavenging load(CompoundTag tag, HolderLookup.Provider registries) {
        Scavenging s = new Scavenging();
        for (Tag e : tag.getList("Trips", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            List<CompoundTag> crew = new ArrayList<>();
            for (Tag c : t.getList("Crew", Tag.TAG_COMPOUND)) {
                crew.add((CompoundTag) c);
            }
            s.trips.add(new Trip(t.getUUID("Owner"), BlockPos.of(t.getLong("Home")), t.getString("Dim"), t.getLong("Back"),
                    t.getCompound("Rig"), crew));
        }
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Trip t : trips) {
            CompoundTag c = new CompoundTag();
            c.putUUID("Owner", t.owner());
            c.putLong("Home", t.home().asLong());
            c.putString("Dim", t.dim());
            c.putLong("Back", t.back());
            c.put("Rig", t.rig());
            ListTag crew = new ListTag();
            crew.addAll(t.crew());
            c.put("Crew", crew);
            list.add(c);
        }
        tag.put("Trips", list);
        return tag;
    }

    /** For the tablet and /gg trips: how many trips this player has out and when the next is back. */
    public long nextBack(UUID owner) {
        return trips.stream().filter(t -> t.owner().equals(owner)).mapToLong(Trip::back).min().orElse(-1);
    }
}
