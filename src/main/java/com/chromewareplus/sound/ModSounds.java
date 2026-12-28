package com.chromewareplus.sound;

import com.chromewareplus.ChromewarePlus;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Custom sound events for Create: Chromeware Plus (Madness / Edgerunner Fury audio cues).
 * All clips live under {@code assets/chromeware_plus/sounds/madness/*.ogg} and can be freely
 * replaced via standard Minecraft resource packs.
 */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(Registries.SOUND_EVENT, ChromewarePlus.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> MADNESS_START = register("madness_start");
    public static final DeferredHolder<SoundEvent, SoundEvent> MADNESS_LAUGH = register("madness_laugh");
    public static final DeferredHolder<SoundEvent, SoundEvent> MADNESS_EXTEND = register("madness_extend");
    public static final DeferredHolder<SoundEvent, SoundEvent> MADNESS_END = register("madness_end");

    private ModSounds() {}

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, name);
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(id));
    }
}
