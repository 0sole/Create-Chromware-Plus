package com.chromewareplus.item;

import com.chromeware.humanity.Humanity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;

import java.util.List;

/**
 * Cyber Claws: Very fast attack speed and high raw damage,
 * intentionally weak against heavily armored targets, with slight humanity strain per strike.
 */
public class CyberClawsItem extends Item {
    public static final double RAW_ATTACK_DAMAGE = 9.5D;
    public static final double ATTACK_SPEED_MODIFIER = -1.2D; // 4.0 - 1.2 = 2.8 attacks/sec (very fast)
    public static final double STRAIN_PER_HIT = 0.65D;

    public CyberClawsItem(Properties properties) {
        super(properties.attributes(createAttributes()));
    }

    private static ItemAttributeModifiers createAttributes() {
        return ItemAttributeModifiers.builder()
                .add(
                        Attributes.ATTACK_DAMAGE,
                        new AttributeModifier(BASE_ATTACK_DAMAGE_ID, RAW_ATTACK_DAMAGE - 1.0D, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND
                )
                .add(
                        Attributes.ATTACK_SPEED,
                        new AttributeModifier(BASE_ATTACK_SPEED_ID, ATTACK_SPEED_MODIFIER, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND
                )
                .build();
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (!attacker.level().isClientSide() && attacker instanceof Player player) {
            Humanity.strain(player, STRAIN_PER_HIT);
        }
        return super.hurtEnemy(stack, target, attacker);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.chromeware_plus.cyber_claws.line1").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.chromeware_plus.cyber_claws.line2").withStyle(ChatFormatting.RED));
        tooltip.add(Component.translatable("tooltip.chromeware_plus.cyber_claws.line3").withStyle(ChatFormatting.DARK_GRAY));
    }
}
