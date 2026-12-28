package com.chromewareplus.mixin.client;

import com.chromewareplus.item.ModItems;
import net.minecraft.world.item.ItemStack;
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
 * Exposes Create: Chromeware Plus augments inside Chromeware's native Augments catalog screen.
 */
@Mixin(targets = "com.chromeware.client.cyberware.AugmentsPage", remap = false)
public final class AugmentsPageMixin {
    @Shadow
    @Final
    @Mutable
    private List<ItemStack> all;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void chromewarePlus$appendPlusAugments(CallbackInfo ci) {
        List<ItemStack> extended = new ArrayList<>(this.all);
        extended.add(ModItems.CLAWS_BLOODLUST.toStack());
        extended.add(ModItems.CLAWS_ARMOR_RIPPER.toStack());
        extended.add(ModItems.CLAWS_BIO_SIPHON.toStack());
        this.all = List.copyOf(extended);
    }
}
