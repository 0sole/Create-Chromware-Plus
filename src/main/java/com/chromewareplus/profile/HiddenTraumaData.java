package com.chromewareplus.profile;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Server-only persistent latent mental trauma, trauma-flavor memory, and medication-dependency state.
 * Never synced to clients: trauma quietly accumulates in {@code latentTrauma} while the player
 * feels fine, then settles in delayed waves into {@link NeuralProfileData#hiddenPsycheCurrent()}.
 *
 * <p>The three flavor weights ({@code violenceWeight}, {@code isolationWeight}, {@code chromeWeight})
 * remember <em>how</em> the player's mind was worn down, subtly shaping which Spark hallucinations
 * surface as Hidden Sanity fractures.
 */
public record HiddenTraumaData(
        double latentTrauma,
        boolean medicationDependent,
        long lastStressTick,
        long calmTicks,
        double violenceWeight,
        double isolationWeight,
        double chromeWeight
) {
    public enum TraumaSource {
        VIOLENCE,
        ISOLATION,
        CHROME
    }

    public static final HiddenTraumaData EMPTY = new HiddenTraumaData(0.0D, false, 0L, 0L, 0.0D, 0.0D, 0.0D);

    public static final Codec<HiddenTraumaData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.DOUBLE.optionalFieldOf("latent_trauma", 0.0D).forGetter(HiddenTraumaData::latentTrauma),
            Codec.BOOL.optionalFieldOf("medication_dependent", false).forGetter(HiddenTraumaData::medicationDependent),
            Codec.LONG.optionalFieldOf("last_stress_tick", 0L).forGetter(HiddenTraumaData::lastStressTick),
            Codec.LONG.optionalFieldOf("calm_ticks", 0L).forGetter(HiddenTraumaData::calmTicks),
            Codec.DOUBLE.optionalFieldOf("violence_weight", 0.0D).forGetter(HiddenTraumaData::violenceWeight),
            Codec.DOUBLE.optionalFieldOf("isolation_weight", 0.0D).forGetter(HiddenTraumaData::isolationWeight),
            Codec.DOUBLE.optionalFieldOf("chrome_weight", 0.0D).forGetter(HiddenTraumaData::chromeWeight)
    ).apply(instance, HiddenTraumaData::new));

    public HiddenTraumaData addTrauma(double amount, long nowTick) {
        return addTrauma(amount, null, nowTick);
    }

    public HiddenTraumaData addTrauma(double amount, TraumaSource source, long nowTick) {
        if (amount <= 0.0D) {
            return this;
        }
        double nextV = violenceWeight;
        double nextI = isolationWeight;
        double nextC = chromeWeight;
        if (source == TraumaSource.VIOLENCE) {
            nextV = Math.min(100.0D, nextV + amount * 1.15D);
        } else if (source == TraumaSource.ISOLATION) {
            nextI = Math.min(100.0D, nextI + amount * 1.35D);
        } else if (source == TraumaSource.CHROME) {
            nextC = Math.min(100.0D, nextC + amount * 1.25D);
        }
        return new HiddenTraumaData(
                Math.min(250.0D, latentTrauma + amount),
                medicationDependent,
                nowTick,
                0L,
                nextV,
                nextI,
                nextC
        );
    }

    public HiddenTraumaData withLatentTrauma(double next) {
        return new HiddenTraumaData(
                Math.max(0.0D, Math.min(250.0D, next)),
                medicationDependent,
                lastStressTick,
                calmTicks,
                violenceWeight,
                isolationWeight,
                chromeWeight
        );
    }

    public HiddenTraumaData withMedicationDependent(boolean dependent) {
        return new HiddenTraumaData(
                latentTrauma,
                dependent,
                lastStressTick,
                calmTicks,
                violenceWeight,
                isolationWeight,
                chromeWeight
        );
    }

    public HiddenTraumaData withCalmProgress(double nextLatent, long addedCalmTicks) {
        // Sustained calm recovery slowly fades trauma-flavor memory as well
        double decay = 0.25D;
        return new HiddenTraumaData(
                Math.max(0.0D, nextLatent),
                medicationDependent,
                lastStressTick,
                calmTicks + addedCalmTicks,
                Math.max(0.0D, violenceWeight - decay),
                Math.max(0.0D, isolationWeight - decay),
                Math.max(0.0D, chromeWeight - decay)
        );
    }

    public double violenceAffinity() {
        double total = violenceWeight + isolationWeight + chromeWeight;
        if (total < 4.0D) {
            return 0.0D;
        }
        return Math.min(1.0D, (violenceWeight / total) * Math.min(1.0D, violenceWeight / 18.0D));
    }

    public double isolationAffinity() {
        double total = violenceWeight + isolationWeight + chromeWeight;
        if (total < 4.0D) {
            return 0.0D;
        }
        return Math.min(1.0D, (isolationWeight / total) * Math.min(1.0D, isolationWeight / 18.0D));
    }

    public double chromeAffinity() {
        double total = violenceWeight + isolationWeight + chromeWeight;
        if (total < 4.0D) {
            return 0.0D;
        }
        return Math.min(1.0D, (chromeWeight / total) * Math.min(1.0D, chromeWeight / 18.0D));
    }
}
