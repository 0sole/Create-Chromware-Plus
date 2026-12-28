package com.chromewareplus.combat;

import com.chromewareplus.ChromewarePlus;
import com.chromewareplus.config.ChromewarePlusConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/** Armor Ripper's stacking crack in a target's armor. Every hit deepens it and restarts the clock. Server only. */
public final class ArmorShred {
    private static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, "armor_shred");

    private record Crack(double amount, long until) {}

    private static final Map<LivingEntity, Crack> CRACKS = new HashMap<>();

    private ArmorShred() {}

    public static double shredPerHit() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.armorRipperShredPerHit.get() : 0.08D;
    }

    public static double maxShred() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.armorRipperMaxShred.get() : 0.40D;
    }

    public static int shredTicks() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.armorRipperShredTicks.get() : 100;
    }

    public static void hit(LivingEntity target) {
        AttributeInstance armor = target.getAttribute(Attributes.ARMOR);
        if (armor == null || !target.isAlive()) {
            return;
        }
        Crack old = CRACKS.get(target);
        double amount = Math.min(maxShred(), (old == null ? 0.0D : old.amount()) + shredPerHit());
        CRACKS.put(target, new Crack(amount, target.level().getGameTime() + shredTicks()));
        armor.addOrUpdateTransientModifier(
                new AttributeModifier(ID, -amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        for (Iterator<Map.Entry<LivingEntity, Crack>> it = CRACKS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<LivingEntity, Crack> entry = it.next();
            LivingEntity target = entry.getKey();
            if (target.isRemoved() || !target.isAlive() || target.level().getGameTime() >= entry.getValue().until()) {
                AttributeInstance armor = target.getAttribute(Attributes.ARMOR);
                if (armor != null) {
                    armor.removeModifier(ID);
                }
                it.remove();
            }
        }
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        CRACKS.clear();
    }
}
