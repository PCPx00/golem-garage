package com.xtrip.golemgarage.combat;

import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.entity.ModEntities;
import com.xtrip.golemgarage.golem.PartInstance;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A piece knocked off a golem: it tumbles, bounces, smokes and is gone after a few seconds. Only for show. */
public class PartDebris extends Entity {
    private static final EntityDataAccessor<ItemStack> ITEM = SynchedEntityData.defineId(PartDebris.class, EntityDataSerializers.ITEM_STACK);
    private static final int LIFE = 90;
    public float spin, spinO;

    public PartDebris(EntityType<? extends PartDebris> type, Level level) {
        super(type, level);
    }

    /** Throws a part off a golem, away from whatever hit it. */
    public static void fling(GolemEntity golem, PartInstance part, Vec3 dir) {
        PartDebris d = ModEntities.PART_DEBRIS.get().create(golem.level());
        if (d == null || golem.level().isClientSide) {
            return;
        }
        double h = switch (part.shape().slot()) {
            case HEAD -> 0.9;
            case LEGS -> 0.2;
            default -> 0.6;
        };
        var r = golem.getRandom();
        d.getEntityData().set(ITEM, part.toStack());
        d.setPos(golem.getX(), golem.getY() + golem.getBbHeight() * h, golem.getZ());
        d.setDeltaMovement(dir.scale(0.25).add((r.nextDouble() - 0.5) * 0.35, 0.3 + r.nextDouble() * 0.25, (r.nextDouble() - 0.5) * 0.35));
        golem.level().addFreshEntity(d);
        golem.playSound(SoundEvents.ANVIL_LAND, 0.35f, 1.4f + r.nextFloat() * 0.3f);
    }

    public ItemStack item() {
        return entityData.get(ITEM);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(ITEM, ItemStack.EMPTY);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 v = getDeltaMovement().add(0, -0.045, 0);
        double fall = v.y;
        setDeltaMovement(v);
        move(MoverType.SELF, v);
        if (onGround()) {
            setDeltaMovement(v.x * 0.6, fall < -0.15 ? -fall * 0.4 : 0, v.z * 0.6);
        }
        spinO = spin;
        spin += (float) Math.min(40, getDeltaMovement().length() * 90);
        if (level().isClientSide) {
            if (random.nextInt(4) == 0) {
                level().addParticle(ParticleTypes.SMOKE, getX(), getY() + 0.2, getZ(), 0, 0.03, 0);
            }
        } else if (tickCount > LIFE) {
            discard();
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
