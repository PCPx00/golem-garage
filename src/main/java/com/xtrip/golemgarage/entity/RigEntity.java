package com.xtrip.golemgarage.entity;

import com.xtrip.golemgarage.ModSounds;
import com.xtrip.golemgarage.item.ModDataComponents;
import com.xtrip.golemgarage.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * The Wasteland Rig: a drivable car built from scrap. W/S drive, A/D steer. It burns furnace fuel (it crawls
 * without), carries a driver, a passenger and a golem or cub on the back deck, and takes three upgrades: a
 * spiked ram that hurts mobs it hits at speed, armour plating, and a roof turret that fires at hostile mobs while
 * a golem rides on the deck to work it. Iron, scrap and repair kits fix it, and so does parking it in a finished
 * Garage. Sneak + right-click with an empty hand packs it back into an item.
 */
public class RigEntity extends Mob implements net.minecraft.world.entity.PlayerRideableJumping {
    private static final EntityDataAccessor<String> OWNER_NAME = SynchedEntityData.defineId(RigEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Byte> ENGINE = SynchedEntityData.defineId(RigEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> WHEELS = SynchedEntityData.defineId(RigEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> FUEL = SynchedEntityData.defineId(RigEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> VARIANT = SynchedEntityData.defineId(RigEntity.class, EntityDataSerializers.BYTE);
    /** Ticks of nitro left (Interceptor) and of cannon flash (Juggernaut), for speed and the renderer. */
    private static final EntityDataAccessor<Integer> BOOST = SynchedEntityData.defineId(RigEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FLASH = SynchedEntityData.defineId(RigEntity.class, EntityDataSerializers.INT);
    /** Spray-can paint job ("" for the factory paint). */
    private static final EntityDataAccessor<String> FINISH = SynchedEntityData.defineId(RigEntity.class, EntityDataSerializers.STRING);
    private int boostCooldown;
    private boolean wasOn;
    private int engineSoundAt;
    private static final EntityDataAccessor<Byte> UPGRADES = SynchedEntityData.defineId(RigEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Float> TURRET_YAW = SynchedEntityData.defineId(RigEntity.class, EntityDataSerializers.FLOAT);

    public static final int RAM = 1, TURRET = 2, PLATING = 4, HARPOON = 8, SMOKE = 16, SPIKES = 32, RACK = 64;
    private static final int[] ALL_UPGRADES = {RAM, TURRET, PLATING, HARPOON, SMOKE, SPIKES, RACK};
    /** Gadget actions sent by the driver's keys. */
    public static final int ACT_HARPOON = 0, ACT_SMOKE = 1, ACT_SPIKES = 2, ACT_LIGHTS = 3, ACT_RACK = 4;
    private static final EntityDataAccessor<Boolean> LIGHTS = SynchedEntityData.defineId(RigEntity.class, EntityDataSerializers.BOOLEAN);
    /** The roof rack's nine slots. */
    private final net.minecraft.world.SimpleContainer rack = new net.minecraft.world.SimpleContainer(9);
    private int harpoonCooldown, smokeCooldown, spikeCooldown;
    /** Rigs that came with a raid: they drive themselves at the base and drop their crew. */
    public static final String ROGUE_TAG = "golemgarage_rogue_rig";
    public static final int MAX_FUEL = 20 * 60 * 20;
    /** The car model is drawn at this scale. */
    public static final float SCALE = 1.75f;

    @Nullable
    private UUID owner;
    private int turretCooldown;
    /** Client: how far the wheels have turned, for the renderer. */
    public float wheelAngle;
    public float wheelAngleO;
    @Nullable
    private Vec3 lastPos;
    /** The pedals and the wheel, eased: throttle from -0.4 to 1, steering from -1 (left) to 1. */
    private float gas, steer;
    /** Client, for the model: steering, lean and pitch in degrees, speed in blocks a tick, and last tick's. */
    private float steerView, steerViewO, lean, leanO, dip, dipO, pace, paceO, lastYaw, turned;
    private int braking;

    public RigEntity(EntityType<? extends RigEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 80.0)
                .add(Attributes.MOVEMENT_SPEED, 0.34)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.STEP_HEIGHT, 1.05)
                .add(Attributes.SAFE_FALL_DISTANCE, 6.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FUEL, 0);
        builder.define(OWNER_NAME, "");
        builder.define(ENGINE, (byte) 0);
        builder.define(WHEELS, (byte) 0);
        builder.define(UPGRADES, (byte) 0);
        builder.define(TURRET_YAW, 0f);
        builder.define(VARIANT, (byte) 0);
        builder.define(BOOST, 0);
        builder.define(FLASH, 0);
        builder.define(FINISH, "");
        builder.define(LIGHTS, true);
    }

    public boolean lightsOn() {
        return entityData.get(LIGHTS);
    }

    /** The fitted upgrades as bits (RAM, TURRET, ...), for the renderer. */
    public int upgrades() {
        return entityData.get(UPGRADES) & 0xFF;
    }

    public net.minecraft.world.SimpleContainer rack() {
        return rack;
    }

    /** Who it belongs to, for people to read. */
    public String ownerName() {
        return entityData.get(OWNER_NAME);
    }

    // =================================================================== custom engine and wheels
    public CarEngine engine() {
        return CarEngine.of(entityData.get(ENGINE));
    }

    public CarWheels wheels() {
        return CarWheels.of(entityData.get(WHEELS));
    }

    public void setEngine(CarEngine e) {
        entityData.set(ENGINE, (byte) e.ordinal());
        tune();
    }

    public void setWheels(CarWheels w) {
        entityData.set(WHEELS, (byte) w.ordinal());
        tune();
    }

    /** Speed and step height: the rig's own, changed by its engine and wheels. */
    private void tune() {
        RigVariant v = variant();
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(v.speed * engine().speed * wheels().speed);
        getAttribute(Attributes.STEP_HEIGHT).setBaseValue(v.step + wheels().step);
    }

    // =================================================================== state
    public int getFuel() {
        return entityData.get(FUEL);
    }

    public void setFuel(int fuel) {
        entityData.set(FUEL, Mth.clamp(fuel, 0, MAX_FUEL));
    }

    public boolean has(int upgrade) {
        return (entityData.get(UPGRADES) & upgrade) != 0;
    }

    public void fit(int upgrade) {
        entityData.set(UPGRADES, (byte) (entityData.get(UPGRADES) | upgrade));
        if (upgrade == PLATING) {
            getAttribute(Attributes.ARMOR).setBaseValue(variant().armor + 10.0);
        }
    }

    public RigVariant variant() {
        return RigVariant.of(entityData.get(VARIANT));
    }

    /** Makes this rig a War Rig, Interceptor, Juggernaut or Skimmer, with that rig's toughness and speed. */
    public void setVariant(RigVariant v) {
        entityData.set(VARIANT, (byte) v.ordinal());
        boolean full = getHealth() >= getMaxHealth();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(v.health);
        getAttribute(Attributes.ARMOR).setBaseValue(v.armor + (has(PLATING) ? 10.0 : 0.0));
        tune();
        if (full || getHealth() > getMaxHealth()) {
            setHealth(getMaxHealth());
        }
    }

    public String finish() {
        return entityData.get(FINISH);
    }

    public void setFinish(String finish) {
        entityData.set(FINISH, finish);
    }

    public boolean boosting() {
        return entityData.get(BOOST) > 0;
    }

    /** Cannon flash, 1 just after a shot fading to 0. */
    public float flash(float partial) {
        int f = entityData.get(FLASH);
        return f <= 0 ? 0 : Math.max(0, (f - partial) / 6f);
    }

    public float turretYaw() {
        return entityData.get(TURRET_YAW);
    }

    public void setOwner(@Nullable UUID owner) {
        this.owner = owner;
    }

    @Nullable
    public UUID getOwnerUuid() {
        return owner;
    }

    public boolean engineOn() {
        return getFuel() > 0 && (getControllingPassenger() != null || isRogue() && !getPassengers().isEmpty() || golemDriving());
    }

    /** A golem drives when no player is aboard: it follows its owner, so a line of rigs makes a convoy. */
    public boolean golemDriving() {
        return !isRogue() && getControllingPassenger() == null && driver() != null;
    }

    @Nullable
    private GolemEntity driver() {
        for (Entity p : getPassengers()) {
            if (p instanceof GolemEntity g && !g.isRogue() && !g.isBroken()) {
                return g;
            }
        }
        return null;
    }

    /** Parked: golem drivers stay put (sneak + use with an empty hand on a crewed rig toggles it). */
    public boolean parked() {
        return getPersistentData().getBoolean("GGParked");
    }

    private void tickConvoy() {
        GolemEntity g = driver();
        if (g == null || getFuel() <= 0 || parked() || g.getOwnerUuid() == null) {
            if (getNavigation().isInProgress() && !isRogue()) {
                getNavigation().stop();
            }
            return;
        }
        Player owner = level().getPlayerByUUID(g.getOwnerUuid());
        if (owner == null || owner.level() != level() || distanceToSqr(owner) > 96 * 96) {
            getNavigation().stop();
            return;
        }
        // Follow the owner, or the rig the owner is driving, keeping a car length or two back.
        Entity lead = owner.getVehicle() instanceof RigEntity r && r != this ? r : owner;
        double d = distanceToSqr(lead);
        if (d < 7 * 7) {
            getNavigation().stop();
            return;
        }
        if (tickCount % 10 == 0 || getNavigation().isDone()) {
            Vec3 step = d > 20 * 20 ? com.xtrip.golemgarage.golem.RogueMarchGoal.hop(this, lead.blockPosition(), 14)
                    : lead.position();
            getNavigation().moveTo(step.x, step.y, step.z, d > 14 * 14 ? 1.35 : 1.1);
        }
        // Face where it's heading so the body turns like a car.
        Vec3 v = getDeltaMovement();
        if (v.horizontalDistanceSqr() > 0.002) {
            float yaw = (float) (Mth.atan2(v.z, v.x) * 57.2958) - 90f;
            setYRot(Mth.approachDegrees(getYRot(), yaw, 8f));
            yBodyRot = getYRot();
            yHeadRot = getYRot();
        }
    }

    public boolean isRogue() {
        return getTags().contains(ROGUE_TAG);
    }

    public void setRaidTarget(BlockPos pos) {
        getPersistentData().putLong("GGRaidTarget", pos.asLong());
    }

    /** A raid rig that has dropped its crew. */
    public boolean hasArrived() {
        return getPersistentData().getBoolean("GGArrived");
    }

    private void tickRogue() {
        if (!getPersistentData().contains("GGRaidTarget") || hasArrived()) {
            return;
        }
        BlockPos t = BlockPos.of(getPersistentData().getLong("GGRaidTarget"));
        if (blockPosition().distSqr(t) < 14 * 14 || tickCount > 20 * 60 || getPassengers().isEmpty()) {
            getPersistentData().putBoolean("GGArrived", true);
            getNavigation().stop();
            for (Entity p : getPassengers()) {
                p.stopRiding();
            }
            playSound(SoundEvents.IRON_DOOR_OPEN, 1f, 0.6f);
            return;
        }
        if (getNavigation().isDone() || tickCount % 30 == 0) {
            Vec3 step = com.xtrip.golemgarage.golem.RogueMarchGoal.hop(this, t, 12);
            getNavigation().moveTo(step.x, step.y, step.z, 1.3);
        }
    }

    // =================================================================== driving
    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        for (Entity p : getPassengers()) {
            if (p instanceof Player player) {
                return player;
            }
        }
        return null;
    }

    private List<Entity> riders(boolean players) {
        return getPassengers().stream().filter(p -> (p instanceof Player) == players).toList();
    }

    @Override
    public boolean isSensitiveToWater() {
        return false;
    }

    @Override
    protected int decreaseAirSupply(int air) {
        return air;
    }

    @Override
    protected void tickRidden(Player player, Vec3 input) {
        super.tickRidden(player, input);
        // A and D turn the wheel, which takes a moment to go over and springs back. The car only turns while it rolls,
        // tightest at a crawl and wider at speed; backing up it swings the other way. Tracks can turn on the spot.
        float want = Mth.clamp(-player.xxa, -1, 1);
        steer = Mth.approach(steer, want, want == 0 || Math.signum(want) != Math.signum(steer) ? 0.28f : 0.17f);
        boolean tracks = variant() == RigVariant.JUGGERNAUT;
        float roll = tracks ? Math.max(0.55f, Math.abs(gas)) : Mth.clamp(Math.abs(gas) * 3.2f, 0, 1);
        float rate = (6.2f - 2.2f * Math.abs(gas)) * roll * (gas < -0.02f ? -1 : 1);
        if (steer != 0 && (tracks && getFuel() > 0 || Math.abs(gas) > 0.02f)) {
            setYRot(getYRot() + steer * rate);
        }
        yBodyRot = getYRot();
        yHeadRot = getYRot();
        setXRot(0);
    }

    @Override
    protected Vec3 getRiddenInput(Player player, Vec3 input) {
        // It gathers speed over a second or so, coasts when you let go and stops short when you brake.
        float want = player.zza > 0 ? 1f : player.zza < 0 ? -0.4f : 0f;
        boolean brake = want * gas < 0;
        float step = brake ? 0.13f : want == 0 ? 0.035f : boosting() ? 0.2f : gas < 0.35f ? 0.085f : 0.045f;
        gas = Mth.approach(gas, want, step);
        // Driving into something takes the speed off.
        if (horizontalCollision && Math.abs(gas) > 0.35f && getDeltaMovement().horizontalDistanceSqr() < 0.004) {
            gas *= 0.6f;
        }
        return new Vec3(0, 0, gas);
    }

    @Override
    protected float getRiddenSpeed(Player player) {
        float speed = (float) getAttributeValue(Attributes.MOVEMENT_SPEED);
        if (boosting()) {
            speed *= 1.6f;
        }
        return getFuel() > 0 ? speed : speed * 0.25f;
    }

    /**
     * Seats: the first player drives, a second player or a cub rides beside them, and golems ride on the back, two
     * of them side by side. Rig space here is z forward, x to the left.
     */
    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dims, float scale) {
        RigVariant v = variant();
        float s = SCALE;
        Vec3 seat;
        List<Entity> crew = riders(false);
        int i = crew.indexOf(passenger);
        boolean cub = passenger instanceof CubEntity && riders(true).size() < 2 && crew.stream().filter(e -> e instanceof CubEntity).findFirst().orElse(null) == passenger;
        if (passenger instanceof Player) {
            seat = new Vec3((riders(true).indexOf(passenger) == 0 ? 1 : -1) * RigVariant.SEAT_Z * s, v.seatY * s, v.seatX * s);
        } else if (cub) {
            seat = new Vec3(-RigVariant.SEAT_Z * s, v.seatY * s, (v.seatX + 0.02) * s);
        } else {
            // A golem's legs fold away under the deck.
            double side = crew.size() > 1 && crew.stream().filter(e -> e instanceof GolemEntity).count() > 1 ? i == 0 ? 0.3 : -0.3 : 0;
            seat = new Vec3(side * s, v.deckY * s - (passenger instanceof GolemEntity ? 0.85 : 0), v.deckX * s);
        }
        return seat.yRot(-getYRot() * Mth.DEG_TO_RAD); // the seats turn with the rig
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().size() < 3 && riders(passenger instanceof Player).size() < 2;
    }

    @Override
    protected void positionRider(Entity passenger, MoveFunction move) {
        super.positionRider(passenger, move);
        if (passenger instanceof Mob mob) {
            mob.yBodyRot = getYRot();
            mob.setYRot(getYRot());
            mob.yHeadRot = getYRot();
        } else if (passenger instanceof Player player) {
            player.setYBodyRot(getYRot());
            if (turned != 0 && player.isLocalPlayer()) {
                // You look where the car's going: your view turns with it, and you can still look around.
                player.setYRot(player.getYRot() + turned);
                player.setYHeadRot(player.getYRot());
                turned = 0;
            }
        }
    }

    @Override
    protected void addPassenger(Entity passenger) {
        super.addPassenger(passenger);
        if (passenger instanceof Player player && getControllingPassenger() == player) {
            gas = steer = 0;
            if (player.isLocalPlayer()) {
                player.setYRot(getYRot());
                player.setYHeadRot(getYRot());
            }
        }
    }

    /** You get out beside your door, if there's room there. */
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Vec3 left = Vec3.directionFromRotation(0, getYRot() - 90).scale(1.9), fwd = Vec3.directionFromRotation(0, getYRot()).scale(variant().seatX * SCALE);
        for (int side : new int[]{1, -1}) {
            for (double up : new double[]{0, 1, -1}) {
                Vec3 at = position().add(left.scale(side)).add(fwd).add(0, up + 0.02, 0);
                AABB box = passenger.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(at);
                if (level().noCollision(passenger, box) && !level().noCollision(passenger, box.move(0, -1.1, 0))) {
                    return at;
                }
            }
        }
        return super.getDismountLocationForPassenger(passenger);
    }

    /** The model is longer than the box it drives around with. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(2.2, 1.2, 2.2);
    }

    // =================================================================== how it's moving, for the model
    private void clientMotion(double speed, double sign) {
        steerViewO = steerView;
        leanO = lean;
        dipO = dip;
        paceO = pace;
        turned = tickCount < 2 ? 0 : Mth.wrapDegrees(getYRot() - lastYaw);
        lastYaw = getYRot();
        float now = (float) (speed * sign);
        float gain = now - pace;
        boolean mine = isControlledByLocalInstance() && getControllingPassenger() != null;
        float turn = mine ? steer : Mth.clamp(turned / 4.5f * (now < 0 ? -1 : 1), -1, 1);
        steerView += (turn - steerView) * (mine ? 1f : 0.3f);
        boolean slowing = now > 0.05f && gain < -0.018f || mine && now > 0.05f && gas < pace * 0.5f && gain < -0.008f;
        braking = slowing ? 4 : Math.max(0, braking - 1);
        // Leans out of corners, squats as it pulls away, dives when it brakes, and follows the ground.
        lean += (Mth.clamp(-turned * Math.abs(now) * 1.5f, -4.5f, 4.5f) - lean) * 0.25f;
        float ground = variant() == RigVariant.SKIMMER || tickCount % 2 != 0 ? 0 : slope();
        if (tickCount % 2 == 0) {
            slope = ground;
        }
        dip += (Mth.clamp(gain * 55f, -3f, 3f) + slope - dip) * 0.22f;
        pace += (now - pace) * 0.5f;
    }

    private float slope;

    /** How steep the ground is from the back wheels to the front, in degrees, gently. */
    private float slope() {
        if (!onGround() && !isVehicle()) {
            return 0;
        }
        Vec3 f = Vec3.directionFromRotation(0, getYRot()).scale(1.55);
        double a = footing(position().add(f)), b = footing(position().subtract(f));
        return Double.isNaN(a) || Double.isNaN(b) ? 0 : Mth.clamp((float) Math.toDegrees(Math.atan2(a - b, 3.1)), -7f, 7f);
    }

    private double footing(Vec3 p) {
        var hit = level().clip(new net.minecraft.world.level.ClipContext(p.add(0, 1.3, 0), p.add(0, -1.4, 0),
                net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, this));
        return hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? Double.NaN : hit.getLocation().y;
    }

    public float steerView(float partial) {
        return Mth.lerp(partial, steerViewO, steerView);
    }

    public float leanView(float partial) {
        return Mth.lerp(partial, leanO, lean);
    }

    public float dipView(float partial) {
        return Mth.lerp(partial, dipO, dip);
    }

    /** Blocks a tick, smoothed. */
    public float paceView(float partial) {
        return Mth.lerp(partial, paceO, pace);
    }

    public boolean brakeLights() {
        return braking > 0;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    /** Racers never wedge against each other: a rival's rig, and any rig at the Raceway, can always be got past. */
    @Override
    public boolean canCollideWith(net.minecraft.world.entity.Entity other) {
        return !(other instanceof RigEntity r && isVehicle() && r.isVehicle() && (com.xtrip.golemgarage.race.Raceway.at(this)
                || ownerName().isEmpty() != r.ownerName().isEmpty())) && super.canCollideWith(other);
    }

    @Override
    public boolean canBeCollidedWith() {
        return isAlive();
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    /** Your rigs never despawn; an abandoned raiders' rig does. */
    @Override
    public boolean isPersistenceRequired() {
        return !isRogue();
    }

    /** Whether this player may pack the rig, park its crew or send it away: the owner, their trusted friends and operators. */
    public boolean mayManage(Player player) {
        return owner == null || com.xtrip.golemgarage.golem.Trust.trusts(player, owner) || player.hasPermissions(2);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return isRogue() && distance > 96 * 96;
    }

    @Override
    protected void registerGoals() {
    }

    // =================================================================== ticking
    @Override
    public void tick() {
        super.tick();
        // The first tick after loading, and a teleport, aren't driving.
        Vec3 moved = lastPos == null || lastPos.distanceToSqr(position()) > 9 ? Vec3.ZERO : position().subtract(lastPos);
        lastPos = position();
        double speed = moved.horizontalDistance();
        if (level().isClientSide) {
            wheelAngleO = wheelAngle;
            Vec3 fwd = Vec3.directionFromRotation(0, getYRot());
            double sign = Math.signum(moved.x * fwd.x + moved.z * fwd.z);
            wheelAngle += (float) (sign * speed / 0.35 * 57.3);
            clientMotion(speed, sign);
            clientEffects(speed);
            return;
        }
        if ((tickCount + getId()) % 40 == 1) {
            String n = com.xtrip.golemgarage.golem.Trust.nameOf(level(), owner);
            if (owner == null || n != null) {
                entityData.set(OWNER_NAME, n == null ? "" : n);
            }
        }
        if (engineOn() && speed > 0.02) {
            setFuel(getFuel() - (random.nextFloat() < engine().thirst - 1 ? 2 : 1));
        }
        // Engine note: a start-up cough, then a burble (or the Skimmer's fan) pitched up with speed.
        boolean on = engineOn();
        if (on && !wasOn) {
            playSound(variant() == RigVariant.SKIMMER ? com.xtrip.golemgarage.ModSounds.RIG_FAN.get()
                    : com.xtrip.golemgarage.ModSounds.RIG_START.get(), 1f, 1f);
            engineSoundAt = tickCount + 26;
        } else if (on && tickCount >= engineSoundAt) {
            float pitch = (variant() == RigVariant.JUGGERNAUT ? 0.6f : variant() == RigVariant.INTERCEPTOR ? 1.0f : 0.8f)
                    + (float) Math.min(0.6, speed * 1.2);
            playSound(variant() == RigVariant.SKIMMER ? com.xtrip.golemgarage.ModSounds.RIG_FAN.get()
                    : com.xtrip.golemgarage.ModSounds.RIG_ENGINE.get(), 0.7f, pitch);
            engineSoundAt = tickCount + Math.max(10, Math.round(17 / pitch));
        }
        wasOn = on;
        if (entityData.get(BOOST) > 0) {
            entityData.set(BOOST, entityData.get(BOOST) - 1);
        }
        if (entityData.get(FLASH) > 0) {
            entityData.set(FLASH, entityData.get(FLASH) - 1);
        }
        if (boostCooldown > 0) {
            boostCooldown--;
        }
        if (harpoonCooldown > 0) {
            harpoonCooldown--;
        }
        if (smokeCooldown > 0) {
            smokeCooldown--;
        }
        if (spikeCooldown > 0) {
            spikeCooldown--;
        }
        if (com.xtrip.golemgarage.rival.Rivals.leaving(this)) {
            return;
        }
        if (isRogue()) {
            tickRogue();
        } else if (!com.xtrip.golemgarage.race.Race.racing(this)) {
            tickConvoy();
        }
        if (speed > 0.2) {
            ram(speed);
        }
        if (variant() == RigVariant.JUGGERNAUT) {
            tickCannon();
        } else {
            tickTurret();
        }
    }

    /** Loose ground gets thrown up behind the wheels, in the ground's own colour. */
    private void plume(double speed, Vec3 back, Vec3 side) {
        if (speed < 0.18 || !onGround()) {
            return;
        }
        BlockPos under = getOnPos();
        var s = level().getBlockState(under);
        if (!s.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_SHOVEL) && !s.is(net.minecraft.tags.BlockTags.TERRACOTTA) || s.is(net.minecraft.tags.BlockTags.SNOW)) {
            return;
        }
        int c = s.getMapColor(level(), under).col;
        if (s.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)) {
            c = 0x8A6A48;
        }
        // Dust is paler than what it came from.
        var dust = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.35f + 0.65f * (c >> 16 & 255) / 255f, 0.3f + 0.65f * (c >> 8 & 255) / 255f,
                0.24f + 0.65f * (c & 255) / 255f), 3.4f);
        for (int k = -1; k <= 1; k += 2) {
            for (int n = speed > 0.45 ? 2 : 1; n > 0; n--) {
                level().addParticle(dust, getX() + back.x * 1.1 + side.x * k * 1.4 + (random.nextDouble() - 0.5) * 0.9, getY() + 0.2 + random.nextDouble() * 0.7,
                        getZ() + back.z * 1.1 + side.z * k * 1.4 + (random.nextDouble() - 0.5) * 0.9, 0, 0.05, 0);
            }
        }
    }

    private void clientEffects(double speed) {
        if (!engineOn()) {
            return;
        }
        Vec3 back = Vec3.directionFromRotation(0, getYRot()).scale(-0.9 * SCALE);
        Vec3 side = Vec3.directionFromRotation(0, getYRot() + 90).scale(0.36 * SCALE);
        RigVariant v = variant();
        if (v == RigVariant.SKIMMER) {
            // Spray and bubbles on water, dust on land, blown back by the fan.
            boolean water = isInWater();
            for (int k = 0; k < (speed > 0.1 ? 3 : 1); k++) {
                double ox = (random.nextDouble() - 0.5) * 1.6, oz = (random.nextDouble() - 0.5) * 1.6;
                level().addParticle(water ? ParticleTypes.SPLASH : ParticleTypes.POOF, getX() + ox, getY() + 0.1,
                        getZ() + oz, back.x * 0.05, 0.02, back.z * 0.05);
            }
            if (water && speed > 0.1) {
                level().addParticle(ParticleTypes.BUBBLE_POP, getX() + back.x * 1.3, getY() + 0.15, getZ() + back.z * 1.3, 0, 0.02, 0);
            }
            return;
        }
        plume(speed, back, side);
        if (boosting()) {
            for (int k = -1; k <= 1; k += 2) {
                level().addParticle(ParticleTypes.SOUL_FIRE_FLAME, getX() + back.x * 1.4 + side.x * k * 0.5, getY() + 0.4,
                        getZ() + back.z * 1.4 + side.z * k * 0.5, back.x * 0.1, 0.01, back.z * 0.1);
            }
        }
        if (v == RigVariant.JUGGERNAUT) {
            back = back.scale(1.47);
            side = side.scale(1.11);
            if (tickCount % (speed > 0.05 ? 4 : 8) == 0) {
                int k = (tickCount / 4) % 2 == 0 ? -1 : 1;
                level().addParticle(ParticleTypes.SMOKE, getX() + back.x + side.x * k, getY() + 1.34 * SCALE,
                        getZ() + back.z + side.z * k, 0, 0.05, 0);
            }
            if (speed > 0.05 && tickCount % 4 == 0) {
                level().addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX() + side.x * 1.65, getY() + 0.1, getZ() + side.z * 1.65, 0, 0.005, 0);
                level().addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX() - side.x * 1.65, getY() + 0.1, getZ() - side.z * 1.65, 0, 0.005, 0);
            }
            return;
        }
        if (v == RigVariant.INTERCEPTOR) {
            // Smoke puffs from the end of the exhaust along each side.
            Vec3 fwd = Vec3.directionFromRotation(0, getYRot()).scale(-0.64 * SCALE);
            Vec3 out = side.scale(1.67);
            if (tickCount % (speed > 0.1 ? 3 : 6) == 0) {
                for (int k = -1; k <= 1; k += 2) {
                    level().addParticle(ParticleTypes.SMOKE, getX() + fwd.x + out.x * k, getY() + 0.2 * SCALE,
                            getZ() + fwd.z + out.z * k, out.x * k * 0.05, 0.03, out.z * k * 0.05);
                }
            }
            return;
        }
        if (tickCount % (speed > 0.1 ? 2 : 5) == 0) {
            for (int k = -1; k <= 1; k += 2) {
                level().addParticle(ParticleTypes.SMOKE, getX() + back.x * 0.69 + side.x * 1.19 * k, getY() + 1.62 * SCALE,
                        getZ() + back.z * 0.69 + side.z * 1.19 * k, 0, 0.06, 0);
            }
        }
        if (speed > 0.15 && tickCount % 3 == 0) {
            level().addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX() + back.x, getY() + 0.2, getZ() + back.z, 0, 0.01, 0);
        }
    }

    /** At speed the rig hits whatever is in front of it: hard with the ram fitted, a bump without. */
    private void ram(double speed) {
        Vec3 fwd = Vec3.directionFromRotation(0, getYRot());
        AABB front = getBoundingBox().move(fwd.scale(0.8)).inflate(0.2, 0, 0.2);
        List<Entity> hit = level().getEntities(this, front, e -> e instanceof LivingEntity le && le.isAlive()
                && !hasPassenger(e) && !friendly(le));
        if (hit.isEmpty()) {
            return;
        }
        float damage = (float) ((has(RAM) ? 26 : 8) * speed * variant().ram * wheels().ram);
        for (Entity e : hit) {
            if (e.hurt(damageSources().mobAttack(this), damage)) {
                e.push(fwd.x * speed * 2, 0.35, fwd.z * speed * 2);
            }
        }
        playSound(SoundEvents.ANVIL_LAND, 0.4f, 0.6f);
        if (random.nextInt(3) == 0) {
            playSound(com.xtrip.golemgarage.ModSounds.RIG_HORN.get(), 1f, 0.9f);
        }
        setDeltaMovement(getDeltaMovement().scale(0.5));
    }

    /** Never hurt players (unless they're hostile mobs), your golems, cubs or other rigs. */
    private boolean friendly(LivingEntity e) {
        if (isRogue()) {
            return e instanceof GolemEntity g && g.isRogue() || e instanceof RigEntity
                    || e instanceof Player p && (p.isCreative() || p.isSpectator());
        }
        return e instanceof Player || e instanceof GolemEntity g && !g.isRogue() || e instanceof CubEntity || e instanceof RigEntity;
    }

    /** With a golem on board to work it, the roof turret picks off hostile mobs. */
    private void tickTurret() {
        if (!has(TURRET) || riders(false).stream().noneMatch(p -> p instanceof GolemEntity)) {
            return;
        }
        if (--turretCooldown > 0) {
            return;
        }
        Vec3 gun = position().add(0, 1.5 * SCALE, 0);
        LivingEntity target = level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(18),
                        e -> enemy(e) && hasLineOfSight(e))
                .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (target == null) {
            turretCooldown = 10;
            return;
        }
        Vec3 aim = target.getEyePosition().subtract(gun);
        // Turret angle in car space (about +y, from forward): forward is yaw + 90 in atan2 terms.
        entityData.set(TURRET_YAW, (float) (getYRot() + 90 - Math.toDegrees(Math.atan2(aim.z, aim.x))));
        Arrow arrow = new Arrow(EntityType.ARROW, level());
        arrow.setPos(gun.add(aim.normalize().scale(1.2)));
        arrow.setOwner(this);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        arrow.setBaseDamage(5.0);
        arrow.shoot(aim.x, aim.y + aim.horizontalDistance() * 0.08, aim.z, 3.0f, 1.5f);
        level().addFreshEntity(arrow);
        playSound(SoundEvents.CROSSBOW_SHOOT, 0.8f, 0.8f + random.nextFloat() * 0.2f);
        turretCooldown = 14;
    }

    /** The Juggernaut's cannon: a heavy shell at the nearest hostile every few seconds while it's crewed. */
    private void tickCannon() {
        if (getPassengers().isEmpty() || --turretCooldown > 0) {
            return;
        }
        Vec3 gun = position().add(0, 1.385 * SCALE, 0).add(Vec3.directionFromRotation(0, getYRot()).scale(-0.4 * SCALE));
        LivingEntity target = level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(24),
                        e -> enemy(e) && hasLineOfSight(e))
                .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (target == null) {
            turretCooldown = 10;
            return;
        }
        Vec3 aim = target.position().add(0, target.getBbHeight() / 2, 0).subtract(gun);
        entityData.set(TURRET_YAW, (float) (getYRot() + 90 - Math.toDegrees(Math.atan2(aim.z, aim.x))));
        entityData.set(FLASH, 6);
        playSound(com.xtrip.golemgarage.ModSounds.RIG_CANNON.get(), 2f, 0.95f + random.nextFloat() * 0.1f);
        if (level() instanceof ServerLevel sl) {
            Vec3 muzzle = gun.add(aim.normalize().scale(1.85 * SCALE));
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, muzzle.x, muzzle.y, muzzle.z, 6, 0.1, 0.1, 0.1, 0.02);
            Vec3 hit = target.position();
            sl.sendParticles(ParticleTypes.EXPLOSION, hit.x, hit.y + 0.5, hit.z, 2, 0.4, 0.3, 0.4, 0);
            sl.playSound(null, hit.x, hit.y, hit.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 1f, 1.1f);
            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(2.5),
                    this::enemy)) {
                e.hurt(damageSources().mobAttack(this), e == target ? 18f : 9f);
                Vec3 push = e.position().subtract(hit).normalize().scale(0.6);
                e.push(push.x, 0.3, push.z);
            }
        }
        // A golem gunner aboard reloads much faster.
        turretCooldown = getPassengers().stream().anyMatch(p -> p instanceof GolemEntity) ? 30 : 50;
    }

    /** Who the guns shoot at: hostile mobs, or for raiders' rigs, players and their golems. */
    private boolean enemy(LivingEntity e) {
        if (isRogue()) {
            return e.isAlive() && (e instanceof Player p && !p.isCreative() && !p.isSpectator()
                    || e instanceof GolemEntity g && !g.isRogue());
        }
        return GolemEntity.isHostile(e);
    }

    // =================================================================== nitro (Interceptor)
    @Override
    public boolean canJump() {
        return (variant() == RigVariant.INTERCEPTOR || engine() == CarEngine.NITRO) && getFuel() > 300 && boostCooldown <= 0 && !boosting();
    }

    @Override
    public void onPlayerJump(int power) {
        // Client: the driver's own client moves the rig, so the kick happens here.
        if (canJump() && power > 0) {
            Vec3 fwd = Vec3.directionFromRotation(0, getYRot());
            setDeltaMovement(getDeltaMovement().add(fwd.scale(0.4 + power / 100.0 * 0.8)));
        }
    }

    @Override
    public void handleStartJump(int power) {
        if (level().isClientSide || !canJump()) {
            return;
        }
        entityData.set(BOOST, 20 + power / 3);
        boostCooldown = 80;
        setFuel(getFuel() - 300);
        playSound(com.xtrip.golemgarage.ModSounds.RIG_NITRO.get(), 1.4f, 1f);
    }

    @Override
    public void handleStopJump() {
    }

    @Override
    public int getJumpCooldown() {
        return boostCooldown;
    }

    // =================================================================== water (Skimmer)
    @Override
    public void travel(Vec3 input) {
        if (variant() == RigVariant.SKIMMER && isInWater()) {
            double depth = getFluidHeight(net.minecraft.tags.FluidTags.WATER);
            moveRelative(getSpeed() * 0.3f, input);
            Vec3 v = getDeltaMovement();
            double vy = depth > 0.12 ? Math.min(v.y + 0.05, 0.15) : v.y - 0.025;
            setDeltaMovement(v.x, vy, v.z);
            move(net.minecraft.world.entity.MoverType.SELF, getDeltaMovement());
            setDeltaMovement(getDeltaMovement().multiply(0.86, 0.6, 0.86));
            calculateEntityAnimation(false);
            return;
        }
        super.travel(input);
    }

    @Override
    public boolean isPushedByFluid() {
        return variant() != RigVariant.SKIMMER && super.isPushedByFluid();
    }

    // =================================================================== using it
    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        boolean client = level().isClientSide;
        // A raiders' rig left empty can be claimed.
        if (isRogue()) {
            if (!getPassengers().isEmpty()) {
                return InteractionResult.PASS;
            }
            if (!client) {
                removeTag(ROGUE_TAG);
                setPersistenceRequired();
                owner = player.getUUID();
                player.displayClientMessage(Component.translatable("golemgarage.rig.claimed"), true);
            }
            return InteractionResult.sidedSuccess(client);
        }
        // A map sends a golem crew off scavenging.
        if (held.is(Items.MAP) || held.is(Items.FILLED_MAP)) {
            if (!client) {
                String err = mayManage(player) ? com.xtrip.golemgarage.world.Scavenging.depart(this, player)
                        : "golemgarage.rig.not_yours";
                if (err != null) {
                    player.displayClientMessage(Component.translatable(err).withStyle(net.minecraft.ChatFormatting.RED), true);
                }
            }
            return InteractionResult.sidedSuccess(client);
        }
        // Spray paint, and a water bucket to wash it off.
        if (held.getItem() instanceof com.xtrip.golemgarage.item.SprayCanItem can) {
            if (!client && !can.finish().equals(finish())) {
                entityData.set(FINISH, can.finish());
                held.hurtAndBreak(1, player, net.minecraft.world.entity.LivingEntity.getSlotForHand(hand));
                playSound(SoundEvents.FIRE_EXTINGUISH, 0.6f, 1.6f);
                if (level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.8, getZ(), 20, 1.0, 0.5, 1.0, 0.02);
                }
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (held.is(Items.WATER_BUCKET) && !finish().isEmpty()) {
            if (!client) {
                entityData.set(FINISH, "");
                playSound(SoundEvents.BUCKET_EMPTY, 1f, 1f);
            }
            return InteractionResult.sidedSuccess(client);
        }
        // A jerry can pours in.
        if (held.getItem() instanceof com.xtrip.golemgarage.deco.JerryCanItem) {
            int have = com.xtrip.golemgarage.deco.JerryCanItem.fuel(held);
            int room = MAX_FUEL - getFuel();
            if (have > 0 && room > 0) {
                if (!client) {
                    int pour = Math.min(have, room);
                    setFuel(getFuel() + pour);
                    com.xtrip.golemgarage.deco.JerryCanItem.setFuel(held, have - pour);
                    playSound(SoundEvents.BUCKET_EMPTY, 1f, 0.7f);
                }
                return InteractionResult.sidedSuccess(client);
            }
        }
        // Fuel.
        int burn = held.getBurnTime(null);
        if (burn > 0 && getFuel() < MAX_FUEL - 100) {
            if (!client) {
                setFuel(getFuel() + burn * 3);
                ItemStack empty = held.getCraftingRemainingItem(); // a lava bucket leaves its bucket
                held.consume(1, player);
                if (!empty.isEmpty() && !player.getAbilities().instabuild) {
                    if (held.isEmpty()) {
                        player.setItemInHand(hand, empty);
                    } else if (!player.addItem(empty)) {
                        player.drop(empty, false);
                    }
                }
                playSound(SoundEvents.FURNACE_FIRE_CRACKLE, 1f, 0.8f);
            }
            return InteractionResult.sidedSuccess(client);
        }
        // Repairs.
        float heal = held.is(ModItems.REPAIR_KIT.get()) ? 40 : held.is(Items.IRON_INGOT) ? 10 : held.is(ModItems.SCRAP.get()) ? 6 : 0;
        if (heal > 0 && getHealth() < getMaxHealth()) {
            if (!client) {
                heal(heal);
                held.consume(1, player);
                playSound(SoundEvents.ANVIL_USE, 0.6f, 1.2f);
            }
            return InteractionResult.sidedSuccess(client);
        }
        // Upgrades.
        int upgrade = held.is(ModItems.RIG_RAM.get()) ? RAM : held.is(ModItems.RIG_TURRET.get()) ? TURRET
                : held.is(ModItems.RIG_PLATING.get()) ? PLATING
                : held.is(com.xtrip.golemgarage.deco.DecoBlocks.RIG_HARPOON.get()) ? HARPOON
                : held.is(com.xtrip.golemgarage.deco.DecoBlocks.RIG_SMOKE.get()) ? SMOKE
                : held.is(com.xtrip.golemgarage.deco.DecoBlocks.RIG_SPIKES.get()) ? SPIKES
                : held.is(com.xtrip.golemgarage.deco.DecoBlocks.RIG_RACK.get()) ? RACK : 0;
        if (upgrade == TURRET && variant() == RigVariant.JUGGERNAUT) {
            if (!client) {
                player.displayClientMessage(Component.translatable("golemgarage.rig.has_cannon"), true);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (upgrade != 0 && !has(upgrade)) {
            if (!client) {
                fit(upgrade);
                held.consume(1, player);
                playSound(SoundEvents.SMITHING_TABLE_USE, 1f, 0.9f);
                if (upgrade >= HARPOON) {
                    player.displayClientMessage(Component.translatable("golemgarage.rig.gadget_fitted." + gadgetName(upgrade)), true);
                }
            }
            return InteractionResult.sidedSuccess(client);
        }
        // The Golem Linker loads your golems and cubs on board, or unloads them.
        if (held.is(ModItems.GOLEM_LINKER.get())) {
            if (!client) {
                loadCrew(player);
            }
            return InteractionResult.sidedSuccess(client);
        }
        // Sneak with an empty hand on a rig with a golem driver parks it, or sends it off again.
        if (held.isEmpty() && player.isSecondaryUseActive() && driver() != null) {
            if (!client && !mayManage(player)) {
                player.displayClientMessage(Component.translatable("golemgarage.rig.not_yours"), true);
            } else if (!client) {
                boolean p = !parked();
                getPersistentData().putBoolean("GGParked", p);
                player.displayClientMessage(Component.translatable(p ? "golemgarage.rig.parked" : "golemgarage.rig.following"), true);
                playSound(p ? SoundEvents.IRON_TRAPDOOR_CLOSE : com.xtrip.golemgarage.ModSounds.RIG_HORN.get(), 1f, 1f);
            }
            return InteractionResult.sidedSuccess(client);
        }
        // Sneak with an empty hand packs it up.
        if (held.isEmpty() && player.isSecondaryUseActive()) {
            if (!client && getPassengers().isEmpty() && mayManage(player) && !com.xtrip.golemgarage.race.Raceway.at(this)) {
                ItemStack item = toItem();
                if (!player.addItem(item)) {
                    spawnAtLocation(item);
                }
                discard();
            } else if (!client) {
                player.displayClientMessage(Component.translatable(mayManage(player) ? "golemgarage.rig.cant_pack"
                        : "golemgarage.rig.not_yours"), true);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (com.xtrip.golemgarage.rival.Rivals.isVisitor(this)) {
            if (!client) {
                player.displayClientMessage(Component.translatable("golemgarage.rig.not_yours"), true);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (!client && getPassengers().size() < 3) {
            player.startRiding(this);
        }
        return InteractionResult.sidedSuccess(client);
    }

    private void loadCrew(Player player) {
        List<Entity> crew = riders(false);
        if (!crew.isEmpty()) {
            crew.forEach(Entity::stopRiding);
            player.displayClientMessage(Component.translatable("golemgarage.rig.unloaded"), true);
            return;
        }
        int loaded = 0;
        for (Mob m : level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(8),
                m -> (m instanceof GolemEntity g && player.getUUID().equals(g.getOwnerUuid()) && !g.isPassenger())
                        || (m instanceof CubEntity c && player.getUUID().equals(c.getOwnerUuid()) && !c.isPassenger()))) {
            if (!canAddPassenger(m)) {
                break;
            }
            if (m.startRiding(this, true)) {
                loaded++;
            }
        }
        player.displayClientMessage(Component.translatable("golemgarage.rig.loaded", loaded), true);
    }

    // =================================================================== damage and saving
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() != null && hasPassenger(source.getEntity())) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        spawnAtLocation(new ItemStack(ModItems.SCRAP.get(), 6 + random.nextInt(4)));
        if (has(RAM)) {
            spawnAtLocation(new ItemStack(ModItems.RIG_RAM.get()));
        }
        if (has(TURRET)) {
            spawnAtLocation(new ItemStack(ModItems.RIG_TURRET.get()));
        }
        if (has(PLATING)) {
            spawnAtLocation(new ItemStack(ModItems.RIG_PLATING.get()));
        }
        for (int u : new int[]{HARPOON, SMOKE, SPIKES, RACK}) {
            if (has(u)) {
                spawnAtLocation(new ItemStack(gadgetItem(u)));
            }
        }
        for (int i = 0; i < rack.getContainerSize(); i++) {
            spawnAtLocation(rack.removeItemNoUpdate(i));
        }
        level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.8, getZ(), 3, 0.8, 0.4, 0.8, 0);
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.IRON_GOLEM_HURT;
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getDeathSound() {
        return SoundEvents.GENERIC_EXPLODE.value();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Fuel", getFuel());
        tag.putByte("Upgrades", entityData.get(UPGRADES));
        tag.putString("Variant", variant().id());
        tag.putString("Finish", finish());
        tag.putBoolean("LightsOff", !lightsOn());
        tag.putByte("Engine", entityData.get(ENGINE));
        tag.putByte("Wheels", entityData.get(WHEELS));
        tag.putString("OwnerName", ownerName());
        tag.put("Rack", rack.createTag(registryAccess()));
        if (owner != null) {
            tag.putUUID("Owner", owner);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        float hp = getHealth();
        for (RigVariant v : RigVariant.values()) {
            if (v.id().equals(tag.getString("Variant"))) {
                setVariant(v);
            }
        }
        if (tag.contains("Health")) {
            setHealth(Math.min(hp, getMaxHealth()));
        }
        setFuel(tag.getInt("Fuel"));
        setEngine(CarEngine.of(tag.getByte("Engine")));
        setWheels(CarWheels.of(tag.getByte("Wheels")));
        entityData.set(OWNER_NAME, tag.getString("OwnerName"));
        entityData.set(FINISH, tag.getString("Finish"));
        entityData.set(LIGHTS, !tag.getBoolean("LightsOff"));
        rack.fromTag(tag.getList("Rack", net.minecraft.nbt.Tag.TAG_COMPOUND), registryAccess());
        byte up = tag.getByte("Upgrades");
        for (int u : ALL_UPGRADES) {
            if ((up & u) != 0) {
                fit(u);
            }
        }
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
    }

    /** The rig as an item, keeping its fuel, health and upgrades. */
    public ItemStack toItem() {
        ItemStack stack = new ItemStack(variant().item());
        CompoundTag t = new CompoundTag();
        t.putInt("Fuel", getFuel());
        t.putByte("Upgrades", entityData.get(UPGRADES));
        t.putFloat("Health", getHealth());
        t.putByte("Engine", entityData.get(ENGINE));
        t.putByte("Wheels", entityData.get(WHEELS));
        t.putString("Finish", finish());
        if (!rack.isEmpty()) {
            t.put("Rack", rack.createTag(registryAccess()));
        }
        stack.set(ModDataComponents.RIG_DATA.get(), net.minecraft.world.item.component.CustomData.of(t));
        if (hasCustomName()) {
            stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, getCustomName());
        }
        return stack;
    }

    /** Sets a freshly placed rig up from its item. */
    public void fromItem(ItemStack stack) {
        if (stack.getItem() instanceof com.xtrip.golemgarage.item.RigItem ri) {
            setVariant(ri.variant());
        }
        if (stack.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)) {
            setCustomName(stack.getHoverName());
        }
        var data = stack.get(ModDataComponents.RIG_DATA.get());
        if (data == null) {
            setFuel(20 * 60 * 2);
            return;
        }
        CompoundTag t = data.copyTag();
        setFuel(t.getInt("Fuel"));
        setEngine(CarEngine.of(t.getByte("Engine")));
        setWheels(CarWheels.of(t.getByte("Wheels")));
        entityData.set(FINISH, t.getString("Finish"));
        if (t.contains("Rack")) {
            rack.fromTag(t.getList("Rack", net.minecraft.nbt.Tag.TAG_COMPOUND), registryAccess());
        }
        byte up = t.getByte("Upgrades");
        for (int u : ALL_UPGRADES) {
            if ((up & u) != 0) {
                fit(u);
            }
        }
        if (t.contains("Health")) {
            setHealth(Math.max(1, t.getFloat("Health")));
        }
    }

    /** Every upgrade bit, and the item that fits it. */
    public static int[] upgradeBits() {
        return ALL_UPGRADES.clone();
    }

    public static net.minecraft.world.item.Item upgradeItem(int bit) {
        return switch (bit) {
            case RAM -> ModItems.RIG_RAM.get();
            case TURRET -> ModItems.RIG_TURRET.get();
            case PLATING -> ModItems.RIG_PLATING.get();
            default -> gadgetItem(bit);
        };
    }

    // =================================================================== gadgets
    private static String gadgetName(int u) {
        return switch (u) {
            case HARPOON -> "harpoon";
            case SMOKE -> "smoke";
            case SPIKES -> "spikes";
            default -> "rack";
        };
    }

    private static net.minecraft.world.item.Item gadgetItem(int u) {
        return switch (u) {
            case HARPOON -> com.xtrip.golemgarage.deco.DecoBlocks.RIG_HARPOON.get();
            case SMOKE -> com.xtrip.golemgarage.deco.DecoBlocks.RIG_SMOKE.get();
            case SPIKES -> com.xtrip.golemgarage.deco.DecoBlocks.RIG_SPIKES.get();
            default -> com.xtrip.golemgarage.deco.DecoBlocks.RIG_RACK.get();
        };
    }

    /** A gadget key pressed by someone aboard. The driver works the gadgets and lights; anyone aboard can open the rack. */
    public void gadget(int action, net.minecraft.server.level.ServerPlayer player) {
        if (!hasPassenger(player) || isRogue()) {
            return;
        }
        boolean driver = getControllingPassenger() == player;
        int need = switch (action) {
            case ACT_HARPOON -> HARPOON;
            case ACT_SMOKE -> SMOKE;
            case ACT_SPIKES -> SPIKES;
            case ACT_RACK -> RACK;
            default -> 0;
        };
        if (need != 0 && !has(need)) {
            player.displayClientMessage(Component.translatable("golemgarage.rig.no_gadget." + gadgetName(need))
                    .withStyle(net.minecraft.ChatFormatting.GRAY), true);
            return;
        }
        if (action != ACT_RACK && !driver) {
            return;
        }
        switch (action) {
            case ACT_HARPOON -> fireHarpoon(player);
            case ACT_SMOKE -> dropSmoke();
            case ACT_SPIKES -> dropSpikes();
            case ACT_LIGHTS -> {
                entityData.set(LIGHTS, !lightsOn());
                playSound(SoundEvents.LEVER_CLICK, 0.8f, lightsOn() ? 1.2f : 0.9f);
            }
            case ACT_RACK -> player.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, p) ->
                    new net.minecraft.world.inventory.ChestMenu(net.minecraft.world.inventory.MenuType.GENERIC_9x1, id, inv, rack, 1),
                    Component.translatable("golemgarage.rig.rack")));
            default -> {
            }
        }
    }

    /** The harpoon: fires where the driver looks and drags the first mob it hits back to the rig. */
    private void fireHarpoon(Player player) {
        if (harpoonCooldown > 0 || !(level() instanceof ServerLevel sl)) {
            return;
        }
        harpoonCooldown = 50;
        // Aim from the driver's eyes (so it goes where they look); the line is drawn from the launcher.
        Vec3 gun = position().add(0, 1.0 * SCALE, 0).add(Vec3.directionFromRotation(0, getYRot()).scale(1.2 * SCALE));
        Vec3 from = player.getEyePosition();
        Vec3 dir = player.getLookAngle().normalize();
        Vec3 to = from.add(dir.scale(26));
        var blockHit = level().clip(new net.minecraft.world.level.ClipContext(from, to,
                net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, this));
        if (blockHit.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
            to = blockHit.getLocation();
        }
        var hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(level(), this, from, to,
                new AABB(from, to).inflate(1.0), e -> e instanceof LivingEntity le && le.isAlive() && !hasPassenger(e)
                        && !friendly(le), 0.3f);
        Vec3 end = hit != null ? hit.getLocation() : to;
        double len = end.distanceTo(gun);
        Vec3 line = end.subtract(gun).normalize();
        for (double d = 0; d < len; d += 0.6) {
            Vec3 p = gun.add(line.scale(d));
            sl.sendParticles(ParticleTypes.CRIT, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
        playSound(SoundEvents.CROSSBOW_SHOOT, 1.2f, 0.6f);
        playSound(SoundEvents.CHAIN_PLACE, 1f, 0.8f);
        if (hit != null && hit.getEntity() instanceof LivingEntity target) {
            target.hurt(damageSources().mobAttack(this), 6f);
            Vec3 pull = position().subtract(target.position());
            double dist = pull.length();
            Vec3 v = pull.normalize().scale(Math.min(2.2, 0.5 + dist * 0.12));
            target.setDeltaMovement(v.x, 0.35 + Math.min(0.4, dist * 0.02), v.z);
            target.hurtMarked = true;
            playSound(SoundEvents.TRIDENT_HIT, 1f, 0.8f);
        }
    }

    /** The smoke dispenser: a thick cloud behind the rig that blinds mobs and makes them lose you. */
    private void dropSmoke() {
        if (smokeCooldown > 0 || !(level() instanceof ServerLevel sl)) {
            return;
        }
        smokeCooldown = 300;
        Vec3 back = position().add(Vec3.directionFromRotation(0, getYRot()).scale(-2.5 * SCALE));
        sl.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, back.x, back.y + 0.6, back.z, 60, 2.0, 0.8, 2.0, 0.02);
        sl.sendParticles(ParticleTypes.LARGE_SMOKE, back.x, back.y + 0.4, back.z, 80, 2.5, 0.6, 2.5, 0.04);
        playSound(SoundEvents.FIRE_EXTINGUISH, 1.5f, 0.5f);
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new AABB(back, back).inflate(7, 3, 7), this::enemy)) {
            e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.BLINDNESS, 120));
            e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 120, 1));
            if (e instanceof Mob m) {
                m.setTarget(null);
                m.getNavigation().stop();
            }
        }
    }

    /** Spike strips: a row of spikes across the road behind the rig. */
    private void dropSpikes() {
        if (spikeCooldown > 0) {
            return;
        }
        spikeCooldown = 200;
        Vec3 fwd = Vec3.directionFromRotation(0, getYRot());
        Vec3 side = Vec3.directionFromRotation(0, getYRot() + 90);
        Vec3 back = position().add(fwd.scale(-2.2 * SCALE));
        int placed = 0;
        for (int k = -1; k <= 1; k++) {
            BlockPos p = BlockPos.containing(back.add(side.scale(k)));
            for (int dy = 1; dy >= -2; dy--) {
                BlockPos q = p.above(dy);
                net.minecraft.world.level.block.state.BlockState st = com.xtrip.golemgarage.deco.DecoBlocks.SPIKE_STRIP.get().defaultBlockState();
                if (level().getBlockState(q).canBeReplaced() && st.canSurvive(level(), q)) {
                    level().setBlock(q, st, 3);
                    placed++;
                    break;
                }
            }
        }
        if (placed > 0) {
            playSound(SoundEvents.CHAIN_FALL, 1.2f, 0.7f);
        }
    }

    /** Garages heal rigs parked inside them. */
    public void garageRepair(float amount) {
        if (getHealth() < getMaxHealth()) {
            heal(amount);
            if (level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.8, getZ(), 6, 0.8, 0.4, 0.8, 0.05);
            }
        }
    }
}
