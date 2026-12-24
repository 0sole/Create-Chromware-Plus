package com.chromewareplus.item;

import com.chromewareplus.cyberware.CyberClawsImplant;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Cyber Claws Arm Implant item.
 * Installed into arm slots via Create: Chromeware's Surgery / Installing pipeline;
 * toggled into combat state with R (ArmControls) and slashed with the arm attack key.
 */
public class CyberClawsItem extends Item {
    public CyberClawsItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ChromewareStyleTooltips.addCategory(tooltip, "tooltip.chromeware_plus.category.arms");
        ChromewareStyleTooltips.addBlank(tooltip);
        tooltip.add(Component.translatable("tooltip.chromeware_plus.cyber_claws.controls").withStyle(ChromewareStyleTooltips.TEXT));
        tooltip.add(ChromewareStyleTooltips.statLine("+2.8/s", ChromewareStyleTooltips.GOOD, "tooltip.chromeware_plus.cyber_claws.speed"));
        tooltip.add(ChromewareStyleTooltips.statLine("-55%", ChromewareStyleTooltips.BAD, "tooltip.chromeware_plus.cyber_claws.armor_pen"));
        ChromewareStyleTooltips.addCapacity(tooltip, CyberClawsImplant.CAPACITY_COST);
    }
}
