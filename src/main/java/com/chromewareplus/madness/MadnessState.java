package com.chromewareplus.madness;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Synced entity attachment representing a player's active independent Madness ("Delilik" / Fury) state.
 * Synced to both self and tracking players so 3rd-person visual symptoms (manic eyes / golden sparks)
 * and client-side HUD / hallucination suppression stay 100% consistent in multiplayer.
 */
public record MadnessState(
        boolean active,
        int remainingTicks,
        int maxTicks,
        int kills
) {
    public static final MadnessState INACTIVE = new MadnessState(false, 0, 0, 0);

    public static final Codec<MadnessState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("active", false).forGetter(MadnessState::active),
            Codec.INT.optionalFieldOf("remaining_ticks", 0).forGetter(MadnessState::remainingTicks),
            Codec.INT.optionalFieldOf("max_ticks", 0).forGetter(MadnessState::maxTicks),
            Codec.INT.optionalFieldOf("kills", 0).forGetter(MadnessState::kills)
    ).apply(instance, MadnessState::new));

    public static final StreamCodec<ByteBuf, MadnessState> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, MadnessState::active,
            ByteBufCodecs.VAR_INT, MadnessState::remainingTicks,
            ByteBufCodecs.VAR_INT, MadnessState::maxTicks,
            ByteBufCodecs.VAR_INT, MadnessState::kills,
            MadnessState::new
    );
}
