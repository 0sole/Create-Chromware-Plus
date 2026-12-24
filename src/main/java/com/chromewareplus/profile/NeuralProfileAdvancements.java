package com.chromewareplus.profile;

import com.chromewareplus.ChromewarePlus;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Grants Cyberpunk 2077 / Edgerunners inspired advancements based on the player's rolled Neural Profile.
 */
public final class NeuralProfileAdvancements {
    private static final ResourceLocation ROOT = ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, "root");
    private static final ResourceLocation BUILT_DIFFERENT = ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, "built_different");
    private static final ResourceLocation CHROME_OVER_FLESH = ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, "chrome_over_flesh");
    private static final ResourceLocation EDGE_OF_THE_BLADE = ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, "edge_of_the_blade");
    private static final ResourceLocation AFTERLIFE_LEGEND = ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, "afterlife_legend");

    private NeuralProfileAdvancements() {}

    public static void grantForProfile(ServerPlayer player, NeuralProfileData profile) {
        if (!profile.initialized()) {
            return;
        }

        award(player, ROOT);

        if (profile.capacityTier() == CapacityTier.ANOMALY) {
            award(player, BUILT_DIFFERENT);
        } else if (profile.capacityTier() == CapacityTier.FRAGILE) {
            award(player, EDGE_OF_THE_BLADE);
        }

        if (profile.resistanceTier() == ResistanceTier.UNYIELDING) {
            award(player, CHROME_OVER_FLESH);
        }

        boolean legendaryCombo = profile.capacityTier() == CapacityTier.ANOMALY
                && (profile.resistanceTier() == ResistanceTier.UNYIELDING
                || profile.hiddenPsycheTier() == HiddenPsycheTier.VOID_ANCHOR);
        if (legendaryCombo) {
            award(player, AFTERLIFE_LEGEND);
        }
    }

    private static void award(ServerPlayer player, ResourceLocation id) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        AdvancementHolder holder = server.getAdvancements().get(id);
        if (holder == null) {
            return;
        }
        AdvancementProgress progress = player.getAdvancements().getOrStartProgress(holder);
        if (progress.isDone()) {
            return;
        }
        for (String criterion : progress.getRemainingCriteria()) {
            player.getAdvancements().award(holder, criterion);
        }
    }
}
