package com.xtrip.golemgarage.entity;

import com.xtrip.golemgarage.client.ClientHooks;
import com.xtrip.golemgarage.golem.BehaviorGoal;
import com.xtrip.golemgarage.golem.GolemData;
import com.xtrip.golemgarage.golem.GolemRule;
import com.xtrip.golemgarage.golem.GolemStats;
import com.xtrip.golemgarage.golem.GolemTrait;
import com.xtrip.golemgarage.golem.PartInstance;
import com.xtrip.golemgarage.golem.PartSlot;
import com.xtrip.golemgarage.golem.ShapeAbility;
import com.xtrip.golemgarage.item.BlueprintItem;
import com.xtrip.golemgarage.item.GolemItem;
import com.xtrip.golemgarage.item.GolemLinkerItem;
import com.xtrip.golemgarage.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * A modular golem. Five part slots (head, torso, arms, legs, core) each hold a shape made
 * from a material; together they decide its stats, abilities and look.
 *
 * It never dies. At zero health it breaks down into a Broken Golem item for its owner.
 * Each part wears on its own and can break; broken parts weaken the golem until repaired.
 */
public class GolemEntity extends PathfinderMob {
    public static final int INVENTORY_SIZE = 36;
    public static final int LOG_SIZE = 10;
    public static final int FLAG_VINES = 1;
    public static final int FLAG_SMELTING = 2;
    public static final int FLAG_EMITTING = 4;
    public static final int FLAG_CLIMBING = 8;
    public static final int FLAG_BREAKING = 16;
    /** What it is, for clients: scoreboard tags stay on the server. */
    public static final int FLAG_ROGUE = 32, FLAG_VISITOR = 64, FLAG_FOREMAN = 128;
    private static final byte EVENT_WORK = 101;
    private static final byte EVENT_WINDUP = 102, EVENT_FINISHER = 103, EVENT_BLOCK = 104;
    /** Damage multiplier for the blow being struck (finishing moves). */
    public float strikeBonus = 1f;
    private final com.xtrip.golemgarage.golem.GolemMemory memory = new com.xtrip.golemgarage.golem.GolemMemory();
    /** Client: how far into a wind-up or a block it is. */
    private int windupTicks, windupLength, blockTicks;
    private boolean finisherShown;
    private int strikes;
    private static final int BREAKDOWN_TICKS = 30;
    private static final EntityDataAccessor<Integer> DATA_PAINT =
            SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> DATA_OWNER_NAME =
            SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_JOB =
            SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_GROUP =
            SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.INT);
    /** Veterancy experience, synced for the panel, Jade and the rank badge. */
    /** Points in each job (JobSkill.JOBS), synced for the panel and Jade. */
    private static final EntityDataAccessor<CompoundTag> DATA_SKILLS =
            SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Integer> DATA_XP =
            SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.INT);
    /** Spray-can finish ("" for none): flames, hazard, rust, camo, chrome or tiger. */
    private static final EntityDataAccessor<String> DATA_FINISH =
            SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.STRING);
    /** Set while picking up: nothing left on the ground that it can get to. */
    public boolean nothingToFetch;
    /** Personality (see {@link Personality}), -1 until first asked for. */
    private static final EntityDataAccessor<Integer> DATA_PERSONALITY =
            SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.INT);
    /** The buried golem of the story's opening: which step of waking it comes next, 0 for ordinary golems. */
    private static final EntityDataAccessor<Integer> DATA_DERELICT =
            SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.INT);
    private boolean paused;
    @Nullable
    private BlockPos dockedAt;
    /** The owner, synced so clients know whose golem it is before opening its panel. */
    private static final EntityDataAccessor<java.util.Optional<UUID>> DATA_OWNER =
            SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private int workAnimationTick;
    private int breakingTicks;
    private int clientBreakingTicks;

    private static final EntityDataAccessor<CompoundTag> DATA_PARTS =
            SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<CompoundTag> DATA_RULES =
            SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<CompoundTag> DATA_LINKS =
            SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<CompoundTag> DATA_LOG =
            SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Integer> DATA_USED =
            SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_POWER =
            SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTIVE_RULE =
            SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> DATA_STATUS =
            SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Byte> DATA_FLAGS =
            SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.BYTE);

    private final Map<PartSlot, PartInstance> parts = new EnumMap<>(PartSlot.class);
    private final Map<GolemLinkerItem.Mode, BlockPos> links = new EnumMap<>(GolemLinkerItem.Mode.class);
    private final SimpleContainer inventory = new SimpleContainer(INVENTORY_SIZE);
    private final List<String> log = new ArrayList<>();
    private final List<com.xtrip.golemgarage.golem.GolemModule> modules = new ArrayList<>();
    private GolemStats stats = GolemStats.compute(parts);
    private UUID ownerUuid;
    private boolean broken;
    private List<GolemRule> rules = new ArrayList<>(GolemRule.followerPreset());
    private int rulesVersion;
    private int power;
    private int powerSpent;
    private int attackAnimationTick;
    private double walked;
    private int workOps;
    private int smeltProgress;
    private int burnTicks;
    private int emitTicks;
    private BlockPos lightPos;
    private Vec3 lastPos;

    public GolemEntity(EntityType<? extends GolemEntity> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    // =================================================================== setup
    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_PARTS, new CompoundTag());
        builder.define(DATA_RULES, new CompoundTag());
        builder.define(DATA_LINKS, new CompoundTag());
        builder.define(DATA_LOG, new CompoundTag());
        builder.define(DATA_USED, 0);
        builder.define(DATA_POWER, 0);
        builder.define(DATA_ACTIVE_RULE, -1);
        builder.define(DATA_PAINT, -1);
        builder.define(DATA_OWNER, java.util.Optional.empty());
        builder.define(DATA_GROUP, 0);
        builder.define(DATA_JOB, com.xtrip.golemgarage.golem.JobOrder.DEFAULT.pack());
        builder.define(DATA_OWNER_NAME, "");
        builder.define(DATA_XP, 0);
        builder.define(DATA_SKILLS, new CompoundTag());
        builder.define(DATA_FINISH, "");
        builder.define(DATA_PERSONALITY, -1);
        builder.define(DATA_STATUS, "");
        builder.define(DATA_DERELICT, 0);
        builder.define(DATA_FLAGS, (byte) 0);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, GolemStats.BASE_HEALTH)
                .add(Attributes.MOVEMENT_SPEED, GolemStats.BASE_SPEED)
                .add(Attributes.ATTACK_DAMAGE, 2.0)
                .add(Attributes.ATTACK_KNOCKBACK, 0.0)
                .add(Attributes.FOLLOW_RANGE, 16.0)
                .add(Attributes.ARMOR, 0.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.0)
                .add(Attributes.STEP_HEIGHT, 0.6);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new BehaviorGoal(this));
        this.goalSelector.addGoal(1, new com.xtrip.golemgarage.combat.GolemMeleeGoal(this));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0f));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        // Rogues hunt players, golems that have an owner, cubs and villagers.
        this.targetSelector.addGoal(2, new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(this,
                LivingEntity.class, 10, true, false, e -> isRogue() && rogueWants(e)));
        this.goalSelector.addGoal(3, new com.xtrip.golemgarage.golem.RogueMarchGoal(this));
    }

    /** What a rogue goes for. */
    private boolean rogueWants(LivingEntity e) {
        if (e instanceof Player p) {
            return !p.isCreative() && !p.isSpectator();
        }
        return e instanceof GolemEntity g && !g.isRogue() && g.derelict() == 0 || e instanceof CubEntity
                || e instanceof net.minecraft.world.entity.npc.AbstractVillager
                || e instanceof net.minecraft.world.entity.animal.IronGolem;
    }

    /** Hostile mobs and rogue golems: what your golems, turrets and rams go after. */
    public static boolean isHostile(Entity e) {
        return e.isAlive() && (e instanceof net.minecraft.world.entity.monster.Enemy && !(e instanceof GolemEntity g && !g.isRogue())
                || e instanceof GolemEntity g2 && g2.isRogue());
    }

    /** Junk Titans are giant rogue bosses. */
    public boolean isTitan() {
        return getTags().contains("golemgarage_titan");
    }

    /** The boss of the Foundry. */
    public boolean isForeman() {
        return level().isClientSide ? hasFlag(FLAG_FOREMAN) : getTags().contains(com.xtrip.golemgarage.story.Foreman.TAG);
    }

    public boolean isBoss() {
        return isTitan() || isForeman();
    }

    public int derelict() {
        return entityData.get(DATA_DERELICT);
    }

    public void setDerelict(int stage) {
        entityData.set(DATA_DERELICT, stage);
        setNoAi(stage > 0);
    }

    @Nullable
    private net.minecraft.server.level.ServerBossEvent titanBar;

    @Override
    public void startSeenByPlayer(net.minecraft.server.level.ServerPlayer player) {
        super.startSeenByPlayer(player);
        watchBoss(player);
    }

    /** Checked again as it goes: a boss can get its title just after players first see it, and the Foreman sleeps at first. */
    private void watchBoss(net.minecraft.server.level.ServerPlayer player) {
        if (isBoss() && !isNoAi() && player.distanceToSqr(this) < 64 * 64) {
            bossBar().addPlayer(player);
        } else if (titanBar != null) {
            titanBar.removePlayer(player);
        }
    }

    @Override
    public void stopSeenByPlayer(net.minecraft.server.level.ServerPlayer player) {
        super.stopSeenByPlayer(player);
        if (titanBar != null) {
            titanBar.removePlayer(player);
        }
    }

    private net.minecraft.server.level.ServerBossEvent bossBar() {
        if (titanBar == null) {
            titanBar = new net.minecraft.server.level.ServerBossEvent(getDisplayName(),
                    net.minecraft.world.BossEvent.BossBarColor.RED, net.minecraft.world.BossEvent.BossBarOverlay.NOTCHED_10);
        }
        return titanBar;
    }

    /** Your golems never despawn; raiders left over after a raid do. */
    @Override
    public boolean isPersistenceRequired() {
        return !isRogue() || isBoss() || getTags().contains("golemgarage_guard");
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return isRogue() && !isBoss() && distance > 96 * 96;
    }

    @Override
    public void die(DamageSource source) {
        // A hit that would kill it (after armor) breaks it down into a repairable item instead.
        if (!level().isClientSide && !isRogue() && !broken && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            startBreakdown();
            return;
        }
        if (titanBar != null) {
            titanBar.removeAllPlayers();
        }
        if (isTitan() && source.getEntity() != null) {
            Entity killer = source.getEntity();
            Player p = killer instanceof Player pl ? pl : killer instanceof GolemEntity g ? g.getOwner() : null;
            if (p == null && killer instanceof RigEntity rig && rig.getControllingPassenger() instanceof Player pl2) {
                p = pl2;
            }
            com.xtrip.golemgarage.advancement.ModTriggers.award(p, "titan_kill");
        }
        if (isRogue() && !level().isClientSide) {
            for (PartInstance p : parts.values()) {
                com.xtrip.golemgarage.combat.PartDebris.fling(this, p, Vec3.ZERO);
            }
        }
        if (isForeman() && level() instanceof ServerLevel sl) {
            com.xtrip.golemgarage.story.Foreman.down(sl, this);
        }
        super.die(source);
    }

    /** Rogues drop scrap and sometimes one of their parts; Junk Titans drop a hoard. */
    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        if (!isRogue()) {
            return;
        }
        if (isForeman()) {
            com.xtrip.golemgarage.story.Foreman.loot(this);
        }
        spawnAtLocation(new ItemStack(com.xtrip.golemgarage.item.ModItems.SCRAP.get(), (isTitan() ? 18 : 2) + random.nextInt(4)));
        List<PartInstance> list = new java.util.ArrayList<>(parts.values());
        int partDrops = isTitan() ? 3 : random.nextInt(4) == 0 ? 1 : 0;
        for (int i = 0; i < partDrops && !list.isEmpty(); i++) {
            PartInstance p = list.remove(random.nextInt(list.size()));
            spawnAtLocation(com.xtrip.golemgarage.item.PartItem.create(p.shape(), p.material()));
        }
        if (isTitan()) {
            spawnAtLocation(com.xtrip.golemgarage.world.Salvage.brokenGolem(random, true));
            spawnAtLocation(new ItemStack(random.nextBoolean() ? com.xtrip.golemgarage.item.ModItems.RIG_TURRET.get()
                    : com.xtrip.golemgarage.item.ModItems.RIG_RAM.get()));
            spawnAtLocation(new ItemStack(Items.DIAMOND, 2 + random.nextInt(3)));
            spawnAtLocation(new ItemStack(com.xtrip.golemgarage.deco.DecoBlocks.TITAN_HEAD_ITEM.get()));
            level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 1, getZ(), 1, 0, 0, 0, 0);
        }
    }

    public void setFinish(String finish) {
        entityData.set(DATA_FINISH, finish);
    }

    public String getFinish() {
        return entityData.get(DATA_FINISH);
    }

    // =================================================================== cub passengers
    public boolean hasShoulderRoom() {
        return getPassengers().stream().filter(p -> p instanceof CubEntity).count() < 2 && !isRogue();
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return passenger instanceof CubEntity && hasShoulderRoom();
    }

    /** Cubs ride; they never steer. */
    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        return null;
    }

    /** Cubs sit on the shoulders: first on the right, then the left. */
    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, net.minecraft.world.entity.EntityDimensions dims, float scale) {
        int i = getPassengers().indexOf(passenger);
        double side = i == 0 ? -0.62 : 0.62;
        return new Vec3(side, getBbHeight() * 0.74, 0.05).yRot(-yBodyRot * Mth.DEG_TO_RAD);
    }

    @Override
    protected void positionRider(Entity passenger, MoveFunction move) {
        super.positionRider(passenger, move);
        if (passenger instanceof CubEntity cub) {
            cub.setYBodyRot(yBodyRot);
            cub.setYRot(yBodyRot);
        }
    }

    // =================================================================== veterancy
    private int combatXp;

    public int getXp() {
        return entityData.get(DATA_XP);
    }

    // =================================================================== getting better at a job
    private int[] skillPoints() {
        int[] p = entityData.get(DATA_SKILLS).getIntArray("P");
        return p.length == com.xtrip.golemgarage.golem.JobSkill.JOBS.size() ? p : java.util.Arrays.copyOf(p, com.xtrip.golemgarage.golem.JobSkill.JOBS.size());
    }

    private void setSkillPoints(int[] p) {
        CompoundTag t = new CompoundTag();
        t.putIntArray("P", p);
        entityData.set(DATA_SKILLS, t);
    }

    /** Points in a job, 0 for one that isn't learned. */
    public int jobPoints(com.xtrip.golemgarage.golem.GolemJob job) {
        int i = com.xtrip.golemgarage.golem.JobSkill.JOBS.indexOf(job);
        return i < 0 ? 0 : skillPoints()[i];
    }

    /** How good it is at a job, 0 (Beginner) to 4 (Master). */
    public int skill(com.xtrip.golemgarage.golem.GolemJob job) {
        return com.xtrip.golemgarage.golem.JobSkill.level(jobPoints(job));
    }

    public int masteries() {
        int n = 0;
        for (int p : skillPoints()) {
            n += p >= com.xtrip.golemgarage.golem.JobSkill.FULL ? 1 : 0;
        }
        return n;
    }

    /** Has mastered every job there is. */
    public boolean grandmaster() {
        return masteries() == com.xtrip.golemgarage.golem.JobSkill.JOBS.size();
    }

    /** The skill behind what it's doing right now. */
    private com.xtrip.golemgarage.golem.GolemJob fightingAs() {
        return onJob() && jobOrder().job() == com.xtrip.golemgarage.golem.GolemJob.FOLLOW ? com.xtrip.golemgarage.golem.GolemJob.FOLLOW : com.xtrip.golemgarage.golem.GolemJob.GUARD;
    }

    /** Masteries its owner hasn't been told about yet, because they were away: a bit for each job, then one for all. */
    private int owed;

    public void learn(com.xtrip.golemgarage.golem.GolemJob job, int points) {
        int i = com.xtrip.golemgarage.golem.JobSkill.JOBS.indexOf(job);
        if (i < 0 || level().isClientSide || isRogue() || points <= 0) {
            return;
        }
        int full = com.xtrip.golemgarage.golem.JobSkill.FULL;
        float gain = points * com.xtrip.golemgarage.Config.get(com.xtrip.golemgarage.Config.JOB_XP_PERCENT::get, 100) / 100f;
        int n = (int) gain + (random.nextFloat() < gain - (int) gain ? 1 : 0);
        int[] p = skillPoints();
        if (n <= 0 || p[i] >= full) {
            return;
        }
        int before = com.xtrip.golemgarage.golem.JobSkill.level(p[i]);
        p[i] = Math.min(full, p[i] + n);
        setSkillPoints(p);
        int after = com.xtrip.golemgarage.golem.JobSkill.level(p[i]);
        if (after == before) {
            return;
        }
        refresh();
        boolean master = after == com.xtrip.golemgarage.golem.JobSkill.MASTER, all = master && grandmaster();
        if (master) {
            owed |= 1 << i;
        }
        if (all) {
            owed |= 1 << com.xtrip.golemgarage.golem.JobSkill.JOBS.size();
            entityData.set(DATA_XP, Math.max(getXp(), Veterancy.THRESHOLDS[Veterancy.THRESHOLDS.length - 1]));
        }
        if (master) {
            memory.note(this, all ? "master_all" : "master", all ? "" : "@golemgarage.skill." + job.id());
        }
        playSound(all ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.PLAYER_LEVELUP, 0.9f, master ? 0.7f : 1.2f);
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(master ? ParticleTypes.TOTEM_OF_UNDYING : ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 1.6, getZ(), all ? 120 : master ? 50 : 16, 0.6, 0.9, 0.6, 0.25);
        }
        Player owner = getOwner();
        if (owner != null) {
            owner.displayClientMessage(Component.translatable("golemgarage.skill.up", getDisplayName(), com.xtrip.golemgarage.golem.JobSkill.title(after),
                    com.xtrip.golemgarage.golem.JobSkill.trade(job)).withStyle(master ? ChatFormatting.GOLD : ChatFormatting.GREEN), !master);
        }
        tellOwner();
    }

    /** Gives the owner what their golem has earned, once they're around to see it. */
    private void tellOwner() {
        if (owed == 0 || !(getOwner() instanceof net.minecraft.server.level.ServerPlayer owner)) {
            return;
        }
        int n = com.xtrip.golemgarage.golem.JobSkill.JOBS.size();
        for (int i = 0; i < n; i++) {
            if ((owed >> i & 1) != 0) {
                com.xtrip.golemgarage.advancement.ModTriggers.award(owner, com.xtrip.golemgarage.golem.JobSkill.event(com.xtrip.golemgarage.golem.JobSkill.JOBS.get(i)));
            }
        }
        if ((owed >> n & 1) != 0) {
            com.xtrip.golemgarage.advancement.ModTriggers.award(owner, "master_all");
            owner.sendSystemMessage(Component.translatable("golemgarage.skill.all", getDisplayName()).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
            com.xtrip.golemgarage.deco.MedalItem.award(com.xtrip.golemgarage.deco.DecoBlocks.LEGEND_MEDAL.get(), this, owner, Component.translatable("golemgarage.skill.medal"));
        }
        owed = 0;
    }

    /** Twice a second: what a practised golem does without being told. */
    private void tickSkills() {
        if (tickCount % 100 == 0) {
            tellOwner();
        }
        if (isRogue() || isBroken() || hasFlag(FLAG_BREAKING) || derelict() > 0) {
            return;
        }
        LivingEntity foe = getTarget();
        boolean fighting = foe != null && foe.isAlive();
        if (!fighting && tickCount % 40 == 0 && getHealth() < getMaxHealth() && fightingAs() == com.xtrip.golemgarage.golem.GolemJob.GUARD
                && onJob() && jobOrder().job() == com.xtrip.golemgarage.golem.GolemJob.GUARD && skill(com.xtrip.golemgarage.golem.GolemJob.GUARD) >= com.xtrip.golemgarage.golem.JobSkill.MASTER) {
            heal(1f);
        }
        if (fighting && fightingAs() == com.xtrip.golemgarage.golem.GolemJob.FOLLOW && skill(com.xtrip.golemgarage.golem.GolemJob.FOLLOW) >= com.xtrip.golemgarage.golem.JobSkill.MASTER
                && getOwner() instanceof Player p && p.distanceToSqr(this) < 64) {
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 60, 0, true, false, true));
        }
        if (tickCount % 30 == 0 && grandmaster() && level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.WAX_ON, getX(), getY() + 1.4, getZ(), 2, 0.6, 0.8, 0.6, 0);
        }
    }

    public int combatXp() {
        return combatXp;
    }

    public int rank() {
        return Veterancy.rank(getXp());
    }

    public boolean hasTrait(Veterancy.Trait trait) {
        return Veterancy.traits(this).contains(trait);
    }

    /** Earns experience; a new rank refreshes stats, celebrates and tells the owner. */
    public void addXp(int amount, boolean combat) {
        if (isRogue() || amount <= 0 || level().isClientSide) {
            return;
        }
        int before = rank();
        entityData.set(DATA_XP, getXp() + amount);
        if (combat) {
            combatXp += amount;
        }
        int after = rank();
        if (after > before) {
            refresh();
            memory.note(this, "rank", "@" + Veterancy.rankKey(after));
            heal(getMaxHealth());
            playSound(SoundEvents.PLAYER_LEVELUP, 0.8f, 0.8f);
            if (level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, getX(), getY() + 1.5, getZ(), 30, 0.5, 0.8, 0.5, 0.2);
            }
            Player owner = getOwner();
            if (owner != null) {
                owner.displayClientMessage(Component.translatable("golemgarage.rank.up", getDisplayName(),
                        Component.translatable(Veterancy.rankKey(after))).withStyle(ChatFormatting.GOLD), false);
                if (after >= 2) {
                    com.xtrip.golemgarage.advancement.ModTriggers.award(owner, "veteran");
                }
                if (after >= 4) {
                    com.xtrip.golemgarage.advancement.ModTriggers.award(owner, "legend");
                }
            }
            if (after >= 4) {
                com.xtrip.golemgarage.deco.MedalItem.award(com.xtrip.golemgarage.deco.DecoBlocks.LEGEND_MEDAL.get(), this, owner,
                        Component.translatable("golemgarage.medal.legend_line"));
            }
        }
    }

    // =================================================================== support parts
    private void fireTurret() {
        if (broken || hasFlag(FLAG_BREAKING) || isPeaceful()) {
            return;
        }
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive() || distanceToSqr(target) > 16 * 16) {
            target = null;
            double best = 16 * 16;
            for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(16),
                    e -> (isRogue() ? rogueWants(e) : isHostile(e)) && canAttack(e) && hasLineOfSight(e))) {
                double d = distanceToSqr(e);
                if (d < best) {
                    best = d;
                    target = e;
                }
            }
        }
        if (target == null) {
            return;
        }
        Vec3 gun = position().add(0, getBbHeight() + 0.1, 0);
        Vec3 aim = target.getEyePosition().subtract(gun);
        net.minecraft.world.entity.projectile.Arrow arrow = new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW, level());
        arrow.setPos(gun.add(aim.normalize()));
        arrow.setOwner(this);
        arrow.pickup = net.minecraft.world.entity.projectile.AbstractArrow.Pickup.DISALLOWED;
        arrow.setBaseDamage(3.0 + rank());
        arrow.shoot(aim.x, aim.y + aim.horizontalDistance() * 0.08, aim.z, 2.6f, 2f);
        level().addFreshEntity(arrow);
        playSound(SoundEvents.CROSSBOW_SHOOT, 0.6f, 1.1f + random.nextFloat() * 0.2f);
        drainPower(1);
    }

    private void medic() {
        boolean healed = false;
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(6),
                e -> e.isAlive() && e.getHealth() < e.getMaxHealth()
                        && (e instanceof GolemEntity g && java.util.Objects.equals(g.getOwnerUuid(), getOwnerUuid()) && !g.isBroken()
                        || e instanceof CubEntity c && java.util.Objects.equals(c.getOwnerUuid(), getOwnerUuid())))) {
            e.heal(3f);
            healed = true;
            if (level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.HEART, e.getX(), e.getY() + e.getBbHeight() + 0.2, e.getZ(), 2, 0.3, 0.2, 0.3, 0);
            }
        }
        if (healed) {
            drainPower(1);
        }
    }

    // =================================================================== war horn orders
    public enum Order { NONE, RALLY, HOLD, CHARGE }

    private Order order = Order.NONE;
    private long orderUntil;
    @Nullable
    private BlockPos holdAt;
    @Nullable
    private UUID orderTarget;

    public Order order() {
        if (order != Order.NONE && level().getGameTime() > orderUntil) {
            order = Order.NONE;
        }
        return order;
    }

    public void giveOrder(Order o, int ticks, @Nullable LivingEntity target) {
        order = o;
        orderUntil = level().getGameTime() + ticks;
        holdAt = blockPosition();
        orderTarget = target == null ? null : target.getUUID();
        if (o == Order.CHARGE && target != null) {
            setTarget(target);
        }
        if (o == Order.RALLY || o == Order.HOLD) {
            setTarget(null);
        }
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(o == Order.CHARGE ? ParticleTypes.ANGRY_VILLAGER : ParticleTypes.NOTE, getX(), getY() + getBbHeight() + 0.4,
                    getZ(), 3, 0.3, 0.1, 0.3, 0);
        }
    }

    /** Runs a War Horn order instead of the golem's rules. Returns true while an order is in force. */
    public boolean runOrder() {
        Order o = order();
        if (o == Order.NONE) {
            return false;
        }
        // Path-finding and scanning every tick for a whole army is heavy; twice a second is plenty.
        boolean step = (tickCount + getId()) % 10 == 0;
        switch (o) {
            case RALLY -> {
                Player owner = getOwner();
                if (owner == null) {
                    return false;
                }
                if (step && getTarget() == null && distanceToSqr(owner) > 9) {
                    getNavigation().moveTo(owner, 1.25);
                }
                // Fight anything that comes close while rallied.
                if (step && getTarget() == null) {
                    level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, getBoundingBox().inflate(8),
                            e -> isHostile(e) && canAttack(e)).stream().findFirst().ifPresent(this::setTarget);
                }
            }
            case HOLD -> {
                if (step && getTarget() == null) {
                    level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, getBoundingBox().inflate(8),
                            e -> isHostile(e) && canAttack(e)).stream().findFirst().ifPresent(this::setTarget);
                }
                if (getTarget() == null && holdAt != null && blockPosition().distSqr(holdAt) > 4) {
                    if (step) {
                        getNavigation().moveTo(holdAt.getX() + 0.5, holdAt.getY(), holdAt.getZ() + 0.5, 1.1);
                    }
                } else if (getTarget() == null) {
                    getNavigation().stop();
                }
            }
            case CHARGE -> {
                Entity t = orderTarget == null || !(level() instanceof ServerLevel sl) ? null : sl.getEntity(orderTarget);
                if (t instanceof LivingEntity le && le.isAlive()) {
                    setTarget(le);
                } else {
                    order = Order.NONE;
                    return false;
                }
            }
            default -> {
            }
        }
        setStatus(com.xtrip.golemgarage.golem.GolemText.of("order_" + o.name().toLowerCase(java.util.Locale.ROOT)));
        return true;
    }

    /** Where a raid is heading, or null. */
    @Nullable
    public BlockPos raidTarget() {
        return getPersistentData().contains("GGRaidTarget") ? BlockPos.of(getPersistentData().getLong("GGRaidTarget")) : null;
    }

    public void setRaidTarget(BlockPos pos) {
        getPersistentData().putLong("GGRaidTarget", pos.asLong());
    }

    // =================================================================== parts
    public Map<PartSlot, PartInstance> getEquipped() {
        return parts;
    }

    @Nullable
    public PartInstance getPart(PartSlot slot) {
        return parts.get(slot);
    }

    public GolemStats stats() {
        return stats;
    }

    /** Fits a part. Returns the part it replaced, or null. */
    @Nullable
    public PartInstance equipPart(PartInstance part) {
        PartInstance old = parts.put(part.shape().slot(), part);
        refresh();
        return old;
    }

    @Nullable
    public PartInstance removePart(PartSlot slot) {
        PartInstance old = parts.remove(slot);
        refresh();
        return old;
    }

    /** Recomputes stats from the parts and pushes them to attributes and clients. */
    public void refresh() {
        stats = buildStats();
        if (level().isClientSide) {
            return;
        }
        bonusKey = bonusKey();
        power = Math.min(power, stats.capacity);
        applyAttributes();
        PathNavigation wanted = stats.climb ? new WallClimberNavigation(this, level()) : new GroundPathNavigation(this, level());
        if (navigation.getClass() != wanted.getClass()) {
            navigation.stop();
            navigation = wanted;
        }
        CompoundTag sync = new CompoundTag();
        sync.put("Parts", GolemData.writeParts(parts));
        sync.putInt("Cap", stats.capacity);
        sync.put("Mods", modulesTag());
        sync.putFloat("Atk", stats.attack);
        sync.putFloat("Spd", stats.speed);
        sync.putString("Nick", memory.nick());
        sync.putInt("Scars", memory.scars());
        sync.putBoolean("Brawler", combatXp * 2 >= getXp());
        this.entityData.set(DATA_PARTS, sync);
        this.entityData.set(DATA_POWER, power);
    }

    /** The parts and modules, then the rank and personality bonuses, each applied exactly once to fresh numbers. */
    private GolemStats buildStats() {
        GolemStats s = GolemStats.compute(parts).withModules(modules);
        if (isTitan()) {
            s.maxHealth = 320f;
            s.attack = 18f;
            s.speed = 0.22f;
            s.knockbackResist = 1f;
        } else if (isForeman()) {
            s.maxHealth = 420f;
            s.attack = 15f;
            s.speed = 0.25f;
            s.knockbackResist = 1f;
            s.vision = 32f;
        } else if (!isRogue()) {
            Veterancy.apply(this, s);
            Personality.apply(getPersonality(), s);
            s.vision += 2f * skill(com.xtrip.golemgarage.golem.GolemJob.GUARD);
        }
        return s;
    }

    /** What the bonuses depend on; when it changes the stats are rebuilt. */
    private int bonusKey;

    private int bonusKey() {
        return (isTitan() ? 1 : 0) | (isRogue() ? 2 : 0) | (isForeman() ? 1 << 12 : 0) | (hasTrait(Veterancy.Trait.BRAWLER) ? 4 : 0)
                | rank() << 3 | getPersonality().ordinal() << 6 | skill(com.xtrip.golemgarage.golem.GolemJob.GUARD) << 13;
    }

    private void applyAttributes() {
        set(Attributes.MAX_HEALTH, stats.maxHealth);
        float powerFactor = stats.capacity > 0 && power <= 0 ? 0.4f : 1f;
        set(Attributes.MOVEMENT_SPEED, stats.speed * powerFactor);
        set(Attributes.ATTACK_DAMAGE, stats.attack);
        set(Attributes.ATTACK_KNOCKBACK, stats.attackKnockback);
        set(Attributes.ARMOR, Math.min(30f, stats.armor));
        set(Attributes.KNOCKBACK_RESISTANCE, stats.knockbackResist);
        set(Attributes.STEP_HEIGHT, stats.step);
        set(Attributes.FOLLOW_RANGE, Math.max(16f, stats.vision));
        if (getHealth() > getMaxHealth()) {
            setHealth(getMaxHealth());
        }
    }

    private void set(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr, double value) {
        AttributeInstance inst = getAttribute(attr);
        if (inst != null && inst.getBaseValue() != value) {
            inst.setBaseValue(value);
        }
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_PARTS.equals(key) && level().isClientSide) {
            parts.clear();
            parts.putAll(GolemData.readParts(this.entityData.get(DATA_PARTS)));
            readModules(this.entityData.get(DATA_PARTS));
            stats = GolemStats.compute(parts).withModules(modules);
            // The server's numbers, rank and personality included, so the panel shows what the golem really does.
            CompoundTag sent = this.entityData.get(DATA_PARTS);
            memory.setNick(sent.getString("Nick"));
            memory.setScars(sent.getInt("Scars"));
            if (sent.contains("Atk")) {
                stats.attack = sent.getFloat("Atk");
                stats.speed = sent.getFloat("Spd");
                // Clients only need to know which side of half its experience came from fighting.
                combatXp = sent.getBoolean("Brawler") ? Integer.MAX_VALUE / 4 : 0;
            }
        }
    }

    // =================================================================== tick
    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && tickCount % 10 == 0) {
            tickSkills();
        }
        // A little personality now and then while idle.
        if (!level().isClientSide && !isRogue() && !broken && tickCount % 160 == (getId() & 127)
                && random.nextInt(3) == 0 && level() instanceof net.minecraft.server.level.ServerLevel sl) {
            Personality p = getPersonality();
            sl.sendParticles(p.particle, getX(), getEyeY() + 0.6, getZ(), p == Personality.CURIOUS ? 12 : 3, 0.3, 0.2, 0.3, 0.02);
            if (p == Personality.CURIOUS) {
                getLookControl().setLookAt(getX() + random.nextGaussian() * 6, getEyeY(), getZ() + random.nextGaussian() * 6);
            }
        }
        if (attackAnimationTick > 0) {
            attackAnimationTick--;
        }
        if (workAnimationTick > 0) {
            workAnimationTick--;
        }
        if (level().isClientSide) {
            clientBreakingTicks = hasFlag(FLAG_BREAKING) ? clientBreakingTicks + 1 : 0;
            if (windupLength > 0 && ++windupTicks > windupLength + 8) {
                windupLength = 0; // it was interrupted
            }
            if (blockTicks > 0) {
                blockTicks--;
            }
            clientEffects();
            return;
        }
        if (hasFlag(FLAG_BREAKING)) {
            tickBreakdown();
            return;
        }
        if (tickCount % 20 == 1) {
            setFlag(FLAG_ROGUE, isRogue());
            setFlag(FLAG_VISITOR, com.xtrip.golemgarage.rival.Rivals.isVisitor(this));
            setFlag(FLAG_FOREMAN, isForeman());
            if (isBoss() && level() instanceof ServerLevel sl) {
                sl.players().forEach(this::watchBoss);
            }
        }
        if (derelict() > 0 || com.xtrip.golemgarage.rival.Rivals.leaving(this)) {
            return;
        }
        if (isForeman()) {
            com.xtrip.golemgarage.story.Foreman.tick(this);
        }
        // Spread periodic work over ticks so golems placed together don't all do it on the same tick.
        int phase = tickCount + getId();
        if (phase % 100 == 7 && getServer() != null) {
            com.xtrip.golemgarage.golem.GolemRegistry.get(getServer()).update(this);
        }
        if (stats.turret && phase % 22 == 0) {
            fireTurret();
        }
        if (stats.medic && !isRogue() && phase % 50 == 0) {
            medic();
        }
        if (dockedAt != null && phase % 20 == 0 && (distanceToSqr(Vec3.atBottomCenterOf(dockedAt)) > 2.5
                || activeAction() != GolemRule.Action.GO_HOME)) {
            undock();
        }
        if (stats.climb) {
            setFlag(FLAG_CLIMBING, horizontalCollision);
        }
        trackWalking();
        if (phase % 5 == 0) {
            updateLight();
        }
        if (phase % 20 == 0) {
            secondTick();
        }
        if (crewRules != null && tickCount > crewUntil) {
            leaveCrew(); // its board is gone or out of reach
        }
        if (phase % 600 == 0) {
            weatherWear();
            if (!isRogue()) {
                memory.socialize(this);
            }
        }
        moduleTick();
        if (phase % 1200 == 0) {
            oxidize();
        }
        if (emitTicks > 0 && --emitTicks == 0) {
            setFlag(FLAG_EMITTING, false);
        }
    }

    private void secondTick() {
        int phase = tickCount + getId();
        int used = 0;
        for (int i = 0; i < INVENTORY_SIZE; i++) {
            if (!inventory.getItem(i).isEmpty()) {
                used++;
            }
        }
        this.entityData.set(DATA_USED, used);
        if (phase % 40 == 0) {
            com.xtrip.golemgarage.companion.Companions.escort(this);
            settleIn();
            findGarage();
            learnOwnerName();
        }

        // Power drain: a little while idle, more while moving.
        if (stats.capacity > 0) {
            boolean moving = !getNavigation().isDone();
            if (moving && phase % 40 == 0) {
                drainPower(1);
            } else if (!moving && phase % 200 == 0) {
                drainPower(1);
            }
            recharge();
            chargeNearby();
        }
        if (stats.smelter) {
            smelt();
        } else {
            setFlag(FLAG_SMELTING, false);
        }
        if (stats.ender && phase % 40 == 0) {
            enderCatchUp();
        }
        if (stats.spotter && !isRogue() && phase % 40 == 0) {
            spotHostiles();
        }
        if (bonusKey != bonusKey()) {
            refresh();
        } else {
            applyAttributes(); // running out of power slows it down
        }
    }

    // =================================================================== power
    public int getPower() {
        return power;
    }

    public int getMaxPower() {
        return stats.capacity;
    }

    /** Percent of power left. Golems without a core show 100. */
    public int getPowerPercent() {
        return stats.capacity <= 0 ? 100 : power * 100 / stats.capacity;
    }

    public void addPower(int amount) {
        int before = power;
        power = Math.max(0, Math.min(stats.capacity, power + amount));
        if (power != before) {
            this.entityData.set(DATA_POWER, power);
            if (power == 0 && before > 0 && !level().isClientSide) {
                playSound(com.xtrip.golemgarage.ModSounds.GOLEM_POWER_LOW.get(), 0.6f, 1f);
            }
        }
    }

    public Personality getPersonality() {
        int v = entityData.get(DATA_PERSONALITY);
        if (v < 0) {
            v = Math.floorMod(getUUID().hashCode(), Personality.values().length);
            if (!level().isClientSide) {
                entityData.set(DATA_PERSONALITY, v);
            }
        }
        return Personality.of(v);
    }

    /** Spends power. Every 100 points spent wears the core a little. */
    public void drainPower(int amount) {
        if (isRogue()) {
            return; // rogues run on whatever they scavenged
        }
        if (hasTrait(Veterancy.Trait.TIRELESS) && random.nextInt(3) == 0) {
            return;
        }
        if (getPersonality() == Personality.LAZY && random.nextInt(6) == 0) {
            return;
        }
        if (stats.capacity <= 0) {
            return;
        }
        amount = scaled(amount, com.xtrip.golemgarage.Config.POWER_DRAIN_MULTIPLIER.get());
        if (amount <= 0) {
            return;
        }
        addPower(-amount);
        powerSpent += amount;
        if (powerSpent >= 100) {
            powerSpent -= 100;
            wearPart(PartSlot.CORE, 1);
        }
    }

    /** How near a redstone block has to be to charge a golem. */
    public static final int CHARGE_RANGE = 4;
    @Nullable
    private BlockPos charger;
    private boolean askedForPower;

    /** Redstone, coal and charcoal charge any golem by hand: four of them, or one block, fill it. 0 for anything else. */
    private static int chargePercent(ItemStack s) {
        return s.is(Items.REDSTONE) || s.is(ItemTags.COALS) ? 25 : s.is(Items.REDSTONE_BLOCK) || s.is(Items.COAL_BLOCK) ? 100 : 0;
    }

    /** Right-clicked with something that charges: uses as much of the stack as it takes to fill up. */
    private void chargeByHand(Player player, ItemStack held) {
        if (stats.capacity <= 0) {
            say(player, Component.translatable("golemgarage.msg.no_core_to_charge"), ChatFormatting.YELLOW);
            return;
        }
        if (power >= stats.capacity) {
            say(player, Component.translatable("golemgarage.msg.already_charged"), ChatFormatting.GREEN);
            return;
        }
        int each = Math.max(1, Mth.ceil(stats.capacity * chargePercent(held) / 100f));
        int n = Math.min(held.getCount(), Mth.positiveCeilDiv(stats.capacity - power, each));
        addPower(n * each);
        if (!player.getAbilities().instabuild) {
            held.shrink(n);
        }
        playSound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.7f, 1.4f);
        burst(ParticleTypes.ELECTRIC_SPARK);
        say(player, Component.translatable("golemgarage.msg.charged", getPowerPercent()), ChatFormatting.GREEN);
    }

    /** A redstone block at {@code block} is near enough to charge a golem standing at {@code here}. */
    public static boolean inRange(BlockPos block, BlockPos here, int r) {
        int dy = block.getY() - here.getY();
        return Math.abs(block.getX() - here.getX()) <= r && Math.abs(block.getZ() - here.getZ()) <= r && dy >= -2 && dy <= 3;
    }

    /** Any golem near a redstone block charges, whatever its core, rules or mode: empty to full in 20 seconds. */
    private void chargeNearby() {
        if (isRogue()) {
            return;
        }
        if (power > 0) {
            askedForPower = false;
        } else if (!askedForPower) {
            askedForPower = true;
            if (getOwner() instanceof net.minecraft.server.level.ServerPlayer owner && owner.level() == level()) {
                owner.sendSystemMessage(Component.translatable("golemgarage.msg.out_of_power",
                        com.xtrip.golemgarage.golem.GolemMemory.nameOf(this)).withStyle(ChatFormatting.YELLOW));
            }
        }
        if (power >= stats.capacity) {
            return;
        }
        BlockPos here = blockPosition();
        if (charger == null || !level().getBlockState(charger).is(Blocks.REDSTONE_BLOCK) || !inRange(charger, here, CHARGE_RANGE)) {
            charger = null;
            if (getPowerPercent() >= 95) {
                return; // not worth looking around for
            }
            for (BlockPos p : BlockPos.betweenClosed(here.offset(-CHARGE_RANGE, -2, -CHARGE_RANGE), here.offset(CHARGE_RANGE, 3, CHARGE_RANGE))) {
                if (level().getBlockState(p).is(Blocks.REDSTONE_BLOCK)) {
                    charger = p.immutable();
                    break;
                }
            }
        }
        if (charger != null) {
            addPower(Math.max(1, stats.capacity / 20));
            if (level() instanceof ServerLevel sl) {
                Vec3 from = Vec3.atCenterOf(charger), to = new Vec3(getX(), getY(0.6), getZ());
                for (int i = 0; i <= 8; i++) {
                    Vec3 q = from.lerp(to, i / 8.0);
                    sl.sendParticles(net.minecraft.core.particles.DustParticleOptions.REDSTONE, q.x, q.y, q.z, 1, 0.05, 0.05, 0.05, 0);
                }
            }
        }
    }

    private void recharge() {
        PartInstance core = parts.get(PartSlot.CORE);
        if (core == null || core.isBroken() || stats.rechargeType == null) {
            return;
        }
        boolean conductive = parts.values().stream().anyMatch(p -> p.material().has(GolemTrait.CONDUCTIVE));
        float boost = conductive ? 1.25f : 1f;
        boolean sky = level().canSeeSky(blockPosition().above());
        switch (stats.rechargeType) {
            case RECHARGE_REDSTONE -> {
                if (getPowerPercent() < 75) {
                    if (consume(s -> s.is(Items.REDSTONE))) {
                        addPower(Math.round(stats.capacity * 0.25f * boost));
                    } else if (getPowerPercent() < 25 && consume(s -> s.is(Items.REDSTONE_BLOCK))) {
                        addPower(stats.capacity);
                    }
                }
            }
            case RECHARGE_FUEL -> {
                if (getPowerPercent() < 90) {
                    for (int i = 0; i < INVENTORY_SIZE; i++) {
                        ItemStack s = inventory.getItem(i);
                        int burn = s.isEmpty() ? 0 : s.getBurnTime(RecipeType.SMELTING);
                        if (burn > 0 && findSmeltable() != i) {
                            useFuel(i);
                            addPower(Math.round(burn / 20f * boost));
                            break;
                        }
                    }
                }
            }
            case RECHARGE_STORM -> {
                if (sky && level().isThundering()) {
                    addPower(Math.round(3 * boost));
                } else if (sky && level().isRaining()) {
                    addPower(Math.round(1 * boost));
                }
            }
            case RECHARGE_SUN -> {
                if (sky && level().isDay() && !level().isRaining()) {
                    addPower(Math.round(2 * boost));
                }
            }
            case RECHARGE_SOUL -> {
                // Runs once a second, offset by the golem's id: tickCount alone never lines up with it.
                int phase = tickCount + getId();
                if (phase % 40 == 0) {
                    addPower(Math.max(1, Math.round(boost)));
                }
                if (phase % 100 == 0 && getHealth() < getMaxHealth()) {
                    heal(1f);
                }
            }
            default -> {
            }
        }
    }

    @Override
    public void thunderHit(ServerLevel level, LightningBolt bolt) {
        if (stats.rechargeType == ShapeAbility.RECHARGE_STORM) {
            addPower(stats.capacity);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.5, getZ(), 40, 0.6, 1.0, 0.6, 0.2);
            setStatus(com.xtrip.golemgarage.golem.GolemText.of("lightning"));
            return;
        }
        super.thunderHit(level, bolt);
    }

    // =================================================================== wear
    /** Wears one part. Hardened materials and matched sets sometimes shrug it off. */
    public void wearPart(PartSlot slot, int amount) {
        PartInstance part = parts.get(slot);
        if (part == null || level().isClientSide || amount <= 0) {
            return;
        }
        amount = scaled(amount, com.xtrip.golemgarage.Config.WEAR_MULTIPLIER.get());
        if (amount <= 0 || hasTrait(Veterancy.Trait.UNBREAKABLE) && random.nextBoolean()) {
            return;
        }
        if (part.material().has(GolemTrait.HARDENED) && random.nextFloat() < 0.3f) {
            return;
        }
        if (stats.matchedSet && random.nextFloat() < 0.1f) {
            return;
        }
        boolean justBroke = part.wear(amount);
        if (justBroke) {
            Player owner = getOwner();
            if (owner != null) {
                owner.displayClientMessage(Component.translatable("golemgarage.msg.part_broke", part.toStack().getHoverName())
                        .withStyle(ChatFormatting.GOLD), false);
            }
            playSound(SoundEvents.ITEM_BREAK, 1f, 0.8f);
            log(com.xtrip.golemgarage.golem.GolemText.of("log.part_broke", com.xtrip.golemgarage.golem.GolemText.key(part.shape().displayKey())));
            refresh();
        } else if (tickCount % 5 == 0) {
            refresh();
        }
    }

    private void wearRandomPart(int amount) {
        PartSlot[] slots = {PartSlot.TORSO, PartSlot.TORSO, PartSlot.HEAD, PartSlot.ARMS, PartSlot.LEGS};
        wearPart(slots[random.nextInt(slots.length)], amount);
    }

    /** Scales a whole amount by a multiplier, rounding the fraction randomly so averages come out right. */
    private int scaled(int amount, double mult) {
        double v = amount * mult;
        int whole = (int) Math.floor(v);
        return whole + (random.nextDouble() < v - whole ? 1 : 0);
    }

    private void weatherWear() {
        if (!com.xtrip.golemgarage.Config.WEATHER_WEAR.get() || !level().canSeeSky(blockPosition().above(2))) {
            return;
        }
        boolean rain = level().isRainingAt(blockPosition().above(2));
        boolean sand = level().getBiome(blockPosition()).is(Tags.Biomes.IS_DESERT);
        // A dust storm scours every unsealed part, three times as hard.
        if (com.xtrip.golemgarage.world.DustStorms.at(level(), blockPosition())) {
            for (Map.Entry<PartSlot, PartInstance> e : new ArrayList<>(parts.entrySet())) {
                if (!stats.isSealed(e.getKey(), e.getValue())) {
                    wearPart(e.getKey(), 3);
                }
            }
            return;
        }
        if (!rain && !sand) {
            return;
        }
        for (Map.Entry<PartSlot, PartInstance> e : new ArrayList<>(parts.entrySet())) {
            if (!stats.isSealed(e.getKey(), e.getValue())) {
                wearPart(e.getKey(), 1);
            }
        }
    }

    /** Wears every part a little (scavenging trips). */
    public void wearAll(int amount) {
        for (PartSlot slot : new ArrayList<>(parts.keySet())) {
            wearPart(slot, amount);
        }
    }

    private void oxidize() {
        if (!com.xtrip.golemgarage.Config.COPPER_AGING.get()) {
            return;
        }
        boolean changed = false;
        for (PartInstance p : parts.values()) {
            if (p.canOxidize() && random.nextInt(16) == 0) {
                p.oxidize();
                changed = true;
            }
        }
        if (changed) {
            refresh();
        }
    }

    private void trackWalking() {
        Vec3 pos = position();
        if (lastPos != null && onGround()) {
            walked += Math.sqrt(pos.distanceToSqr(lastPos));
            if (walked >= 48) {
                walked -= 48;
                wearPart(PartSlot.LEGS, 1);
            }
        }
        lastPos = pos;
    }

    /** Called by behaviors after each unit of work (moving a stack, harvesting a crop). */
    public void onWorkDone() {
        workOps++;
        if (workOps % 4 == 0) {
            addXp(1, false);
        }
        level().broadcastEntityEvent(this, EVENT_WORK);
        if (workOps % 3 == 0) {
            crowdSound(com.xtrip.golemgarage.ModSounds.GOLEM_WORK.get(), com.xtrip.golemgarage.golem.SoundCrowd.Kind.WORK, 0.35f, 0.9f + random.nextFloat() * 0.2f);
        }
        drainPower(1);
        if (workOps % 12 == 0) {
            wearPart(PartSlot.ARMS, 1);
        }
    }

    /** A Repair Kit restores a quarter of every part and a quarter of health. */
    public void useRepairKit() {
        useRepairKit(1f);
    }

    /** A skilled medic gets more out of a kit. */
    public void useRepairKit(float skill) {
        for (PartInstance p : parts.values()) {
            p.repair(Math.max(1, Math.round(p.maxDurability() * 0.25f * skill)));
        }
        heal(getMaxHealth() / 4f * skill);
        refresh();
        playSound(SoundEvents.IRON_GOLEM_REPAIR, 1f, 1f);
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 1.4, getZ(), 12, 0.6, 0.8, 0.6, 0);
        }
    }

    public boolean hasBrokenPart() {
        return parts.values().stream().anyMatch(PartInstance::isBroken);
    }

    /** Lowest part condition, 0..1 (1 when there are no parts). */
    public float worstCondition() {
        return (float) parts.values().stream().mapToDouble(PartInstance::condition).min().orElse(1.0);
    }

    // =================================================================== smelting
    private int findSmeltable() {
        for (int i = 0; i < INVENTORY_SIZE; i++) {
            ItemStack s = inventory.getItem(i);
            if (!s.isEmpty() && smeltingRecipe(s).isPresent()) {
                return i;
            }
        }
        return -1;
    }

    private Optional<RecipeHolder<SmeltingRecipe>> smeltingRecipe(ItemStack stack) {
        return level().getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(stack), level());
    }

    private void smelt() {
        int input = findSmeltable();
        if (input < 0) {
            smeltProgress = 0;
            setFlag(FLAG_SMELTING, false);
            return;
        }
        if (burnTicks <= 0) {
            for (int i = 0; i < INVENTORY_SIZE; i++) {
                ItemStack s = inventory.getItem(i);
                if (i != input && !s.isEmpty() && s.getBurnTime(RecipeType.SMELTING) > 0) {
                    burnTicks = s.getBurnTime(RecipeType.SMELTING);
                    useFuel(i);
                    break;
                }
            }
        }
        if (burnTicks <= 0) {
            setFlag(FLAG_SMELTING, false);
            setStatus(com.xtrip.golemgarage.golem.GolemText.of("needs_fuel"));
            return;
        }
        setFlag(FLAG_SMELTING, true);
        burnTicks -= 20;
        smeltProgress += Math.round(20 * Math.max(0.5f, stats.work));
        if (smeltProgress >= 200) {
            smeltProgress = 0;
            ItemStack in = inventory.getItem(input);
            smeltingRecipe(in).ifPresent(r -> {
                ItemStack out = r.value().assemble(new SingleRecipeInput(in), level().registryAccess()).copy();
                if (inventory.canAddItem(out)) {
                    debug("Smelted " + in.getHoverName().getString() + " into " + out.getHoverName().getString());
                    in.shrink(1);
                    inventory.addItem(out);
                    onWorkDone();
                }
            });
        }
    }

    private void useFuel(int slot) {
        ItemStack fuel = inventory.getItem(slot);
        ItemStack remainder = fuel.getCraftingRemainingItem();
        fuel.shrink(1);
        if (!remainder.isEmpty()) {
            inventory.addItem(remainder);
        }
    }

    // =================================================================== light, ender, spotter
    private void updateLight() {
        int level = stats.lightLevel;
        BlockPos target = level > 0 ? BlockPos.containing(getX(), getY() + 1.6, getZ()) : null;
        if (lightPos != null && !lightPos.equals(target)) {
            clearLight();
        }
        if (target != null && !target.equals(lightPos)) {
            BlockState here = level().getBlockState(target);
            if (here.isAir()) {
                level().setBlock(target, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, level), 3);
                lightPos = target;
            }
        }
    }

    private void clearLight() {
        if (lightPos != null && level().getBlockState(lightPos).is(Blocks.LIGHT)) {
            level().setBlock(lightPos, Blocks.AIR.defaultBlockState(), 3);
        }
        lightPos = null;
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide) {
            clearLight();
            undock();
            if (getServer() != null) {
                var registry = com.xtrip.golemgarage.golem.GolemRegistry.get(getServer());
                if (reason.shouldDestroy()) {
                    registry.remove(getUUID()); // picked up, broken down, repaired into an item, or killed
                } else {
                    registry.update(this); // unloaded or changing dimension: remember where it was
                }
            }
        }
        super.remove(reason);
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        if (!level().isClientSide && getServer() != null) {
            var registry = com.xtrip.golemgarage.golem.GolemRegistry.get(getServer());
            if (registry.takePurged(getUUID())) {
                discard(); // removed by /golemgarage purge while it was unloaded
                return;
            }
            if (!isRogue() && derelict() == 0 && memory.nick().isEmpty()) {
                memory.begin(this);
                refresh();
            }
            registry.update(this);
        }
    }

    /** Admin repair: every part like new, full health and power. */
    public void repairFully() {
        for (PartInstance p : parts.values()) {
            p.repairFully();
        }
        refresh();
        setHealth(getMaxHealth());
        addPower(stats.capacity);
    }

    // =================================================================== groups, pausing, docking
    private static final int CREW_BIT = 1 << 24;
    /** It does its job by rules the player changed, instead of the job's own. */
    private static final int OWN_BIT = 1 << 25;
    /** The rules its job works by, made again whenever the job or a place changes. */
    private List<GolemRule> jobRules = com.xtrip.golemgarage.golem.JobOrder.DEFAULT.rules(false, false, false, false);

    /** Its job, with the job's switches and work area. CUSTOM runs the rules written by hand. */
    public com.xtrip.golemgarage.golem.JobOrder jobOrder() {
        return com.xtrip.golemgarage.golem.JobOrder.unpack(entityData.get(DATA_JOB) & ~(CREW_BIT | OWN_BIT));
    }

    /** Whether it's doing one of the ready-made jobs itself, rather than its own rules or a crew's. */
    public boolean onJob() {
        return crewRules == null && jobOrder().job() != com.xtrip.golemgarage.golem.GolemJob.CUSTOM;
    }

    private boolean onJobAlone() {
        return jobOrder().job() != com.xtrip.golemgarage.golem.GolemJob.CUSTOM;
    }

    /** Known to clients: a Crew Board is giving it orders at the moment. */
    public boolean inCrew() {
        return (entityData.get(DATA_JOB) & CREW_BIT) != 0;
    }

    /** Known to clients: still on its job, but by rules the player has changed. */
    public boolean ownRules() {
        return (entityData.get(DATA_JOB) & OWN_BIT) != 0;
    }

    /** Changes how it does its job. The job itself stays what it was. */
    public void adjustRules(List<GolemRule> newRules) {
        if (jobOrder().job() == com.xtrip.golemgarage.golem.GolemJob.CUSTOM) {
            setRules(newRules);
            return;
        }
        keepRules(newRules);
        entityData.set(DATA_JOB, entityData.get(DATA_JOB) | OWN_BIT);
        rulesVersion++;
    }

    /** What its job alone would have it do, with the places it knows (works on clients too). */
    public List<GolemRule> plainJobRules() {
        return jobOrder().rules(readSyncedLink(GolemLinkerItem.Mode.CHEST_A) != null, readSyncedLink(GolemLinkerItem.Mode.CHEST_B) != null,
                readSyncedLink(GolemLinkerItem.Mode.HOME) != null, readSyncedLink(GolemLinkerItem.Mode.GARAGE) != null);
    }

    public void setJobOrder(com.xtrip.golemgarage.golem.JobOrder order) {
        com.xtrip.golemgarage.golem.JobOrder was = jobOrder();
        boolean own = ownRules() && was.job() == order.job();
        entityData.set(DATA_JOB, order.pack() | (crewRules != null ? CREW_BIT : 0) | (own ? OWN_BIT : 0));
        if (was.job() != order.job()) {
            setTarget(null);
            getNavigation().stop();
        }
        planJob();
    }

    /** Takes up a job where it stands. Going from one stationed job to another, it keeps its spot. */
    public void takeJob(com.xtrip.golemgarage.golem.JobOrder order) {
        if (order.stationed() && (!jobOrder().stationed() || getLink(GolemLinkerItem.Mode.POST) == null)) {
            setLink(GolemLinkerItem.Mode.POST, blockPosition());
        }
        entityData.set(DATA_JOB, entityData.get(DATA_JOB) & ~OWN_BIT);
        setJobOrder(order);
    }

    /** With a part broken or badly hurt and no Garage of its own yet: the nearest one its owner may use. */
    private void findGarage() {
        if (!onJob() || !jobOrder().on(com.xtrip.golemgarage.golem.JobSwitch.REPAIR) || links.containsKey(GolemLinkerItem.Mode.GARAGE)
                || ownerUuid == null || getHealth() > getMaxHealth() * 0.4f && parts.values().stream().noneMatch(PartInstance::isBroken)) {
            return;
        }
        BlockPos g = com.xtrip.golemgarage.block.entity.GarageControllerBlockEntity.nearest(level(), blockPosition(), 48, ownerUuid);
        if (g != null) {
            setLink(GolemLinkerItem.Mode.GARAGE, g);
            planJob();
        }
    }

    private void planJob() {
        com.xtrip.golemgarage.golem.JobOrder o = jobOrder();
        if (tickCount > 0 && o.on(com.xtrip.golemgarage.golem.JobSwitch.NIGHT) && links.get(GolemLinkerItem.Mode.HOME) == null) {
            BlockPos dock = nearestDock(o.reach());
            if (dock != null) {
                links.put(GolemLinkerItem.Mode.HOME, dock);
                syncLinks();
            }
        }
        List<GolemRule> plan = o.rules(links.containsKey(GolemLinkerItem.Mode.CHEST_A), links.containsKey(GolemLinkerItem.Mode.CHEST_B),
                links.containsKey(GolemLinkerItem.Mode.HOME), links.containsKey(GolemLinkerItem.Mode.GARAGE));
        if (!plan.equals(jobRules)) {
            jobRules = plan;
        }
        rulesVersion++;
    }

    @Nullable
    private BlockPos nearestDock(int reach) {
        BlockPos from = links.getOrDefault(GolemLinkerItem.Mode.POST, blockPosition()), best = null;
        for (BlockPos p : BlockPos.betweenClosed(from.offset(-reach, -3, -reach), from.offset(reach, 3, reach))) {
            if ((best == null || p.distSqr(from) < best.distSqr(from)) && level().isLoaded(p)
                    && level().getBlockState(p).getBlock() instanceof com.xtrip.golemgarage.block.GolemDockBlock) {
                best = p.immutable();
            }
        }
        return best;
    }

    /** A stationed golem needs a spot: where it's put down, and again when it's carried far away from the old one. */
    private void settleIn() {
        if (!onJob() || !jobOrder().stationed() || isPassenger() || !onGround()) {
            return;
        }
        BlockPos post = links.get(GolemLinkerItem.Mode.POST);
        if (post == null || post.distSqr(blockPosition()) > 64 * 64) {
            for (GolemLinkerItem.Mode m : GolemLinkerItem.Mode.MARKS) {
                BlockPos p = links.get(m);
                if (p != null && p.distSqr(blockPosition()) > 64 * 64) {
                    links.remove(m);
                }
            }
            setLink(GolemLinkerItem.Mode.POST, blockPosition());
        }
    }

    /** Told never to fight. */
    public boolean isPeaceful() {
        return jobOrder().peaceful() && !inCrew();
    }

    public int getGroup() {
        return entityData.get(DATA_GROUP);
    }

    public void setGroup(int group) {
        entityData.set(DATA_GROUP, Math.max(0, Math.min(9, group)));
    }

    public boolean isPaused() {
        return paused;
    }

    public void setPaused(boolean paused) {
        this.paused = paused;
        if (paused) {
            getNavigation().stop();
            setTarget(null);
        }
    }

    /** Called each work cycle while it stands on its dock: a slow top-up of power and health. */
    public void restOnDock(BlockPos dock) {
        if (dockedAt == null || !dockedAt.equals(dock)) {
            undock();
            dockedAt = dock.immutable();
            BlockState s = level().getBlockState(dock);
            if (s.hasProperty(com.xtrip.golemgarage.block.GolemDockBlock.OCCUPIED)) {
                level().setBlock(dock, s.setValue(com.xtrip.golemgarage.block.GolemDockBlock.OCCUPIED, true), 3);
            }
        }
        if (tickCount % 40 == 0) {
            // A dock fed with Forge Energy charges five times as fast.
            boolean fast = (stats.capacity > 0 && getPower() < stats.capacity || getHealth() < getMaxHealth())
                    && level().getBlockEntity(dock) instanceof com.xtrip.golemgarage.block.entity.GolemDockBlockEntity be
                    && be.drawCharge();
            if (stats.capacity > 0) {
                addPower(Math.max(1, stats.capacity / (fast ? 10 : 50)));
            }
            if (getHealth() < getMaxHealth()) {
                heal(fast ? 4f : 1f);
            }
            if (fast && level() instanceof net.minecraft.server.level.ServerLevel sl) {
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.2, getZ(), 6, 0.4, 0.1, 0.4, 0.05);
            }
        }
    }

    private void undock() {
        if (dockedAt == null) {
            return;
        }
        BlockState s = level().getBlockState(dockedAt);
        if (s.hasProperty(com.xtrip.golemgarage.block.GolemDockBlock.OCCUPIED)) {
            level().setBlock(dockedAt, s.setValue(com.xtrip.golemgarage.block.GolemDockBlock.OCCUPIED, false), 3);
        }
        dockedAt = null;
    }

    /** Players are fair game only as the server's playerDamage setting allows, and never the owner. */
    @Override
    public boolean canAttack(LivingEntity target) {
        if (target instanceof GolemEntity g && com.xtrip.golemgarage.world.Arena.opponents(this, g)) {
            return true;
        }
        if (target instanceof GolemEntity g && !level().isClientSide && com.xtrip.golemgarage.world.Arena.offLimits(this, g)) {
            return false;
        }
        if (isRogue()) {
            return !(target instanceof GolemEntity g && g.isRogue()) && super.canAttack(target);
        }
        if (target instanceof GolemEntity g && g.isRogue()) {
            return !isPeaceful();
        }
        if (isPeaceful()) {
            return false; // never fights, even when hit
        }
        if (target instanceof Player p) {
            if (p.getUUID().equals(getOwnerUuid()) || p.isCreative() || p.isSpectator()) {
                return false;
            }
            com.xtrip.golemgarage.Config.PlayerDamage mode = com.xtrip.golemgarage.Config.get(
                    com.xtrip.golemgarage.Config.PLAYER_DAMAGE::get, com.xtrip.golemgarage.Config.PlayerDamage.PVP);
            return switch (mode) {
                case NEVER -> false;
                case PVP -> getServer() != null && getServer().isPvpAllowed() && super.canAttack(target);
                case ALWAYS -> super.canAttack(target);
            };
        }
        if (target instanceof GolemEntity other && java.util.Objects.equals(other.getOwnerUuid(), getOwnerUuid())) {
            return false;
        }
        return super.canAttack(target);
    }

    private void enderCatchUp() {
        Player owner = getOwner();
        if (owner == null || distanceToSqr(owner) < 24 * 24) {
            return;
        }
        GolemRule active = activeRule();
        if (active != null && active.action() != GolemRule.Action.FOLLOW_OWNER) {
            return;
        }
        for (int i = 0; i < 10; i++) {
            double x = owner.getX() + random.nextInt(5) - 2;
            double z = owner.getZ() + random.nextInt(5) - 2;
            BlockPos p = BlockPos.containing(x, owner.getY(), z);
            if (level().getBlockState(p.below()).isSolid() && level().noCollision(this, getBoundingBox().move(
                    x - getX(), owner.getY() - getY(), z - getZ()))) {
                if (level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.PORTAL, getX(), getY() + 1, getZ(), 30, 0.5, 1, 0.5, 0.2);
                }
                teleportTo(x, owner.getY(), z);
                playSound(SoundEvents.ENDERMAN_TELEPORT, 1f, 1f);
                getNavigation().stop();
                return;
            }
        }
    }

    private void spotHostiles() {
        for (Mob m : level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(stats.vision), GolemEntity::isHostile)) {
            m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0, false, false));
        }
    }

    // =================================================================== client effects
    private void clientEffects() {
        if (random.nextInt(4) != 0) {
            return;
        }
        float yaw = yBodyRot * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw);
        double fz = Mth.cos(yaw);
        if (hasFlag(FLAG_SMELTING) && random.nextInt(2) == 0) {
            // Chimney sits on the back right of the torso.
            double cx = getX() - fx * 0.15 + fz * 0.35;
            double cz = getZ() - fz * 0.15 - fx * 0.35;
            level().addParticle(ParticleTypes.SMOKE, cx, getY() + 2.45, cz, 0, 0.05, 0);
        }
        if (stats.rechargeType == ShapeAbility.RECHARGE_SOUL && random.nextInt(6) == 0) {
            level().addParticle(ParticleTypes.SOUL_FIRE_FLAME, getX() - fx * 0.45, getY() + 1.6, getZ() - fz * 0.45, 0, 0.02, 0);
        }
        if (stats.rechargeType == ShapeAbility.RECHARGE_STORM && random.nextInt(8) == 0) {
            level().addParticle(ParticleTypes.ELECTRIC_SPARK, getX() - fx * 0.4, getY() + 2.9, getZ() - fz * 0.4, 0, 0, 0);
        }
        for (Map.Entry<PartSlot, PartInstance> e : parts.entrySet()) {
            if (e.getValue().isBroken() && random.nextInt(5) == 0) {
                double h = switch (e.getKey()) {
                    case HEAD -> 2.4;
                    case TORSO, CORE -> 1.7;
                    case ARMS -> 1.2;
                    case LEGS -> 0.5;
                };
                ParticleOptions p = random.nextBoolean() ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.SMOKE;
                level().addParticle(p, getX() + (random.nextDouble() - 0.5) * 1.2, getY() + h,
                        getZ() + (random.nextDouble() - 0.5) * 1.2, 0, 0.03, 0);
            }
        }
    }

    // =================================================================== status and log
    public void setStatus(String status) {
        if (status.equals(this.entityData.get(DATA_STATUS))) {
            return;
        }
        this.entityData.set(DATA_STATUS, status);
        // Only log a new kind of activity, so "Charging 41%" -> "Charging 42%" doesn't flood the log.
        String key = status.replaceAll("[0-9]+", "#");
        if (!key.equals(lastLogKey)) {
            lastLogKey = key;
            log(status);
        }
    }

    private String lastLogKey = "";

    /** Prints a line only in debug runs; never shown in game. */
    public void debug(String entry) {
        if (DEBUG && !level().isClientSide) {
            com.xtrip.golemgarage.GolemGarage.LOGGER.info("[golem {} at {}] {}",
                    hasCustomName() && getCustomName() != null ? getCustomName().getString() : getId(),
                    blockPosition().toShortString(), entry);
        }
    }

    public String readSyncedStatus() {
        return this.entityData.get(DATA_STATUS);
    }

    /** Set -Dgolemgarage.debug=true to print every golem's activity to the log (used by the behavior tests). */
    public static final boolean DEBUG = Boolean.getBoolean("golemgarage.debug");

    private void log(String entry) {
        if (entry.isEmpty()) {
            return;
        }
        if (DEBUG && !level().isClientSide) {
            com.xtrip.golemgarage.GolemGarage.LOGGER.info("[golem {} at {}] {}",
                    hasCustomName() && getCustomName() != null ? getCustomName().getString() : getId(),
                    blockPosition().toShortString(), entry);
        }
        log.add(entry);
        while (log.size() > LOG_SIZE) {
            log.remove(0);
        }
        ListTag list = new ListTag();
        for (String s : log) {
            list.add(StringTag.valueOf(s));
        }
        CompoundTag t = new CompoundTag();
        t.put("L", list);
        this.entityData.set(DATA_LOG, t);
    }

    public List<String> readSyncedLog() {
        ListTag list = this.entityData.get(DATA_LOG).getList("L", Tag.TAG_STRING);
        List<String> out = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            out.add(list.getString(i));
        }
        return out;
    }

    public void setActiveRule(int index) {
        if (this.entityData.get(DATA_ACTIVE_RULE) != index) {
            this.entityData.set(DATA_ACTIVE_RULE, index);
        }
    }

    public int readActiveRule() {
        return this.entityData.get(DATA_ACTIVE_RULE);
    }

    @Nullable
    private GolemRule activeRule() {
        int i = readActiveRule();
        return i >= 0 && i < workRules().size() ? workRules().get(i) : null;
    }

    public int readSyncedPower() {
        return this.entityData.get(DATA_POWER);
    }

    public int readSyncedCapacity() {
        return this.entityData.get(DATA_PARTS).getInt("Cap");
    }

    public int readUsedSlots() {
        return this.entityData.get(DATA_USED);
    }

    // =================================================================== flags
    public boolean hasFlag(int flag) {
        return (this.entityData.get(DATA_FLAGS) & flag) != 0;
    }

    private void setFlag(int flag, boolean on) {
        byte b = this.entityData.get(DATA_FLAGS);
        byte nb = (byte) (on ? b | flag : b & ~flag);
        if (nb != b) {
            this.entityData.set(DATA_FLAGS, nb);
        }
    }

    public boolean hasVines() {
        return hasFlag(FLAG_VINES);
    }

    /** Keeps the redstone signal on for a moment; Signal Plates under the golem output it. */
    public void emitSignal() {
        emitTicks = 20;
        setFlag(FLAG_EMITTING, true);
    }

    public boolean isEmittingSignal() {
        return hasFlag(FLAG_EMITTING);
    }

    // =================================================================== inventory
    public SimpleContainer getInventory() {
        return inventory;
    }

    public int getCarrySlots() {
        return stats.carry;
    }

    public int readCarrySlots() {
        return stats.carry;
    }

    public boolean isInventoryFull() {
        int used = 0;
        for (int i = 0; i < INVENTORY_SIZE; i++) {
            if (!inventory.getItem(i).isEmpty()) {
                used++;
            }
        }
        return used >= stats.carry;
    }

    public boolean isInventoryEmpty() {
        return inventory.isEmpty();
    }

    /** Adds a stack within the golem's carry limit. Returns what did not fit. */
    public ItemStack store(ItemStack stack) {
        ItemStack left = stack.copy();
        for (int i = 0; i < INVENTORY_SIZE && !left.isEmpty(); i++) {
            ItemStack cur = inventory.getItem(i);
            if (!cur.isEmpty() && ItemStack.isSameItemSameComponents(cur, left)) {
                int move = Math.min(cur.getMaxStackSize() - cur.getCount(), left.getCount());
                cur.grow(move);
                left.shrink(move);
            }
        }
        for (int i = 0; i < INVENTORY_SIZE && !left.isEmpty(); i++) {
            if (inventory.getItem(i).isEmpty()) {
                if (isInventoryFull()) {
                    break;
                }
                inventory.setItem(i, left.copy());
                left.setCount(0);
            }
        }
        inventory.setChanged();
        return left;
    }

    private boolean consume(java.util.function.Predicate<ItemStack> test) {
        for (int i = 0; i < INVENTORY_SIZE; i++) {
            ItemStack s = inventory.getItem(i);
            if (!s.isEmpty() && test.test(s)) {
                s.shrink(1);
                return true;
            }
        }
        return false;
    }

    /** Uses one Repair Kit from the golem's own inventory. */
    public boolean consumeRepairKit() {
        return consume(s -> s.is(ModItems.REPAIR_KIT.get()));
    }

    // =================================================================== links
    @Nullable
    public BlockPos getLink(GolemLinkerItem.Mode mode) {
        if (crewRules != null) {
            BlockPos p = crewLinks.get(mode);
            if (p != null) {
                return p;
            }
        }
        return links.get(mode);
    }

    public void setLink(GolemLinkerItem.Mode mode, @Nullable BlockPos pos) {
        if (pos == null) {
            links.remove(mode);
        } else {
            links.put(mode, pos.immutable());
        }
        syncLinks();
        planJob();
    }

    private void syncLinks() {
        CompoundTag t = new CompoundTag();
        links.forEach((m, p) -> t.putLong(m.name(), p.asLong()));
        this.entityData.set(DATA_LINKS, t);
    }

    @Nullable
    public BlockPos readSyncedLink(GolemLinkerItem.Mode mode) {
        CompoundTag t = this.entityData.get(DATA_LINKS);
        return t.contains(mode.name()) ? BlockPos.of(t.getLong(mode.name())) : null;
    }

    // =================================================================== crews
    /** Orders from a Crew Board, followed instead of its own rules until the board lets it go. */
    @Nullable
    private List<GolemRule> crewRules;
    private final Map<GolemLinkerItem.Mode, BlockPos> crewLinks = new EnumMap<>(GolemLinkerItem.Mode.class);
    @Nullable
    private com.xtrip.golemgarage.crew.CrewBoardBlockEntity.Role crewRole;
    private int crewUntil;

    public void joinCrew(com.xtrip.golemgarage.crew.CrewBoardBlockEntity.Role role, List<GolemRule> orders, Map<GolemLinkerItem.Mode, BlockPos> links) {
        crewUntil = tickCount + 300;
        if (role == crewRole && orders.equals(crewRules) && links.equals(crewLinks)) {
            return;
        }
        crewRole = role;
        crewRules = orders;
        crewLinks.clear();
        crewLinks.putAll(links);
        entityData.set(DATA_JOB, entityData.get(DATA_JOB) | CREW_BIT);
        rulesVersion++;
    }

    public void leaveCrew() {
        if (crewRules != null) {
            crewRules = null;
            crewRole = null;
            crewLinks.clear();
            entityData.set(DATA_JOB, entityData.get(DATA_JOB) & ~CREW_BIT);
            rulesVersion++;
        }
    }

    @Nullable
    public com.xtrip.golemgarage.crew.CrewBoardBlockEntity.Role crewRole() {
        return crewRole;
    }

    /** The rules it's working by: its crew's, its job's, or the ones written by hand. */
    public List<GolemRule> workRules() {
        return crewRules != null ? crewRules : onJob() && !ownRules() ? jobRules : rules;
    }

    // =================================================================== rules
    public List<GolemRule> getRules() {
        return rules;
    }

    public int getRulesVersion() {
        return rulesVersion;
    }

    /** Rules written by hand (or from a card or blueprint). It works by them from now on. */
    public void setRules(List<GolemRule> newRules) {
        keepRules(newRules);
        setJobOrder(jobOrder().with(com.xtrip.golemgarage.golem.GolemJob.CUSTOM));
    }

    /** Stores rules without switching to them. */
    public void keepRules(List<GolemRule> newRules) {
        this.rules = new ArrayList<>(newRules.subList(0, Math.min(GolemRule.MAX_RULES, newRules.size())));
        this.entityData.set(DATA_RULES, GolemRule.toTag(this.rules));
        this.rulesVersion++;
    }

    public List<GolemRule> readSyncedRules() {
        return GolemRule.fromTag(this.entityData.get(DATA_RULES));
    }

    // =================================================================== owner
    @Nullable
    public Player getOwner() {
        return ownerUuid == null ? null : level().getPlayerByUUID(ownerUuid);
    }

    /** Rogue golems are wasteland raiders: no owner, hostile to players, golems and cubs. */
    public boolean isRogue() {
        return level().isClientSide ? hasFlag(FLAG_ROGUE) : getTags().contains("golemgarage_rogue");
    }

    public UUID getOwnerUuid() {
        return level().isClientSide ? this.entityData.get(DATA_OWNER).orElse(null) : ownerUuid;
    }

    /** Who it belongs to, for people to read. Empty if nobody, or if they haven't been seen since it learned to say. */
    public String ownerName() {
        return entityData.get(DATA_OWNER_NAME);
    }

    private void learnOwnerName() {
        String n = com.xtrip.golemgarage.golem.Trust.nameOf(level(), ownerUuid);
        if (n != null && !n.equals(ownerName())) {
            entityData.set(DATA_OWNER_NAME, n);
        }
    }

    public void setOwnerUuid(UUID uuid) {
        if (!java.util.Objects.equals(uuid, ownerUuid)) {
            entityData.set(DATA_OWNER_NAME, "");
        }
        this.ownerUuid = uuid;
        this.entityData.set(DATA_OWNER, java.util.Optional.ofNullable(uuid));
    }

    /**
     * Whether this player may change the golem: its owner, anyone if it has no owner or the server
     * lets others edit, and operators.
     */
    public boolean canEdit(Player player) {
        UUID owner = getOwnerUuid();
        return owner == null || owner.equals(player.getUUID()) || player.hasPermissions(2)
                || com.xtrip.golemgarage.Config.OTHERS_CAN_EDIT.get()
                || !level().isClientSide && com.xtrip.golemgarage.golem.Trust.trusts(player, owner);
    }

    public boolean isBroken() {
        return broken;
    }

    // =================================================================== combat
    @Override
    public boolean fireImmune() {
        return stats.fireproof || super.fireImmune();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || broken) {
            return super.hurt(source, amount);
        }
        if (!source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if (derelict() > 0 || isForeman() && isNoAi()) {
                return false;
            }
            if (isForeman()) {
                amount = com.xtrip.golemgarage.story.Foreman.soften(this, amount);
            }
        }
        if (getPersonality() == Personality.GRUMPY && !isRogue()) {
            amount *= 0.9f;
        }
        if (!isRogue() && fightingAs() == com.xtrip.golemgarage.golem.GolemJob.FOLLOW) {
            amount *= 1f - 0.04f * skill(com.xtrip.golemgarage.golem.GolemJob.FOLLOW);
        }
        if (isInvulnerableTo(source) || (fireImmune() && source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE))) {
            return false;
        }
        if (hasFlag(FLAG_BREAKING)) {
            return false;
        }
        if (stats.shield && !hasFlag(FLAG_BREAKING)) {
            if (source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile && random.nextInt(4) != 0) {
                playSound(SoundEvents.SHIELD_BLOCK, 0.8f, 0.9f + random.nextFloat() * 0.2f);
                return false;
            }
            amount *= 0.66f;
        }
        // Sometimes the arms come up in time to take the worst of a blow from in front.
        if (amount > 1 && source.getDirectEntity() instanceof LivingEntity foe && foe == source.getEntity() && attackAnimationTick == 0
                && !(isForeman() || derelict() > 0) && facing(foe) && random.nextFloat() < armStyle().block) {
            amount *= 0.35f;
            level().broadcastEntityEvent(this, EVENT_BLOCK);
            playSound(SoundEvents.SHIELD_BLOCK, 0.7f, 0.7f + random.nextFloat() * 0.2f);
        }
        if (isRogue()) {
            float was = getHealth() / getMaxHealth();
            boolean hit = super.hurt(source, amount);
            loseParts(was, source);
            if (titanBar != null) {
                titanBar.setProgress(getHealth() / getMaxHealth());
            }
            return hit;
        }
        boolean hit = super.hurt(source, amount);
        if (hit && amount > 0) {
            wearRandomPart(1);
            Entity attacker = source.getEntity();
            com.xtrip.golemgarage.rival.Rivals.struck(this, attacker instanceof Player pl ? pl
                    : attacker instanceof GolemEntity ag ? ag.getOwner() : null);
            if (getHealth() > 1.01f && getHealth() < getMaxHealth() * 0.2f && !(attacker instanceof GolemEntity g
                    && com.xtrip.golemgarage.world.Arena.opponents(this, g))) {
                memory.closeCall(this, attacker);
            }
            if (stats.thorns > 0 && attacker instanceof LivingEntity living && source.getDirectEntity() == attacker
                    && attacker != this) {
                living.hurt(damageSources().thorns(this), amount * stats.thorns);
            }
        }
        return hit;
    }

    private boolean facing(Entity foe) {
        Vec3 to = foe.position().subtract(position()).multiply(1, 0, 1).normalize();
        return to.dot(Vec3.directionFromRotation(0, yBodyRot)) > 0.3;
    }

    /** Raiders come apart as they lose: at half health the arms or head fly off for real, bosses only shed plates. */
    private void loseParts(float was, DamageSource source) {
        float now = getHealth() / getMaxHealth();
        Vec3 dir = source.getSourcePosition() == null ? Vec3.ZERO : position().subtract(source.getSourcePosition()).multiply(1, 0, 1).normalize();
        if (isBoss()) {
            if ((int) (was * 6) > (int) (now * 6) && !parts.isEmpty()) {
                List<PartInstance> all = new ArrayList<>(parts.values());
                com.xtrip.golemgarage.combat.PartDebris.fling(this, all.get(random.nextInt(all.size())), dir);
            }
            return;
        }
        if (isAlive() && was > 0.5f && now <= 0.5f && !getPersistentData().getBoolean("GGLost")) {
            getPersistentData().putBoolean("GGLost", true);
            PartSlot slot = random.nextInt(3) == 0 ? PartSlot.HEAD : PartSlot.ARMS;
            PartInstance p = getPart(slot);
            if (p != null) {
                float hp = getHealth();
                com.xtrip.golemgarage.combat.PartDebris.fling(this, p, dir);
                removePart(slot);
                setHealth(Math.min(hp, getMaxHealth()));
            }
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        attackAnimationTick = 10;
        level().broadcastEntityEvent(this, (byte) 4);
        float dmg = (float) getAttributeValue(Attributes.ATTACK_DAMAGE);
        if (stats.smite && target.getType().is(EntityTypeTags.UNDEAD)) {
            dmg *= 1.5f;
        }
        dmg *= (0.8f + random.nextFloat() * 0.4f) * strikeBonus;
        if (!isRogue()) {
            dmg *= memory.courage(this);
            dmg *= 1f + (fightingAs() == com.xtrip.golemgarage.golem.GolemJob.FOLLOW ? 0.05f : 0.06f) * skill(fightingAs());
        }
        DamageSource src = damageSources().mobAttack(this);
        boolean hit = target.hurt(src, dmg);
        if (hit) {
            double kb = getAttributeValue(Attributes.ATTACK_KNOCKBACK);
            boolean spar = target instanceof GolemEntity g && com.xtrip.golemgarage.world.Arena.opponents(this, g);
            if (spar) {
                ((LivingEntity) target).knockback(0.15, Mth.sin(getYRot() * Mth.DEG_TO_RAD), -Mth.cos(getYRot() * Mth.DEG_TO_RAD));
            } else if (target instanceof LivingEntity living) {
                living.knockback(0.4 + kb * 0.5, Mth.sin(getYRot() * Mth.DEG_TO_RAD), -Mth.cos(getYRot() * Mth.DEG_TO_RAD));
                if (kb > 0) {
                    target.setDeltaMovement(target.getDeltaMovement().add(0, 0.25 + 0.1 * kb, 0));
                }
            }
            if (stats.sweep) {
                for (Mob m : level().getEntitiesOfClass(Mob.class, target.getBoundingBox().inflate(2.5), GolemEntity::isHostile)) {
                    if (m != target && m.isAlive()) {
                        m.hurt(src, dmg * 0.5f);
                        m.knockback(0.4, Mth.sin(getYRot() * Mth.DEG_TO_RAD), -Mth.cos(getYRot() * Mth.DEG_TO_RAD));
                    }
                }
                if (level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY(0.5), target.getZ(), 1, 0, 0, 0, 0);
                }
            }
            wearPart(PartSlot.ARMS, 1);
            drainPower(1);
        }
        crowdSound(com.xtrip.golemgarage.ModSounds.GOLEM_ATTACK.get(), com.xtrip.golemgarage.golem.SoundCrowd.Kind.FIGHT, 0.7f, 0.9f + random.nextFloat() * 0.2f);
        return hit;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == 4) {
            attackAnimationTick = 10;
            windupLength = 0;
            strikes++;
        } else if (id == EVENT_WINDUP || id == EVENT_FINISHER) {
            finisherShown = id == EVENT_FINISHER;
            windupTicks = 0;
            windupLength = armStyle().windup + (finisherShown ? 6 : 0);
            attackAnimationTick = 0;
        } else if (id == EVENT_BLOCK) {
            blockTicks = 10;
            for (int i = 0; i < 8; i++) {
                level().addParticle(ParticleTypes.ELECTRIC_SPARK, getX() - Mth.sin(yBodyRot * Mth.DEG_TO_RAD) * 0.9 + (random.nextDouble() - 0.5) * 0.6,
                        getY(0.65) + (random.nextDouble() - 0.5) * 0.6, getZ() + Mth.cos(yBodyRot * Mth.DEG_TO_RAD) * 0.9 + (random.nextDouble() - 0.5) * 0.6,
                        (random.nextDouble() - 0.5) * 0.4, 0.15, (random.nextDouble() - 0.5) * 0.4);
            }
        } else if (id == EVENT_WORK) {
            workAnimationTick = 12;
        } else {
            super.handleEntityEvent(id);
        }
    }

    public com.xtrip.golemgarage.golem.GolemMemory memory() {
        return memory;
    }

    public com.xtrip.golemgarage.combat.ArmStyle armStyle() {
        return com.xtrip.golemgarage.combat.ArmStyle.of(this);
    }

    /** Starts drawing back for a blow; returns how many ticks until it lands. */
    public int beginWindup(boolean finisher) {
        level().broadcastEntityEvent(this, finisher ? EVENT_FINISHER : EVENT_WINDUP);
        int n = armStyle().windup + (finisher ? 6 : 0) + (isBoss() ? 4 : 0);
        if (finisher) {
            playSound(SoundEvents.IRON_GOLEM_REPAIR, 0.7f, 0.6f);
        }
        return n;
    }

    /** The target stepped away in time. */
    public void swingAtAir() {
        attackAnimationTick = 10;
        level().broadcastEntityEvent(this, (byte) 4);
        crowdSound(SoundEvents.PLAYER_ATTACK_NODAMAGE, com.xtrip.golemgarage.golem.SoundCrowd.Kind.FIGHT, 0.7f, 0.6f);
    }

    /** Client: 0 to 1 through the current wind-up, 0 when there's none. */
    public float windup(float partial) {
        return windupLength <= 0 ? 0f : Math.min(1f, (windupTicks + partial) / windupLength);
    }

    public boolean finisherShown() {
        return finisherShown;
    }

    /** Client: 1 fading to 0 while it holds a block. */
    public float blocking(float partial) {
        return blockTicks <= 0 ? 0f : Math.min(1f, (blockTicks - partial) / 5f);
    }

    /** Client: a stand-in for something bigger shows this moment of a blow (10 to 0). */
    public void showSwing(int ticks) {
        attackAnimationTick = ticks;
    }

    /** Client: blows struck so far, so fists can alternate. */
    public int strikes() {
        return strikes;
    }

    public int getAttackAnimationTick() {
        return attackAnimationTick;
    }

    public int getWorkAnimationTick() {
        return workAnimationTick;
    }

    /** 0..1 while the golem slumps before breaking down (client side). */
    public float breakdownProgress(float partialTick) {
        return derelict() > 0 ? 0.35f : hasFlag(FLAG_BREAKING) ? Math.min(1f, (clientBreakingTicks + partialTick) / 12f) : 0f;
    }

    public boolean isBreakingDown() {
        return hasFlag(FLAG_BREAKING);
    }

    /** Dye color id of the trim paint, or -1 for none. */
    public int getPaint() {
        return entityData.get(DATA_PAINT);
    }

    public void setPaint(int dye) {
        entityData.set(DATA_PAINT, dye);
    }

    /** Starts the breakdown: sparks and a slump, then {@link #breakDown()} turns it into an item. */
    private void startBreakdown() {
        if (hasFlag(FLAG_BREAKING) || broken) {
            return;
        }
        setFlag(FLAG_BREAKING, true);
        breakingTicks = BREAKDOWN_TICKS;
        setHealth(1f);
        getNavigation().stop();
        setTarget(null);
        playSound(com.xtrip.golemgarage.ModSounds.GOLEM_BREAKDOWN.get(), 1f, 1f);
        if (!isRogue()) {
            com.xtrip.golemgarage.Hints.show(getOwner(), "breakdown");
        }
    }

    private void tickBreakdown() {
        getNavigation().stop();
        setTarget(null);
        setDeltaMovement(getDeltaMovement().multiply(0, 1, 0));
        if (level() instanceof ServerLevel sl && breakingTicks % 4 == 0) {
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.6, getZ(), 6, 0.5, 0.6, 0.5, 0.15);
            sl.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 1.4, getZ(), 3, 0.4, 0.4, 0.4, 0.01);
        }
        if (--breakingTicks <= 0) {
            setFlag(FLAG_BREAKING, false);
            breakDown();
        }
    }

    // =================================================================== movement
    @Override
    public boolean causeFallDamage(float distance, float mult, DamageSource source) {
        return !stats.noFallDamage && super.causeFallDamage(distance, mult, source);
    }

    @Override
    public boolean canStandOnFluid(FluidState fluid) {
        return stats.waterWalk && (fluid.is(FluidTags.WATER) || (fireImmune() && fluid.is(FluidTags.LAVA)));
    }

    @Override
    public boolean onClimbable() {
        return stats.climb && hasFlag(FLAG_CLIMBING);
    }

    @Override
    public void jumpFromGround() {
        if (!stats.noJump) {
            super.jumpFromGround();
        }
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return com.xtrip.golemgarage.ModSounds.GOLEM_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.IRON_GOLEM_DEATH;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        // Nobody home: a dead golem only ticks and hums. Otherwise it talks in its own voice.
        return derelict() > 0 || isRogue() ? com.xtrip.golemgarage.ModSounds.GOLEM_AMBIENT.get() : com.xtrip.golemgarage.ModSounds.voice(getPersonality());
    }

    @Override
    public int getAmbientSoundInterval() {
        return 900;
    }

    @Override
    protected float getSoundVolume() {
        return 0.45f;
    }

    /** Ambient beeps share a budget with nearby golems, so a crowd doesn't chatter. */
    @Override
    public void playAmbientSound() {
        crowdSound(getAmbientSound(), com.xtrip.golemgarage.golem.SoundCrowd.Kind.AMBIENT, getSoundVolume(), getVoicePitch());
    }

    @Override
    protected void playHurtSound(DamageSource source) {
        crowdSound(getHurtSound(source), com.xtrip.golemgarage.golem.SoundCrowd.Kind.FIGHT, getSoundVolume(), getVoicePitch());
    }

    /** Plays a sound quieter (or not at all) when many golems nearby just made the same kind of sound. */
    private void crowdSound(@Nullable SoundEvent sound, com.xtrip.golemgarage.golem.SoundCrowd.Kind kind, float volume, float pitch) {
        if (sound == null || isSilent()) {
            return;
        }
        float f = com.xtrip.golemgarage.golem.SoundCrowd.factor(this, kind);
        if (f > 0f) {
            playSound(sound, volume * f, pitch);
        }
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        PartInstance legs = parts.get(PartSlot.LEGS);
        if (legs != null && legs.shape().has(ShapeAbility.NO_JUMP)) {
            crowdSound(com.xtrip.golemgarage.ModSounds.GOLEM_STEP_WHEELS.get(), com.xtrip.golemgarage.golem.SoundCrowd.Kind.STEP, 0.35f, 0.9f + random.nextFloat() * 0.2f);
            return;
        }
        if (legs != null && legs.shape().has(ShapeAbility.TREADS)) {
            crowdSound(com.xtrip.golemgarage.ModSounds.GOLEM_STEP_TREADS.get(), com.xtrip.golemgarage.golem.SoundCrowd.Kind.STEP, 0.4f, 1f);
        } else {
            crowdSound(com.xtrip.golemgarage.ModSounds.GOLEM_STEP.get(), com.xtrip.golemgarage.golem.SoundCrowd.Kind.STEP, 0.45f, legs != null && legs.shape().has(ShapeAbility.CLIMB) ? 1.3f : 0.95f + random.nextFloat() * 0.1f);
        }
    }

    // =================================================================== breakdown
    /** Turns the golem into a Broken Golem item and sends it to the owner. */
    public void breakDown() {
        if (broken || level().isClientSide) {
            return;
        }
        if (com.xtrip.golemgarage.rival.Rivals.isVisitor(this)) {
            // A rival's golem goes back to its own garage, not into your pocket.
            playSound(SoundEvents.IRON_GOLEM_DEATH, 1f, 0.8f);
            discard();
            return;
        }
        broken = true;
        memory.count("breakdowns", this);
        log(com.xtrip.golemgarage.golem.GolemText.of("log.broke_down"));
        for (PartInstance p : parts.values()) {
            p.wear(Math.max(1, p.maxDurability() * 15 / 100));
        }
        ItemStack stack = GolemItem.createStack(this, true);
        Player owner = getOwner();
        com.xtrip.golemgarage.advancement.ModTriggers.award(owner, "breakdown");
        if (owner != null && owner.getInventory().add(stack)) {
            owner.displayClientMessage(Component.translatable("golemgarage.msg.broke_down")
                    .withStyle(ChatFormatting.RED), false);
        } else {
            spawnAtLocation(stack);
        }
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 1.2, getZ(), 2, 0.4, 0.4, 0.4, 0);
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1.2, getZ(), 20, 0.5, 0.8, 0.5, 0.02);
        }
        playSound(SoundEvents.IRON_GOLEM_DEATH, 1f, 0.8f);
        discard();
    }

    // =================================================================== interaction
    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (derelict() > 0) {
            if (hand == InteractionHand.MAIN_HAND) {
                com.xtrip.golemgarage.story.Story.tinker(this, player, held);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (level().isClientSide ? hasFlag(FLAG_VISITOR) && !isRogue() : com.xtrip.golemgarage.rival.Rivals.isVisitor(this) && !isRogue()) {
            if (hand == InteractionHand.MAIN_HAND && player instanceof net.minecraft.server.level.ServerPlayer sp) {
                if (getTags().contains(com.xtrip.golemgarage.rival.Rivals.BOSS)) {
                    com.xtrip.golemgarage.rival.Rivals.talk(sp, this);
                } else {
                    say(player, Component.translatable("golemgarage.rival.ask_boss", com.xtrip.golemgarage.rival.Rivals.crewOf(this).boss()), ChatFormatting.YELLOW);
                }
            }
            return InteractionResult.SUCCESS;
        }
        // A golem riding a rig covers most of it, so rig items (maps, spray paint, a water bucket) pass through to the rig.
        if (getVehicle() instanceof RigEntity rig && (held.is(net.minecraft.world.item.Items.MAP)
                || held.is(net.minecraft.world.item.Items.FILLED_MAP) || held.is(net.minecraft.world.item.Items.WATER_BUCKET)
                || held.getItem() instanceof com.xtrip.golemgarage.item.SprayCanItem)) {
            return rig.interact(player, hand);
        }
        if (level().isClientSide) {
            if (!player.isShiftKeyDown() && held.isEmpty() && canEdit(player)) {
                ClientHooks.openGolemScreen(this);
            }
            return InteractionResult.SUCCESS;
        }

        if (!canEdit(player) && !(player.isShiftKeyDown() && held.isEmpty())) {
            say(player, Component.translatable("golemgarage.msg.not_yours"), ChatFormatting.RED);
            return InteractionResult.SUCCESS;
        }
        if (held.getItem() instanceof GolemLinkerItem) {
            GolemLinkerItem.applyTo(this, held, player);
            return InteractionResult.SUCCESS;
        }
        if (player.isShiftKeyDown() && held.isEmpty()) {
            tryPickUp(player);
            return InteractionResult.SUCCESS;
        }
        if (held.getItem() instanceof com.xtrip.golemgarage.item.ModuleItem mi) {
            installModule(player, held, mi.module());
            return InteractionResult.SUCCESS;
        }
        if (held.getItem() instanceof BlueprintItem) {
            useBlueprint(player, held);
            return InteractionResult.SUCCESS;
        }
        if (held.getItem() instanceof com.xtrip.golemgarage.item.RuleCardItem) {
            com.xtrip.golemgarage.item.RuleCardItem.useOn(this, player, hand);
            return InteractionResult.SUCCESS;
        }
        if (chargePercent(held) > 0) {
            chargeByHand(player, held);
            return InteractionResult.SUCCESS;
        }
        if (held.is(ModItems.REPAIR_KIT.get())) {
            useRepairKit();
            consumeHeld(player, held);
            say(player, Component.translatable("golemgarage.msg.kit"), ChatFormatting.GREEN);
            return InteractionResult.SUCCESS;
        }
        if (held.getItem() instanceof net.minecraft.world.item.DyeItem dye) {
            if (getPaint() != dye.getDyeColor().getId()) {
                setPaint(dye.getDyeColor().getId());
                consumeHeld(player, held);
                com.xtrip.golemgarage.advancement.ModTriggers.award(player, "paint");
                playSound(SoundEvents.DYE_USE, 1f, 1f);
            }
            return InteractionResult.SUCCESS;
        }
        if (held.getItem() instanceof com.xtrip.golemgarage.item.SprayCanItem can) {
            if (!getFinish().equals(can.finish())) {
                entityData.set(DATA_FINISH, can.finish());
                held.hurtAndBreak(1, player, net.minecraft.world.entity.LivingEntity.getSlotForHand(player.getUsedItemHand()));
                com.xtrip.golemgarage.advancement.ModTriggers.award(player, "spray");
                playSound(SoundEvents.FIRE_EXTINGUISH, 0.5f, 1.8f);
                if (level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 1.4, getZ(), 12, 0.6, 0.8, 0.6, 0.02);
                }
            }
            return InteractionResult.SUCCESS;
        }
        if (held.is(Items.WATER_BUCKET) && (getPaint() >= 0 || !getFinish().isEmpty())) {
            setPaint(-1);
            entityData.set(DATA_FINISH, "");
            playSound(SoundEvents.BUCKET_EMPTY, 0.8f, 1.3f);
            return InteractionResult.SUCCESS;
        }
        if (held.is(Items.HONEYCOMB)) {
            boolean any = false;
            for (PartInstance p : parts.values()) {
                any |= p.wax();
            }
            if (any) {
                consumeHeld(player, held);
                refresh();
                playSound(SoundEvents.HONEYCOMB_WAX_ON, 1f, 1f);
                burst(ParticleTypes.WAX_ON);
                return InteractionResult.SUCCESS;
            }
            say(player, Component.translatable("golemgarage.msg.no_wax"), ChatFormatting.GRAY);
            return InteractionResult.SUCCESS;
        }
        if (held.is(ItemTags.AXES)) {
            PartInstance most = parts.values().stream()
                    .filter(p -> p.waxed() || p.oxidation() > 0)
                    .max((a, b) -> Integer.compare(a.oxidation() + (a.waxed() ? 10 : 0), b.oxidation() + (b.waxed() ? 10 : 0)))
                    .orElse(null);
            if (most != null) {
                boolean wasWaxed = most.waxed();
                most.scrape();
                refresh();
                held.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
                playSound(wasWaxed ? SoundEvents.AXE_WAX_OFF : SoundEvents.AXE_SCRAPE, 1f, 1f);
                burst(wasWaxed ? ParticleTypes.WAX_OFF : ParticleTypes.SCRAPE);
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        }
        if (held.is(Items.VINE) && !hasVines()) {
            setFlag(FLAG_VINES, true);
            consumeHeld(player, held);
            playSound(SoundEvents.VINE_PLACE, 1f, 1f);
            return InteractionResult.SUCCESS;
        }
        if (held.is(Items.SHEARS) && hasVines()) {
            setFlag(FLAG_VINES, false);
            spawnAtLocation(new ItemStack(Items.VINE));
            held.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
            playSound(SoundEvents.SHEEP_SHEAR, 1f, 1f);
            return InteractionResult.SUCCESS;
        }
        PartInstance part = PartInstance.fromStack(held);
        if (part != null && part.blockedReason() != null) {
            say(player, part.blockedReason(), ChatFormatting.RED);
            return InteractionResult.SUCCESS;
        }
        if (part != null) {
            PartInstance old = equipPart(part);
            consumeHeld(player, held);
            giveBack(player, old);
            playSound(com.xtrip.golemgarage.ModSounds.GOLEM_PART_FIT.get(), 0.9f, 1f);
            burst(ParticleTypes.CRIT);
            com.xtrip.golemgarage.advancement.ModTriggers.award(player, "fit_part");
            if (stats.matchedSet) {
                com.xtrip.golemgarage.advancement.ModTriggers.award(player, "matched_set");
            }
            if (part.material().tier() >= 5) {
                com.xtrip.golemgarage.advancement.ModTriggers.award(player, "endgame_part");
            }
            player.displayClientMessage(Component.translatable("golemgarage.msg.fitted", part.toStack().getHoverName()), true);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    private void burst(ParticleOptions particle) {
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(particle, getX(), getY() + 1.4, getZ(), 14, 0.6, 0.9, 0.6, 0.05);
        }
    }

    private static void consumeHeld(Player player, ItemStack held) {
        if (!player.getAbilities().instabuild) {
            held.shrink(1);
        }
    }

    private static void say(Player player, Component text, ChatFormatting color) {
        player.displayClientMessage(text.copy().withStyle(color), true);
    }

    private void giveBack(Player player, @Nullable PartInstance old) {
        if (old == null) {
            return;
        }
        ItemStack stack = old.toStack();
        if (!player.getInventory().add(stack)) {
            spawnAtLocation(stack);
        }
    }

    /** Removes a part and hands it to the player. Used by the status screen. */
    public void ejectPart(Player player, PartSlot slot) {
        PartInstance old = removePart(slot);
        giveBack(player, old);
        if (old != null) {
            playSound(com.xtrip.golemgarage.ModSounds.GOLEM_PART_FIT.get(), 0.8f, 0.8f);
        }
    }

    private void useBlueprint(Player player, ItemStack blueprint) {
        if (BlueprintItem.isEmpty(blueprint)) {
            if (parts.isEmpty()) {
                say(player, Component.translatable("golemgarage.msg.bp_empty"), ChatFormatting.RED);
                return;
            }
            BlueprintItem.write(blueprint, parts, rules, jobOrder());
            say(player, Component.translatable("golemgarage.msg.bp_saved", parts.size(), rules.size()), ChatFormatting.AQUA);
            return;
        }
        int fitted = 0;
        int missing = 0;
        for (PartSlot slot : PartSlot.values()) {
            BlueprintItem.Entry e = BlueprintItem.entry(blueprint, slot);
            if (e == null) {
                continue;
            }
            PartInstance cur = parts.get(slot);
            if (cur != null && cur.shape() == e.shape() && cur.materialId().equals(e.material())) {
                continue;
            }
            PartInstance found = takePart(player, e);
            if (found == null) {
                missing++;
                continue;
            }
            giveBack(player, equipPart(found));
            fitted++;
        }
        List<GolemRule> planRules = BlueprintItem.rules(blueprint);
        if (!planRules.isEmpty()) {
            keepRules(planRules);
            takeJob(BlueprintItem.order(blueprint));
        }
        say(player, Component.translatable("golemgarage.msg.bp_used", fitted, missing),
                missing > 0 ? ChatFormatting.GOLD : ChatFormatting.GREEN);
    }

    @Nullable
    private static PartInstance takePart(Player player, BlueprintItem.Entry e) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            PartInstance p = PartInstance.fromStack(s);
            if (p != null && p.shape() == e.shape() && p.materialId().equals(e.material()) && p.blockedReason() == null) {
                s.shrink(1);
                return p;
            }
        }
        return null;
    }

    /** Its job's work area around its spot, or the area from its two Linker corners (full height range of 6 blocks), or null if it has none. */
    @org.jetbrains.annotations.Nullable
    public net.minecraft.world.phys.AABB area() {
        if (onJob()) {
            BlockPos post = getLink(GolemLinkerItem.Mode.POST);
            if (post == null || !jobOrder().stationed()) {
                return null;
            }
            int r = jobOrder().reach();
            return new net.minecraft.world.phys.AABB(post.getX() - r, post.getY() - 4, post.getZ() - r,
                    post.getX() + r + 1, post.getY() + 6, post.getZ() + r + 1);
        }
        BlockPos a = getLink(GolemLinkerItem.Mode.AREA_1);
        BlockPos b = getLink(GolemLinkerItem.Mode.AREA_2);
        if (a == null || b == null) {
            return null;
        }
        return new net.minecraft.world.phys.AABB(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()) - 1,
                Math.min(a.getZ(), b.getZ()), Math.max(a.getX(), b.getX()) + 1, Math.max(a.getY(), b.getY()) + 4,
                Math.max(a.getZ(), b.getZ()) + 1);
    }

    /** True when there's no area, or the point is inside it. */
    public boolean inArea(Vec3 p) {
        net.minecraft.world.phys.AABB area = area();
        return area == null || area.contains(p);
    }

    /** The action of the rule it's running now, or null. */
    @org.jetbrains.annotations.Nullable
    public GolemRule.Action activeAction() {
        int i = entityData.get(DATA_ACTIVE_RULE);
        return i >= 0 && i < workRules().size() ? workRules().get(i).action() : null;
    }

    // =================================================================== modules
    public List<com.xtrip.golemgarage.golem.GolemModule> getModules() {
        return modules;
    }

    private net.minecraft.nbt.ListTag modulesTag() {
        net.minecraft.nbt.ListTag l = new net.minecraft.nbt.ListTag();
        for (var m : modules) {
            l.add(StringTag.valueOf(m.id));
        }
        return l;
    }

    private void readModules(CompoundTag tag) {
        modules.clear();
        String key = tag.contains("Modules") ? "Modules" : "Mods";
        for (net.minecraft.nbt.Tag t : tag.getList(key, net.minecraft.nbt.Tag.TAG_STRING)) {
            var m = com.xtrip.golemgarage.golem.GolemModule.byId(t.getAsString());
            if (m != null && modules.size() < com.xtrip.golemgarage.golem.GolemModule.SOCKETS) {
                modules.add(m);
            }
        }
    }

    /** Installs a module from the held item. */
    private boolean installModule(Player player, ItemStack held, com.xtrip.golemgarage.golem.GolemModule m) {
        if (m.isDisabled()) {
            say(player, Component.translatable("golemgarage.msg.module_off"), ChatFormatting.RED);
            return false;
        }
        if (modules.contains(m)) {
            say(player, Component.translatable("golemgarage.msg.module_dupe"), ChatFormatting.YELLOW);
            return false;
        }
        if (modules.size() >= com.xtrip.golemgarage.golem.GolemModule.SOCKETS) {
            say(player, Component.translatable("golemgarage.msg.module_full"), ChatFormatting.YELLOW);
            return false;
        }
        modules.add(m);
        consumeHeld(player, held);
        refresh();
        com.xtrip.golemgarage.advancement.ModTriggers.award(player, "module");
        if (modules.size() >= com.xtrip.golemgarage.golem.GolemModule.SOCKETS) {
            com.xtrip.golemgarage.advancement.ModTriggers.award(player, "two_modules");
        }
        playSound(com.xtrip.golemgarage.ModSounds.GOLEM_MODULE.get(), 1f, 1f);
        log(com.xtrip.golemgarage.golem.GolemText.of("log.module", com.xtrip.golemgarage.golem.GolemText.key("item.golemgarage." + m.itemId())));
        return true;
    }

    /** Takes a module out and gives its item back. */
    public void removeModule(Player player, int index) {
        if (index < 0 || index >= modules.size()) {
            return;
        }
        var m = modules.remove(index);
        refresh();
        ItemStack stack = new ItemStack(com.xtrip.golemgarage.item.ModItems.MODULES.get(m).get());
        if (!player.getInventory().add(stack)) {
            spawnAtLocation(stack);
        }
        playSound(SoundEvents.ARMOR_EQUIP_IRON.value(), 0.8f, 0.8f);
    }

    /** Magnet, regeneration and self-repair modules. */
    private void moduleTick() {
        if (stats.magnet && tickCount % 5 == 0 && !isInventoryFull()) {
            for (net.minecraft.world.entity.item.ItemEntity it : level().getEntitiesOfClass(
                    net.minecraft.world.entity.item.ItemEntity.class, getBoundingBox().inflate(6),
                    e -> e.isAlive() && !e.hasPickUpDelay())) {
                Vec3 to = position().add(0, 1, 0).subtract(it.position());
                if (to.lengthSqr() < 2.5) {
                    debug("Magnet pulled in " + it.getItem().getCount() + " " + it.getItem().getHoverName().getString());
                    ItemStack rest = store(it.getItem());
                    if (rest.isEmpty()) {
                        it.discard();
                    } else {
                        it.setItem(rest);
                    }
                } else {
                    it.setDeltaMovement(it.getDeltaMovement().scale(0.5).add(to.normalize().scale(0.25)));
                }
            }
        }
        if (stats.regen && tickCount % 80 == 0 && getHealth() < getMaxHealth()) {
            heal(1f);
            if (getHealth() >= getMaxHealth()) {
                debug("Regen module: back to full health");
            }
        }
        if (stats.selfRepair && tickCount % 600 == 0) {
            boolean any = false;
            for (PartInstance p : parts.values()) {
                if (p.damage() > 0) {
                    p.repair(2);
                    any = true;
                }
            }
            if (any) {
                refresh();
            }
        }
    }

    /** False (and tells the player) when they're at the server's golem limit. */
    public static boolean canPlaceAnother(net.minecraft.server.level.ServerLevel level, UUID owner, Player player) {
        return canPlaceAnother(level, owner, player, null);
    }

    /** Checks the per-player and per-chunk golem limits; {@code at} is where the new golem would go. */
    public static boolean canPlaceAnother(net.minecraft.server.level.ServerLevel level, UUID owner, Player player,
                                          @Nullable BlockPos at) {
        int perChunk = com.xtrip.golemgarage.Config.get(com.xtrip.golemgarage.Config.MAX_GOLEMS_PER_CHUNK::get, 0);
        if (perChunk > 0 && at != null) {
            net.minecraft.world.level.ChunkPos cp = new net.minecraft.world.level.ChunkPos(at);
            int here = level.getEntities(ModEntities.GOLEM.get(), new net.minecraft.world.phys.AABB(
                    cp.getMinBlockX(), level.getMinBuildHeight(), cp.getMinBlockZ(),
                    cp.getMaxBlockX() + 1, level.getMaxBuildHeight(), cp.getMaxBlockZ() + 1), g -> true).size();
            if (here >= perChunk) {
                if (player != null) {
                    player.displayClientMessage(Component.translatable("golemgarage.msg.chunk_limit", here, perChunk)
                            .withStyle(ChatFormatting.RED), true);
                }
                return false;
            }
        }
        int max = com.xtrip.golemgarage.Config.get(com.xtrip.golemgarage.Config.MAX_GOLEMS_PER_PLAYER::get, 0);
        if (max <= 0 || owner == null) {
            return true;
        }
        // Count every golem the server knows of, loaded or not.
        int count = com.xtrip.golemgarage.golem.GolemRegistry.get(level.getServer()).forOwner(owner).size();
        if (count >= max) {
            if (player != null) {
                player.displayClientMessage(Component.translatable("golemgarage.msg.limit", count, max).withStyle(ChatFormatting.RED), true);
            }
            return false;
        }
        return true;
    }

    /** Picks the golem up into the player's inventory, if it's theirs (or nobody's). */
    public void tryPickUp(Player player) {
        if (derelict() > 0 || isRogue() || com.xtrip.golemgarage.rival.Rivals.isVisitor(this)) {
            return;
        }
        if (getOwnerUuid() != null && !com.xtrip.golemgarage.golem.Trust.trusts(player, getOwnerUuid())
                && !com.xtrip.golemgarage.Config.OTHERS_CAN_PICK_UP.get()) {
            say(player, Component.translatable("golemgarage.msg.not_yours"), ChatFormatting.RED);
            return;
        }
        pickUp(player);
    }

    private void pickUp(Player player) {
        ItemStack stack = GolemItem.createStack(this, false);
        if (!player.getInventory().add(stack)) {
            spawnAtLocation(stack);
        }
        playSound(SoundEvents.ITEM_PICKUP, 1f, 0.8f);
        discard();
    }

    // =================================================================== save / load
    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        exportData(tag);
        if (lightPos != null) {
            tag.putLong("LightPos", lightPos.asLong());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        importData(tag);
        if (tag.contains("LightPos")) {
            lightPos = BlockPos.of(tag.getLong("LightPos"));
        }
    }

    /** Everything needed to rebuild this golem: used for saves, golem items and the Garage. */
    public void exportData(CompoundTag tag) {
        tag.put("Parts", GolemData.writeParts(parts));
        if (ownerUuid != null) {
            tag.putUUID("Owner", ownerUuid);
        }
        tag.putBoolean("Broken", broken);
        tag.put("Rules", GolemRule.toTag(rules).get("Rules"));
        tag.putInt("Power", power);
        tag.putFloat("HealthLeft", getHealth());
        tag.putBoolean("Vines", hasVines());
        tag.put("Modules", modulesTag());
        tag.putInt("Paint", getPaint());
        tag.putInt("Group", getGroup());
        jobOrder().write(tag);
        tag.putBoolean("OwnRules", ownRules());
        if (!ownerName().isEmpty()) {
            tag.putString("OwnerName", ownerName());
        }
        tag.putBoolean("Paused", paused);
        tag.putInt("Xp", getXp());
        tag.putIntArray("Skills", skillPoints());
        tag.putInt("SkillsOwed", owed);
        tag.putString("Finish", getFinish());
        tag.putInt("Personality", getPersonality().ordinal());
        if (derelict() > 0) {
            tag.putInt("Derelict", derelict());
        }
        tag.putInt("ArenaWins", getPersistentData().getInt("GGArenaWins"));
        tag.putInt("XpCombat", combatXp);
        if (!isRogue()) {
            tag.put("Memory", memory.save());
        }
        CompoundTag l = new CompoundTag();
        links.forEach((m, p) -> l.putLong(m.name(), p.asLong()));
        tag.put("Links", l);
        if (hasCustomName() && getCustomName() != null) {
            tag.putString("Name", getCustomName().getString());
        }
        NonNullList<ItemStack> items = NonNullList.withSize(INVENTORY_SIZE, ItemStack.EMPTY);
        for (int i = 0; i < INVENTORY_SIZE; i++) {
            items.set(i, inventory.getItem(i));
        }
        ContainerHelper.saveAllItems(tag, items, level().registryAccess());
    }

    public void importData(CompoundTag tag) {
        parts.clear();
        parts.putAll(GolemData.readParts(tag));
        if (tag.hasUUID("Owner")) {
            setOwnerUuid(tag.getUUID("Owner"));
        }
        broken = tag.getBoolean("Broken");
        List<GolemRule> loaded = GolemRule.fromTag(tag);
        keepRules(loaded.isEmpty() ? GolemRule.followerPreset() : loaded);
        links.clear();
        CompoundTag l = tag.getCompound("Links");
        for (GolemLinkerItem.Mode m : GolemLinkerItem.Mode.MARKS) {
            if (l.contains(m.name())) {
                links.put(m, BlockPos.of(l.getLong(m.name())));
            }
        }
        syncLinks();
        setFlag(FLAG_VINES, tag.getBoolean("Vines"));
        setPaint(tag.contains("Paint") ? tag.getInt("Paint") : -1);
        setGroup(tag.getInt("Group"));
        entityData.set(DATA_JOB, entityData.get(DATA_JOB) & ~OWN_BIT);
        setJobOrder(com.xtrip.golemgarage.golem.JobOrder.read(tag, loaded));
        if (tag.getBoolean("OwnRules") && !loaded.isEmpty() && onJobAlone()) {
            entityData.set(DATA_JOB, entityData.get(DATA_JOB) | OWN_BIT);
        }
        entityData.set(DATA_OWNER_NAME, tag.getString("OwnerName"));
        paused = tag.getBoolean("Paused");
        entityData.set(DATA_XP, tag.getInt("Xp"));
        setSkillPoints(java.util.Arrays.copyOf(tag.getIntArray("Skills"), com.xtrip.golemgarage.golem.JobSkill.JOBS.size()));
        owed = tag.getInt("SkillsOwed");
        entityData.set(DATA_FINISH, tag.getString("Finish"));
        entityData.set(DATA_DERELICT, tag.getInt("Derelict"));
        if (tag.contains("ArenaWins")) {
            getPersistentData().putInt("GGArenaWins", tag.getInt("ArenaWins"));
        }
        if (tag.contains("Personality")) {
            entityData.set(DATA_PERSONALITY, tag.getInt("Personality"));
        }
        combatXp = tag.getInt("XpCombat");
        memory.load(tag.getCompound("Memory"));
        if (tag.contains("Modules")) {
            readModules(tag);
        } else {
            modules.clear();
        }
        if (tag.contains("Name") && !hasCustomName()) {
            setCustomName(Component.literal(tag.getString("Name")));
        }
        NonNullList<ItemStack> items = NonNullList.withSize(INVENTORY_SIZE, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, level().registryAccess());
        for (int i = 0; i < INVENTORY_SIZE; i++) {
            inventory.setItem(i, items.get(i));
        }
        stats = buildStats();
        power = tag.contains("Power") ? Math.min(tag.getInt("Power"), stats.capacity) : stats.capacity;
        refresh();
        float hp = tag.contains("HealthLeft") ? tag.getFloat("HealthLeft") : getMaxHealth();
        setHealth(hp <= 0 ? getMaxHealth() : Math.min(getMaxHealth(), hp));
    }
}
