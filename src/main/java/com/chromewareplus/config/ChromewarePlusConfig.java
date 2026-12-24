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
