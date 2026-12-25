package com.chromewareplus.profile;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Per-player innate neural profile calculated on first join.
 * Hidden psyche fields are intentionally never synced to the client.
 */
public record NeuralProfileData(
        CapacityTier capacityTier,
        int baseCapacity,
        ResistanceTier resistanceTier,
        double humanityDrainMultiplier,
        HiddenPsycheTier hiddenPsycheTier,
        double hiddenPsycheMax,
        double hiddenPsycheCurrent,
        double hiddenPsycheDrainMultiplier,
        boolean initialized
) {
    public static final NeuralProfileData UNINITIALIZED = new NeuralProfileData(
            CapacityTier.STANDARD,
            38,
            ResistanceTier.NORMAL,
            1.0D,
            HiddenPsycheTier.BALANCED_MIND,
            100.0D,
            100.0D,
            1.0D,
            false
    );

    public static final Codec<NeuralProfileData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            CapacityTier.CODEC.fieldOf("capacity_tier").forGetter(NeuralProfileData::capacityTier),
            Codec.INT.fieldOf("base_capacity").forGetter(NeuralProfileData::baseCapacity),
            ResistanceTier.CODEC.fieldOf("resistance_tier").forGetter(NeuralProfileData::resistanceTier),
            Codec.DOUBLE.fieldOf("humanity_drain_multiplier").forGetter(NeuralProfileData::humanityDrainMultiplier),
            HiddenPsycheTier.CODEC.fieldOf("hidden_psyche_tier").forGetter(NeuralProfileData::hiddenPsycheTier),
            Codec.DOUBLE.fieldOf("hidden_psyche_max").forGetter(NeuralProfileData::hiddenPsycheMax),
            Codec.DOUBLE.fieldOf("hidden_psyche_current").forGetter(NeuralProfileData::hiddenPsycheCurrent),
            Codec.DOUBLE.fieldOf("hidden_psyche_drain_multiplier").forGetter(NeuralProfileData::hiddenPsycheDrainMultiplier),
            Codec.BOOL.fieldOf("initialized").forGetter(NeuralProfileData::initialized)
    ).apply(instance, NeuralProfileData::new));

    public NeuralProfileData withHiddenPsycheCurrent(double nextValue) {
        double clamped = Math.max(0.0D, Math.min(hiddenPsycheMax, nextValue));
        return new NeuralProfileData(
                capacityTier,
                baseCapacity,
                resistanceTier,
                humanityDrainMultiplier,
                hiddenPsycheTier,
                hiddenPsycheMax,
                clamped,
                hiddenPsycheDrainMultiplier,
                initialized
        );
    }

    public NeuralProfileData withHiddenPsycheDelta(double delta) {
        return withHiddenPsycheCurrent(hiddenPsycheCurrent + delta);
    }

    public double hiddenPsycheRatio() {
        if (hiddenPsycheMax <= 0.0D) {
            return 0.0D;
        }
        return Math.max(0.0D, Math.min(1.0D, hiddenPsycheCurrent / hiddenPsycheMax));
    }
}
