package com.chromewareplus.mixin.client;

import com.chromeware.client.humanity.PsychosisClient;
import com.chromeware.humanity.HumanityPackets;
import com.chromewareplus.client.MadnessClientHandler;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Suppresses Create: Chromeware's native psychosis distortion shader, fog closing,
 * and incoming non-dispel psychosis episodes while independent Madness ("Delilik") is active.
 */
@Mixin(value = PsychosisClient.class, remap = false)
public final class PsychosisClientMadnessMixin {

    @Inject(method = "receive", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$suppressEpisodeInMadness(HumanityPackets.Episode episode, CallbackInfo ci) {
        if (MadnessClientHandler.isLocalActive() && episode != null && episode.kind() != 1) {
            ci.cancel();
        }
    }

    @Inject(method = "fog", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$suppressFogInMadness(ViewportEvent.RenderFog event, CallbackInfo ci) {
        if (MadnessClientHandler.isLocalActive()) {
            ci.cancel();
        }
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$suppressOverlayInMadness(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        if (MadnessClientHandler.isLocalActive()) {
            ci.cancel();
        }
    }
}
