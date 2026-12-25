package com.chromewareplus.mixin;

import com.chromeware.augment.AugmentItem;
import com.chromewareplus.cyberware.CyberClawsImplant;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Enables Create: Chromeware's native Augment Table and Augment slots on Cyber Claws.
 */
@Mixin(value = AugmentItem.class, remap = false)
public final class AugmentItemMixin {

    @Inject(method = "takesAugments", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$clawsTakeAugments(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (CyberClawsImplant.is(stack)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "slots", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$clawsAugmentSlots(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        if (CyberClawsImplant.is(stack)) {
            cir.setReturnValue(2);
        }
    }
}
