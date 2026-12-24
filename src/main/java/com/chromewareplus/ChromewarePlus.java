package com.chromewareplus;

import com.chromewareplus.combat.CombatEvents;
import com.chromewareplus.command.ProfileCommands;
import com.chromewareplus.config.ChromewarePlusConfig;
import com.chromewareplus.item.ModItems;
import com.chromewareplus.network.ModNetworking;
import com.chromewareplus.profile.NeuralProfileAttachments;
import com.chromewareplus.profile.NeuralProfileEvents;
import com.chromewareplus.spark.SparkEventManager;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(ChromewarePlus.MOD_ID)
public final class ChromewarePlus {
    public static final String MOD_ID = "chromeware_plus";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ChromewarePlus(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.SERVER, ChromewarePlusConfig.SERVER_SPEC);

        NeuralProfileAttachments.ATTACHMENTS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        modEventBus.addListener(ModItems::onBuildCreativeTabs);
        modEventBus.addListener(ModNetworking::onRegisterPayloads);

        NeoForge.EVENT_BUS.addListener(NeuralProfileEvents::onPlayerLogin);
        NeoForge.EVENT_BUS.addListener(NeuralProfileEvents::onPlayerClone);
        NeoForge.EVENT_BUS.addListener(CombatEvents::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(SparkEventManager::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(ProfileCommands::onRegisterCommands);

        LOGGER.info("Create: Chromeware Plus initialized.");
    }
}
