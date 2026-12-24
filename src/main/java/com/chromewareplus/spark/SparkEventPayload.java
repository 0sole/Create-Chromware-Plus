package com.chromewareplus.spark;

import com.chromewareplus.ChromewarePlus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Lightweight server->client packet sent ONLY to the affected player.
 */
public record SparkEventPayload(
        int eventId,
        int durationTicks,
        int auxSlot,
        String subjectName
) implements CustomPacketPayload {

    public static final Type<SparkEventPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, "spark_event"));

    public static final StreamCodec<ByteBuf, SparkEventPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SparkEventPayload::eventId,
            ByteBufCodecs.VAR_INT, SparkEventPayload::durationTicks,
            ByteBufCodecs.VAR_INT, SparkEventPayload::auxSlot,
            ByteBufCodecs.STRING_UTF8, SparkEventPayload::subjectName,
            SparkEventPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
