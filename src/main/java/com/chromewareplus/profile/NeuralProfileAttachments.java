package com.chromewareplus.profile;

import com.chromewareplus.ChromewarePlus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

public final class NeuralProfileAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ChromewarePlus.MOD_ID);

    /**
     * Server-side persistent neural profile.
     * Intentionally NOT synced automatically so hidden psyche values never leak to clients.
     */
    public static final Supplier<AttachmentType<NeuralProfileData>> NEURAL_PROFILE = ATTACHMENTS.register(
            "neural_profile",
            () -> AttachmentType.builder(() -> NeuralProfileData.UNINITIALIZED)
                    .serialize(NeuralProfileData.CODEC)
                    .copyOnDeath()
                    .build()
    );

    private NeuralProfileAttachments() {}
}
