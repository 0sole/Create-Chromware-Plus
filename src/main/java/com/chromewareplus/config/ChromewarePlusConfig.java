package com.chromewareplus.config;

import com.chromewareplus.profile.CapacityTier;
import com.chromewareplus.profile.HiddenPsycheTier;
import com.chromewareplus.profile.ResistanceTier;
import com.chromewareplus.spark.SparkEventType;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.apache.commons.lang3.tuple.Pair;

import java.util.EnumMap;
import java.util.Map;

public final class ChromewarePlusConfig {
    public static final ServerConfig SERVER;
    public static final ModConfigSpec SERVER_SPEC;
    public static final ClientConfig CLIENT;
    public static final ModConfigSpec CLIENT_SPEC;

    static {
        Pair<ServerConfig, ModConfigSpec> pair = new ModConfigSpec.Builder().configure(ServerConfig::new);
        SERVER = pair.getLeft();
        SERVER_SPEC = pair.getRight();

        Pair<ClientConfig, ModConfigSpec> clientPair = new ModConfigSpec.Builder().configure(ClientConfig::new);
        CLIENT = clientPair.getLeft();
        CLIENT_SPEC = clientPair.getRight();
    }

    private ChromewarePlusConfig() {}

    // --- Safe client accessibility readers (never throw before client config load) ---

    public static boolean reduceFlashes() {
        return CLIENT_SPEC.isLoaded() && CLIENT.reduceFlashes.get();
    }

    public static float cameraShakeIntensity() {
        return CLIENT_SPEC.isLoaded() ? CLIENT.cameraShakeIntensity.get().floatValue() : 1.0F;
    }

    public static float madnessTintIntensity() {
        return CLIENT_SPEC.isLoaded() ? CLIENT.madnessTintIntensity.get().floatValue() : 1.0F;
    }

    public static float madnessLaughVolume() {
        return CLIENT_SPEC.isLoaded() ? CLIENT.madnessLaughVolume.get().floatValue() : 1.0F;
    }

    public static boolean madnessWords() {
        return !CLIENT_SPEC.isLoaded() || CLIENT.madnessWords.get();
    }

    public static int madnessWordsDensity() {
        return CLIENT_SPEC.isLoaded() ? CLIENT.madnessWordsDensity.get() : 70;
    }

    public static boolean madnessShake() {
        return !CLIENT_SPEC.isLoaded() || CLIENT.madnessShake.get();
    }

    public static float sparkShaderIntensity() {
        float base = CLIENT_SPEC.isLoaded() ? CLIENT.sparkShaderIntensity.get().floatValue() : 1.0F;
        return reduceFlashes() ? base * 0.45F : base;
    }

    public static float blackoutMaxOpacity() {
        float base = CLIENT_SPEC.isLoaded() ? CLIENT.blackoutMaxOpacity.get().floatValue() : 0.94F;
        return reduceFlashes() ? Math.min(base, 0.42F) : base;
    }

    // --- Safe Spark readers (defaults apply before the server config loads) ---

    /** 0.0 when Sparks are switched off. */
    public static double sparkFrequency() {
        if (!SERVER_SPEC.isLoaded()) {
            return 1.0D;
        }
        return SERVER.enableSparks.get() ? SERVER.sparkFrequencyMultiplier.get() : 0.0D;
    }

    public static boolean sparkEventEnabled(SparkEventType type) {
        return !SERVER_SPEC.isLoaded() || SERVER.sparkEvents.get(type).get();
    }

    public static boolean showSmartLinkLockHighlight() {
        return !CLIENT_SPEC.isLoaded() || CLIENT.showSmartLinkLockHighlight.get();
    }

    public static boolean smartLinkMarker() {
        return !CLIENT_SPEC.isLoaded() || CLIENT.smartLinkMarker.get();
    }

    public static final class ClientConfig {
        public final ModConfigSpec.BooleanValue reduceFlashes;
        public final ModConfigSpec.DoubleValue cameraShakeIntensity;
        public final ModConfigSpec.DoubleValue madnessTintIntensity;
        public final ModConfigSpec.DoubleValue madnessLaughVolume;
        public final ModConfigSpec.BooleanValue madnessWords;
        public final ModConfigSpec.IntValue madnessWordsDensity;
        public final ModConfigSpec.BooleanValue madnessShake;
        public final ModConfigSpec.DoubleValue sparkShaderIntensity;
        public final ModConfigSpec.DoubleValue blackoutMaxOpacity;
        public final ModConfigSpec.BooleanValue showSmartLinkLockHighlight;
        public final ModConfigSpec.BooleanValue smartLinkMarker;

        ClientConfig(ModConfigSpec.Builder builder) {
            builder.comment("Accessibility & visual comfort settings (client-side only; does not affect server gameplay)")
                    .push("accessibility");
            reduceFlashes = builder
                    .comment("Photosensitivity safe mode: disables rapid Madness ending flicker, softens kill flashes, caps Micro-Blackout darkening to a mild veil, and softens Spark psychosis distortion pulses.")
                    .define("reduceFlashes", false);
            cameraShakeIntensity = builder
                    .comment("Intensity multiplier for neurological camera twitches and 1st-person hand tremor during Spark events (0.0 = completely off, 1.0 = full).")
                    .defineInRange("cameraShakeIntensity", 1.0D, 0.0D, 1.0D);
            madnessTintIntensity = builder
                    .comment("Intensity multiplier for the golden-amber Madness screen wash, peripheral vignette, and comedown fade (0.0 = off, 1.0 = full).")
                    .defineInRange("madnessTintIntensity", 1.0D, 0.0D, 1.0D);
            madnessLaughVolume = builder
                    .comment("Independent volume multiplier for Madness onset, distant manic background laughter, kill chuckles, and fade cues (0.0 = mute, 1.0 = default).")
                    .defineInRange("madnessLaughVolume", 1.0D, 0.0D, 1.5D);
            madnessWords = builder
                    .comment("If true, words surface all over the screen during Madness.")
                    .define("madnessWords", true);
            madnessWordsDensity = builder
                    .comment("How many Madness words are on the screen at once (0 = none, 70 = default, 100 = crowded).")
                    .defineInRange("madnessWordsDensity", 70, 0, 100);
            madnessShake = builder
                    .comment("If true, the camera shakes lightly during Madness. Also scaled by cameraShakeIntensity and Minecraft's Distortion Effects option.")
                    .define("madnessShake", true);
            sparkShaderIntensity = builder
                    .comment("Intensity multiplier for native Chromeware psychosis distortion pulses triggered by Spark events (0.0 = disable distortion pulses, 1.0 = full).")
                    .defineInRange("sparkShaderIntensity", 1.0D, 0.0D, 1.0D);
            blackoutMaxOpacity = builder
                    .comment("Maximum screen darkness opacity during Micro-Blackout dissociation (0.0 = no blackout overlay, 0.94 = default; capped at 0.42 when reduceFlashes is true).")
                    .defineInRange("blackoutMaxOpacity", 0.94D, 0.0D, 0.95D);
            showSmartLinkLockHighlight = builder
                    .comment("If true, Smart Link highlights the entity your next shot goes to via Create: Chromeware's native Kiroshi highlight while holding a ranged weapon or gun.")
                    .define("showSmartLinkLockHighlight", true);
            smartLinkMarker = builder
                    .comment("If true, a rotating frame on the screen marks the entity your next Smart Link shot goes to.")
                    .define("smartLinkMarker", true);
            builder.pop();
        }
    }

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
        public final ModConfigSpec.IntValue armorRipperCapacity;
        public final ModConfigSpec.DoubleValue armorRipperPenaltyMultiplier;
        public final ModConfigSpec.DoubleValue armorRipperShredPerHit;
        public final ModConfigSpec.DoubleValue armorRipperMaxShred;
        public final ModConfigSpec.IntValue armorRipperShredTicks;
        public final ModConfigSpec.IntValue bioSiphonCapacity;
        public final ModConfigSpec.DoubleValue bioSiphonHitHeal;
        public final ModConfigSpec.DoubleValue bioSiphonKillHeal;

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

        // Independent "Delilik" (Madness / Edgerunner Fury) mechanic
        public final ModConfigSpec.BooleanValue enableMadness;
        public final ModConfigSpec.DoubleValue madnessHumanityThreshold;
        public final ModConfigSpec.DoubleValue madnessBaseChance;
        public final ModConfigSpec.DoubleValue madnessMaxChance;
        public final ModConfigSpec.IntValue madnessBaseDurationSeconds;
        public final ModConfigSpec.IntValue madnessKillExtensionSeconds;
        public final ModConfigSpec.IntValue madnessMaxDurationSeconds;
        public final ModConfigSpec.IntValue madnessRefractoryCooldownSeconds;
        public final ModConfigSpec.DoubleValue madnessSpeedBonus;
        public final ModConfigSpec.DoubleValue madnessAttackSpeedBonus;
        public final ModConfigSpec.DoubleValue madnessDamageBonus;
        public final ModConfigSpec.DoubleValue madnessHumanityDrainMultiplier;
        public final ModConfigSpec.DoubleValue madnessCooldownReduction;
        public final ModConfigSpec.BooleanValue madnessCrashEnabled;

        // Smart Link homing projectile guidance & damage trade-off
        public final ModConfigSpec.BooleanValue enableSmartLinkHoming;
        public final ModConfigSpec.IntValue smartLinkCapacity;
        public final ModConfigSpec.DoubleValue smartLinkDamageMultiplier;
        public final ModConfigSpec.DoubleValue smartLinkLockRange;
        public final ModConfigSpec.DoubleValue smartLinkMaxTurnDegrees;
        public final ModConfigSpec.DoubleValue smartLinkLockConeDot;
        public final ModConfigSpec.DoubleValue smartLinkSpeedMultiplier;
        public final ModConfigSpec.DoubleValue smartLinkMinCruiseSpeed;
        public final ModConfigSpec.DoubleValue smartLinkMaxCruiseSpeed;
        public final ModConfigSpec.DoubleValue smartLinkCurveKickDegrees;
        public final ModConfigSpec.IntValue smartLinkGazeMemoryTicks;
        public final ModConfigSpec.DoubleValue smartLinkDriftBelowHumanity;
        public final ModConfigSpec.DoubleValue smartLinkDriftLongestPause;
        public final ModConfigSpec.DoubleValue smartLinkDriftShortestPause;
        public final ModConfigSpec.DoubleValue smartLinkDriftSeconds;
        public final ModConfigSpec.DoubleValue smartLinkDriftMaxChance;

        // Spark hallucination engine
        public final ModConfigSpec.BooleanValue enableSparks;
        public final ModConfigSpec.DoubleValue sparkFrequencyMultiplier;
        public final Map<SparkEventType, ModConfigSpec.BooleanValue> sparkEvents = new EnumMap<>(SparkEventType.class);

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

            // Chromeware 1.5.5 CyberwareCapacity.DEFAULT_LIMIT is 38 (plus advancements/frames/perks).
            builder.comment("Innate Cyberware Capacity tiers (calibrated to Create: Chromeware 1.5.5 default base limit of 38)")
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
            armorRipperCapacity = builder
                    .comment("Extra cyberware capacity cost of the Armor Ripper augment.")
                    .defineInRange("armorRipperCapacity", 4, 0, 1000);
            armorRipperPenaltyMultiplier = builder
                    .comment("Armor Ripper multiplies the claws' damage penalty against armor by this (0.5 = half the penalty).")
                    .defineInRange("armorRipperPenaltyMultiplier", 0.5D, 0.0D, 1.0D);
            armorRipperShredPerHit = builder
                    .comment("Share of the target's armor Armor Ripper cracks with each claw hit (0.08 = -8%).")
                    .defineInRange("armorRipperShredPerHit", 0.08D, 0.0D, 1.0D);
            armorRipperMaxShred = builder
                    .comment("Most armor Armor Ripper can crack in total (0.40 = -40%).")
                    .defineInRange("armorRipperMaxShred", 0.40D, 0.0D, 1.0D);
            armorRipperShredTicks = builder
                    .comment("Ticks (20 = 1s) until cracked armor recovers after the last claw hit.")
                    .defineInRange("armorRipperShredTicks", 100, 1, 1200);
            bioSiphonCapacity = builder
                    .comment("Extra cyberware capacity cost of the Bio-Siphon augment.")
                    .defineInRange("bioSiphonCapacity", 5, 0, 1000);
            bioSiphonHitHeal = builder
                    .comment("Health Bio-Siphon restores when claws hit an enemy that is already bleeding, at most twice a second (1.0 = half a heart).")
                    .defineInRange("bioSiphonHitHeal", 0.5D, 0.0D, 20.0D);
            bioSiphonKillHeal = builder
                    .comment("Health Bio-Siphon restores when claws kill an enemy (2.0 = one heart).")
                    .defineInRange("bioSiphonKillHeal", 2.0D, 0.0D, 20.0D);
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
                    .comment("If true, applies Create: Chromeware Plus's curated balance tweaks to outlier base Chromeware 1.5.5 implants (Berserk, Chrome Compressor, Kerenzikov/Defenzikov, Quantum Tuner/Axolotl, Chitin/Rara Avis/Epimorphic/Second Heart, COX-2, Isometric Stabilizer).")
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

            builder.comment("Independent 'Delilik' (Madness / Edgerunner Fury) mechanic — completely separate from Chromeware's 0%-Humanity Cyberpsychosis.")
                    .push("madness");
            enableMadness = builder
                    .comment("If true, killing living entities while below the Humanity threshold has a scaling chance to trigger Madness.")
                    .define("enableMadness", true);
            madnessHumanityThreshold = builder
                    .comment("Maximum Humanity % at which Madness can begin triggering on kills (default 60.0 = below 60% Humanity).")
                    .defineInRange("humanityThreshold", 60.0D, 5.0D, 100.0D);
            madnessBaseChance = builder
                    .comment("Base Madness trigger probability per kill just below the Humanity threshold (0.005 = 0.5%).")
                    .defineInRange("baseChance", 0.005D, 0.0001D, 1.0D);
            madnessMaxChance = builder
                    .comment("Maximum base Madness trigger probability per kill as Humanity approaches 0% (0.08 = 8.0%).")
                    .defineInRange("maxChance", 0.08D, 0.001D, 1.0D);
            madnessBaseDurationSeconds = builder
                    .comment("Initial duration of Madness in seconds upon triggering (default 8s).")
                    .defineInRange("baseDurationSeconds", 8, 2, 120);
            madnessKillExtensionSeconds = builder
                    .comment("Extra seconds added to Madness remaining duration for every living kill while active (default +4s).")
                    .defineInRange("killExtensionSeconds", 4, 0, 60);
            madnessMaxDurationSeconds = builder
                    .comment("Maximum remaining Madness duration cap in seconds (0 = uncapped, default 45s).")
                    .defineInRange("maxDurationSeconds", 45, 0, 600);
            madnessRefractoryCooldownSeconds = builder
                    .comment("Cooldown in seconds after a Madness episode ends before it can naturally re-trigger (default 30s).")
                    .defineInRange("refractoryCooldownSeconds", 30, 0, 600);
            madnessSpeedBonus = builder
                    .comment("Multiplicative movement speed bonus during Madness (0.20 = +20%).")
                    .defineInRange("speedBonus", 0.20D, 0.0D, 2.0D);
            madnessAttackSpeedBonus = builder
                    .comment("Multiplicative attack speed bonus during Madness for melee weapons and arm implants (0.25 = +25%).")
                    .defineInRange("attackSpeedBonus", 0.25D, 0.0D, 2.0D);
            madnessDamageBonus = builder
                    .comment("Multiplicative damage bonus during Madness for melee, arm implants, bows, and firearms (0.25 = +25%).")
                    .defineInRange("damageBonus", 0.25D, 0.0D, 3.0D);
            madnessHumanityDrainMultiplier = builder
                    .comment("Multiplier applied to implant Humanity consumption during Madness (0.45 = -55% Humanity cost).")
                    .defineInRange("humanityDrainMultiplier", 0.45D, 0.0D, 1.0D);
            madnessCooldownReduction = builder
                    .comment("Cooldown reduction applied to all Chromeware implants during Madness (0.35 = -35% cooldowns).")
                    .defineInRange("cooldownReduction", 0.35D, 0.0D, 0.75D);
            madnessCrashEnabled = builder
                    .comment("If true, surviving Madness ends with a brief comedown crash (Slowness/Weakness + delayed hidden trauma rebound).")
                    .define("crashEnabled", true);
            builder.pop();

            builder.comment("Smart Link hand implant: gaze-locked, slowed, visibly curving ('falsolu') homing guidance for arrows & gun bullets, balanced by reduced weapon damage.")
                    .push("smart_link");
            enableSmartLinkHoming = builder
                    .comment("If true, Smart Link locks onto the target you look at and slows/curves fired arrows and supported gun bullets toward it.")
                    .define("enableSmartLinkHoming", true);
            smartLinkCapacity = builder
                    .comment("Cyberware capacity used by Smart Link.")
                    .defineInRange("capacity", 10, 0, 100);
            smartLinkDamageMultiplier = builder

                    .comment("Damage multiplier for ranged & firearm shots while Smart Link is installed (0.80 = -20% weapon damage trade-off for homing).")
                    .defineInRange("damageMultiplier", 0.80D, 0.25D, 1.50D);
            smartLinkLockRange = builder
                    .comment("Maximum gaze target-lock distance in blocks for Smart Link.")
                    .defineInRange("lockRange", 48.0D, 8.0D, 128.0D);
            smartLinkMaxTurnDegrees = builder
                    .comment("Base maximum steering turn angle (degrees per tick) for curving projectiles toward the locked target.")
                    .defineInRange("maxTurnDegrees", 18.0D, 4.0D, 60.0D);
            smartLinkLockConeDot = builder
                    .comment("Tight gaze tolerance dot product for small targets near your look ray (0.992 = ~7 deg tight gaze cone).")
                    .defineInRange("lockConeDot", 0.992D, 0.90D, 0.999D);
            smartLinkSpeedMultiplier = builder
                    .comment("Speed multiplier applied to locked Smart Link projectiles so their curved flight is clearly visible (0.45 = 45% speed).")
                    .defineInRange("projectileSpeedMultiplier", 0.45D, 0.15D, 1.0D);
            smartLinkMinCruiseSpeed = builder
                    .comment("Minimum cruise speed (blocks/tick) for slowed Smart Link projectiles.")
                    .defineInRange("minCruiseSpeed", 0.58D, 0.25D, 2.0D);
            smartLinkMaxCruiseSpeed = builder
                    .comment("Maximum cruise speed cap (blocks/tick) so even high-velocity gun bullets visibly cruise and curve mid-air.")
                    .defineInRange("maxCruiseSpeed", 1.05D, 0.40D, 4.0D);
            smartLinkCurveKickDegrees = builder
                    .comment("Initial sideways/upward curve kick ('falso' arc in degrees) added when firing straight at a locked target so every shot visibly arcs.")
                    .defineInRange("curveKickDegrees", 24.0D, 0.0D, 50.0D);
            smartLinkGazeMemoryTicks = builder
                    .comment("Ticks (20 = 1s) that Smart Link remembers the entity you just looked at, letting you flick sideways/upward to curve shots while it stays in sight.")
                    .defineInRange("gazeMemoryTicks", 24, 4, 100);
            smartLinkDriftBelowHumanity = builder
                    .comment("Below this Humanity (percent) Smart Link's target slips to bystanders for a moment now and then. Cyberpsychosis counts as 0 Humanity. In Madness it keeps hopping. Immunosuppressants stop it. 0 turns all of this off.")
                    .defineInRange("driftBelowHumanity", 60.0D, 0.0D, 100.0D);
            smartLinkDriftLongestPause = builder
                    .comment("Average seconds between two slips right below driftBelowHumanity, varied by 25%. Only time with a locked target counts.")
                    .defineInRange("driftLongestPause", 90.0D, 1.0D, 3600.0D);
            smartLinkDriftShortestPause = builder
                    .comment("Average seconds between two slips at 0 Humanity and in Cyberpsychosis, varied by 25%.")
                    .defineInRange("driftShortestPause", 20.0D, 1.0D, 3600.0D);
            smartLinkDriftSeconds = builder
                    .comment("Average length of a slip in seconds, varied by 20%.")
                    .defineInRange("driftSeconds", 2.5D, 0.2D, 60.0D);
            smartLinkDriftMaxChance = builder
                    .comment("Chance that a hop during a slip or in Madness lands on a wrong target instead of the locked one. 0 turns all of this off.")
                    .defineInRange("driftMaxChance", 0.5D, 0.0D, 1.0D);
            builder.pop();

            builder.comment("Spark hallucination events. Admin command /cwplus spark trigger ignores these switches.")
                    .push("spark");
            enableSparks = builder
                    .comment("If false, no Spark hallucination ever triggers on its own.")
                    .define("enableSparks", true);
            sparkFrequencyMultiplier = builder
                    .comment("How often Sparks occur (0.5 = about half as often, 1.0 = default, 2.0 = about twice as often, 0.0 = never).")
                    .defineInRange("frequencyMultiplier", 1.0D, 0.0D, 5.0D);
            builder.comment("Turn individual Spark events on or off.").push("events");
            for (SparkEventType type : SparkEventType.values()) {
                sparkEvents.put(type, builder.define(type.serializedName(), true));
            }
            builder.pop();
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
