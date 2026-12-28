package com.chromewareplus.mixin;

import com.chromeware.config.ChromewareConfig;
import com.chromeware.humanity.Humanity;
import com.chromeware.humanity.ImmunosuppressantItem;
import com.chromewareplus.config.ChromewarePlusConfig;
import com.chromewareplus.madness.MadnessManager;
import com.chromewareplus.profile.CyberpunkAdvancementEvents;
import com.chromewareplus.profile.HiddenSanityManager;
import com.chromewareplus.profile.NeuralProfileAttachments;
import com.chromewareplus.profile.NeuralProfileData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * Hooks Create: Chromeware's {@link Humanity} class to:
 * <ol>
 *   <li>Scale incoming humanity strain (including {@code lose}, which delegates to it) and active implant use ({@code wear})
 *       by the player's innate {@code humanityDrainMultiplier}, plus the Madness discount while Madness is active.</li>
 *   <li>Quietly feed active chrome usage into {@link HiddenSanityManager}'s delayed latent trauma pool.</li>
 *   <li>Detect new cyberware installations for the co-op "Major Leagues" advancement.</li>
 * </ol>
 */
@Mixin(value = Humanity.class, remap = false)
public final class HumanityDrainMixin {

    // Humanity.lose(...) delegates to strain(...), so scaling here covers both; hooking lose too would apply it twice.
    @ModifyVariable(method = "strain", at = @At("HEAD"), argsOnly = true, index = 1)
    private static double chromewarePlus$scaleStrain(double amount, Player player) {
        return chromewarePlus$scaleLoss(amount, player);
    }

    // used(), activated() and running implants all pay through wear(...), which writes USE_LOSS without calling strain(...).
    @ModifyVariable(method = "wear", at = @At("HEAD"), argsOnly = true, index = 1)
    private static double chromewarePlus$scaleWear(double amount, Player player) {
        return chromewarePlus$scaleLoss(amount, player);
    }

    @Inject(method = "psychosis", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$suppressPsychosisInMadness(ServerPlayer player, CallbackInfo ci) {
        if (MadnessManager.isActive(player)) {
            ci.cancel();
        }
    }

    @Inject(method = "episode", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$suppressEpisodeInMadness(
            ServerPlayer player,
            @Coerce Object watch,
            double humanity,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (MadnessManager.isActive(player)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "malfunction", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$suppressMalfunctionInMadness(ServerPlayer player, double chance, CallbackInfo ci) {
        if (MadnessManager.isActive(player)) {
            ci.cancel();
        }
    }

    @Inject(method = "used", at = @At("TAIL"))
    private static void chromewarePlus$trackChromeUsed(Player player, int capacity, CallbackInfo ci) {
        if (player instanceof ServerPlayer sp && capacity > 0) {
            double amt = Math.max(1.0D, capacity * 0.12D);
            if (MadnessManager.isActive(sp)) {
                amt *= 0.5D; // Reduced immediate trauma during Madness; comedown pays the rebound bill
            }
            HiddenSanityManager.onChromeUsed(sp, amt);
        }
    }

    @Inject(method = "activated", at = @At("TAIL"))
    private static void chromewarePlus$trackChromeActivated(Player player, ItemStack stack, CallbackInfo ci) {
        if (player instanceof ServerPlayer sp && stack != null && !stack.isEmpty()) {
            double amt = MadnessManager.isActive(sp) ? 0.75D : 1.5D;
            HiddenSanityManager.onChromeUsed(sp, amt);
        }
    }

    @Inject(method = "chromeChanged", at = @At("TAIL"))
    private static void chromewarePlus$trackChromeInstalled(Player player, List<Item> before, List<Item> after, CallbackInfo ci) {
        if (!(player instanceof ServerPlayer sp) || before == null || after == null) {
            return;
        }
        // Detect if a new implant was added (size grew or contains an item absent from 'before')
        if (after.size() > before.size()) {
            HiddenSanityManager.onChromeInstalled(sp);
            return;
        }
        for (Item item : after) {
            if (!before.contains(item)) {
                HiddenSanityManager.onChromeInstalled(sp);
                return;
            }
        }
    }

    @Inject(method = "suppress", at = @At("HEAD"))
    private static void chromewarePlus$trackImmunosuppressant(
            Player player,
            ImmunosuppressantItem.Grade grade,
            CallbackInfoReturnable<Double> cir
    ) {
        if (player instanceof ServerPlayer sp
                && !sp.level().isClientSide()
                && ChromewareConfig.humanityEnabled()) {
            CyberpunkAdvancementEvents.onImmunosuppressantTaken(sp);
        }
    }

    private static double chromewarePlus$scaleLoss(double amount, Player player) {
        if (amount <= 0.0D || player == null || player.level().isClientSide()) {
            return amount;
        }
        double scaled = amount;
        if (ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                && ChromewarePlusConfig.SERVER.enableInnateProfile.get()) {
            NeuralProfileData profile = player.getData(NeuralProfileAttachments.NEURAL_PROFILE);
            if (profile.initialized()) {
                scaled *= profile.humanityDrainMultiplier();
            }
        }
        if (MadnessManager.isActive(player)) {
            scaled *= MadnessManager.humanityDrainMultiplier();
        }
        return scaled;
    }
}
