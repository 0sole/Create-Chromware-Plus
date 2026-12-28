package com.chromewareplus.client;

import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * Where something in the world appears on a screen of {@code width} x {@code height}, in the units of that size.
 * Holds no client state, so the game tests can check it.
 */
public record ScreenProjection(float x, float y, float halfHeight) {
    /** Null if the point is behind the camera. {@code offset} is relative to the camera. */
    public static ScreenProjection of(
            Matrix4f modelView, Matrix4f projection, Vec3 offset, double objectHeight, float width, float height
    ) {
        Vector4f point = new Vector4f((float) offset.x, (float) offset.y, (float) offset.z, 1.0F)
                .mul(modelView).mul(projection);
        if (point.w <= 0.05F) {
            return null;
        }
        return new ScreenProjection(
                (point.x / point.w * 0.5F + 0.5F) * width,
                (0.5F - point.y / point.w * 0.5F) * height,
                (float) (objectHeight * 0.25D) * Math.abs(projection.m11()) / point.w * height
        );
    }
}
