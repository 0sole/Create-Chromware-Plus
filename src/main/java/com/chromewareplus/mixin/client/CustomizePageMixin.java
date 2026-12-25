package com.chromewareplus.mixin.client;

import com.chromewareplus.item.ModItems;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Resolves the "cyber_claws" row icon and installed-implant check inside Chromeware's Customize screen.
 */
@Mixin(targets = "com.chromeware.client.cyberware.CustomizePage", remap = false)
public final class CustomizePageMixin {

    @Inject(method = "implantItem", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$resolveCyberClawsItem(String id, CallbackInfoReturnable<ItemStack> cir) {
        if ("cyber_claws".equals(id)) {
            cir.setReturnValue(ModItems.CYBER_CLAWS.toStack());
        }
    }
}
