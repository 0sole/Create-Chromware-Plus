package com.chromewareplus.profile;

import com.chromeware.cyberware.PlayerData;
import com.chromewareplus.ChromewarePlus;
import com.chromewareplus.config.ChromewarePlusConfig;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

public final class NeuralProfileEvents {
    private NeuralProfileEvents() {}

    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                || !ChromewarePlusConfig.SERVER.enableInnateProfile.get()) {
            return;
        }

        NeuralProfileData existing = player.getData(NeuralProfileAttachments.NEURAL_PROFILE);
        if (!existing.initialized()) {
            NeuralProfileData rolled = NeuralProfileCalculator.rollNewProfile(player.getRandom());
            applyProfile(player, rolled);
            ChromewarePlus.LOGGER.debug(
                    "Assigned innate neural profile to {}: capacity={} ({}), resistance={} ({}x), hidden={} ({} max, {}x)",
                    player.getScoreboardName(),
                    rolled.baseCapacity(),
                    rolled.capacityTier().getSerializedName(),
                    rolled.resistanceTier().getSerializedName(),
                    rolled.humanityDrainMultiplier(),
                    rolled.hiddenPsycheTier().getSerializedName(),
                    rolled.hiddenPsycheMax(),
                    rolled.hiddenPsycheDrainMultiplier()
            );
        } else {
            restoreCapacityIfUnset(player, existing);
            // Idempotently ensure root & innate tier advancements are present (e.g. after rename/save import)
            NeuralProfileAdvancements.grantForProfile(player, existing);
        }
    }

    public static void onPlayerClone(PlayerEvent.Clone event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                || !ChromewarePlusConfig.SERVER.enableInnateProfile.get()) {
            return;
        }
        if (event.isWasDeath() && ChromewarePlusConfig.SERVER.resetProfileOnDeath.get()) {
            NeuralProfileData rerolled = NeuralProfileCalculator.rollNewProfile(player.getRandom());
            applyProfile(player, rerolled);
        } else {
            NeuralProfileData current = player.getData(NeuralProfileAttachments.NEURAL_PROFILE);
            if (current.initialized()) {
                restoreCapacityIfUnset(player, current);
            }
        }
    }

    public static void applyProfile(ServerPlayer player, NeuralProfileData profile) {
        player.setData(NeuralProfileAttachments.NEURAL_PROFILE, profile);
        syncCapacityToChromeware(player, profile);
        NeuralProfileAdvancements.grantForProfile(player, profile);
    }

    /** Keeps a capacity that an admin or another mod changed; only fills it in when no custom limit is stored. */
    private static void restoreCapacityIfUnset(ServerPlayer player, NeuralProfileData profile) {
        if (!player.getData(PlayerData.CAPACITY_CUSTOM_LIMIT)) {
            syncCapacityToChromeware(player, profile);
        }
    }

    public static void syncCapacityToChromeware(ServerPlayer player, NeuralProfileData profile) {
        player.setData(PlayerData.CAPACITY_LIMIT, profile.baseCapacity());
        player.setData(PlayerData.CAPACITY_CUSTOM_LIMIT, true);
    }
}
