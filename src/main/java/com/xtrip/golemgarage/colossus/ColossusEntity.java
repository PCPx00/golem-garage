package com.xtrip.golemgarage.colossus;

import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.entity.ModEntities;
import com.xtrip.golemgarage.golem.Trust;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Three golems locked together. The owner climbs on and drives: look to turn, left click to punch, right click to
 * stomp, the rig harpoon key for the core beam. Left standing, it guards the spot. It runs for a few minutes of
 * action, then (or when it's beaten, or sneak-clicked) comes apart into the three golems again.
 */
public class ColossusEntity extends PathfinderMob {
    public static final int PUNCH = 0, STOMP = 1, BEAM = 2;
    public static final int MAX_POWER = 20 * 60 * 4, ASSEMBLY = 60;
    private static final EntityDataAccessor<CompoundTag> CREW = SynchedEntityData.defineId(ColossusEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Integer> POWER = SynchedEntityData.defineId(ColossusEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BUILD = SynchedEntityData.defineId(ColossusEntity.class, EntityDataSerializers.INT);

    private final List<CompoundTag> golems = new ArrayList<>();
    private ItemStack core = ItemStack.EMPTY;
    @Nullable
    private UUID owner;
    private int punchWait, stompWait, beamWait, landing;
    private boolean apart;
    /** Client: attack animation, as the golem model wants it (10 to 0), and the core beam's end. */
    public int swing;
    public boolean stomping;
    @Nullable
    public Object clientLook;

    public ColossusEntity(EntityType<? extends ColossusEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 300).add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.ATTACK_DAMAGE, 30).add(Attributes.ARMOR, 14).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.STEP_HEIGHT, 2.1).add(Attributes.FOLLOW_RANGE, 24).add(Attributes.SAFE_FALL_DISTANCE, 40);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CREW, new CompoundTag());
        builder.define(POWER, MAX_POWER);
        builder.define(BUILD, 0);
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false, GolemEntity::isHostile));
    }

    /** Takes three golems in: body, arms and legs, in that order. */
    void assemble(Player player, List<GolemEntity> three, ItemStack coreItem) {
        owner = player.getUUID();
        core = coreItem;
        double hp = 0, atk = 0, armor = 0;
        ListTag looks = new ListTag();
        for (GolemEntity g : three) {
            g.stopRiding();
            g.ejectPassengers();
            g.memory().count("colossus", g);
            CompoundTag t = new CompoundTag();
            g.exportData(t);
            golems.add(t);
            hp += g.getMaxHealth();
            atk += g.stats().attack;
            armor += g.stats().armor;
            CompoundTag look = new CompoundTag();
            look.put("Parts", t.getCompound("Parts").copy());
            look.putInt("Paint", g.getPaint());
            look.putString("Finish", g.getFinish());
            look.putDouble("X", g.getX() - getX());
            look.putDouble("Y", g.getY() - getY());
            look.putDouble("Z", g.getZ() - getZ());
            look.putFloat("Yaw", g.yBodyRot);
            looks.add(look);
            g.discard();
        }
        CompoundTag crew = new CompoundTag();
        crew.put("L", looks);
        entityData.set(CREW, crew);
        entityData.set(BUILD, ASSEMBLY);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp * 1.3);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(atk * 1.3);
        getAttribute(Attributes.ARMOR).setBaseValue(Math.min(26, armor * 0.6));
        setHealth(getMaxHealth());
        playSound(com.xtrip.golemgarage.ModSounds.GARAGE_START.get(), 2f, 0.7f);
    }

    /** The three golems' parts, paint and starting places, for the renderer. */
    public ListTag looks() {
        return entityData.get(CREW).getList("L", Tag.TAG_COMPOUND);
    }

    public int power() {
        return entityData.get(POWER);
    }

    /** Ticks left of locking together. */
    public int building() {
        return entityData.get(BUILD);
    }

    @Nullable
    public UUID getOwnerUuid() {
        return owner;
    }

    public List<CompoundTag> crew() {
        return golems;
    }

    // =================================================================== driving
    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        return building() <= 0 && getFirstPassenger() instanceof Player p ? p : null;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return passenger instanceof Player && getPassengers().isEmpty();
    }

    /** The driver sits behind the head. */
    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dims, float scale) {
        return new Vec3(0, 6.7, -0.55).yRot(-yBodyRot * Mth.DEG_TO_RAD);
    }

    @Override
    protected void tickRidden(Player player, Vec3 input) {
        super.tickRidden(player, input);
        setYRot(Mth.approachDegrees(getYRot(), player.getYRot(), 7f));
        yRotO = getYRot();
        yBodyRot = getYRot();
        yHeadRot = player.getYHeadRot();
        setXRot(player.getXRot() * 0.5f);
    }

    @Override
    protected Vec3 getRiddenInput(Player player, Vec3 input) {
        return new Vec3(player.xxa * 0.4, 0, player.zza < 0 ? player.zza * 0.4 : player.zza);
    }

    @Override
    protected float getRiddenSpeed(Player player) {
        return (float) getAttributeValue(Attributes.MOVEMENT_SPEED) * (player.isSprinting() ? 1.3f : 1f);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected int decreaseAirSupply(int air) {
        return air;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        if (distance > 4 && !level().isClientSide) {
            stompNow();
        }
        return false;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (owner != null && !Trust.trusts(player, owner)) {
            player.displayClientMessage(Component.translatable("golemgarage.msg.not_yours").withStyle(ChatFormatting.RED), true);
        } else if (building() > 0) {
            return InteractionResult.SUCCESS;
        } else if (player.isSecondaryUseActive()) {
            comeApart(1f);
        } else if (player.startRiding(this)) {
            player.displayClientMessage(Component.translatable("golemgarage.colossus.controls").withStyle(ChatFormatting.GOLD), false);
        }
        return InteractionResult.SUCCESS;
    }

    // =================================================================== ticking
    @Override
    public void tick() {
        super.tick();
        if (swing > 0) {
            swing--;
        }
        if (level().isClientSide) {
            return;
        }
        ServerLevel sl = (ServerLevel) level();
        if (building() > 0) {
            entityData.set(BUILD, building() - 1);
            getNavigation().stop();
            if (building() % 6 == 0) {
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 3, getZ(), 40, 1.4, 2.2, 1.4, 0.3);
                playSound(SoundEvents.ANVIL_USE, 0.8f, 0.6f + (ASSEMBLY - building()) / 60f);
            }
            if (building() == 0) {
                sl.sendParticles(ParticleTypes.FLASH, getX(), getY() + 4, getZ(), 1, 0, 0, 0, 0);
                sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, getX(), getY() + 4, getZ(), 120, 1.5, 2.5, 1.5, 0.5);
                playSound(com.xtrip.golemgarage.ModSounds.GARAGE_DONE.get(), 2f, 0.6f);
                playSound(SoundEvents.RAID_HORN.value(), 8f, 0.7f);
            }
            return;
        }
        punchWait--;
        stompWait--;
        beamWait--;
        Entity driver = getFirstPassenger();
        if ((driver != null || getTarget() != null) && tickCount % 2 == 0) {
            entityData.set(POWER, power() - 2);
            if (driver instanceof Player p && tickCount % 20 == 0) {
                p.displayClientMessage(Component.translatable("golemgarage.colossus.status", Math.round(getHealth()), Math.round(getMaxHealth()),
                        power() / 20).withStyle(power() < 600 ? ChatFormatting.RED : ChatFormatting.GOLD), true);
            }
            if (power() <= 0) {
                comeApart(1f);
                return;
            }
        }
        if (driver == null) {
            guard();
        }
        if (getDeltaMovement().horizontalDistanceSqr() > 0.002 && tickCount % 4 == 0) {
            trample(sl);
        }
    }

    /** On its own it fights whatever comes near. */
    private void guard() {
        LivingEntity t = getTarget();
        if (t == null || !t.isAlive()) {
            getNavigation().stop();
            return;
        }
        getLookControl().setLookAt(t);
        double d = distanceToSqr(t);
        if (d > 5 * 5) {
            if (tickCount % 10 == 0) {
                getNavigation().moveTo(t, 1);
            }
        } else {
            getNavigation().stop();
            yBodyRot = Mth.approachDegrees(yBodyRot, (float) (Mth.atan2(t.getZ() - getZ(), t.getX() - getX()) * Mth.RAD_TO_DEG) - 90, 20);
            act(stompWait <= 0 && random.nextInt(3) == 0 ? STOMP : PUNCH, Vec3.directionFromRotation(0, yBodyRot));
        }
    }

    /** Leaves give way to something this big. */
    private void trample(ServerLevel sl) {
        if (!sl.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING)) {
            return;
        }
        int n = 0;
        AABB b = getBoundingBox().inflate(0.4, 0, 0.4);
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(b.minX, b.minY + 1, b.minZ), BlockPos.containing(b.maxX, b.maxY, b.maxZ))) {
            if (n < 12 && sl.getBlockState(p).is(BlockTags.LEAVES)) {
                sl.destroyBlock(p, false);
                n++;
            }
        }
    }

    // =================================================================== its moves
    /** Something the driver pressed, aimed where they look. */
    public void act(int action, Vec3 look) {
        if (building() > 0 || !(level() instanceof ServerLevel sl)) {
            return;
        }
        switch (action) {
            case PUNCH -> {
                if (punchWait > 0) {
                    return;
                }
                punchWait = 18;
                level().broadcastEntityEvent(this, (byte) 4);
                playSound(com.xtrip.golemgarage.ModSounds.GOLEM_ATTACK.get(), 1.6f, 0.6f);
                Vec3 flat = look.multiply(1, 0, 1).normalize();
                com.xtrip.golemgarage.ModEvents.later(sl.getServer(), 20, age -> {
                    if (age < 4) {
                        return false;
                    }
                    for (LivingEntity e : foes(new AABB(position().add(flat.scale(3.5)), position().add(flat.scale(3.5))).inflate(3, 4.5, 3))) {
                        if (e.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE))) {
                            e.setDeltaMovement(flat.x * 1.6, 0.55, flat.z * 1.6);
                            e.hurtMarked = true;
                            sl.sendParticles(ParticleTypes.CRIT, e.getX(), e.getY(0.6), e.getZ(), 20, 0.4, 0.5, 0.4, 0.4);
                        }
                    }
                    return true;
                });
            }
            case STOMP -> {
                if (stompWait > 0) {
                    return;
                }
                stompWait = 60;
                level().broadcastEntityEvent(this, (byte) 60);
                com.xtrip.golemgarage.ModEvents.later(sl.getServer(), 20, age -> {
                    if (age < 6) {
                        return false;
                    }
                    if (isAlive()) {
                        stompNow();
                    }
                    return true;
                });
            }
            case BEAM -> {
                if (beamWait > 0) {
                    return;
                }
                beamWait = 100;
                Vec3 from = position().add(0, 4.6, 0).add(Vec3.directionFromRotation(0, yBodyRot).scale(1.2)), to = from.add(look.normalize().scale(32));
                var hit = level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
                to = hit.getLocation();
                Vec3 dir = to.subtract(from).normalize();
                double len = to.distanceTo(from);
                for (double d = 0; d < len; d += 0.4) {
                    Vec3 p = from.add(dir.scale(d));
                    sl.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0.03, 0.03, 0.03, 0);
                    if ((int) (d * 5) % 4 == 0) {
                        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x, p.y, p.z, 1, 0.08, 0.08, 0.08, 0.01);
                    }
                }
                sl.sendParticles(ParticleTypes.EXPLOSION, to.x, to.y, to.z, 3, 0.4, 0.4, 0.4, 0);
                playSound(com.xtrip.golemgarage.ModSounds.RIG_CANNON.get(), 2f, 1.3f);
                float dmg = (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.7f;
                for (LivingEntity e : foes(new AABB(from, to).inflate(1.5))) {
                    Vec3 rel = e.getBoundingBox().getCenter().subtract(from);
                    double along = rel.dot(dir);
                    if (along > 0 && along < len + 2 && rel.subtract(dir.scale(along)).length() < 1.2 + e.getBbWidth() / 2) {
                        e.hurt(damageSources().indirectMagic(this, this), dmg);
                        e.igniteForSeconds(4);
                    }
                }
            }
            default -> {
            }
        }
    }

    private void stompNow() {
        if (!(level() instanceof ServerLevel sl)) {
            return;
        }
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.6f, 0.6f);
        for (int i = 0; i < 40; i++) {
            double a = i / 40.0 * Math.PI * 2;
            for (int r = 2; r <= 6; r += 2) {
                sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX() + Math.cos(a) * r, getY() + 0.1, getZ() + Math.sin(a) * r, 1, 0, 0, 0, 0.02);
            }
        }
        for (LivingEntity e : foes(getBoundingBox().inflate(5, 1, 5))) {
            if (e.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.6f)) {
                Vec3 out = e.position().subtract(position()).multiply(1, 0, 1).normalize();
                e.setDeltaMovement(out.x * 0.8, 0.8, out.z * 0.8);
                e.hurtMarked = true;
            }
        }
    }

    /** Hostile things only: never players, their golems or their animals. */
    private List<LivingEntity> foes(AABB box) {
        return level().getEntitiesOfClass(LivingEntity.class, box, e -> e != this && GolemEntity.isHostile(e));
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == 4 || id == 60) {
            swing = 10;
            stomping = id == 60;
        } else {
            super.handleEntityEvent(id);
        }
    }

    // =================================================================== coming apart
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (building() > 0 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || source.getEntity() != null && (hasPassenger(source.getEntity()) || source.getEntity().getUUID().equals(owner))) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide && !apart) {
            setHealth(1f);
            comeApart(0.25f);
        }
    }

    /** Lets the golems go, each with a share of its health, and gives the core back. */
    public void comeApart(float health) {
        if (apart || !(level() instanceof ServerLevel sl)) {
            return;
        }
        apart = true;
        ejectPassengers();
        for (int i = 0; i < golems.size(); i++) {
            GolemEntity g = ModEntities.GOLEM.get().create(sl);
            if (g == null) {
                continue;
            }
            g.importData(golems.get(i));
            double a = Math.PI * 2 * i / Math.max(1, golems.size());
            g.moveTo(getX() + Math.cos(a) * 1.2, getY() + 0.2, getZ() + Math.sin(a) * 1.2, yBodyRot, 0);
            if (health < 1) {
                g.setHealth(g.getMaxHealth() * health);
                g.wearAll(20);
            }
            g.addPower(-g.getPower() / 2);
            sl.addFreshEntity(g);
            g.setDeltaMovement(Math.cos(a) * 0.35, 0.35, Math.sin(a) * 0.35);
        }
        golems.clear();
        Player p = owner == null ? null : sl.getPlayerByUUID(owner);
        if (!core.isEmpty()) {
            if (p == null || !p.isAlive() || !p.getInventory().add(core)) {
                spawnAtLocation(core);
            }
            if (p != null) {
                p.getCooldowns().addCooldown(Colossus.LINK_CORE.get(), 20 * 90);
            }
            core = ItemStack.EMPTY;
        }
        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 3, getZ(), 1, 0, 0, 0, 0);
        playSound(com.xtrip.golemgarage.ModSounds.GOLEM_BREAKDOWN.get(), 2f, 0.6f);
        discard();
    }

    // =================================================================== saving
    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        ListTag l = new ListTag();
        l.addAll(golems);
        tag.put("Golems", l);
        tag.put("Looks", entityData.get(CREW).copy());
        tag.putInt("Power", power());
        tag.putInt("Build", building());
        if (owner != null) {
            tag.putUUID("Owner", owner);
        }
        if (!core.isEmpty()) {
            tag.put("Core", core.save(registryAccess()));
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        golems.clear();
        for (Tag t : tag.getList("Golems", Tag.TAG_COMPOUND)) {
            golems.add((CompoundTag) t);
        }
        entityData.set(CREW, tag.getCompound("Looks").copy());
        entityData.set(POWER, tag.contains("Power") ? tag.getInt("Power") : MAX_POWER);
        entityData.set(BUILD, tag.getInt("Build"));
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        core = ItemStack.parseOptional(registryAccess(), tag.getCompound("Core"));
    }
}
