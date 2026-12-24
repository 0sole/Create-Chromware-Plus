package com.chromewareplus.mixin.client;

import com.chromeware.client.cyberware.ImplantCreativeSections;
import com.chromewareplus.item.ModItems;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Places Create: Chromeware Plus items into Create: Chromeware's exact creative tab sections
 * (arms, hands, shards) so they sit alongside the base mod's own implants.
 */
@Mixin(value = ImplantCreativeSections.class, remap = false)
public final class ImplantCreativeSectionsMixin {

    @Inject(method = "category", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$assignNativeSection(ItemStack stack, CallbackInfoReturnable<String> cir) {
        if (stack.is(ModItems.CYBER_CLAWS.get())) {
            cir.setReturnValue("arms");
        } else if (stack.is(ModItems.SMART_LINK.get())) {
            cir.setReturnValue("hands");
        } else if (stack.is(ModItems.OVERCLOCK_SHARD.get())) {
            cir.setReturnValue("shards");
        }
    }
}
