package com.chromewareplus.mixin.client;

import com.chromeware.client.cyberware.ArmRechargeHud;
import com.chromewareplus.cyberware.CyberClawsImplant;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Drives Create: Chromeware's native crosshair charge meter ({@code ArmRechargeHud})
 * while holding an arm button to charge Cyber Claws' Predatory Lunge-Rend.
 */
@Mixin(value = ArmRechargeHud.class, remap = false)
public final class ArmRechargeHudMixin {

    @Inject(method = "chargeTicks", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$clawsChargeTicks(Player player, HumanoidArm arm, CallbackInfoReturnable<Integer> cir) {
        if (CyberClawsImplant.charging(player, arm)) {
            cir.setReturnValue(CyberClawsImplant.chargeTicks());
        }
    }
}
