package com.chromewareplus.network;

import com.chromewareplus.ChromewarePlus;
import com.chromewareplus.client.ArmInspectClient;
import com.chromewareplus.client.MadnessClientHandler;
import com.chromewareplus.client.SmartLinkClientHandler;
import com.chromewareplus.client.SparkClientHandler;
import com.chromewareplus.combat.SlowedShot;
import com.chromewareplus.cyberware.ArmInspectManager;
import com.chromewareplus.madness.MadnessEventPayload;
import com.chromewareplus.spark.SparkEventPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetworking {
    private ModNetworking() {}

    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(ChromewarePlus.MOD_ID).versioned("1");
        registrar.playToClient(
                SparkEventPayload.TYPE,
                SparkEventPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> SparkClientHandler.handle(payload))
        );
        registrar.playToServer(
                ArmInspectRequestPayload.TYPE,
                ArmInspectRequestPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer sp) {
                        ArmInspectManager.handleRequest(sp);
                    }
                })
        );
        registrar.playToClient(
                ArmInspectBroadcastPayload.TYPE,
                ArmInspectBroadcastPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> ArmInspectClient.handleBroadcast(payload))
        );
        registrar.playToClient(
                MadnessEventPayload.TYPE,
                MadnessEventPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> MadnessClientHandler.handle(payload))
        );
        registrar.playToClient(
                SmartLinkTargetPayload.TYPE,
                SmartLinkTargetPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> SmartLinkClientHandler.handle(payload))
        );
        registrar.playToClient(
                SlowedShotPayload.TYPE,
                SlowedShotPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> SlowedShot.handle(payload))
        );
        registrar.playToClient(
                SlowedShotPathPayload.TYPE,
                SlowedShotPathPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> SlowedShot.handle(payload))
        );
    }
}
