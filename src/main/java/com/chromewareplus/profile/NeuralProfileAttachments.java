package com.chromewareplus.profile;

import com.chromewareplus.ChromewarePlus;
import com.chromewareplus.cyberware.CyberClawsState;
import com.chromewareplus.madness.MadnessState;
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

    /**
     * Server-side delayed mental trauma & medication dependency pool (never synced to clients).
     */
    public static final Supplier<AttachmentType<HiddenTraumaData>> HIDDEN_TRAUMA = ATTACHMENTS.register(
            "hidden_trauma",
            () -> AttachmentType.builder(() -> HiddenTraumaData.EMPTY)
                    .serialize(HiddenTraumaData.CODEC)
                    .copyOnDeath()
                    .build()
    );

    /**
     * Deployed & cooldown state for Cyber Claws arm implants (synced to clients).
     */
    public static final Supplier<AttachmentType<CyberClawsState>> CLAWS_STATE = ATTACHMENTS.register(
            "claws_state",
            () -> AttachmentType.builder(() -> CyberClawsState.EMPTY)
                    .serialize(CyberClawsState.CODEC)
                    .sync(CyberClawsState.STREAM_CODEC)
                    .build()
    );

    /**
     * Independent "Delilik" (Madness / Edgerunner Fury) state synced to self and nearby players.
     */
    public static final Supplier<AttachmentType<MadnessState>> MADNESS_STATE = ATTACHMENTS.register(
            "madness_state",
            () -> AttachmentType.builder(() -> MadnessState.INACTIVE)
                    .serialize(MadnessState.CODEC)
                    .sync(MadnessState.STREAM_CODEC)
                    .build()
    );

    private NeuralProfileAttachments() {}
}
