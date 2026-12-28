package com.chromewareplus.combat;

import com.chromeware.config.ImplantSettings;
import com.chromeware.cyberware.Implant;
import com.chromeware.cyberware.ImplantEffects;
import com.chromeware.cyberware.KiroshiOptics;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The living targets a player's Kiroshi scanner currently outlines through walls, kept on the server. Follows the rules of
 * Create: Chromeware's client-only {@code KiroshiHighlights}, so Smart Link can lock exactly what the player sees outlined.
 */
public final class ScannerSight {
    private record Sight(ResourceKey<Level> dimension, Map<Integer, Long> outlinedUntil) {}

    private static final Map<UUID, Sight> SIGHTS = new ConcurrentHashMap<>();

    private ScannerSight() {}

    /** Outlines whatever the running scanner picks up now and lets old outlines fade like Chromeware does. */
    public static void update(Player player) {
        Level level = player.level();
        Implant optic = KiroshiOptics.installed(player);
        if (optic == null) {
            SIGHTS.remove(player.getUUID());
            return;
        }
        long now = level.getGameTime();
        Sight sight = SIGHTS.get(player.getUUID());
        if (sight != null && !sight.dimension().equals(level.dimension())) {
            SIGHTS.remove(player.getUUID());
            sight = null;
        }
        if (sight != null) {
            sight.outlinedUntil().values().removeIf(until -> until < now);
        }
        if (!ImplantEffects.scanning(player)) {
            return;
        }
        if (sight == null) {
            sight = new Sight(level.dimension(), new HashMap<>());
            SIGHTS.put(player.getUUID(), sight);
        }

        long until = now + ImplantSettings.ticks(player, optic.id, "effect_seconds", KiroshiOptics.AFTER_SCAN);
        AABB box = player.getBoundingBox();
        List<LivingEntity> seen = new ArrayList<>();
        if (KiroshiOptics.enemies(player)) {
            double range = ImplantSettings.stat(player, "clairvoyant", "enemy_range", KiroshiOptics.CLAIRVOYANT_RANGE);
            seen.addAll(level.getEntitiesOfClass(LivingEntity.class, box.inflate(range), e -> KiroshiOptics.clairvoyant(player, e)));
        }
        if (KiroshiOptics.stalker(player)) {
            double range = ImplantSettings.stat(player, "stalker", "horizontal_range", KiroshiOptics.STALKER_RANGE);
            double depth = ImplantSettings.stat(player, "stalker", "vertical_range", KiroshiOptics.STALKER_DEPTH);
            seen.addAll(level.getEntitiesOfClass(LivingEntity.class, box.inflate(range, depth, range), e -> KiroshiOptics.stalked(player, e)));
        }
        if (KiroshiOptics.traps(player)) {
            double range = ImplantSettings.stat(player, "doomsayer", "trap_range", KiroshiOptics.TRAP_RANGE);
            Vec3 eye = player.getEyePosition();
            Vec3 look = player.getLookAngle();
            seen.addAll(level.getEntitiesOfClass(LivingEntity.class, box.inflate(range), e -> KiroshiOptics.dangerous(player, e, eye, look)));
        }
        for (LivingEntity entity : seen) {
            if (entity != player) {
                sight.outlinedUntil().put(entity.getId(), until);
            }
        }
    }

    /** Whether the running scanner shows this entity. Outlines that only fade after it went off do not count. */
    static boolean shows(Player player, LivingEntity entity) {
        if (!ImplantEffects.scanning(player)) {
            return false;
        }
        Sight sight = SIGHTS.get(player.getUUID());
        return sight != null && sight.dimension().equals(entity.level().dimension())
                && sight.outlinedUntil().getOrDefault(entity.getId(), Long.MIN_VALUE) >= entity.level().getGameTime();
    }

    /** Living entities still outlined for this player as of the last {@link #update}. */
    public static List<LivingEntity> outlined(Player player) {
        Level level = player.level();
        Sight sight = SIGHTS.get(player.getUUID());
        if (sight == null || !sight.dimension().equals(level.dimension())) {
            return List.of();
        }
        long now = level.getGameTime();
        List<LivingEntity> result = new ArrayList<>();
        sight.outlinedUntil().forEach((id, until) -> {
            Entity entity = until >= now ? level.getEntity(id) : null;
            if (entity instanceof LivingEntity living) {
                result.add(living);
            }
        });
        return result;
    }

    static void forget(UUID player) {
        SIGHTS.remove(player);
    }

    static void clear() {
        SIGHTS.clear();
    }
}
