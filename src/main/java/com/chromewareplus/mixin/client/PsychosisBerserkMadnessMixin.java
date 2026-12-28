package com.chromewareplus.mixin.client;

import com.chromewareplus.client.MadnessClientHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Guarantees zero client-side forced key-press / attack hijacking from Create: Chromeware's
 * {@code PsychosisClient$PsychosisBerserk} while independent Madness ("Delilik") is active.
 */
@Mixin(targets = "com.chromeware.client.humanity.PsychosisClient$PsychosisBerserk", remap = false)
public final class PsychosisBerserkMadnessMixin {

    @Shadow
    private static void stop() {
        throw new AssertionError();
    }

    @Inject(method = "trigger", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$blockForcedTriggerInMadness(int ticks, CallbackInfo ci) {
        if (MadnessClientHandler.isLocalActive()) {
            stop();
            ci.cancel();
        }
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$blockForcedTickInMadness(CallbackInfo ci) {
        if (MadnessClientHandler.isLocalActive()) {
            stop();
            ci.cancel();
        }
    }
}
