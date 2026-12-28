package com.chromewareplus;

import com.chromewareplus.combat.ArmorShred;
import com.chromewareplus.combat.CombatEvents;
import com.chromewareplus.combat.SlowedShot;
import com.chromewareplus.command.ProfileCommands;
import com.chromewareplus.config.ChromewarePlusConfig;
import com.chromewareplus.cyberware.ArmInspectManager;
import com.chromewareplus.cyberware.BlinkBoost;
import com.chromewareplus.cyberware.CyberClawsImplant;
import com.chromewareplus.item.ModItems;
import com.chromewareplus.madness.MadnessManager;
import com.chromewareplus.network.ModNetworking;
import com.chromewareplus.profile.CyberpunkAdvancementEvents;
import com.chromewareplus.profile.HiddenSanityManager;
import com.chromewareplus.profile.NeuralProfileAttachments;
import com.chromewareplus.profile.NeuralProfileEvents;
import com.chromewareplus.sound.ModSounds;
import com.chromewareplus.spark.SparkEventManager;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

// Selam breen, normalde AI kullanmak istemezdim ama eh, fazla tembelim, naparsın. -sole
// (Hi breen, I normally wouldn't have used AI, but eh, I'm too lazy, what can you do. -sole)
@Mod(ChromewarePlus.MOD_ID)
public final class ChromewarePlus {
    public static final String MOD_ID = "chromeware_plus";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ChromewarePlus(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.SERVER, ChromewarePlusConfig.SERVER_SPEC);
        modContainer.registerConfig(ModConfig.Type.CLIENT, ChromewarePlusConfig.CLIENT_SPEC);

        NeuralProfileAttachments.ATTACHMENTS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModSounds.SOUND_EVENTS.register(modEventBus);
        modEventBus.addListener(ModItems::onBuildCreativeTabs);
        modEventBus.addListener(ModNetworking::onRegisterPayloads);

        NeoForge.EVENT_BUS.addListener(NeuralProfileEvents::onPlayerLogin);
        NeoForge.EVENT_BUS.addListener(NeuralProfileEvents::onPlayerClone);
        NeoForge.EVENT_BUS.addListener(MadnessManager::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(MadnessManager::onPlayerDeath);
        NeoForge.EVENT_BUS.addListener(MadnessManager::onPlayerLogin);
        NeoForge.EVENT_BUS.addListener(MadnessManager::onPlayerClone);
        NeoForge.EVENT_BUS.addListener(MadnessManager::onPlayerLogout);
        NeoForge.EVENT_BUS.addListener(MadnessManager::onServerStopped);
        NeoForge.EVENT_BUS.addListener(CyberClawsImplant::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(CyberClawsImplant::onPlayerLogout);
        NeoForge.EVENT_BUS.addListener(CyberClawsImplant::onServerStopped);
        NeoForge.EVENT_BUS.addListener(BlinkBoost::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(ArmorShred::onServerTick);
        NeoForge.EVENT_BUS.addListener(ArmorShred::onServerStopped);
        NeoForge.EVENT_BUS.addListener(ArmInspectManager::onPlayerLogout);
        NeoForge.EVENT_BUS.addListener(ArmInspectManager::onServerStopped);
        NeoForge.EVENT_BUS.addListener(CombatEvents::onEntityJoinLevel);
        NeoForge.EVENT_BUS.addListener(CombatEvents::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(CombatEvents::onPlayerLogout);
        NeoForge.EVENT_BUS.addListener(CombatEvents::onServerTick);
        NeoForge.EVENT_BUS.addListener(CombatEvents::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(CombatEvents::onServerStopped);
        NeoForge.EVENT_BUS.addListener(SlowedShot::onStartTracking);
        NeoForge.EVENT_BUS.addListener(SlowedShot::onStopTracking);
        NeoForge.EVENT_BUS.addListener(SlowedShot::onServerTick);
        NeoForge.EVENT_BUS.addListener(SlowedShot::onLeaveLevel);
        NeoForge.EVENT_BUS.addListener(SlowedShot::onEntityTickPre);
        NeoForge.EVENT_BUS.addListener(SlowedShot::onEntityTickPost);
        NeoForge.EVENT_BUS.addListener(SparkEventManager::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(SparkEventManager::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(SparkEventManager::onPlayerLogout);
        NeoForge.EVENT_BUS.addListener(SparkEventManager::onServerStopped);
        NeoForge.EVENT_BUS.addListener(HiddenSanityManager::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(HiddenSanityManager::onLivingDeath);
        NeoForge.EVENT_BUS.addListener(HiddenSanityManager::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(HiddenSanityManager::onPlayerLogout);
        NeoForge.EVENT_BUS.addListener(HiddenSanityManager::onServerStopped);
        NeoForge.EVENT_BUS.addListener(CyberpunkAdvancementEvents::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(CyberpunkAdvancementEvents::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(CyberpunkAdvancementEvents::onLivingDeath);
        NeoForge.EVENT_BUS.addListener(CyberpunkAdvancementEvents::onBlockPlaced);
        NeoForge.EVENT_BUS.addListener(CyberpunkAdvancementEvents::onEntityInteract);
        NeoForge.EVENT_BUS.addListener(CyberpunkAdvancementEvents::onVillagerTrade);
        NeoForge.EVENT_BUS.addListener(CyberpunkAdvancementEvents::onSleepFinished);
        NeoForge.EVENT_BUS.addListener(CyberpunkAdvancementEvents::onItemTossed);
        NeoForge.EVENT_BUS.addListener(CyberpunkAdvancementEvents::onItemPickedUp);
        NeoForge.EVENT_BUS.addListener(CyberpunkAdvancementEvents::onPlayerLogout);
        NeoForge.EVENT_BUS.addListener(CyberpunkAdvancementEvents::onServerStopped);
        NeoForge.EVENT_BUS.addListener(ProfileCommands::onRegisterCommands);

        LOGGER.info("Create: Chromeware Plus initialized.");
    }
}
