package com.chromewareplus.client;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.yggdrasil.ProfileResult;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.neoforged.fml.loading.FMLEnvironment;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Dev-only ({@code !FMLEnvironment.production}) helper that resolves the real Mojang skin
 * for the dev test account (set by the {@code client} run in build.gradle) when running offline via {@code gradlew runClient}.
 * Completely inert in production builds.
 */
public final class DevSkinResolver {
    private static final String DEV_NAME = System.getProperty("chromeware_plus.devSkin.name");
    private static final String DEV_MOJANG_UUID = System.getProperty("chromeware_plus.devSkin.uuid");

    private static final AtomicBoolean FETCH_STARTED = new AtomicBoolean(false);
    private static volatile PlayerSkin resolvedSkin;

    private DevSkinResolver() {}

    public static PlayerSkin resolve(AbstractClientPlayer player) {
        if (FMLEnvironment.production || player == null || DEV_NAME == null || DEV_MOJANG_UUID == null) {
            return null;
        }
        GameProfile profile = player.getGameProfile();
        if (profile == null || !DEV_NAME.equalsIgnoreCase(profile.getName())) {
            return null;
        }
        if (resolvedSkin != null) {
            return resolvedSkin;
        }
        if (FETCH_STARTED.compareAndSet(false, true)) {
            Minecraft mc = Minecraft.getInstance();
            CompletableFuture.runAsync(() -> {
                try {
                    ProfileResult result = mc.getMinecraftSessionService().fetchProfile(UUID.fromString(DEV_MOJANG_UUID), false);
                    if (result != null && result.profile() != null) {
                        mc.getSkinManager().getOrLoad(result.profile()).thenAccept(skin -> {
                            if (skin != null) {
                                resolvedSkin = skin;
                            }
                        });
                    }
                } catch (Throwable ignored) {
                    // Offline or Mojang session server unreachable — silently keep default skin
                }
            }, Util.backgroundExecutor());
        }
        return resolvedSkin;
    }
}
