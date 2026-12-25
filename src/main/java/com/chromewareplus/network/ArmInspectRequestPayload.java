package com.chromewareplus.network;

import com.chromewareplus.ChromewarePlus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Client-to-server request sent when the player presses the Arm Implant Inspect key (default: H).
 */
public record ArmInspectRequestPayload() implements CustomPacketPayload {
    public static final ArmInspectRequestPayload INSTANCE = new ArmInspectRequestPayload();

    public static final Type<ArmInspectRequestPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, "arm_inspect_request"));

    public static final StreamCodec<ByteBuf, ArmInspectRequestPayload> STREAM_CODEC =
            StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
