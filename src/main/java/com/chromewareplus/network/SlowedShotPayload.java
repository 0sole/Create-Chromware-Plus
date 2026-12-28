package com.chromewareplus.network;

import com.chromewareplus.ChromewarePlus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Tells clients that Smart Link slowed a shot down, and how fast it was before ({@code combat.SlowedShot}). */
public record SlowedShotPayload(int entityId, double originalSpeed) implements CustomPacketPayload {
    public static final Type<SlowedShotPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, "slowed_shot"));

    public static final StreamCodec<ByteBuf, SlowedShotPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SlowedShotPayload::entityId,
            ByteBufCodecs.DOUBLE, SlowedShotPayload::originalSpeed,
            SlowedShotPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
