package com.xtrip.golemgarage.mixin;

import com.xtrip.golemgarage.client.DrivingView;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sits people properly in a rig. The pose is set after the game's own, so sleeves and armour follow it. */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void golemgarage$seat(LivingEntity who, float swing, float amount, float age, float yaw, float pitch, CallbackInfo ci) {
        if (who.isPassenger()) {
            DrivingView.seat((HumanoidModel<?>) (Object) this, who);
        }
    }
}
