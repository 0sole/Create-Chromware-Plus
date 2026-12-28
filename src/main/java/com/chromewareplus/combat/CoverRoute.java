package com.chromewareplus.combat;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/** Finds a short way through the air around cover, for Smart Link shots that have no direct arc to their target. */
final class CoverRoute {
    /** Search limit; a target in a closed room gives up much earlier because the search starts on its side. */
    private static final int MAX_CELLS = 5000;
    private static final double MAX_LENGTH = 70.0D;
    private static final double CLEARANCE = 0.2D;

    private record Step(BlockPos cell, double length, double estimate) {}

    private CoverRoute() {}

    /** Corner points between {@code from} and {@code to}, without either end; empty when there is no way through. */
    static List<Vec3> find(Level level, Entity proj, Vec3 from, Vec3 to) {
        BlockPos start = BlockPos.containing(to);
        BlockPos goal = BlockPos.containing(from);
        PriorityQueue<Step> open = new PriorityQueue<>((a, b) -> Double.compare(a.estimate(), b.estimate()));
        Map<BlockPos, Double> lengths = new HashMap<>();
        Map<BlockPos, BlockPos> next = new HashMap<>();
        Map<BlockPos, Boolean> free = new HashMap<>();
        Set<BlockPos> closed = new HashSet<>();
        free.put(start, true);
        free.put(goal, true);
        lengths.put(start, 0.0D);
        open.add(new Step(start, 0.0D, 0.0D));

        while (!open.isEmpty() && closed.size() < MAX_CELLS) {
            Step step = open.poll();
            BlockPos cell = step.cell();
            if (!closed.add(cell)) {
                continue;
            }
            if (cell.equals(goal)) {
                return corners(level, proj, from, to, next, goal);
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        BlockPos other = cell.offset(dx, dy, dz);
                        if (closed.contains(other) || !passable(level, free, cell, dx, dy, dz)) {
                            continue;
                        }
                        double length = step.length() + Math.sqrt(dx * dx + dy * dy + dz * dz);
                        if (length > MAX_LENGTH || length >= lengths.getOrDefault(other, Double.MAX_VALUE)) {
                            continue;
                        }
                        lengths.put(other, length);
                        next.put(other, cell);
                        // Slightly greedy: a good detour now beats the perfect one after a much wider search
                        open.add(new Step(other, length, length + Math.sqrt(other.distSqr(goal)) * 1.25D));
                    }
                }
            }
        }
        return List.of();
    }

    /** Diagonal steps need every cell they brush past to be free, so a shot never clips a corner. */
    private static boolean passable(Level level, Map<BlockPos, Boolean> free, BlockPos cell, int dx, int dy, int dz) {
        for (int x = 0; x <= Math.abs(dx); x++) {
            for (int y = 0; y <= Math.abs(dy); y++) {
                for (int z = 0; z <= Math.abs(dz); z++) {
                    BlockPos pos = cell.offset(x * dx, y * dy, z * dz);
                    if (!free.computeIfAbsent(pos, p -> level.isLoaded(p)
                            && level.getBlockState(p).getCollisionShape(level, p).isEmpty())) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static List<Vec3> corners(
            Level level, Entity proj, Vec3 from, Vec3 to, Map<BlockPos, BlockPos> next, BlockPos goal
    ) {
        List<Vec3> points = new ArrayList<>();
        points.add(from);
        for (BlockPos cell = next.get(goal); cell != null; cell = next.get(cell)) {
            points.add(Vec3.atCenterOf(cell));
        }
        if (points.size() > 1) {
            points.removeLast(); // the target's own cell
        }
        points.add(to);

        List<Vec3> corners = new ArrayList<>();
        int at = 0;
        while (at < points.size() - 1) {
            int reach = at + 1;
            while (reach + 1 < points.size() && isWide(level, proj, points.get(at), points.get(reach + 1))) {
                reach++;
            }
            at = reach;
            if (at < points.size() - 1) {
                corners.add(points.get(at));
            }
        }
        return Collections.unmodifiableList(corners);
    }

    /** True if a shot flying straight from {@code from} to {@code to} keeps a little distance to every block. */
    static boolean isWide(Level level, Entity proj, Vec3 from, Vec3 to) {
        Vec3 dir = to.subtract(from);
        if (dir.lengthSqr() < 1.0E-6D) {
            return true;
        }
        dir = dir.normalize();
        Vec3 right = dir.cross(new Vec3(0.0D, 1.0D, 0.0D));
        right = right.lengthSqr() < 1.0E-4D ? new Vec3(1.0D, 0.0D, 0.0D) : right.normalize();
        Vec3 up = right.cross(dir).normalize();
        return isClear(level, proj, from, to)
                && isClear(level, proj, from, to, right.scale(CLEARANCE))
                && isClear(level, proj, from, to, right.scale(-CLEARANCE))
                && isClear(level, proj, from, to, up.scale(CLEARANCE))
                && isClear(level, proj, from, to, up.scale(-CLEARANCE));
    }

    private static boolean isClear(Level level, Entity proj, Vec3 from, Vec3 to, Vec3 offset) {
        return isClear(level, proj, from.add(offset), to.add(offset));
    }

    static boolean isClear(Level level, Entity proj, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, proj))
                .getType() == HitResult.Type.MISS;
    }
}
