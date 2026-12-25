package com.chromewareplus.mixin;

import com.chromeware.cyberware.ArmImplants;
import com.chromewareplus.cyberware.CyberClawsImplant;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ArmImplants.class, remap = false)
public final class ArmImplantsMixin {

    @Inject(method = "canPlace", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$canPlaceClaws(ItemStack stack, HumanoidArm arm, CallbackInfoReturnable<Boolean> cir) {
        if (CyberClawsImplant.is(stack)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "retract", at = @At("TAIL"))
    private static void chromewarePlus$retractClaws(LivingEntity entity, HumanoidArm arm, CallbackInfo ci) {
        CyberClawsImplant.retract(entity, arm);
    }

    @Inject(method = "retractAll", at = @At("TAIL"))
    private static void chromewarePlus$retractAllClaws(LivingEntity entity, CallbackInfo ci) {
        CyberClawsImplant.retractAll(entity);
    }
}
