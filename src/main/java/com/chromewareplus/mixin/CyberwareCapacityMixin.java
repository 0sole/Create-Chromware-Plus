package com.chromewareplus.mixin;

import com.chromeware.cyberware.CyberwareCapacity;
import com.chromewareplus.profile.NeuralProfileAttachments;
import com.chromewareplus.profile.PlusImplantLoadout;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Adds Create: Chromeware Plus installed implant capacity directly into
 * Create: Chromeware's CyberwareCapacity.used(Player) so it displays seamlessly in the base mod's UI.
 */
@Mixin(value = CyberwareCapacity.class, remap = false)
public final class CyberwareCapacityMixin {

    @Inject(method = "used", at = @At("RETURN"), cancellable = true)
    private static void chromewarePlus$addInstalledCapacity(Player player, CallbackInfoReturnable<Integer> cir) {
        if (player == null) {
            return;
        }
        PlusImplantLoadout loadout = player.getData(NeuralProfileAttachments.PLUS_LOADOUT);
        int extra = loadout.usedCapacity();
        if (extra > 0) {
            cir.setReturnValue(cir.getReturnValue() + extra);
        }
    }
}
