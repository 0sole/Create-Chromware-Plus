package com.chromewareplus.mixin;

import com.chromeware.cyberware.ArmHardware;
import com.chromewareplus.cyberware.CyberClawsImplant;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Marks deployed Cyber Claws as an active arm melee weapon in Create: Chromeware's
 * {@code ArmHardware.meleeOut}, preventing vanilla block-mining / double-attacking while deployed.
 */
@Mixin(value = ArmHardware.class, remap = false)
public final class ArmHardwareMixin {

    @Inject(method = "meleeOut", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$clawsMeleeOut(LivingEntity entity, CallbackInfoReturnable<Boolean> cir) {
        if (CyberClawsImplant.deployed(entity, entity.getMainArm())) {
            cir.setReturnValue(true);
        }
    }
}
