package com.chromewareplus.network;

import com.chromewareplus.ChromewarePlus;
import com.chromewareplus.client.SparkClientHandler;
import com.chromewareplus.spark.SparkEventPayload;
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
    }
}
