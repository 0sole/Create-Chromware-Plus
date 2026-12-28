package com.chromewareplus.combat;

import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Replays the path a slowed shot flew on the server, one point per client tick and about a tick behind,
 * so points that arrive unevenly still give an even flight.
 */
public final class ShotPlayback {
    private static final int MAX_COAST_TICKS = 2;
    private static final int MAX_BUFFERED = 3;

    private final Deque<Vec3> points = new ArrayDeque<>();
    private Vec3 from;
    private Vec3 to;
    private boolean started;
    /** Steps shown without a point from the server; the points for them are skipped when they arrive late. */
    private int coasted;

    public ShotPlayback(Vec3 start) {
        this.from = start;
        this.to = start;
    }

    public void add(Vec3 point) {
        points.add(point);
    }

    public Vec3 from() {
        return from;
    }

    public Vec3 to() {
        return to;
    }

    /** Moves on by one tick. */
    public void step() {
        started |= points.size() > 1;
        if (!started) {
            return;
        }
        while (coasted > 0 && points.size() > 1) {
            points.poll();
            coasted--;
        }
        Vec3 next = points.poll();
        if (points.size() >= MAX_BUFFERED) {
            next = points.poll();
        }
        if (next != null) {
            coasted = 0;
        } else if (coasted < MAX_COAST_TICKS) {
            next = to.add(to.subtract(from));
            coasted++;
        } else {
            next = to;
        }
        from = to;
        to = next;
    }
}
