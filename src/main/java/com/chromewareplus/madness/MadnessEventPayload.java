package com.chromewareplus.madness;

import com.chromewareplus.ChromewarePlus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Lightweight server->client transition notification for the independent Madness ("Delilik") state:
 * drives immediate audio cues (onset surge, distant manic laughs, kill-extension chuckles, comedown exhale)
 * and screen tint transitions without polling NBT every tick.
 */
public record MadnessEventPayload(
        int kind,
        int remainingTicks,
        int maxTicks,
        int kills
) implements CustomPacketPayload {

    public static final int KIND_START = 0;
    public static final int KIND_EXTEND = 1;
    public static final int KIND_END_SURVIVED = 2;
    public static final int KIND_END_ABORTED = 3;

    public static final Type<MadnessEventPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, "madness_event"));

    public static final StreamCodec<ByteBuf, MadnessEventPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MadnessEventPayload::kind,
            ByteBufCodecs.VAR_INT, MadnessEventPayload::remainingTicks,
            ByteBufCodecs.VAR_INT, MadnessEventPayload::maxTicks,
            ByteBufCodecs.VAR_INT, MadnessEventPayload::kills,
            MadnessEventPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
