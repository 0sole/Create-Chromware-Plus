package com.chromewareplus.mixin;

import com.chromeware.cyberware.ImplantCategory;
import com.chromeware.cyberware.InventoryImplants;
import com.chromewareplus.item.ModItems;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Registers Smart Link as a native Hands-slot implant inside Create: Chromeware's
 * InventoryImplants / Surgery / CyberwareScreen pipeline.
 */
@Mixin(value = InventoryImplants.class, remap = false)
public final class InventoryImplantsMixin {

    @Inject(method = "supported", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$supportedSmartLink(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (stack.is(ModItems.SMART_LINK.get())) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "category", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$categorySmartLink(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        if (stack.is(ModItems.SMART_LINK.get())) {
            cir.setReturnValue(ImplantCategory.HANDS.index);
        }
    }
}
