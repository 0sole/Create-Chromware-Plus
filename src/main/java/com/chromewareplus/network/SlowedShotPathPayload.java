package com.chromewareplus.network;

import com.chromewareplus.ChromewarePlus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** Where the slowed shots a player can see are this tick ({@code combat.SlowedShot}). */
public record SlowedShotPathPayload(List<Point> points) implements CustomPacketPayload {
    public record Point(int entityId, double x, double y, double z) {
        static final StreamCodec<ByteBuf, Point> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Point::entityId,
                ByteBufCodecs.DOUBLE, Point::x,
                ByteBufCodecs.DOUBLE, Point::y,
                ByteBufCodecs.DOUBLE, Point::z,
                Point::new
        );
    }

    public static final Type<SlowedShotPathPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, "slowed_shot_path"));

    public static final StreamCodec<ByteBuf, SlowedShotPathPayload> STREAM_CODEC =
            Point.STREAM_CODEC.apply(ByteBufCodecs.list()).map(SlowedShotPathPayload::new, SlowedShotPathPayload::points);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
