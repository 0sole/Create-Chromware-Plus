package com.chromewareplus.mixin;

import com.chromeware.cyberware.ImplantColors;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * Registers "cyber_claws" inside Create: Chromeware's native ImplantColors registry so
 * Customize screen rows, packet validation, and per-part recoloring work seamlessly.
 */
@Mixin(value = ImplantColors.class, remap = false)
public final class ImplantColorsMixin {
    @Shadow
    @Final
    @Mutable
    public static List<String> IMPLANTS;

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void chromewarePlus$registerCyberClawsColors(CallbackInfo ci) {
        if (!IMPLANTS.contains("cyber_claws")) {
            List<String> extended = new ArrayList<>(IMPLANTS);
            extended.add("cyber_claws");
            IMPLANTS = List.copyOf(extended);
        }
    }
}
