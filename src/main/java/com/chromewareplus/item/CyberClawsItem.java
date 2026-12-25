package com.chromewareplus.item;

import com.chromewareplus.cyberware.CyberClawsImplant;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantment;

import java.util.List;

/**
 * Cyber Claws Arm Implant item.
 * Stacks to 2 (matching Create: Chromeware's Gorilla Arms &amp; Mantis Blades),
 * supports native Sword enchantments, Augment Table augments, and ImplantTint recoloring.
 */
public class CyberClawsItem extends Item {
    private static final int ENCHANTABILITY = 14;

    public CyberClawsItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return true;
    }

    @Override
    public int getEnchantmentValue(ItemStack stack) {
        return ENCHANTABILITY;
    }

    @Override
    public boolean isPrimaryItemFor(ItemStack stack, Holder<Enchantment> enchantment) {
        return supportsEnchantment(stack, enchantment);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ChromewareStyleTooltips.addCategory(tooltip, "tooltip.chromeware_plus.category.arms");
        ChromewareStyleTooltips.addBlank(tooltip);
        tooltip.add(Component.translatable("tooltip.chromeware_plus.cyber_claws.controls").withStyle(ChromewareStyleTooltips.TEXT));
        tooltip.add(ChromewareStyleTooltips.statLine("+2.8/s", ChromewareStyleTooltips.GOOD, "tooltip.chromeware_plus.cyber_claws.speed"));
        tooltip.add(ChromewareStyleTooltips.statLine("-55%", ChromewareStyleTooltips.BAD, "tooltip.chromeware_plus.cyber_claws.armor_pen"));
        tooltip.add(Component.translatable("tooltip.chromeware_plus.cyber_claws.enchants").withStyle(ChromewareStyleTooltips.TEXT));
        int cap = CyberClawsImplant.capacityCost()
                + (CyberClawsImplant.hasBloodlustAugment(stack) ? CyberClawsImplant.bloodlustCapacityCost() : 0);
        ChromewareStyleTooltips.addCapacity(tooltip, cap);
    }
}
