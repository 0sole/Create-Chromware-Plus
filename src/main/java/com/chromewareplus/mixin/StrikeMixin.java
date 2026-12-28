package com.chromewareplus.mixin;

import com.chromeware.cyberware.ArmHardware;
import com.chromeware.cyberware.ArmImplants;
import com.chromeware.cyberware.GorillaCombat;
import com.chromeware.cyberware.ImplantCriticals;
import com.chromeware.cyberware.ImplantEffects;
import com.chromeware.mantis.MantisImplant;
import com.chromeware.monowire.MonowireImplant;
import com.chromewareplus.ChromewarePlus;
import com.chromewareplus.cyberware.CyberClawsImplant;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Constructor;
import java.util.List;

/**
 * Integrates deployed Cyber Claws into Create: Chromeware 1.5.5's Stats tab
 * ({@code com.chromeware.stats.Strike}), reporting enchanted slash damage, reach,
 * attack speed, and {@link ImplantCriticals.Weapon#BLADE} critical classification.
 */
@Mixin(targets = "com.chromeware.stats.Strike", remap = false)
public final class StrikeMixin {

    @Unique
    private static volatile Constructor<?> chromewarePlus$strikeCtor;

    @Unique
    private static volatile boolean chromewarePlus$ctorFailed;

    @Shadow
    private static float enchanted(ServerPlayer player, ItemStack stack, float damage) {
        throw new AssertionError();
    }

    @Inject(method = "of", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$cyberClawsStrike(ServerPlayer player, CallbackInfoReturnable<Object> cir) {
        if (player == null) {
            return;
        }
        for (HumanoidArm arm : List.of(player.getMainArm(), player.getMainArm().getOpposite())) {
            if (MantisImplant.deployed(player, arm)
                    || MonowireImplant.deployed(player, arm)
                    || GorillaCombat.deployed(player, arm)) {
                return;
            }
            if (CyberClawsImplant.deployed(player, arm)) {
                Constructor<?> ctor = chromewarePlus$resolveCtor();
                if (ctor == null) {
                    return;
                }
                ItemStack clawStack = ArmImplants.get(player, arm).item();
                float rawDamage = ArmHardware.strikeDamage(player, CyberClawsImplant.rawDamage());
                float finalDmg = enchanted(player, clawStack, rawDamage);
                double reach = CyberClawsImplant.REACH;
                double speed = 20.0D / Math.max(1, ImplantEffects.meleeInterval(player, CyberClawsImplant.slashCooldownTicks()));
                try {
                    Object strike = ctor.newInstance((double) finalDmg, reach, speed, ImplantCriticals.Weapon.BLADE);
                    cir.setReturnValue(strike);
                } catch (ReflectiveOperationException e) {
                    ChromewarePlus.LOGGER.error("Failed to construct com.chromeware.stats.Strike for Cyber Claws", e);
                }
                return;
            }
        }
    }

    @Unique
    private static Constructor<?> chromewarePlus$resolveCtor() {
        if (chromewarePlus$strikeCtor != null) {
            return chromewarePlus$strikeCtor;
        }
        if (chromewarePlus$ctorFailed) {
            return null;
        }
        try {
            Constructor<?> ctor = Class.forName("com.chromeware.stats.Strike")
                    .getDeclaredConstructor(double.class, double.class, double.class, ImplantCriticals.Weapon.class);
            ctor.setAccessible(true);
            chromewarePlus$strikeCtor = ctor;
            return ctor;
        } catch (ReflectiveOperationException e) {
            chromewarePlus$ctorFailed = true;
            ChromewarePlus.LOGGER.error("Failed to resolve com.chromeware.stats.Strike constructor", e);
            return null;
        }
    }
}
