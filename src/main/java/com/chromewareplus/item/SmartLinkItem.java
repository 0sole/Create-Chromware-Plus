package com.chromewareplus.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Smart Link Hands Implant item.
 * Installed into the Hands slot via Create: Chromeware's Surgery / Installing pipeline.
 * Passively boosts TaCZ, Point Blank, and vanilla ranged damage while installed.
 */
public class SmartLinkItem extends Item {
    public static final int CAPACITY_COST = 10;

    public SmartLinkItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ChromewareStyleTooltips.addCategory(tooltip, "tooltip.chromeware_plus.category.hands");
        ChromewareStyleTooltips.addBlank(tooltip);
        tooltip.add(ChromewareStyleTooltips.statLine("+22%", ChromewareStyleTooltips.GOOD, "tooltip.chromeware_plus.smart_link.gun_bonus"));
        tooltip.add(ChromewareStyleTooltips.statLine("+15%", ChromewareStyleTooltips.GOOD, "tooltip.chromeware_plus.smart_link.ranged_bonus"));
        ChromewareStyleTooltips.addCapacity(tooltip, CAPACITY_COST);
    }
}
