package com.chromewareplus.mixin.client;

import com.chromewareplus.client.DevSkinResolver;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Dev-only ({@code runClient}) skin override for the offline {@code 0Sole} test player.
 * Does nothing in production builds.
 */
@Mixin(AbstractClientPlayer.class)
public final class DevSkinMixin {

    @Inject(method = "getSkin", at = @At("HEAD"), cancellable = true)
    private void chromewarePlus$devSkin(CallbackInfoReturnable<PlayerSkin> cir) {
        PlayerSkin devSkin = DevSkinResolver.resolve((AbstractClientPlayer) (Object) this);
        if (devSkin != null) {
            cir.setReturnValue(devSkin);
        }
    }
}
