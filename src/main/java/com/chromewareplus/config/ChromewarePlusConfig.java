package com.chromewareplus.config;

import com.chromewareplus.profile.CapacityTier;
import com.chromewareplus.profile.HiddenPsycheTier;
import com.chromewareplus.profile.ResistanceTier;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.apache.commons.lang3.tuple.Pair;

import java.util.EnumMap;
import java.util.Map;

public final class ChromewarePlusConfig {
    public static final ServerConfig SERVER;
    public static final ModConfigSpec SERVER_SPEC;

    static {
        Pair<ServerConfig, ModConfigSpec> pair = new ModConfigSpec.Builder().configure(ServerConfig::new);
        SERVER = pair.getLeft();
        SERVER_SPEC = pair.getRight();
    }

    private ChromewarePlusConfig() {}

    public static final class ServerConfig {
        public final ModConfigSpec.BooleanValue enableInnateProfile;
        public final ModConfigSpec.BooleanValue enableBadLuckProtection;
        public final ModConfigSpec.DoubleValue badLuckUnstableWeightFactor;
        public final ModConfigSpec.DoubleValue hiddenSoftCouplingBias;
        public final ModConfigSpec.BooleanValue resetProfileOnDeath;

        public final Map<CapacityTier, TierIntRange> capacityTiers = new EnumMap<>(CapacityTier.class);
        public final Map<ResistanceTier, TierDoubleRange> resistanceTiers = new EnumMap<>(ResistanceTier.class);
        public final Map<HiddenPsycheTier, HiddenTierRange> hiddenPsycheTiers = new EnumMap<>(HiddenPsycheTier.class);

        // Cyber Claws implant settings (modeled after Create: Chromeware's chromeware-implant-defaults.json)
        public final ModConfigSpec.IntValue clawsCapacity;
        public final ModConfigSpec.DoubleValue clawsDamage;
        public final ModConfigSpec.IntValue clawsCooldownTicks;
        public final ModConfigSpec.IntValue clawsChargeTicks;
        public final ModConfigSpec.DoubleValue clawsChargedDamageMultiplier;
        public final ModConfigSpec.IntValue clawsChargedCooldownTicks;
        public final ModConfigSpec.DoubleValue clawsMaxArmorPenalty;
        public final ModConfigSpec.DoubleValue clawsChargedArmorPenalty;
        public final ModConfigSpec.DoubleValue clawsBleedChance;
        public final ModConfigSpec.DoubleValue clawsStrainPerHit;
        public final ModConfigSpec.DoubleValue clawsLungeStrength;
        public final ModConfigSpec.IntValue clawsBloodlustCapacity;

        // Usage-driven Humanity & external symptoms balance
        public final ModConfigSpec.BooleanValue enableUsageDrivenHumanity;
        public final ModConfigSpec.DoubleValue installedHumanityLossMultiplier;
        public final ModConfigSpec.DoubleValue usageHumanityLossMultiplier;
        public final ModConfigSpec.BooleanValue enableExternalSymptoms;
        public final ModConfigSpec.BooleanValue enableBaseChromeBalance;

        // Delayed Hidden Sanity / Trauma & Medication Dependency
        public final ModConfigSpec.BooleanValue enableHiddenSanityEngine;
        public final ModConfigSpec.DoubleValue hiddenTraumaRateMultiplier;
        public final ModConfigSpec.DoubleValue hiddenRecoveryRateMultiplier;

        // Smart Link homing projectile guidance & damage trade-off
        public final ModConfigSpec.BooleanValue enableSmartLinkHoming;
        public final ModConfigSpec.DoubleValue smartLinkDamageMultiplier;
        public final ModConfigSpec.DoubleValue smartLinkLockRange;
        public final ModConfigSpec.DoubleValue smartLinkMaxTurnDegrees;
        public final ModConfigSpec.DoubleValue smartLinkLockConeDot;

        // Limitbreaker (Sandevistan Overdrive) rebalance
        public final ModConfigSpec.BooleanValue enableLimitbreakerRebalance;
        public final ModConfigSpec.DoubleValue minSpeedHeatRate;
        public final ModConfigSpec.DoubleValue maxSpeedHeatRate;
        public final ModConfigSpec.DoubleValue referenceSprintSpeed;
        public final ModConfigSpec.DoubleValue burnDamageMultiplier;
        public final ModConfigSpec.DoubleValue burnGrowthExponent;
        public final ModConfigSpec.DoubleValue maxBurnMaxHealthFraction;

        ServerConfig(ModConfigSpec.Builder builder) {
            builder.comment("General Neural Profile settings").push("general");
            enableInnateProfile = builder
                    .comment("If true, players receive a randomized innate capacity, humanity resistance, and hidden psyche profile on first join.")
                    .define("enableInnateProfile", true);
            enableBadLuckProtection = builder
                    .comment("Reduces the chance of rolling UNSTABLE humanity resistance when a player rolls FRAGILE capacity.")
                    .define("enableBadLuckProtection", true);
            badLuckUnstableWeightFactor = builder
                    .comment("Multiplier applied to UNSTABLE resistance weight when capacity is FRAGILE (0.0 = impossible, 0.5 = half chance).")
                    .defineInRange("badLuckUnstableWeightFactor", 0.5D, 0.0D, 1.0D);
            hiddenSoftCouplingBias = builder
                    .comment("How strongly the hidden psyche tier leans toward the visible capacity tier (0.0 = fully independent, 0.15 = 15% soft coupling).")
                    .defineInRange("hiddenSoftCouplingBias", 0.15D, 0.0D, 1.0D);
            resetProfileOnDeath = builder
                    .comment("If true, a player's innate profile is rerolled on death. Default false (permanent per player).")
                    .define("resetProfileOnDeath", false);
            builder.pop();

            // Chromeware 1.5.1 CyberwareCapacity.DEFAULT_LIMIT is 38 (plus advancements/frames/perks).
            builder.comment("Innate Cyberware Capacity tiers (calibrated to Create: Chromeware 1.5.1 default base limit of 38)")
                    .push("capacity_tiers");
            capacityTiers.put(CapacityTier.FRAGILE, defineIntTier(builder, "fragile", 10.0D, 28, 34));
            capacityTiers.put(CapacityTier.STANDARD, defineIntTier(builder, "standard", 55.0D, 36, 44));
            capacityTiers.put(CapacityTier.RESILIENT, defineIntTier(builder, "resilient", 23.0D, 48, 60));
            capacityTiers.put(CapacityTier.SUPERIOR, defineIntTier(builder, "superior", 10.0D, 66, 82));
            capacityTiers.put(CapacityTier.ANOMALY, defineIntTier(builder, "anomaly", 2.0D, 95, 120));
            builder.pop();

            builder.comment("Humanity drain resistance tiers (lower multiplier = humanity drains slower / harder to lose)")
                    .push("resistance_tiers");
            resistanceTiers.put(ResistanceTier.UNSTABLE, defineDoubleTier(builder, "unstable", 15.0D, 1.12D, 1.25D));
            resistanceTiers.put(ResistanceTier.NORMAL, defineDoubleTier(builder, "normal", 55.0D, 0.95D, 1.05D));
            resistanceTiers.put(ResistanceTier.TEMPERED, defineDoubleTier(builder, "tempered", 22.0D, 0.82D, 0.94D));
            resistanceTiers.put(ResistanceTier.IRON_WILLED, defineDoubleTier(builder, "iron_willed", 7.0D, 0.70D, 0.81D));
            resistanceTiers.put(ResistanceTier.UNYIELDING, defineDoubleTier(builder, "unyielding", 1.0D, 0.58D, 0.68D));
            builder.pop();

            builder.comment("Hidden Psyche tiers (server-only background value for future storyline & events)")
                    .push("hidden_psyche_tiers");
            hiddenPsycheTiers.put(HiddenPsycheTier.FRACTURED_MIND, defineHiddenTier(builder, "fractured_mind", 15.0D, 75.0D, 95.0D, 1.15D, 1.30D));
            hiddenPsycheTiers.put(HiddenPsycheTier.BALANCED_MIND, defineHiddenTier(builder, "balanced_mind", 55.0D, 100.0D, 125.0D, 0.95D, 1.05D));
            hiddenPsycheTiers.put(HiddenPsycheTier.STEADY_MIND, defineHiddenTier(builder, "steady_mind", 22.0D, 130.0D, 160.0D, 0.80D, 0.94D));
            hiddenPsycheTiers.put(HiddenPsycheTier.ABERRANT_CALM, defineHiddenTier(builder, "aberrant_calm", 7.0D, 170.0D, 210.0D, 0.65D, 0.79D));
            hiddenPsycheTiers.put(HiddenPsycheTier.VOID_ANCHOR, defineHiddenTier(builder, "void_anchor", 1.0D, 230.0D, 280.0D, 0.50D, 0.64D));
            builder.pop();

            builder.comment("Cyber Claws arm implant settings (calibrated alongside Create: Chromeware's Gorilla Arms & Mantis Blades)")
                    .push("cyber_claws");
            clawsCapacity = builder
                    .comment("Cyberware capacity cost per Cyber Claws implant (Gorilla Arms & Mantis Blades default to 4 each).")
                    .defineInRange("capacity", 6, 0, 1000);
            clawsDamage = builder
                    .comment("Base raw slash damage before enchantments, critical hits, and armor reduction.")
                    .defineInRange("damage", 9.5D, 0.5D, 1000.0D);
            clawsCooldownTicks = builder
                    .comment("Ticks between rapid slashes per arm (20 ticks = 1.0s; default 7 ticks = ~2.85 slashes/sec).")
                    .defineInRange("cooldownTicks", 7, 1, 200);
            clawsChargeTicks = builder
                    .comment("Ticks of holding the arm button to reach full Predatory Rend charge (Gorilla Arms defaults to 10).")
                    .defineInRange("chargeTicks", 10, 2, 100);
            clawsChargedDamageMultiplier = builder
                    .comment("Damage multiplier for a fully charged Predatory Lunge-Rend.")
                    .defineInRange("chargedDamageMultiplier", 1.65D, 1.0D, 10.0D);
            clawsChargedCooldownTicks = builder
                    .comment("Cooldown ticks after releasing a charged Predatory Lunge-Rend (default 20 = 1.0s).")
                    .defineInRange("chargedCooldownTicks", 20, 1, 400);
            clawsMaxArmorPenalty = builder
                    .comment("Maximum extra damage reduction against heavily armored targets on rapid slashes (0.55 = -55%).")
                    .defineInRange("maxArmorPenalty", 0.55D, 0.0D, 0.95D);
            clawsChargedArmorPenalty = builder
                    .comment("Maximum extra damage reduction against armored targets on a charged Predatory Rend (0.25 = -25%).")
                    .defineInRange("chargedArmorPenalty", 0.25D, 0.0D, 0.95D);
            clawsBleedChance = builder
                    .comment("Chance for rapid slashes to inflict Create: Chromeware's Bleed effect (charged Rend always bleeds).")
                    .defineInRange("bleedChance", 0.25D, 0.0D, 1.0D);
            clawsStrainPerHit = builder
                    .comment("Extra temporary Humanity strain per successful claw hit (in addition to Chromeware's armHit cost).")
                    .defineInRange("strainPerHit", 0.08D, 0.0D, 50.0D);
            clawsLungeStrength = builder
                    .comment("Forward predator pounce impulse when releasing a charged Predatory Rend.")
                    .defineInRange("lungeStrength", 0.72D, 0.0D, 3.0D);
            clawsBloodlustCapacity = builder
                    .comment("Extra cyberware capacity cost when the Bloodlust Actuator augment is fitted onto Cyber Claws.")
                    .defineInRange("bloodlustAugmentCapacity", 4, 0, 1000);
            builder.pop();

            builder.comment("Usage-driven Humanity rebalance: installing chrome feels mild at first, while actively USING chrome drains Humanity heavily.")
                    .push("humanity_balance");
            enableUsageDrivenHumanity = builder
                    .comment("If true, reduces passive installed-chrome Humanity loss and increases active-usage Humanity cost.")
                    .define("enableUsageDrivenHumanity", true);
            installedHumanityLossMultiplier = builder
                    .comment("Multiplier on within-capacity passive Humanity loss from installed chrome (0.50 = 50% lighter install penalty; overflow still punishes fully).")
                    .defineInRange("installedHumanityLossMultiplier", 0.50D, 0.05D, 2.0D);
            usageHumanityLossMultiplier = builder
                    .comment("Multiplier on Humanity drained when actively using cyberware implants (1.35 = 35% heavier usage burn than stock Chromeware).")
                    .defineInRange("usageHumanityLossMultiplier", 1.35D, 0.10D, 5.0D);
            enableExternalSymptoms = builder
                    .comment("If true, nearby players can visually notice sparks, eye twitches, and faint mechanical clicks on players with critically low Humanity.")
                    .define("enableExternalSymptoms", true);
            enableBaseChromeBalance = builder
                    .comment("If true, applies Create: Chromeware Plus's curated balance tweaks to outlier base Chromeware 1.5.1 implants (Berserk, Chrome Compressor, Kerenzikov/Defenzikov, Quantum Tuner/Axolotl, Chitin/Rara Avis/Epimorphic/Second Heart, COX-2, Isometric Stabilizer).")
                    .define("enableBaseChromeBalance", true);
            builder.pop();

            builder.comment("Delayed Hidden Sanity / Trauma accumulation and medication dependency system.")
                    .push("hidden_sanity");
            enableHiddenSanityEngine = builder
                    .comment("If true, darkness, hostile crowds, unprovoked slaughter sprees, and chrome usage silently accumulate latent trauma that settles over time into Hidden Psyche, eventually causing immunosuppressant dependency until chrome is reduced or stress is avoided.")
                    .define("enableHiddenSanityEngine", true);
            hiddenTraumaRateMultiplier = builder
                    .comment("Global multiplier on how quickly latent mental trauma accumulates from darkness, crowds, kills, and chrome usage.")
                    .defineInRange("hiddenTraumaRateMultiplier", 1.0D, 0.0D, 5.0D);
            hiddenRecoveryRateMultiplier = builder
                    .comment("Global multiplier on how quickly Hidden Psyche recovers in well-lit, calm, low-chrome conditions.")
                    .defineInRange("hiddenRecoveryRateMultiplier", 1.0D, 0.1D, 5.0D);
            builder.pop();

            builder.comment("Smart Link hand implant: real mid-air curving homing guidance for arrows & gun bullets, balanced by reduced weapon damage.")
                    .push("smart_link");
            enableSmartLinkHoming = builder
                    .comment("If true, Smart Link steers fired arrows and supported gun bullets mid-air toward nearby targets in front of the shot.")
                    .define("enableSmartLinkHoming", true);
            smartLinkDamageMultiplier = builder
                    .comment("Damage multiplier for ranged & firearm shots while Smart Link is installed (0.80 = -20% weapon damage trade-off for homing).")
                    .defineInRange("damageMultiplier", 0.80D, 0.25D, 1.50D);
            smartLinkLockRange = builder
                    .comment("Maximum target acquisition distance in blocks for Smart Link homing shots.")
                    .defineInRange("lockRange", 48.0D, 8.0D, 128.0D);
            smartLinkMaxTurnDegrees = builder
                    .comment("Base maximum steering turn angle (degrees per tick) for curving projectiles (scales smoothly for fast gun bullets).")
                    .defineInRange("maxTurnDegrees", 16.0D, 2.0D, 60.0D);
            smartLinkLockConeDot = builder
                    .comment("Minimum dot product between shot direction and target direction to lock on (0.86 = ~30 deg cone).")
                    .defineInRange("lockConeDot", 0.86D, 0.50D, 0.99D);
            builder.pop();

            builder.comment("Sandevistan Limitbreaker (Overdrive) speed-scaled heating and gentler overheat burn rebalance.")
                    .push("limitbreaker");
            enableLimitbreakerRebalance = builder
                    .comment("If true, Limitbreaker heats up based on movement speed (slow when still, fast when sprinting/blinking) and deals smoother overheat burn damage.")
                    .define("enableLimitbreakerRebalance", true);
            minSpeedHeatRate = builder
                    .comment("Heat buildup multiplier while standing still (0.35 = 65% slower heat buildup when stationary).")
                    .defineInRange("minSpeedHeatRate", 0.35D, 0.05D, 1.5D);
            maxSpeedHeatRate = builder
                    .comment("Heat buildup multiplier at extreme sprint / Fast-Forward / Blink speed.")
                    .defineInRange("maxSpeedHeatRate", 1.85D, 0.5D, 4.0D);
            referenceSprintSpeed = builder
                    .comment("Horizontal speed (blocks/tick) at which Limitbreaker heats at normal 1.0x rate (vanilla sprint is ~0.24-0.28).")
                    .defineInRange("referenceSprintSpeed", 0.24D, 0.05D, 2.0D);
            burnDamageMultiplier = builder
                    .comment("Base multiplier applied to Limitbreaker overheat health damage (Humanity strain remains untouched).")
                    .defineInRange("burnDamageMultiplier", 0.50D, 0.05D, 2.0D);
            burnGrowthExponent = builder
                    .comment("Damping exponent on Chromeware's exponential overheat growth (1.0 = vanilla 2^sec insta-kill, 0.58 = smooth escalating burn).")
                    .defineInRange("burnGrowthExponent", 0.58D, 0.25D, 1.0D);
            maxBurnMaxHealthFraction = builder
                    .comment("Maximum fraction of max HP that Limitbreaker overheat can deal per second (0.18 = 18% max HP/sec cap).")
                    .defineInRange("maxBurnMaxHealthFraction", 0.18D, 0.02D, 1.0D);
            builder.pop();
        }

        private static TierIntRange defineIntTier(ModConfigSpec.Builder builder, String name, double weight, int min, int max) {
            builder.push(name);
            ModConfigSpec.DoubleValue w = builder.defineInRange("weight", weight, 0.0D, 10000.0D);
            ModConfigSpec.IntValue minVal = builder.defineInRange("min", min, 1, 10000);
            ModConfigSpec.IntValue maxVal = builder.defineInRange("max", max, 1, 10000);
            builder.pop();
            return new TierIntRange(w, minVal, maxVal);
        }

        private static TierDoubleRange defineDoubleTier(ModConfigSpec.Builder builder, String name, double weight, double min, double max) {
            builder.push(name);
            ModConfigSpec.DoubleValue w = builder.defineInRange("weight", weight, 0.0D, 10000.0D);
            ModConfigSpec.DoubleValue minVal = builder.defineInRange("minMultiplier", min, 0.05D, 5.0D);
            ModConfigSpec.DoubleValue maxVal = builder.defineInRange("maxMultiplier", max, 0.05D, 5.0D);
            builder.pop();
            return new TierDoubleRange(w, minVal, maxVal);
        }

        private static HiddenTierRange defineHiddenTier(
                ModConfigSpec.Builder builder, String name, double weight,
                double minCap, double maxCap, double minDrain, double maxDrain
        ) {
            builder.push(name);
            ModConfigSpec.DoubleValue w = builder.defineInRange("weight", weight, 0.0D, 10000.0D);
            ModConfigSpec.DoubleValue minC = builder.defineInRange("minMaxPsyche", minCap, 1.0D, 10000.0D);
            ModConfigSpec.DoubleValue maxC = builder.defineInRange("maxMaxPsyche", maxCap, 1.0D, 10000.0D);
            ModConfigSpec.DoubleValue minD = builder.defineInRange("minDrainMultiplier", minDrain, 0.05D, 5.0D);
            ModConfigSpec.DoubleValue maxD = builder.defineInRange("maxDrainMultiplier", maxDrain, 0.05D, 5.0D);
            builder.pop();
            return new HiddenTierRange(w, minC, maxC, minD, maxD);
        }
    }

    public record TierIntRange(
            ModConfigSpec.DoubleValue weight,
            ModConfigSpec.IntValue min,
            ModConfigSpec.IntValue max
    ) {}

    public record TierDoubleRange(
            ModConfigSpec.DoubleValue weight,
            ModConfigSpec.DoubleValue min,
            ModConfigSpec.DoubleValue max
    ) {}

    public record HiddenTierRange(
            ModConfigSpec.DoubleValue weight,
            ModConfigSpec.DoubleValue minCapacity,
            ModConfigSpec.DoubleValue maxCapacity,
            ModConfigSpec.DoubleValue minDrain,
            ModConfigSpec.DoubleValue maxDrain
    ) {}
}
