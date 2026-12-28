package com.chromewareplus.mixin.client;

import com.chromeware.client.humanity.Hallucinations;
import com.chromeware.client.humanity.PsychoEyes;
import com.chromeware.humanity.Humanity;
import com.chromeware.humanity.HumanityState;
import com.chromewareplus.client.SparkClientHandler;
import com.chromewareplus.madness.MadnessManager;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Extends Create: Chromeware's native PsychoEyes layer:
 * 1) Peripheral Shadow doppelgangers ({@link Hallucinations.Ghost}) always flash eerie glitching eyes.
 * 2) During UNCANNY_STARE hallucinations, staring entities up to 64 blocks away flash glitching eyes.
 * 3) Other players can subtly notice periodic eye glitches when a teammate's Humanity drops below 30%.
 */
@Mixin(value = PsychoEyes.class, remap = false)
public final class PsychoEyesSymptomMixin {

    @Inject(method = "glitching", at = @At("RETURN"), cancellable = true)
    private static void chromewarePlus$externalEyeSymptom(LivingEntity entity, long gameTime, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValue() || entity == null) {
            return;
        }
        if (entity instanceof Hallucinations.Ghost) {
            cir.setReturnValue(true);
            return;
        }
        if (SparkClientHandler.isUncannyStareActive()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && entity != mc.player
                    && entity.distanceToSqr(mc.player) <= SparkClientHandler.UNCANNY_STARE_RADIUS_SQ) {
                cir.setReturnValue(true);
                return;
            }
        }
        if (!(entity instanceof Player player)) {
            return;
        }
        // Players currently in Madness ("Delilik") show rapid manic eye glitches to observers
        if (MadnessManager.isActive(player)) {
            long phase = Math.floorMod(gameTime + (player.getId() * 13L), 28L);
            if (phase < 18L) {
                cir.setReturnValue(true);
            }
            return;
        }
        HumanityState.View view = Humanity.view(player);
        double humanity = view.humanity();
        if (humanity >= 30.0D) {
            return;
        }
        long period = humanity < 15.0D ? 55L : 110L;
        long phase = Math.floorMod(gameTime + (player.getId() * 19L), period);
        if (phase < 10L) {
            cir.setReturnValue(true);
        }
    }
}
