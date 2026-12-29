package com.chromewareplus.client;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Bends the Monowire between the hands into a heart during its inspect.
 * The shape is the one the Blender studio shows as "Kalp (♡) Referans", so the pose lines up in both.
 */
public final class MonowireHeart {
    // Parts of the inspect clip
    private static final float FORMS = 0.22F;
    private static final float FORMED = 0.38F;
    private static final float DISSOLVES = 0.74F;
    private static final float GONE = 0.90F;
    /** Part of the wire that leads from each hand to the tip of the heart. */
    private static final double LEAD = 0.16;
    private static final float BEAT_TICKS = 18.0F;
    private static final float BEAT_SIZE = 0.07F;

    private MonowireHeart() {}

    /** 0 = plain wire, 1 = full heart. */
    public static float amount(float progress) {
        return smooth((progress - FORMS) / (FORMED - FORMS)) * (1.0F - smooth((progress - DISSOLVES) / (GONE - DISSOLVES)));
    }

    /** Two quick swells and a pause, like a heartbeat. */
    public static float beat(float ticks) {
        float phase = Mth.positiveModulo(ticks, BEAT_TICKS) / BEAT_TICKS;
        return 1.0F + BEAT_SIZE * (bump(phase, 0.12F) + 0.6F * bump(phase, 0.34F));
    }

    /** Keeps both ends and the number of points, because Chromeware draws and cuts the wire by index. */
    public static Vec3[] bend(Vec3[] wire, Vec3 down, float amount, float size) {
        if (amount <= 0.0F || wire.length < 3) {
            return wire;
        }
        Vec3 from = wire[0];
        Vec3 to = wire[wire.length - 1];
        Vec3 across = from.subtract(to);
        double distance = across.length();
        if (distance < 1.0E-4) {
            return wire;
        }
        across = across.scale(1.0 / distance);
        Vec3 up = down.scale(-1.0);
        up = up.subtract(across.scale(up.dot(across)));
        if (up.lengthSqr() < 1.0E-6) {
            return wire; // One hand straight above the other
        }
        up = up.normalize();
        Vec3 depth = across.cross(up);
        double scale = Mth.clamp(distance * 0.36, 0.085, 0.16) * size;
        Vec3 center = from.add(to).scale(0.5).add(up.scale(0.065)).add(depth.scale(0.02));
        Vec3 tip = point(center, across, up, scale, Math.PI);
        Vec3 drop = tip.subtract(up.scale(scale * 0.08));
        Vec3 leadFrom = drop.add(across.scale(scale * 0.45));
        Vec3 leadTo = drop.subtract(across.scale(scale * 0.45));

        Vec3[] bent = new Vec3[wire.length];
        for (int i = 0; i < wire.length; i++) {
            double along = i / (double) (wire.length - 1);
            Vec3 heart;
            if (along < LEAD) {
                heart = curve(from, leadFrom, tip, along / LEAD);
            } else if (along > 1.0 - LEAD) {
                heart = curve(tip, leadTo, to, (along - 1.0 + LEAD) / LEAD);
            } else {
                heart = point(center, across, up, scale, Math.PI - (along - LEAD) / (1.0 - 2.0 * LEAD) * 2.0 * Math.PI);
            }
            bent[i] = wire[i].lerp(heart, amount);
        }
        return bent;
    }

    private static Vec3 point(Vec3 center, Vec3 across, Vec3 up, double scale, double angle) {
        double sin = Math.sin(angle);
        double x = sin * sin * sin;
        double y = (13.0 * Math.cos(angle) - 5.0 * Math.cos(2.0 * angle) - 2.0 * Math.cos(3.0 * angle) - Math.cos(4.0 * angle)) / 16.0;
        return center.add(across.scale(x * scale)).add(up.scale(y * scale));
    }

    private static Vec3 curve(Vec3 from, Vec3 lead, Vec3 to, double part) {
        double rest = 1.0 - part;
        return from.scale(rest * rest).add(lead.scale(2.0 * rest * part)).add(to.scale(part * part));
    }

    private static float bump(float phase, float at) {
        float away = Math.min(1.0F, Math.abs(phase - at) / 0.1F);
        return 1.0F - smooth(away);
    }

    private static float smooth(float part) {
        float clamped = Mth.clamp(part, 0.0F, 1.0F);
        return clamped * clamped * (3.0F - 2.0F * clamped);
    }
}
