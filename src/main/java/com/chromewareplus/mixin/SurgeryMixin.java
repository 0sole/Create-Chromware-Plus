package com.chromewareplus.mixin;

import com.chromeware.surgery.Surgery;
import com.chromewareplus.cyberware.CyberClawsImplant;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Registers Cyber Claws as native arm hardware inside Surgery so the Cyberware Screen
 * (Arms slot), Surgery Chair, and removal/stock pipelines all recognize it seamlessly.
 */
@Mixin(value = Surgery.class, remap = false)
public final class SurgeryMixin {

    @Inject(method = "armHardware", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$armHardwareClaws(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (CyberClawsImplant.is(stack)) {
            cir.setReturnValue(true);
        }
    }
}
