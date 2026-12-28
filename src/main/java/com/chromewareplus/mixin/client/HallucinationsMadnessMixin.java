package com.chromewareplus.mixin.client;

import com.chromeware.client.humanity.Hallucinations;
import com.chromewareplus.client.MadnessClientHandler;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Suppresses Create: Chromeware's native 3D hallucinations & entity disguises while
 * independent Madness ("Delilik") is active.
 */
@Mixin(value = Hallucinations.class, remap = false)
public final class HallucinationsMadnessMixin {

    @Shadow
    private static void dispel() {
        throw new AssertionError();
    }

    @Inject(method = "active", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$suppressActiveInMadness(Minecraft mc, CallbackInfoReturnable<Boolean> cir) {
        if (MadnessClientHandler.isLocalActive()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$suppressTickInMadness(CallbackInfo ci) {
        if (MadnessClientHandler.isLocalActive()) {
            dispel();
            ci.cancel();
        }
    }
}
