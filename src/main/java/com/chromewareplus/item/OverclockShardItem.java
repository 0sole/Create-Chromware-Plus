package com.chromewareplus.item;

import com.chromeware.humanity.Humanity;
import com.chromewareplus.profile.NeuralProfileAttachments;
import com.chromewareplus.profile.NeuralProfileData;
import com.chromewareplus.spark.SparkEventManager;
import com.chromewareplus.spark.SparkEventType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Two-faced Data Shard: grants strong short-term combat buffs with no obvious penalty at first,
 * while silently eroding the player's Hidden Psyche until an unexpected backlash hits.
 */
public class OverclockShardItem extends Item {
    private static final int BUFF_TICKS = 240; // 12 seconds
    private static final int COOLDOWN_TICKS = 200; // 10 seconds
    private static final double HIDDEN_EROSION = 14.0D;

    public OverclockShardItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            serverPlayer.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, BUFF_TICKS, 1, false, true));
            serverPlayer.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, BUFF_TICKS, 1, false, true));
            serverPlayer.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, BUFF_TICKS, 0, false, true));
            serverPlayer.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, BUFF_TICKS, 0, false, false));

            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.7F, 1.6F);
            player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);

            NeuralProfileData profile = serverPlayer.getData(NeuralProfileAttachments.NEURAL_PROFILE);
            if (profile.initialized()) {
                double loss = HIDDEN_EROSION * profile.hiddenPsycheDrainMultiplier();
                NeuralProfileData updated = profile.withHiddenPsycheCurrent(profile.hiddenPsycheCurrent() - loss);
                serverPlayer.setData(NeuralProfileAttachments.NEURAL_PROFILE, updated);

                if (updated.hiddenPsycheRatio() <= 0.45D) {
                    Humanity.strain(serverPlayer, 18.0D);
                    SparkEventManager.trigger(serverPlayer, SparkEventType.HUD_GLITCH);
                    SparkEventManager.trigger(serverPlayer, SparkEventType.PHANTOM_WHISPER);
                    serverPlayer.displayClientMessage(
                            Component.translatable("message.chromeware_plus.overclock.backlash")
                                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                            true
                    );
                } else {
                    serverPlayer.displayClientMessage(
                            Component.translatable("message.chromeware_plus.overclock.active")
                                    .withStyle(ChromewareStyleTooltips.GOOD),
                            true
                    );
                }
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ChromewareStyleTooltips.addCategory(tooltip, "tooltip.chromeware_plus.category.shard");
        ChromewareStyleTooltips.addBlank(tooltip);
        tooltip.add(ChromewareStyleTooltips.statLine("12s", ChromewareStyleTooltips.GOOD, "tooltip.chromeware_plus.overclock_shard.buffs"));
        tooltip.add(Component.translatable("tooltip.chromeware_plus.overclock_shard.line2").withStyle(ChromewareStyleTooltips.CATEGORY));
    }
}
