package com.chromewareplus.mixin;

import com.chromeware.config.ImplantSettings;
import com.chromewareplus.config.ChromewarePlusConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

/**
 * Applies Create: Chromeware Plus's curated base-implant balance overrides directly through
 * Create: Chromeware's own {@link ImplantSettings#stat(String, String, double)} pipeline so
 * both real gameplay AND dynamic tooltips update automatically.
 *
 * <p>Only overrides when Create: Chromeware's returned value still matches its stock 1.5.1 default,
 * preserving any manual edits an admin makes in {@code chromeware-server.toml}.</p>
 */
@Mixin(value = ImplantSettings.class, remap = false)
public final class ImplantSettingsMixin {

    @Unique
    private record BalanceRule(double stockDefault, double balancedValue) {}

    @Unique
    private static final Map<String, BalanceRule> CHROMEWARE_PLUS$RULES = Map.ofEntries(
            // Zetatech Berserk: no longer 11s invincibility for a tiny 12 capacity
            Map.entry("zetatech_berserk:capacity", new BalanceRule(12.0D, 26.0D)),
            Map.entry("zetatech_berserk:duration_seconds", new BalanceRule(11.0D, 8.0D)),
            Map.entry("zetatech_berserk:cooldown_seconds", new BalanceRule(25.0D, 38.0D)),

            // Chrome Compressor: strong OS tradeoff without erasing innate capacity tiers
            Map.entry("chrome_compressor:capacity_bonus", new BalanceRule(70.0D, 40.0D)),

            // Kerenzikov + Defenzikov: break near-permanent slow-mo + 90% mitigation loop
            Map.entry("kerenzikov:cooldown_seconds", new BalanceRule(6.0D, 14.0D)),
            Map.entry("kerenzikov:duration_seconds", new BalanceRule(3.75D, 2.75D)),
            Map.entry("defenzikov:mitigation_chance", new BalanceRule(0.9D, 0.60D)),
            Map.entry("defenzikov:duration_seconds", new BalanceRule(4.0D, 3.0D)),

            // Quantum Tuner + Axolotl: prevent infinite Sandevistan / Second Heart resets
            Map.entry("quantum_tuner:reserve_seconds", new BalanceRule(50.0D, 28.0D)),
            Map.entry("quantum_tuner:cooldown_seconds", new BalanceRule(60.0D, 80.0D)),
            Map.entry("axolotl:kill_refund_fraction", new BalanceRule(0.075D, 0.05D)),

            // Immortal tank stack: curb unkillable PvP raid-boss stacking
            Map.entry("chitin:natural_healing_multiplier", new BalanceRule(2.0D, 1.5D)),
            Map.entry("rara_avis:armor_bonus_fraction", new BalanceRule(0.4D, 0.25D)),
            Map.entry("epimorphic_skeleton:health_bonus", new BalanceRule(0.5D, 0.35D)),
            Map.entry("second_heart:cooldown_seconds", new BalanceRule(220.0D, 300.0D)),

            // COX-2: high-crit netrunning instead of guaranteed 100% crits
            Map.entry("cox_2_cybersomatic_optimizer:quickhack_critical_chance", new BalanceRule(1.0D, 0.55D)),

            // Isometric Stabilizer: fair QoL cost instead of an absurd 40 capacity
            Map.entry("isometric_stabilizer:capacity", new BalanceRule(40.0D, 14.0D))
    );

    @Inject(method = "stat(Ljava/lang/String;Ljava/lang/String;D)D", at = @At("RETURN"), cancellable = true)
    private static void chromewarePlus$applyBaseBalance(
            String id,
            String key,
            double fallback,
            CallbackInfoReturnable<Double> cir
    ) {
        if (id == null || key == null) {
            return;
        }
        if (ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                && !ChromewarePlusConfig.SERVER.enableBaseChromeBalance.get()) {
            return;
        }
        BalanceRule rule = CHROMEWARE_PLUS$RULES.get(id + ":" + key);
        if (rule == null) {
            return;
        }
        double current = cir.getReturnValue();
        if (Math.abs(current - rule.stockDefault()) < 1.0E-4D) {
            cir.setReturnValue(rule.balancedValue());
        }
    }
}
