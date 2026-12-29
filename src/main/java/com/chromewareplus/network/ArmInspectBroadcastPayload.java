package com.chromewareplus.network;

import com.chromewareplus.ChromewarePlus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server-to-client broadcast notifying all tracking clients (and the player themselves)
 * to play an arm cyberware inspect animation + synced audio/particle cues.
 */
public record ArmInspectBroadcastPayload(int entityId, byte kind) implements CustomPacketPayload {
    public static final byte KIND_GORILLA = 1;
    public static final byte KIND_MANTIS = 2;
    public static final byte KIND_CLAWS = 3;
    public static final byte KIND_MONOWIRE = 4;

    public static final Type<ArmInspectBroadcastPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, "arm_inspect_broadcast"));

    public static final StreamCodec<ByteBuf, ArmInspectBroadcastPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ArmInspectBroadcastPayload::entityId,
            ByteBufCodecs.BYTE, ArmInspectBroadcastPayload::kind,
            ArmInspectBroadcastPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
