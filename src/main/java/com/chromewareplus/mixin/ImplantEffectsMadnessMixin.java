package com.chromewareplus.mixin;

import com.chromeware.cyberware.ImplantEffects;
import com.chromewareplus.madness.MadnessManager;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Extends Madness ("Delilik") attack speed bonus to Create: Chromeware's arm cyberware melee intervals
 * (Mantis Blades, Gorilla Arms, Monowire, and Cyber Claws).
 */
@Mixin(value = ImplantEffects.class, remap = false)
public final class ImplantEffectsMadnessMixin {

    @Inject(method = "meleeInterval", at = @At("RETURN"), cancellable = true)
    private static void chromewarePlus$applyMadnessArmAttackSpeed(
            LivingEntity entity,
            int baseTicks,
            CallbackInfoReturnable<Integer> cir
    ) {
        if (!MadnessManager.isActive(entity)) {
            return;
        }
        double bonus = MadnessManager.attackSpeedBonus();
        if (bonus <= 0.0D) {
            return;
        }
        int current = cir.getReturnValue();
        int faster = Math.max(1, (int) Math.round(current / (1.0D + bonus)));
        cir.setReturnValue(faster);
    }
}
