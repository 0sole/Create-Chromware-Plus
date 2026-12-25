package com.chromewareplus.mixin;

import com.chromeware.config.ChromewareConfig;
import com.chromeware.humanity.HumanityRules;
import com.chromewareplus.config.ChromewarePlusConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Rebalances Create: Chromeware's Humanity economy around "easy to chrome up, dangerous to actually use":
 * installing chrome inside capacity looks deceptively mild, while actively triggering implants
 * burns significantly more Humanity so cyberpsychosis catches players off-guard in combat.
 */
@Mixin(value = HumanityRules.class, remap = false)
public final class HumanityRulesMixin {

    @Inject(method = "installedLoss", at = @At("RETURN"), cancellable = true)
    private static void chromewarePlus$softenInstallLoss(
            int used,
            int capacity,
            boolean overflow,
            CallbackInfoReturnable<Double> cir
    ) {
        if (!ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                || !ChromewarePlusConfig.SERVER.enableUsageDrivenHumanity.get()) {
            return;
        }
        double raw = cir.getReturnValue();
        if (raw <= 0.0D) {
            return;
        }
        double mult = ChromewarePlusConfig.SERVER.installedHumanityLossMultiplier.get();
        double overflowPenalty = overflow
                ? Math.max(0, used - capacity) * ChromewareConfig.get(ChromewareConfig.CHROME_OVERFLOW)
                : 0.0D;
        double withinCapacityPortion = Math.max(0.0D, raw - overflowPenalty);
        double adjusted = HumanityRules.clamp(withinCapacityPortion * mult + overflowPenalty);
        cir.setReturnValue(adjusted);
    }

    @Inject(method = "useCost", at = @At("RETURN"), cancellable = true)
    private static void chromewarePlus$amplifyUsageCost(int capacity, CallbackInfoReturnable<Double> cir) {
        if (!ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                || !ChromewarePlusConfig.SERVER.enableUsageDrivenHumanity.get()) {
            return;
        }
        double raw = cir.getReturnValue();
        if (raw <= 0.0D) {
            return;
        }
        cir.setReturnValue(raw * ChromewarePlusConfig.SERVER.usageHumanityLossMultiplier.get());
    }
}
