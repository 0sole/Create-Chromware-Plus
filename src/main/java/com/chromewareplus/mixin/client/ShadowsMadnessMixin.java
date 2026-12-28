package com.chromewareplus.mixin.client;

import com.chromewareplus.client.MadnessClientHandler;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Suppresses Create: Chromeware's native shadow-figure hallucinations ({@code Shadows})
 * while independent Madness ("Delilik") is active.
 */
@Mixin(targets = "com.chromeware.client.humanity.Shadows", remap = false)
public final class ShadowsMadnessMixin {

    @Shadow
    private static void clear() {
        throw new AssertionError();
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$suppressShadowsInMadness(Minecraft mc, CallbackInfo ci) {
        if (MadnessClientHandler.isLocalActive()) {
            clear();
            ci.cancel();
        }
    }
}
