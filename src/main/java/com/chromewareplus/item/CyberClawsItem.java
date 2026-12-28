package com.chromewareplus.item;

import net.minecraft.core.Holder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

/**
 * Cyber Claws Arm Implant item.
 * Stacks to 2 (matching Create: Chromeware's Gorilla Arms &amp; Mantis Blades),
 * supports native Sword enchantments, Augment Table augments, ImplantTint recoloring,
 * and native {@code ImplantTooltips} rendering.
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
}
