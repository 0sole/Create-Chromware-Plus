package com.chromewareplus.mixin;

import com.chromeware.cyberware.QuantumTuner;
import com.chromewareplus.madness.MadnessManager;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hooks Create: Chromeware's universal implant cooldown multiplier ({@link QuantumTuner#cooldowns})
 * so active Madness ("Delilik") reduces cooldowns across ALL implants (Sandevistan, Berserk,
 * Blood Pump, Arm Hardware, Netrunning, etc.) AND automatically updates {@code Stat.COOLDOWN_REDUCTION}.
 */
@Mixin(value = QuantumTuner.class, remap = false)
public final class QuantumTunerMadnessMixin {

    @Inject(method = "cooldowns", at = @At("RETURN"), cancellable = true)
    private static void chromewarePlus$applyMadnessCooldownReduction(
            LivingEntity entity,
            CallbackInfoReturnable<Double> cir
    ) {
        if (!MadnessManager.isActive(entity)) {
            return;
        }
        double reduction = MadnessManager.cooldownReduction();
        if (reduction <= 0.0D) {
            return;
        }
        double base = cir.getReturnValue();
        double adjusted = Math.max(0.20D, base * (1.0D - reduction));
        cir.setReturnValue(adjusted);
    }
}
