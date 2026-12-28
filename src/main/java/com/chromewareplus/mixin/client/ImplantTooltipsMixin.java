package com.chromewareplus.mixin.client;

import com.chromeware.augment.AugmentItem;
import com.chromeware.client.cyberware.ImplantTooltips;
import com.chromewareplus.cyberware.CyberClawsImplant;
import com.chromewareplus.item.ChromewareStyleTooltips;
import com.chromewareplus.item.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * Plugs Cyber Claws, their augments and Smart Link directly into Create: Chromeware 1.5.5's
 * native {@link ImplantTooltips} pipeline so tooltips render in the exact same position
 * (above enchantments, before advanced IDs) and style as base Chromeware items.
 */
@Mixin(value = ImplantTooltips.class, remap = false)
public final class ImplantTooltipsMixin {

    @Inject(method = "implant", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$recognizeCustomImplants(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (stack != null && (stack.is(ModItems.CYBER_CLAWS.get()) || stack.is(ModItems.SMART_LINK.get()))) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "describe", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$describeCustomImplants(ItemStack stack, CallbackInfoReturnable<List<Component>> cir) {
        if (stack == null) {
            return;
        }
        if (stack.is(ModItems.CYBER_CLAWS.get())) {
            cir.setReturnValue(ChromewareStyleTooltips.describeCyberClaws(stack));
        } else if (stack.is(ModItems.SMART_LINK.get())) {
            cir.setReturnValue(ChromewareStyleTooltips.describeSmartLink(stack));
        }
    }

    @Inject(method = "augment", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$describeCustomAugments(AugmentItem item, CallbackInfoReturnable<List<Component>> cir) {
        if (CyberClawsImplant.isAugment(item)) {
            cir.setReturnValue(ChromewareStyleTooltips.describeClawAugment(item));
        }
    }
}
