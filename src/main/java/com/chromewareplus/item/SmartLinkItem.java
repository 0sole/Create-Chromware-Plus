package com.chromewareplus.item;

import com.chromeware.cyberware.CyberwareCapacity;
import com.chromeware.humanity.Humanity;
import com.chromewareplus.profile.NeuralProfileAttachments;
import com.chromewareplus.profile.PlusImplantLoadout;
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
 * Smart Link Hand Implant:
 * - Shift + Right-click installs directly into the player's Hands slot (consumes 10 Cyberware Capacity).
 * - Right-click triggers a neural targeting pulse (highlights nearby entities).
 * - While installed (or held), passively boosts ranged, TaCZ, and Point Blank weapon damage.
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

        // Shift + Right-click: Install as a body implant (consistent with Chromeware's internal implant feel)
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                PlusImplantLoadout loadout = player.getData(NeuralProfileAttachments.PLUS_LOADOUT);
                if (loadout.smartLinkInstalled()) {
                    player.displayClientMessage(
                            Component.translatable("message.chromeware_plus.already_installed", getDescription())
                                    .withStyle(ChatFormatting.RED),
                            true
                    );
                    return InteractionResultHolder.fail(stack);
                }

                int usedAfter = CyberwareCapacity.used(player) + PlusImplantLoadout.SMART_LINK_CAPACITY;
                int limit = CyberwareCapacity.limit(player);
                if (CyberwareCapacity.enabled(player) && usedAfter > limit) {
                    player.displayClientMessage(
                            Component.translatable("message.chromeware_plus.not_enough_capacity", usedAfter, limit)
                                    .withStyle(ChatFormatting.RED),
                            true
                    );
                    return InteractionResultHolder.fail(stack);
                }

                player.setData(NeuralProfileAttachments.PLUS_LOADOUT, loadout.withSmartLink(true));
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                level.playSound(null, player.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.45F, 1.6F);
                player.displayClientMessage(
                        Component.translatable("message.chromeware_plus.installed", getDescription())
                                .withStyle(ChromewareStyleTooltips.NEUTRAL),
                        true
                );
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }

        // Normal Right-click: Target scan pulse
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
                    Component.translatable("message.chromeware_plus.smart_link.scan", marked)
                            .withStyle(ChromewareStyleTooltips.NEUTRAL),
                    true
            );
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ChromewareStyleTooltips.addCategory(tooltip, "tooltip.chromeware_plus.category.hands");
        ChromewareStyleTooltips.addBlank(tooltip);
        tooltip.add(ChromewareStyleTooltips.statLine("+22%", ChromewareStyleTooltips.GOOD, "tooltip.chromeware_plus.smart_link.gun_bonus"));
        tooltip.add(ChromewareStyleTooltips.statLine("+15%", ChromewareStyleTooltips.GOOD, "tooltip.chromeware_plus.smart_link.ranged_bonus"));
        tooltip.add(Component.translatable("tooltip.chromeware_plus.smart_link.install_hint").withStyle(ChromewareStyleTooltips.TEXT));
        ChromewareStyleTooltips.addCapacity(tooltip, PlusImplantLoadout.SMART_LINK_CAPACITY);
    }
}
