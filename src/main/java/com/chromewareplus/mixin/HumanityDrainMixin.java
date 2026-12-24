package com.chromewareplus.mixin;

import com.chromeware.humanity.Humanity;
import com.chromewareplus.config.ChromewarePlusConfig;
import com.chromewareplus.profile.NeuralProfileAttachments;
import com.chromewareplus.profile.NeuralProfileData;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Scales incoming humanity strain and permanent humanity loss using the player's
 * innate humanityDrainMultiplier.
 */
@Mixin(value = Humanity.class, remap = false)
public final class HumanityDrainMixin {

    @ModifyVariable(method = "strain", at = @At("HEAD"), argsOnly = true, index = 1)
    private static double chromewarePlus$scaleStrain(double amount, Player player) {
        return chromewarePlus$scaleLoss(amount, player);
    }

    @ModifyVariable(method = "lose", at = @At("HEAD"), argsOnly = true, index = 1)
    private static double chromewarePlus$scalePermanentLoss(double amount, Player player) {
        return chromewarePlus$scaleLoss(amount, player);
    }

    private static double chromewarePlus$scaleLoss(double amount, Player player) {
        if (amount <= 0.0D || player == null || player.level().isClientSide()) {
            return amount;
        }
        if (!ChromewarePlusConfig.SERVER.enableInnateProfile.get()) {
            return amount;
        }
        NeuralProfileData profile = player.getData(NeuralProfileAttachments.NEURAL_PROFILE);
        if (!profile.initialized()) {
            return amount;
        }
        return amount * profile.humanityDrainMultiplier();
    }
}
