package com.chromewareplus.item;

import net.minecraft.world.item.Item;

/**
 * Smart Link Hand Implant item.
 * Installed into the Hands slot via Create: Chromeware's Surgery / Installing pipeline.
 * Steers fired arrows and supported gun bullets mid-air toward nearby targets in exchange for lower weapon damage.
 * Tooltip is rendered natively via {@code ImplantTooltipsMixin}.
 */
public class SmartLinkItem extends Item {
    public static final int CAPACITY_COST = 10;

    public SmartLinkItem(Properties properties) {
        super(properties);
    }
}
