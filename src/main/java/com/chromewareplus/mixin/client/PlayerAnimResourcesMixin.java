package com.chromewareplus.mixin.client;

import com.chromewareplus.client.BaseMotions;
import com.zigythebird.playeranim.animation.PlayerAnimResources;
import com.zigythebird.playeranimcore.animation.Animation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/** Completes our clips in the same reload, so no reload order between mods can leave them without the base motions. */
@Mixin(value = PlayerAnimResources.class, remap = false)
public abstract class PlayerAnimResourcesMixin {
    @Shadow @Final private static Map<ResourceLocation, Animation> ANIMATIONS;

    @Inject(method = "onResourceManagerReload", at = @At("TAIL"))
    private void chromewarePlus$addBaseMotions(ResourceManager resources, CallbackInfo ci) {
        BaseMotions.complete(resources, ANIMATIONS);
    }
}
