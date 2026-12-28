package com.chromewareplus.cyberware;

import com.chromeware.sandevistan.Blink;
import com.chromewareplus.ChromewarePlus;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Gives the Sandevistan's Blink augment a mild version of the speed and step-up a normal Sandevistan run has. */
public final class BlinkBoost {
    /** A normal run gives +50%. */
    private static final AttributeModifier SPEED = new AttributeModifier(
            id("blink_speed"), 0.20D, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    /** Players step 0.6 blocks by default, so this clears one full block. */
    private static final AttributeModifier STEP = new AttributeModifier(
            id("blink_step"), 0.5D, AttributeModifier.Operation.ADD_VALUE);

    private BlinkBoost() {}

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide()) {
            return;
        }
        boolean blinking = player.isAlive() && Blink.active(player);
        apply(player, Attributes.MOVEMENT_SPEED, SPEED, blinking);
        apply(player, Attributes.STEP_HEIGHT, STEP, blinking);
    }

    private static void apply(Player player, Holder<Attribute> attribute, AttributeModifier modifier, boolean on) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null || instance.hasModifier(modifier.id()) == on) {
            return;
        }
        if (on) {
            instance.addTransientModifier(modifier);
        } else {
            instance.removeModifier(modifier.id());
        }
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, path);
    }
}
