package com.chromewareplus.item;

import com.chromewareplus.config.ChromewarePlusConfig;
import net.minecraft.world.item.Item;

/**
 * Smart Link Hand Implant item.
 * Installed into the Hands slot via Create: Chromeware's Surgery / Installing pipeline.
 * Steers fired arrows and supported gun bullets mid-air toward nearby targets in exchange for lower weapon damage.
 * Tooltip is rendered natively via {@code ImplantTooltipsMixin}.
 */
public class SmartLinkItem extends Item {
    public static final int DEFAULT_CAPACITY_COST = 10;

    public SmartLinkItem(Properties properties) {
        super(properties);
    }

    public static int capacityCost() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.smartLinkCapacity.get() : DEFAULT_CAPACITY_COST;
    }
}
