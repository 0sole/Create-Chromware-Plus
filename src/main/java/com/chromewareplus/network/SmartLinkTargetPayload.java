package com.chromewareplus.network;

import com.chromewareplus.ChromewarePlus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Who the player's next Smart Link shot goes to ({@code combat.SmartLinkTarget}). */
public record SmartLinkTargetPayload(int entityId, boolean drifted) implements CustomPacketPayload {
    public static final int NO_TARGET = -1;

    public static final Type<SmartLinkTargetPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, "smart_link_target"));

    public static final StreamCodec<ByteBuf, SmartLinkTargetPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SmartLinkTargetPayload::entityId,
            ByteBufCodecs.BOOL, SmartLinkTargetPayload::drifted,
            SmartLinkTargetPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
