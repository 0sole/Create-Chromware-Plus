package com.chromewareplus.spark;

import com.chromeware.humanity.Humanity;
import com.chromeware.humanity.HumanityRules;
import com.chromewareplus.compat.GunCompatBridge;
import com.chromewareplus.profile.NeuralProfileAttachments;
import com.chromewareplus.profile.NeuralProfileData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side context scanner for "Spark" hallucination events.
 * Optimized for SP & MP: checks every 60 ticks with O(1) early exit for stable players.
 */
public final class SparkEventManager {
    private static final int CHECK_INTERVAL_TICKS = 60;
    private static final long MIN_COOLDOWN_TICKS = 20L * 35L; // 35s between organic sparks
    private static final Map<UUID, Long> LAST_SPARK_TICK = new ConcurrentHashMap<>();

    private SparkEventManager() {}

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        // Stagger checks per player to avoid tick spikes on multiplayer servers
        if (((player.tickCount + (player.getId() * 7)) % CHECK_INTERVAL_TICKS) != 0) {
            return;
        }

        double currentHumanity = HumanityRules.humanity(Humanity.state(player).loss());
        NeuralProfileData profile = player.getData(NeuralProfileAttachments.NEURAL_PROFILE);
        double hiddenRatio = profile.initialized() ? profile.hiddenPsycheRatio() : 1.0D;

        // O(1) early exit for stable players
        if (currentHumanity >= 75.0D && hiddenRatio >= 0.65D) {
            return;
        }

        long now = player.level().getGameTime();
        long last = LAST_SPARK_TICK.getOrDefault(player.getUUID(), -MIN_COOLDOWN_TICKS);
        if (now - last < MIN_COOLDOWN_TICKS) {
            return;
        }

        // Risk escalates as humanity or hidden psyche drops
        double humanityRisk = Math.max(0.0D, (75.0D - currentHumanity) / 75.0D);
        double hiddenRisk = Math.max(0.0D, (0.65D - hiddenRatio) / 0.65D);
        double chance = 0.03D + (humanityRisk * 0.14D) + (hiddenRisk * 0.10D);

        RandomSource rng = player.getRandom();
        if (rng.nextDouble() < chance) {
            SparkEventType chosen = chooseContextualEvent(player, currentHumanity, rng);
            trigger(player, chosen);
            LAST_SPARK_TICK.put(player.getUUID(), now);
        }
    }

    private static SparkEventType chooseContextualEvent(ServerPlayer player, double humanity, RandomSource rng) {
        if (humanity < 50.0D && findNearbySubjectName(player) != null && rng.nextDouble() < 0.30D) {
            return SparkEventType.BETRAYAL_SPARK;
        }
        if (humanity < 45.0D && GunCompatBridge.findWeaponSlotInHotbar(player) >= 0 && rng.nextDouble() < 0.25D) {
            return SparkEventType.INVOLUNTARY_DRAW;
        }
        double roll = rng.nextDouble();
        if (roll < 0.38D) {
            return SparkEventType.HUD_GLITCH;
        } else if (roll < 0.72D) {
            return SparkEventType.PHANTOM_CREEPER;
        }
        return SparkEventType.PHANTOM_WHISPER;
    }

    public static void trigger(ServerPlayer player, SparkEventType type) {
        int duration = 80;
        int auxSlot = -1;
        String subject = "";

        switch (type) {
            case BETRAYAL_SPARK -> {
                duration = 95;
                String nearby = findNearbySubjectName(player);
                subject = nearby != null ? nearby : "UNKNOWN";
                // Brief adrenaline reflex surge — leaves the final decision to the player
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 50, 1, false, false));
            }
            case PHANTOM_CREEPER -> duration = 55;
            case HUD_GLITCH -> duration = 75;
            case INVOLUNTARY_DRAW -> {
                duration = 45;
                auxSlot = GunCompatBridge.findWeaponSlotInHotbar(player);
            }
            case PHANTOM_WHISPER -> duration = 60;
        }

        PacketDistributor.sendToPlayer(player, new SparkEventPayload(type.id(), duration, auxSlot, subject));
    }

    private static String findNearbySubjectName(ServerPlayer player) {
        AABB box = player.getBoundingBox().inflate(18.0D);
        List<ServerPlayer> otherPlayers = player.level().getEntitiesOfClass(
                ServerPlayer.class, box, p -> p != player && p.isAlive() && !p.isSpectator()
        );
        if (!otherPlayers.isEmpty()) {
            return otherPlayers.get(player.getRandom().nextInt(otherPlayers.size())).getScoreboardName();
        }
        List<LivingEntity> living = player.level().getEntitiesOfClass(
                LivingEntity.class, box, e -> e != player && e.isAlive()
        );
        if (!living.isEmpty()) {
            return living.get(player.getRandom().nextInt(living.size())).getDisplayName().getString();
        }
        return null;
    }
}
