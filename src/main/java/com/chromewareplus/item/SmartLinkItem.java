package com.chromewareplus.item;

import com.chromeware.humanity.Humanity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Smart Link interface: highlights nearby targets (smart targeting pulse)
 * and grants ranged/gun damage bonus via CombatEvents while held or carried in offhand.
 */
public class SmartLinkItem extends Item {
    public static final double SCAN_RADIUS = 28.0D;
    public static final int GLOW_DURATION_TICKS = 140;
    public static final int COOLDOWN_TICKS = 120;
    public static final double SCAN_STRAIN = 1.8D;

    public SmartLinkItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide()) {
            AABB box = player.getBoundingBox().inflate(SCAN_RADIUS);
            List<LivingEntity> targets = level.getEntitiesOfClass(
                    LivingEntity.class,
                    box,
                    e -> e != player && e.isAlive() && !e.isSpectator()
            );
            int marked = 0;
            for (LivingEntity entity : targets) {
                entity.addEffect(new MobEffectInstance(MobEffects.GLOWING, GLOW_DURATION_TICKS, 0, false, false));
                marked++;
            }
            Humanity.strain(player, SCAN_STRAIN);
            player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);
            level.playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.55F, 1.8F);
            player.displayClientMessage(
                    Component.translatable("message.chromeware_plus.smart_link.scan", marked).withStyle(ChatFormatting.AQUA),
                    true
            );
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.chromeware_plus.smart_link.line1").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.chromeware_plus.smart_link.line2").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.chromeware_plus.smart_link.line3").withStyle(ChatFormatting.DARK_GRAY));
    }
}
