package com.chromewareplus.mixin;

import com.chromeware.cyberware.Installing;
import com.chromewareplus.cyberware.CyberClawsImplant;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Installing.class, remap = false)
public final class InstallingMixin {

    @Inject(method = "supported", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$supportedClaws(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (CyberClawsImplant.is(stack)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "installHeld", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$installHeldClaws(Player player, CallbackInfo ci) {
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        if (CyberClawsImplant.is(main) || (!Installing.supported(main) && CyberClawsImplant.is(off))) {
            CyberClawsImplant.installHeld(player);
            ci.cancel();
        }
    }
}
