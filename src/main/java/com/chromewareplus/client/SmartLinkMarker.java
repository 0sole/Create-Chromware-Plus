package com.chromewareplus.client;

import com.chromewareplus.config.ChromewarePlusConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * Four slowly turning corner brackets around the entity the next Smart Link shot goes to. Drawn on the HUD and only
 * projected from the world, so shader packs cannot touch it.
 */
public final class SmartLinkMarker implements LayeredDraw.Layer {
    public static final SmartLinkMarker INSTANCE = new SmartLinkMarker();

    private static final int LOCKED_COLOR = 0xE63DEBEB;
    private static final int DRIFTED_COLOR = 0xF0FF3B30;
    private static final float SPIN = 90.0F;
    private static final float DRIFTED_SPIN = 240.0F;
    private static final float MIN_HALF_SIZE = 6.0F;
    private static final float MAX_HALF_SIZE = 42.0F;
    private static final float THICKNESS = 1.0F;
    /** A new target starts with a larger frame that snaps down onto it. */
    private static final float SNAP_MILLIS = 250.0F;
    private static final float SNAP_SCALE = 0.8F;
    private static final float JITTER = 0.9F;

    /** This frame's place on the screen, or null if there is nothing to mark. */
    private ScreenProjection place;
    private int markedId = -1;
    private long markedSince;
    private long lastFrame;
    private float angle;

    private SmartLinkMarker() {}

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            INSTANCE.locate(event);
        }
    }

    private void locate(RenderLevelStageEvent event) {
        place = null;
        LivingEntity target = SmartLinkClientHandler.target();
        if (target == null || !ChromewarePlusConfig.smartLinkMarker()) {
            markedId = -1;
            return;
        }
        if (target.getId() != markedId) {
            markedId = target.getId();
            markedSince = Util.getMillis();
        }
        Minecraft mc = Minecraft.getInstance();
        boolean frozen = mc.level != null && mc.level.tickRateManager().isEntityFrozen(target);
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(!frozen);
        Vec3 center = target.getPosition(partial).add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        place = ScreenProjection.of(event.getModelViewMatrix(), event.getProjectionMatrix(),
                center.subtract(event.getCamera().getPosition()), target.getBbHeight(),
                mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
    }

    @Override
    public void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        long now = Util.getMillis();
        float seconds = Math.min(100L, now - lastFrame) / 1000.0F;
        lastFrame = now;
        Minecraft mc = Minecraft.getInstance();
        if (place == null || mc.options.hideGui || mc.screen != null || mc.player == null || mc.player.isSpectator()) {
            return;
        }
        boolean drifted = SmartLinkClientHandler.drifted();
        angle = (angle + seconds * (drifted ? DRIFTED_SPIN : SPIN)) % 360.0F;
        float x = place.x();
        float y = place.y();
        if (drifted && !ChromewarePlusConfig.reduceFlashes()) {
            x += (mc.player.getRandom().nextFloat() - 0.5F) * 2.0F * JITTER;
            y += (mc.player.getRandom().nextFloat() - 0.5F) * 2.0F * JITTER;
        }
        float left = 1.0F - Mth.clamp((now - markedSince) / SNAP_MILLIS, 0.0F, 1.0F);
        float half = Mth.clamp(place.halfHeight() * 1.1F, MIN_HALF_SIZE, MAX_HALF_SIZE) * (1.0F + SNAP_SCALE * left * left);

        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(x, y, 0.0F);
        pose.mulPose(Axis.ZP.rotationDegrees(angle));
        VertexConsumer lines = graphics.bufferSource().getBuffer(RenderType.gui());
        int color = drifted ? DRIFTED_COLOR : LOCKED_COLOR;
        float arm = half * 0.45F;
        for (int corner = 0; corner < 4; corner++) {
            Matrix4f matrix = pose.last().pose();
            quad(lines, matrix, -half, -half, -half + arm, -half + THICKNESS, color);
            quad(lines, matrix, -half, -half + THICKNESS, -half + THICKNESS, -half + arm, color);
            pose.mulPose(Axis.ZP.rotationDegrees(90.0F));
        }
        pose.popPose();
        graphics.flush();
    }

    /** Same vertex order as {@link GuiGraphics#fill}, which only takes whole pixels. */
    private static void quad(VertexConsumer lines, Matrix4f matrix, float x0, float y0, float x1, float y1, int color) {
        lines.addVertex(matrix, x1, y1, 0.0F).setColor(color);
        lines.addVertex(matrix, x1, y0, 0.0F).setColor(color);
        lines.addVertex(matrix, x0, y0, 0.0F).setColor(color);
        lines.addVertex(matrix, x0, y1, 0.0F).setColor(color);
    }
}
