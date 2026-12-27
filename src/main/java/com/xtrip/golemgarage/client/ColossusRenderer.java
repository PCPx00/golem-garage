package com.xtrip.golemgarage.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.xtrip.golemgarage.colossus.ColossusEntity;
import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.entity.ModEntities;
import com.xtrip.golemgarage.golem.PartSlot;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Draws the three golems running together and snapping into one giant: head and body, arms and legs from each. */
public class ColossusRenderer extends EntityRenderer<ColossusEntity> {
    static final float SCALE = 2.55f;

    /** Stand-in golems the golem renderer can draw: the giant and its three parts. */
    static final class Look {
        CompoundTag from;
        GolemEntity giant;
        GolemEntity[] small = new GolemEntity[3];
        int lastTick = -1;
        double lastX, lastZ;
    }

    public ColossusRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 2.2f;
    }

    private static GolemEntity golem(ColossusEntity c, CompoundTag look) {
        GolemEntity g = ModEntities.GOLEM.get().create(c.level());
        if (g != null) {
            g.importData(look.copy());
        }
        return g;
    }

    private static Look look(ColossusEntity c) {
        ListTag l = c.looks();
        if (l.size() < 3) {
            return null;
        }
        Look k = c.clientLook instanceof Look x ? x : new Look();
        if (k.giant == null) {
            for (int i = 0; i < 3; i++) {
                k.small[i] = golem(c, l.getCompound(i));
            }
            CompoundTag body = l.getCompound(0).copy();
            CompoundTag parts = body.getCompound("Parts");
            for (int i = 1; i < 3; i++) {
                String slot = i == 1 ? PartSlot.ARMS.id() : PartSlot.LEGS.id();
                CompoundTag p = l.getCompound(i).getCompound("Parts");
                if (p.contains(slot)) {
                    parts.put(slot, p.getCompound(slot).copy());
                }
            }
            k.giant = golem(c, body);
            c.clientLook = k;
        }
        return k.giant == null ? null : k;
    }

    @Override
    public void render(ColossusEntity c, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        Look k = look(c);
        if (k == null) {
            return;
        }
        float done = c.building() <= 0 ? 1f : 1f - (c.building() - partial) / ColossusEntity.ASSEMBLY;
        if (c.tickCount != k.lastTick) {
            // Step the stand-in along with the real thing.
            double dx = c.getX() - k.lastX, dz = c.getZ() - k.lastZ;
            float speed = k.lastTick < 0 ? 0 : (float) Math.sqrt(dx * dx + dz * dz);
            k.giant.walkAnimation.update(Math.min(1f, speed * 2.2f), 0.4f);
            k.giant.yBodyRotO = c.yBodyRotO;
            k.giant.yHeadRotO = c.yHeadRotO;
            k.lastTick = c.tickCount;
            k.lastX = c.getX();
            k.lastZ = c.getZ();
        }
        k.giant.tickCount = c.tickCount;
        k.giant.yBodyRot = c.yBodyRot;
        k.giant.yBodyRotO = c.yBodyRotO;
        k.giant.yHeadRot = c.yHeadRot;
        k.giant.yHeadRotO = c.yHeadRotO;
        k.giant.setXRot(c.getXRot());
        k.giant.xRotO = c.xRotO;
        k.giant.hurtTime = c.hurtTime;
        k.giant.showSwing(c.swing);
        var dispatcher = net.minecraft.client.Minecraft.getInstance().getEntityRenderDispatcher();
        boolean shadows = true;
        dispatcher.setRenderShadow(false);
        if (done < 0.55f) {
            // The three close in, rising off the ground.
            float t = Mth.clamp(done / 0.55f, 0, 1);
            t = t * t * (3 - 2 * t);
            ListTag l = c.looks();
            for (int i = 0; i < 3; i++) {
                CompoundTag at = l.getCompound(i);
                GolemEntity g = k.small[i];
                if (g == null) {
                    continue;
                }
                float spin = at.getFloat("Yaw") + t * 360;
                g.yBodyRot = g.yBodyRotO = g.yHeadRot = g.yHeadRotO = spin;
                g.tickCount = c.tickCount;
                double lift = new double[]{3.6, 2.2, 0.2}[i];
                pose.pushPose();
                pose.translate(at.getDouble("X") * (1 - t), Mth.lerp(t, at.getDouble("Y"), lift), at.getDouble("Z") * (1 - t));
                dispatcher.render(g, 0, 0, 0, spin, partial, pose, buffers, light);
                pose.popPose();
            }
        } else {
            float grow = done >= 1 ? 1 : Mth.clamp((done - 0.55f) / 0.45f, 0, 1);
            float s = Mth.lerp(1 - (1 - grow) * (1 - grow), 1.1f, SCALE);
            pose.pushPose();
            if (c.swing > 0 && c.stomping) {
                pose.translate(0, Mth.sin((10 - c.swing + partial) / 10f * Mth.PI) * 0.9f, 0);
            }
            if (done < 1) {
                pose.translate(c.getRandom().nextFloat() * 0.1f, 0, c.getRandom().nextFloat() * 0.1f);
            }
            pose.scale(s, s, s);
            dispatcher.render(k.giant, 0, 0, 0, c.yBodyRot, partial, pose, buffers, done < 1 ? 0xF000F0 : light);
            pose.popPose();
        }
        dispatcher.setRenderShadow(shadows);
        super.render(c, yaw, partial, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(ColossusEntity c) {
        return GolemRenderer.tex("frame");
    }
}
