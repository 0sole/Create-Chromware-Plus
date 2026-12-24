package com.chromewareplus.profile;

import com.chromewareplus.config.ChromewarePlusConfig;
import net.minecraft.util.RandomSource;

import java.util.EnumMap;
import java.util.Map;

/**
 * Weighted probability calculator for innate capacity, humanity resistance,
 * and server-only hidden psyche profiles.
 */
public final class NeuralProfileCalculator {
    private NeuralProfileCalculator() {}

    public static NeuralProfileData rollNewProfile(RandomSource random) {
        ChromewarePlusConfig.ServerConfig cfg = ChromewarePlusConfig.SERVER;

        // 1. Roll visible capacity tier & value
        Map<CapacityTier, Double> capacityWeights = new EnumMap<>(CapacityTier.class);
        for (CapacityTier tier : CapacityTier.values()) {
            capacityWeights.put(tier, cfg.capacityTiers.get(tier).weight().get());
        }
        CapacityTier capacityTier = weightedRoll(random, capacityWeights, CapacityTier.STANDARD);
        ChromewarePlusConfig.TierIntRange capRange = cfg.capacityTiers.get(capacityTier);
        int baseCapacity = randomIntInclusive(random, capRange.min().get(), capRange.max().get());

        // 2. Roll humanity drain resistance tier & multiplier (with optional bad-luck protection)
        Map<ResistanceTier, Double> resistanceWeights = new EnumMap<>(ResistanceTier.class);
        for (ResistanceTier tier : ResistanceTier.values()) {
            double weight = cfg.resistanceTiers.get(tier).weight().get();
            if (cfg.enableBadLuckProtection.get()
                    && capacityTier == CapacityTier.FRAGILE
                    && tier == ResistanceTier.UNSTABLE) {
                weight *= cfg.badLuckUnstableWeightFactor.get();
            }
            resistanceWeights.put(tier, weight);
        }
        ResistanceTier resistanceTier = weightedRoll(random, resistanceWeights, ResistanceTier.NORMAL);
        ChromewarePlusConfig.TierDoubleRange resRange = cfg.resistanceTiers.get(resistanceTier);
        double drainMultiplier = round2(randomDouble(random, resRange.min().get(), resRange.max().get()));

        // 3. Roll hidden psyche tier (mostly independent, with configurable soft coupling toward capacity rank)
        double bias = cfg.hiddenSoftCouplingBias.get();
        Map<HiddenPsycheTier, Double> hiddenWeights = new EnumMap<>(HiddenPsycheTier.class);
        for (HiddenPsycheTier tier : HiddenPsycheTier.values()) {
            double baseWeight = cfg.hiddenPsycheTiers.get(tier).weight().get();
            if (bias > 0.0D) {
                int rankDiff = Math.abs(tier.rank() - capacityTier.rank());
                // Same rank gets a slight boost, distant ranks get slightly attenuated according to bias
                double alignment = Math.max(0.0D, 1.0D - (rankDiff * 0.25D));
                double factor = (1.0D - bias) + (bias * (0.6D + 0.8D * alignment));
                baseWeight *= factor;
            }
            hiddenWeights.put(tier, baseWeight);
        }
        HiddenPsycheTier hiddenTier = weightedRoll(random, hiddenWeights, HiddenPsycheTier.BALANCED_MIND);
        ChromewarePlusConfig.HiddenTierRange hiddenRange = cfg.hiddenPsycheTiers.get(hiddenTier);
        double hiddenMax = round2(randomDouble(random, hiddenRange.minCapacity().get(), hiddenRange.maxCapacity().get()));
        double hiddenDrain = round2(randomDouble(random, hiddenRange.minDrain().get(), hiddenRange.maxDrain().get()));

        return new NeuralProfileData(
                capacityTier,
                baseCapacity,
                resistanceTier,
                drainMultiplier,
                hiddenTier,
                hiddenMax,
                hiddenMax,
                hiddenDrain,
                true
        );
    }

    public static <T extends Enum<T>> T weightedRoll(RandomSource random, Map<T, Double> weights, T fallback) {
        double totalWeight = 0.0D;
        for (double w : weights.values()) {
            if (w > 0.0D) {
                totalWeight += w;
            }
        }
        if (totalWeight <= 0.0D) {
            return fallback;
        }

        double roll = random.nextDouble() * totalWeight;
        double cumulative = 0.0D;
        T lastPositive = fallback;
        for (Map.Entry<T, Double> entry : weights.entrySet()) {
            double w = entry.getValue();
            if (w <= 0.0D) {
                continue;
            }
            lastPositive = entry.getKey();
            cumulative += w;
            if (roll < cumulative) {
                return entry.getKey();
            }
        }
        return lastPositive;
    }

    private static int randomIntInclusive(RandomSource random, int min, int max) {
        int lo = Math.min(min, max);
        int hi = Math.max(min, max);
        if (lo == hi) {
            return lo;
        }
        return lo + random.nextInt(hi - lo + 1);
    }

    private static double randomDouble(RandomSource random, double min, double max) {
        double lo = Math.min(min, max);
        double hi = Math.max(min, max);
        if (lo == hi) {
            return lo;
        }
        return lo + random.nextDouble() * (hi - lo);
    }

    private static double round2(double value) {
        return Math.round(value * 100.0D) / 100.0D;
    }
}
