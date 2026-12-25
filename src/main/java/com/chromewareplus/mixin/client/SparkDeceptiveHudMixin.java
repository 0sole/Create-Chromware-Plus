package com.chromewareplus.mixin.client;

import com.chromewareplus.client.SparkClientHandler;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Silent deceptive HUD sabotage during DECEPTIVE_HUD sparks.
 * Quietly lowers the displayed heart bar to 1.5 - 2.5 trembling hearts without any fake warning banners.
 */
@Mixin(Gui.class)
public final class SparkDeceptiveHudMixin {

    @ModifyVariable(method = "renderHearts", at = @At("HEAD"), argsOnly = true, ordinal = 4)
    private int chromewarePlus$deceiveCurrentHealth(int currentHealth) {
        if (!SparkClientHandler.isDeceptiveHudActive()) {
            return currentHealth;
        }
        return Math.min(currentHealth, SparkClientHandler.deceptiveHalfHearts());
    }

    @ModifyVariable(method = "renderHearts", at = @At("HEAD"), argsOnly = true, ordinal = 5)
    private int chromewarePlus$deceiveDisplayHealth(int displayHealth) {
        if (!SparkClientHandler.isDeceptiveHudActive()) {
            return displayHealth;
        }
        return Math.min(displayHealth, SparkClientHandler.deceptiveHalfHearts());
    }
}
