package com.chromewareplus.mixin.client;

import com.chromeware.client.cyberware.ArmInput;
import com.chromewareplus.cyberware.CyberClawsImplant;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Enables Create: Chromeware's native tap-vs-hold input state machine ({@code ArmInput})
 * for deployed Cyber Claws so holding an arm button charges the Predatory Lunge-Rend.
 */
@Mixin(value = ArmInput.class, remap = false)
public final class ArmInputMixin {

    @Inject(method = "chargeable", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$clawsChargeable(Player player, HumanoidArm arm, CallbackInfoReturnable<Boolean> cir) {
        if (CyberClawsImplant.deployed(player, arm)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "charged", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$clawsCharged(Player player, HumanoidArm arm, CallbackInfoReturnable<Boolean> cir) {
        if (CyberClawsImplant.charging(player, arm)) {
            cir.setReturnValue(true);
        }
    }
}
