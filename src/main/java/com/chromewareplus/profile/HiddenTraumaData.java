package com.chromewareplus.profile;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Server-only persistent latent mental trauma & medication-dependency state.
 * Never synced to clients: trauma quietly accumulates in {@code latentTrauma} while the player
 * feels fine, then settles in delayed waves into {@link NeuralProfileData#hiddenPsycheCurrent()}.
 */
public record HiddenTraumaData(
        double latentTrauma,
        boolean medicationDependent,
        long lastStressTick,
        long calmTicks
) {
    public static final HiddenTraumaData EMPTY = new HiddenTraumaData(0.0D, false, 0L, 0L);

    public static final Codec<HiddenTraumaData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.DOUBLE.optionalFieldOf("latent_trauma", 0.0D).forGetter(HiddenTraumaData::latentTrauma),
            Codec.BOOL.optionalFieldOf("medication_dependent", false).forGetter(HiddenTraumaData::medicationDependent),
            Codec.LONG.optionalFieldOf("last_stress_tick", 0L).forGetter(HiddenTraumaData::lastStressTick),
            Codec.LONG.optionalFieldOf("calm_ticks", 0L).forGetter(HiddenTraumaData::calmTicks)
    ).apply(instance, HiddenTraumaData::new));

    public HiddenTraumaData addTrauma(double amount, long nowTick) {
        if (amount <= 0.0D) {
            return this;
        }
        return new HiddenTraumaData(
                Math.min(250.0D, latentTrauma + amount),
                medicationDependent,
                nowTick,
                0L
        );
    }

    public HiddenTraumaData withLatentTrauma(double next) {
        return new HiddenTraumaData(Math.max(0.0D, Math.min(250.0D, next)), medicationDependent, lastStressTick, calmTicks);
    }

    public HiddenTraumaData withMedicationDependent(boolean dependent) {
        return new HiddenTraumaData(latentTrauma, dependent, lastStressTick, calmTicks);
    }

    public HiddenTraumaData withCalmProgress(double nextLatent, long addedCalmTicks) {
        return new HiddenTraumaData(Math.max(0.0D, nextLatent), medicationDependent, lastStressTick, calmTicks + addedCalmTicks);
    }
}
