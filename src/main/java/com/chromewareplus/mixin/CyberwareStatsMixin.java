package com.chromewareplus.mixin;

import com.chromeware.cyberware.CyberwareStats;
import com.chromewareplus.cyberware.CyberClawsImplant;
import com.chromewareplus.item.ModItems;
import com.chromewareplus.item.SmartLinkItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Registers native capacity costs into Create: Chromeware's CyberwareStats so
 * Loadout, CyberwareCapacity.used(), Augment capacity sums, and the base mod's UI read them automatically.
 */
@Mixin(value = CyberwareStats.class, remap = false)
public final class CyberwareStatsMixin {
    private static final CyberwareStats.Stats SMART_LINK_STATS = new CyberwareStats.Stats(SmartLinkItem.CAPACITY_COST, 0);

    @Inject(method = "get", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$getStats(ItemStack stack, CallbackInfoReturnable<CyberwareStats.Stats> cir) {
        if (stack.is(ModItems.CYBER_CLAWS.get())) {
            int cap = CyberClawsImplant.capacityCost()
                    + (CyberClawsImplant.hasBloodlustAugment(stack) ? CyberClawsImplant.bloodlustCapacityCost() : 0);
            cir.setReturnValue(new CyberwareStats.Stats(cap, 0));
        } else if (stack.is(ModItems.CLAWS_BLOODLUST.get())) {
            cir.setReturnValue(new CyberwareStats.Stats(CyberClawsImplant.bloodlustCapacityCost(), 0));
        } else if (stack.is(ModItems.SMART_LINK.get())) {
            cir.setReturnValue(SMART_LINK_STATS);
        }
    }
}
