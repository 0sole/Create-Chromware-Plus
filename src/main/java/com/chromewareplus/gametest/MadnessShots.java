package com.chromewareplus.gametest;

import com.chromeware.cyberware.CyberwareItems;
import com.chromeware.surgery.Sockets;
import com.chromewareplus.ChromewarePlus;
import com.chromewareplus.madness.MadnessManager;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.io.File;
import java.util.function.Consumer;

/**
 * Records two Madness runs (Turkish, then English) frame by frame in a fresh world, then closes the game.
 * Run with {@code gradlew runClient -PnoLocalTestMods -Pshots}. Not packed into the jar.
 */
@EventBusSubscriber(modid = ChromewarePlus.MOD_ID, value = Dist.CLIENT)
public final class MadnessShots {
    private static final boolean ACTIVE = System.getProperty("chromeware_plus.shots") != null;
    private static final int RUN_TICKS = 220;
    /** World generation makes the first seconds stutter. */
    private static final int START_AT = 260;
    private static final int KILL_AT = 70;
    private static final int RECORDED_TICKS = 330;

    private static boolean created;
    private static int run;
    private static int timer;
    private static boolean due;

    private MadnessShots() {}

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!ACTIVE) {
            return;
        }
        if (!created) {
            if (minecraft.screen instanceof TitleScreen && minecraft.getOverlay() == null) {
                created = true;
                String name = "madness_" + System.currentTimeMillis();
                minecraft.createWorldOpenFlows().createFreshLevel(name,
                        new LevelSettings(name, GameType.CREATIVE, false, Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                        new WorldOptions(2077L, false, false), WorldPresets::createNormalWorldDimensions, minecraft.screen);
            }
            return;
        }
        if (minecraft.player == null || minecraft.getOverlay() != null) {
            return;
        }
        if (minecraft.screen instanceof PauseScreen) {
            minecraft.setScreen(null);
        }
        timer++;
        if (timer == 1) {
            minecraft.options.pauseOnLostFocus = false;
            // Second run: English at the automatic GUI scale
            minecraft.options.guiScale().set(run == 0 ? 2 : 0);
            minecraft.resizeDisplay();
            onServer(player -> {
                ItemStack implant = CyberwareItems.SANDEVISTAN.toStack();
                if (run == 0) {
                    Sockets.put(player, Sockets.fitting(implant).getFirst(), implant);
                }
                player.serverLevel().setDayTime(run == 0 ? 6000L : 14000L);
                player.setXRot(4.0F);
                // Kills in Creative do not count for Madness
                player.setGameMode(GameType.SURVIVAL);
            });
        } else if (timer == START_AT) {
            onServer(player -> MadnessManager.start(player, RUN_TICKS));
        } else if (timer == START_AT + KILL_AT) {
            onServer(player -> {
                Husk husk = EntityType.HUSK.create(player.serverLevel());
                husk.setPos(player.position().add(player.getLookAngle().scale(4.0D)));
                player.serverLevel().addFreshEntity(husk);
                husk.hurt(player.damageSources().playerAttack(player), 1000.0F);
            });
        } else if (timer == START_AT + RECORDED_TICKS + 60) {
            timer = 0;
            if (++run == 2) {
                minecraft.stop();
                return;
            }
            minecraft.getLanguageManager().setSelected("en_us");
            minecraft.options.languageCode = "en_us";
            minecraft.reloadResourcePacks();
        }
        due = timer >= START_AT && timer < START_AT + RECORDED_TICKS;
    }

    @SubscribeEvent
    public static void onFrame(RenderFrameEvent.Post event) {
        if (!due) {
            return;
        }
        due = false;
        Minecraft minecraft = Minecraft.getInstance();
        File folder = new File(minecraft.gameDirectory, "frames" + run);
        folder.mkdirs();
        File file = new File(folder, String.format("%04d.png", timer - START_AT));
        var image = Screenshot.takeScreenshot(minecraft.getMainRenderTarget());
        Util.ioPool().execute(() -> {
            try (image) {
                image.writeToFile(file);
            } catch (Exception e) {
                ChromewarePlus.LOGGER.error("Could not write {}", file, e);
            }
        });
    }

    private static void onServer(Consumer<ServerPlayer> action) {
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }
}
