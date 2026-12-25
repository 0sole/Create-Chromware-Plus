package com.chromewareplus.mixin.client;

import com.chromeware.client.cyberware.ImplantTint;
import com.chromewareplus.client.CyberClawsClientRenderer;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Routes "cyber_claws" base texture lookup inside Chromeware's ImplantTint dynamic recoloring engine
 * to Create: Chromeware Plus's 64x64 entity texture.
 */
@Mixin(value = ImplantTint.class, remap = false)
public final class ImplantTintMixin {

    @Inject(method = "base", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$cyberClawsBaseTexture(String name, CallbackInfoReturnable<ResourceLocation> cir) {
        if ("cyber_claws".equals(name)) {
            cir.setReturnValue(CyberClawsClientRenderer.HARDWARE_TEXTURE);
        }
    }
}
