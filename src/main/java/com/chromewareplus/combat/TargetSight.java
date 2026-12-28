package com.chromewareplus.combat;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** What a player can see of a possible Smart Link target. */
public final class TargetSight {
    private static final double[] HEIGHTS = {0.9D, 0.5D, 0.1D};
    private static final double[] SIDES = {0.0D, -0.4D, 0.4D};

    private TargetSight() {}

    /** In plain sight, or shown through the wall by the running scanner. */
    static boolean perceives(Player player, LivingEntity target) {
        return inPlainSight(player, target) || ScannerSight.shows(player, target);
    }

    /** Whether any part of the target's hitbox, as seen from the player's eyes, is not behind blocks. */
    public static boolean inPlainSight(Player player, LivingEntity target) {
        Vec3 eye = player.getEyePosition();
        AABB box = target.getBoundingBox();
        Vec3 center = box.getCenter();
        Vec3 across = new Vec3(eye.z - center.z, 0.0D, center.x - eye.x).normalize().scale(box.getXsize());
        for (double height : HEIGHTS) {
            for (double side : SIDES) {
                Vec3 point = new Vec3(center.x + across.x * side, box.minY + box.getYsize() * height, center.z + across.z * side);
                if (player.level().clip(new ClipContext(eye, point, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player))
                        .getType() == HitResult.Type.MISS) {
                    return true;
                }
            }
        }
        return false;
    }
}
