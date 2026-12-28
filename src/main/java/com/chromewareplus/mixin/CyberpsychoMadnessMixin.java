package com.chromewareplus.mixin;

import com.chromeware.humanity.Cyberpsycho;
import com.chromewareplus.madness.MadnessManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Ensures the player never loses control to Create: Chromeware's native Cyberpsycho
 * forced-aiming/shooting loop while our independent Madness ("Delilik") state is active.
 */
@Mixin(value = Cyberpsycho.class, remap = false)
public final class CyberpsychoMadnessMixin {

    @Shadow
    private static void end(Player player) {
        throw new AssertionError();
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$suppressControlLossInMadness(
            ServerPlayer player,
            double loss,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (MadnessManager.isActive(player)) {
            end(player);
            cir.setReturnValue(false);
        }
    }
}
