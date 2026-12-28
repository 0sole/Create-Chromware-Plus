package com.chromewareplus.mixin;

import com.chromeware.stats.Stat;
import com.chromeware.stats.StatSheet;
import com.chromewareplus.combat.CombatEvents;
import com.chromewareplus.config.ChromewarePlusConfig;
import com.chromewareplus.madness.MadnessManager;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

/**
 * Reflects Smart Link's ranged/firearm damage trade-off AND active Madness ("Delilik")
 * ranged damage bonus inside Create: Chromeware 1.5.5's Stats tab.
 */
@Mixin(value = StatSheet.class, remap = false)
public final class StatSheetMixin {

    @Inject(method = "of", at = @At("RETURN"), cancellable = true)
    private static void chromewarePlus$applySmartLinkRangedStat(
            ServerPlayer player,
            CallbackInfoReturnable<StatSheet> cir
    ) {
        if (player == null) {
            return;
        }
        boolean hasLink = CombatEvents.hasSmartLink(player);
        boolean inMadness = MadnessManager.isActive(player);
        if (!hasLink && !inMadness) {
            return;
        }
        StatSheet original = cir.getReturnValue();
        if (original == null || original.values() == null) {
            return;
        }
        int idx = Stat.RANGED_DAMAGE.ordinal();
        if (idx < 0 || idx >= original.values().size()) {
            return;
        }
        float mult = 1.0F;
        if (hasLink) {
            mult *= ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                    ? ChromewarePlusConfig.SERVER.smartLinkDamageMultiplier.get().floatValue()
                    : 0.80F;
        }
        if (inMadness) {
            mult *= (float) (1.0D + MadnessManager.damageBonus());
        }
        float currentBonus = original.values().get(idx);
        float adjustedBonus = (1.0F + currentBonus) * mult - 1.0F;
        List<Float> updated = new ArrayList<>(original.values());
        updated.set(idx, adjustedBonus);
        cir.setReturnValue(new StatSheet(List.copyOf(updated), original.limits()));
    }
}
