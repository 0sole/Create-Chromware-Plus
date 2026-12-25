package com.chromewareplus.mixin;

import com.chromeware.cyberware.ArmRecharge;
import com.chromewareplus.cyberware.CyberClawsImplant;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Feeds Cyber Claws per-arm cooldowns into Create: Chromeware's {@code ArmRecharge}
 * so the native dual-arm crosshair recharge bars reflect Cyber Claws attacks automatically.
 */
@Mixin(value = ArmRecharge.class, remap = false)
public final class ArmRechargeMixin {

    @Inject(method = "remaining", at = @At("RETURN"), cancellable = true)
    private static void chromewarePlus$clawsCooldown(Player player, HumanoidArm arm, CallbackInfoReturnable<Integer> cir) {
        int cd = CyberClawsImplant.cooldown(player, arm);
        if (cd > cir.getReturnValueI()) {
            cir.setReturnValue(cd);
        }
    }
}
