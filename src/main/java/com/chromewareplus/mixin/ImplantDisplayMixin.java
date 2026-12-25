package com.chromewareplus.mixin;

import com.chromeware.cyberware.ImplantDisplay;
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
 * Registers "cyber_claws" inside Create: Chromeware's native ImplantDisplay lists so
 * players can toggle Hide Hardware and Enchantment Glint in the Customize screen.
 */
@Mixin(value = ImplantDisplay.class, remap = false)
public final class ImplantDisplayMixin {
    @Shadow
    @Final
    @Mutable
    private static List<String> HIDEABLE;

    @Shadow
    @Final
    @Mutable
    private static List<String> GLINTING;

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void chromewarePlus$registerCyberClawsDisplay(CallbackInfo ci) {
        if (!HIDEABLE.contains("cyber_claws")) {
            List<String> h = new ArrayList<>(HIDEABLE);
            h.add("cyber_claws");
            HIDEABLE = List.copyOf(h);
        }
        if (!GLINTING.contains("cyber_claws")) {
            List<String> g = new ArrayList<>(GLINTING);
            g.add("cyber_claws");
            GLINTING = List.copyOf(g);
        }
    }
}
