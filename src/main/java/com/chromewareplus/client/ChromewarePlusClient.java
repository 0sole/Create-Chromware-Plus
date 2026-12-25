package com.chromewareplus.client;

import com.chromewareplus.ChromewarePlus;
import com.chromewareplus.cyberware.CyberClawsImplant;
import com.chromewareplus.item.ChromewareStyleTooltips;
import com.chromewareplus.item.ModItems;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = ChromewarePlus.MOD_ID, value = Dist.CLIENT)
public final class ChromewarePlusClient {
    private ChromewarePlusClient() {}

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        CyberClawsAnimation.registerFactories();
    }

    @SubscribeEvent
    public static void onRegisterClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(CyberClawsItemRenderer.extensions(), ModItems.CYBER_CLAWS.get());
    }

    @SubscribeEvent
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(
                VanillaGuiLayers.CROSSHAIR,
                ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, "spark_glitch_overlay"),
                SparkHudOverlay.INSTANCE
        );
    }

    @SubscribeEvent
    public static void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) rm -> {
            CyberClawsMesh.invalidate();
            CyberClawsClientRenderer.clearMorphCache();
        });
    }

    @SubscribeEvent
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skinModel : event.getSkins()) {
            if (event.getSkin(skinModel) instanceof PlayerRenderer renderer) {
                renderer.addLayer(new CyberClawsRenderLayer(renderer));
            }
        }
    }

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(ArmInspectClient.INSPECT_KEY);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        SparkClientHandler.clientTick();
        CyberClawsAnimation.tickAll();
        ArmInspectClient.clientTick();
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        SparkClientHandler.onRenderHand(event);
    }

    @SubscribeEvent
    public static void onRenderLivingPre(RenderLivingEvent.Pre<?, ?> event) {
        SparkClientHandler.onRenderLivingPre(event);
    }

    @SubscribeEvent
    public static void onRenderLivingPost(RenderLivingEvent.Post<?, ?> event) {
        SparkClientHandler.onRenderLivingPost(event);
    }

    @SubscribeEvent
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        SparkClientHandler.onComputeCameraAngles(event);
    }

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        if (event.getItemStack().is(ModItems.CLAWS_BLOODLUST.get())) {
            var tooltip = event.getToolTip();
            ChromewareStyleTooltips.addBlank(tooltip);
            tooltip.add(ChromewareStyleTooltips.statLine("0s", ChromewareStyleTooltips.GOOD, "tooltip.chromeware_plus.claws_bloodlust.reset"));
            tooltip.add(ChromewareStyleTooltips.statLine("100%", ChromewareStyleTooltips.GOOD, "tooltip.chromeware_plus.claws_bloodlust.bleed"));
            ChromewareStyleTooltips.addCapacity(tooltip, CyberClawsImplant.bloodlustCapacityCost());
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        SparkClientHandler.clear();
        CyberClawsClientRenderer.clearMorphCache();
        ArmInspectClient.clear();
    }
}
