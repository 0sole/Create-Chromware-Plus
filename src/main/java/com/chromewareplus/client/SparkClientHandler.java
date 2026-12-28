package com.chromewareplus.client;

import com.chromeware.client.cyberware.KiroshiHighlights;
import com.chromeware.client.humanity.Hallucinations;
import com.chromeware.holocall.Holocall;
import com.chromeware.humanity.Acquaintances;
import com.chromeware.humanity.HumanityPackets;
import com.chromeware.humanity.HumanitySounds;
import com.chromeware.netrunning.NetrunningSounds;
import com.chromewareplus.compat.GunCompatBridge;
import com.chromewareplus.config.ChromewarePlusConfig;
import com.chromewareplus.spark.SparkEventPayload;
import com.chromewareplus.spark.SparkEventType;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Curated, 100% native Create: Chromeware cyberpsychosis stager (13 events).
 * Integrates directly into Chromeware's native PsychosisClient GLSL shader, Hallucinations$Ghost,
 * Holocall HUD & Ringtone (with self-answering dead-line transmission), KiroshiHighlights,
 * PsychoEyes, NetrunningSounds, and 1st-person neurological hand tremor.
 */
public final class SparkClientHandler {
    public static final double UNCANNY_STARE_RADIUS = 64.0D;
    public static final double UNCANNY_STARE_RADIUS_SQ = UNCANNY_STARE_RADIUS * UNCANNY_STARE_RADIUS;

    // 1. Betrayal Spark
    private static int betrayalTicks = 0;
    private static int betrayalSubjectId = -1;
    private static int betrayalAimTargetId = -1;

    // 2. Deceptive HUD
    private static int deceptiveHudTicks = 0;
    private static int deceptiveHalfHearts = 4;

    // 3. Micro-Blackout
    private static int blackoutTicks = 0;
    private static int blackoutMaxTicks = 1;
    private static int blackoutTargetId = -1;
    private static int blackoutAuxSlot = -1;
    private static boolean blackoutSnapped = false;

    // 4. Phantom Echo footsteps
    private static int echoWindowTicks = 0;
    private static double echoWalkAccum = 0.0D;
    private static boolean echoWasMoving = false;
    private static SoundEvent lastStepSound = null;
    private static final Deque<PendingStep> PENDING_STEPS = new ArrayDeque<>();

    // 5. Uncanny Stare (64-block near & far body+head lock + PsychoEyes -> HOLDS UNTIL YOU NOTICE ONE!)
    private static boolean uncannyStareActive = false;
    private static int uncannyStareAgeTicks = 0;
    private static int uncannyStareMaxCap = 1200;
    private static int uncannyNoticeTicks = 0;
    private static int uncannyBreakCountdown = -1;
    private static final Map<Integer, SavedEntityPose> SAVED_POSES = new ConcurrentHashMap<>();

    // 6. Motor Tremor & Involuntary Hand Spasm (Edgerunners shaking 1st-person hand + escalating nerve jolts!)
    private static int motorTremorTicks = 0;
    private static int motorTremorMaxTicks = 1;
    private static int motorTargetId = -1;
    private static float spasmPitchKick = 0.0F;
    private static float spasmYawKick = 0.0F;
    private static float spasmRollKick = 0.0F;
    private static float handShakeBurst = 0.0F;
    private static int spasmCountdown = 0;

    // 7. Hotbar Hijack (weapon snaps back with native glitch if holstered)
    private static int hijackTicks = 0;
    private static int hijackWeaponSlot = -1;
    private static int hijackSnapsRemaining = 0;

    // 8. Phantom Holocall (extended ringing -> auto-answers itself -> corrupted dead-line transmission -> static cutoff!)
    private static int phantomHolocallTicks = 0;
    private static int phantomHolocallMaxTicks = 1;
    private static int phantomHolocallAnswerAt = 0;
    private static String phantomHolocallCaller = "UNKNOWN";
    private static boolean phantomHolocallAnswered = false;
    private static boolean phantomHolocallLine1Sent = false;
    private static boolean phantomHolocallLine2Sent = false;

    private static ItemStack loadedCrossbowCache;
    private static ItemStack emptyCrossbowCache;

    private record PendingStep(int playAtTick, SoundEvent sound, double x, double y, double z, float volume, float pitch) {}
    private record SavedEntityPose(float yBodyRot, float yBodyRotO, float yHeadRot, float yHeadRotO, float xRot, float xRotO) {}

    private SparkClientHandler() {}

    public static void handle(SparkEventPayload payload) {
        if (MadnessClientHandler.isLocalActive()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            return;
        }

        SparkEventType type = SparkEventType.byId(payload.eventId());
        switch (type) {
            case BETRAYAL_SPARK -> {
                betrayalTicks = Math.max(betrayalTicks, payload.durationTicks());
                betrayalSubjectId = payload.subjectEntityId();
                betrayalAimTargetId = payload.aimTargetEntityId();
                BetrayalScene.start(betrayalTicks);
                pulseNativePsychosis(0.34F, 0, false);
                player.playSound(HumanitySounds.HEARTBEAT, 0.72F, 1.15F);
                highlightEntityNative(mc, betrayalSubjectId, payload.durationTicks() * 50L);
            }
            case CHROME_REFLEX -> {
                pulseNativePsychosis(0.30F, 0, false);
                player.playSound(HumanitySounds.GLITCH, 0.52F, 1.08F);
                if (payload.auxSlot() >= 0 && payload.auxSlot() < 9) {
                    player.getInventory().selected = payload.auxSlot();
                    float yawDelta = (player.getRandom().nextFloat() - 0.5F) * 12.0F;
                    float pitchDelta = (player.getRandom().nextFloat() - 0.5F) * 5.0F;
                    player.setYRot(player.getYRot() + yawDelta);
                    player.setXRot(Mth.clamp(player.getXRot() + pitchDelta, -90.0F, 90.0F));
                }
                if (payload.subjectEntityId() >= 0) {
                    highlightEntityNative(mc, payload.subjectEntityId(), payload.durationTicks() * 50L);
                }
            }
            case DECEPTIVE_HUD -> {
                deceptiveHudTicks = Math.max(deceptiveHudTicks, payload.durationTicks());
                deceptiveHalfHearts = Mth.clamp(payload.auxSlot() > 0 ? payload.auxSlot() : 4, 2, 6);
            }
            case MICRO_BLACKOUT -> {
                blackoutTicks = Math.max(16, payload.durationTicks());
                blackoutMaxTicks = blackoutTicks;
                blackoutTargetId = payload.subjectEntityId();
                blackoutAuxSlot = payload.auxSlot();
                blackoutSnapped = false;
                pulseNativePsychosis(0.84F, 0, true);
                player.playSound(HumanitySounds.GLITCH, 0.80F, 0.84F);
            }
            case PHANTOM_ECHO -> {
                echoWindowTicks = Math.max(echoWindowTicks, payload.durationTicks());
                echoWalkAccum = 0.0D;
                echoWasMoving = false;
            }
            case UNCANNY_STARE -> {
                uncannyStareActive = true;
                uncannyStareAgeTicks = 0;
                uncannyStareMaxCap = Math.max(400, payload.durationTicks());
                uncannyNoticeTicks = 0;
                uncannyBreakCountdown = -1;
            }
            case PERIPHERAL_SHADOW -> {
                spawnNativePlayerDoppelganger(mc, player, payload.subjectEntityId());
            }
            case OPTIC_FALSE_HOSTILES -> {
                triggerOpticFalseHostiles(mc, player, payload.durationTicks());
            }
            case MOTOR_TREMOR_LOCK -> {
                motorTremorTicks = Math.max(85, payload.durationTicks());
                motorTremorMaxTicks = motorTremorTicks;
                motorTargetId = payload.subjectEntityId();
                spasmCountdown = 6;
                handShakeBurst = 0.45F;
                pulseNativePsychosis(0.24F, 0, false);
                player.playSound(HumanitySounds.GLITCH, 0.28F, 1.38F);
            }
            case PHANTOM_WOUND -> {
                triggerPhantomWound(mc, player);
            }
            case HOTBAR_HIJACK -> {
                int slot = payload.auxSlot();
                if (slot >= 0 && slot < 9) {
                    player.getInventory().selected = slot;
                    hijackWeaponSlot = slot;
                    hijackTicks = Math.max(60, payload.durationTicks());
                    hijackSnapsRemaining = 1;
                    player.playSound(HumanitySounds.GLITCH, 0.30F, 1.25F);
                }
            }
            case BLIND_SPOT_BREACH -> {
                triggerBlindSpotBreach(mc, player);
            }
            case PHANTOM_HOLOCALL -> {
                triggerPhantomHolocall(mc, player, payload.durationTicks(), payload.subjectEntityId());
            }
        }
    }

    public static void clientTick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            clear();
            return;
        }

        // 1. Betrayal Spark
        BetrayalScene.tick(player, betrayalTicks > 0 ? mc.level.getEntity(betrayalSubjectId) : null);
        if (betrayalTicks > 0) {
            betrayalTicks--;
            if (betrayalTicks == 0) {
                betrayalSubjectId = -1;
                betrayalAimTargetId = -1;
            }
        }

        // 2. Deceptive HUD
        if (deceptiveHudTicks > 0) {
            deceptiveHudTicks--;
        }

        // 3. Micro-Blackout dissociation peak
        if (blackoutTicks > 0) {
            int elapsed = blackoutMaxTicks - blackoutTicks;
            if (!blackoutSnapped && elapsed >= 6) {
                blackoutSnapped = true;
                if (blackoutAuxSlot >= 0 && blackoutAuxSlot < 9) {
                    player.getInventory().selected = blackoutAuxSlot;
                }
                snapAimTowardTarget(mc, player, blackoutTargetId);
            }
            blackoutTicks--;
        }

        // 4. Phantom Echo footsteps
        tickPhantomEcho(mc, player);

        // 5. Uncanny Stare -> holds across 64 blocks until the player actually catches a staring creature in their gaze!
        if (uncannyStareActive) {
            tickUncannyStare(mc, player);
        }

        // 6. Motor Tremor & Involuntary Hand Spasm (David Martinez trembling 1st-person hand + escalating nerve jolts)
        if (motorTremorTicks > 0) {
            tickMotorTremor(mc, player);
        }

        // 7. Hotbar Hijack
        if (hijackTicks > 0) {
            hijackTicks--;
            if (hijackSnapsRemaining > 0 && hijackWeaponSlot >= 0 && hijackWeaponSlot < 9
                    && player.getInventory().selected != hijackWeaponSlot) {
                hijackSnapsRemaining--;
                player.getInventory().selected = hijackWeaponSlot;
                pulseNativePsychosis(0.24F, 0, false);
                player.playSound(HumanitySounds.GLITCH, 0.45F, 1.15F);
            }
            if (hijackTicks == 0) {
                hijackWeaponSlot = -1;
                hijackSnapsRemaining = 0;
            }
        }

        // 8. Phantom Holocall -> extended ringing -> self-answers with corrupted transmission -> cuts to static!
        if (phantomHolocallTicks > 0) {
            tickPhantomHolocall(player);
        }
    }

    private static void tickUncannyStare(Minecraft mc, LocalPlayer player) {
        uncannyStareAgeTicks++;

        if (uncannyBreakCountdown > 0) {
            uncannyBreakCountdown--;
            if (uncannyBreakCountdown == 0) {
                endUncannyStare(player, true);
            }
            return;
        }

        if (uncannyStareAgeTicks >= uncannyStareMaxCap) {
            endUncannyStare(player, false);
            return;
        }

        // Wait 1 second so mobs smoothly turn onto you before notice detection starts; check every 2 ticks
        if (uncannyStareAgeTicks >= 20 && (uncannyStareAgeTicks & 1) == 0 && mc.level != null) {
            Vec3 eye = player.getEyePosition();
            Vec3 look = player.getLookAngle().normalize();
            AABB box = player.getBoundingBox().inflate(UNCANNY_STARE_RADIUS);
            List<LivingEntity> candidates = mc.level.getEntitiesOfClass(
                    LivingEntity.class, box,
                    e -> e != player && e.isAlive() && !e.isInvisible()
            );

            boolean spotted = false;
            for (LivingEntity e : candidates) {
                Vec3 toEntity = e.getEyePosition().subtract(eye);
                double distSq = toEntity.lengthSqr();
                if (distSq < 1.0D || distSq > UNCANNY_STARE_RADIUS_SQ) {
                    continue;
                }
                double dot = toEntity.normalize().dot(look);
                // Slightly stricter cone for distant mobs so you truly register them staring at you
                double minDot = distSq > (24.0D * 24.0D) ? 0.94D : 0.89D;
                if (dot >= minDot && player.hasLineOfSight(e)) {
                    spotted = true;
                    break;
                }
            }

            if (spotted) {
                uncannyNoticeTicks += 2;
                if (uncannyNoticeTicks >= 10) {
                    // You caught them staring! Hold the chilling eye contact for ~0.9s, then snap everyone back!
                    uncannyBreakCountdown = 18;
                    player.playSound(HumanitySounds.HEARTBEAT, 0.45F, 1.05F);
                }
            } else if (uncannyNoticeTicks > 0) {
                uncannyNoticeTicks = Math.max(0, uncannyNoticeTicks - 1);
            }
        }
    }

    private static void endUncannyStare(LocalPlayer player, boolean noticed) {
        uncannyStareActive = false;
        uncannyStareAgeTicks = 0;
        uncannyNoticeTicks = 0;
        uncannyBreakCountdown = -1;
        SAVED_POSES.clear();
        if (noticed) {
            pulseNativePsychosis(0.32F, 0, false);
            player.playSound(HumanitySounds.GLITCH, 0.36F, 1.30F);
        }
    }

    private static void tickMotorTremor(Minecraft mc, LocalPlayer player) {
        motorTremorTicks--;
        float progress = 1.0F - ((float) motorTremorTicks / (float) Math.max(1, motorTremorMaxTicks));
        // Escalates from subtle start -> intense mid-peak -> lingering shaky aftermath
        float intensity = (float) Math.sin(progress * Math.PI);
        float ramp = Mth.clamp(0.35F + intensity * 0.85F, 0.25F, 1.15F);

        spasmPitchKick *= 0.30F;
        spasmYawKick *= 0.30F;
        spasmRollKick *= 0.25F;
        handShakeBurst *= 0.78F;

        spasmCountdown--;
        if (spasmCountdown <= 0) {
            spasmCountdown = Math.max(5, (int) (13 - ramp * 5) + player.getRandom().nextInt(8));
            spasmPitchKick = (player.getRandom().nextFloat() - 0.5F) * 2.8F * ramp;
            spasmYawKick = (player.getRandom().nextFloat() - 0.5F) * 3.6F * ramp;
            spasmRollKick = (player.getRandom().nextBoolean() ? 1.0F : -1.0F) * (0.75F + player.getRandom().nextFloat() * 0.95F) * ramp;
            handShakeBurst = 1.0F;

            // Involuntary hand twitch/half-swing (client visual only — never deals accidental server damage)
            if (player.getRandom().nextFloat() < 0.72F) {
                InteractionHand twitchHand = player.getRandom().nextFloat() < 0.82F
                        ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
                player.swing(twitchHand);
                player.playSound(HumanitySounds.GLITCH, 0.22F + 0.14F * ramp, 1.32F + player.getRandom().nextFloat() * 0.28F);
            }

            // Faint neural spark arcing right off your shaking right hand
            if (mc.level != null && player.getRandom().nextFloat() < 0.60F) {
                Vec3 look = player.getLookAngle();
                Vec3 right = new Vec3(-look.z, 0.0D, look.x);
                if (right.lengthSqr() > 1.0E-4D) {
                    right = right.normalize().scale(0.32D);
                    Vec3 handPos = player.getEyePosition().add(look.scale(0.55D)).add(right).add(0.0D, -0.22D, 0.0D);
                    mc.level.addParticle(ParticleTypes.ELECTRIC_SPARK, handPos.x, handPos.y, handPos.z, 0.0D, 0.01D, 0.0D);
                }
            }

            // Peak heartbeat & short optic flicker
            if (progress > 0.38F && progress < 0.65F && player.getRandom().nextFloat() < 0.50F) {
                player.playSound(HumanitySounds.HEARTBEAT, 0.52F, 1.18F);
                pulseNativePsychosis(0.28F, 0, false);
            }

            // Brief involuntary aim jerk toward nearest living target
            if (motorTargetId >= 0 && mc.level != null) {
                Entity target = mc.level.getEntity(motorTargetId);
                if (target != null && target.isAlive() && target != player && target.distanceToSqr(player) <= 22.0D * 22.0D) {
                    Vec3 diff = target.getEyePosition().subtract(player.getEyePosition());
                    double horiz = Math.sqrt(diff.x * diff.x + diff.z * diff.z);
                    float targetYaw = (float) (Mth.atan2(diff.z, diff.x) * (180.0D / Math.PI)) - 90.0F;
                    float targetPitch = (float) (-(Mth.atan2(diff.y, Math.max(1.0E-4D, horiz)) * (180.0D / Math.PI)));
                    float yawDiff = Mth.wrapDegrees(targetYaw - player.getYRot());
                    float pitchDiff = targetPitch - player.getXRot();
                    if (Math.abs(yawDiff) < 75.0F) {
                        player.setYRot(player.getYRot() + Mth.clamp(yawDiff * 0.24F * ramp, -7.0F, 7.0F));
                        player.setXRot(Mth.clamp(player.getXRot() + Mth.clamp(pitchDiff * 0.20F * ramp, -4.5F, 4.5F), -85.0F, 85.0F));
                    }
                }
            }
        }

        if (motorTremorTicks == 0) {
            motorTargetId = -1;
            spasmPitchKick = 0.0F;
            spasmYawKick = 0.0F;
            spasmRollKick = 0.0F;
            handShakeBurst = 0.0F;
        }
    }

    private static void tickPhantomHolocall(LocalPlayer player) {
        int elapsed = phantomHolocallMaxTicks - phantomHolocallTicks;

        // Subtle tense heartbeat while the call keeps ringing persistently
        if (elapsed == 68) {
            player.playSound(HumanitySounds.HEARTBEAT, 0.42F, 0.94F);
        }

        // Phase 2: The call answers ITSELF even though you didn't pick up!
        if (!phantomHolocallAnswered && elapsed >= phantomHolocallAnswerAt) {
            phantomHolocallAnswered = true;
            if (Holocall.clientReceiver != null) {
                Holocall.clientReceiver.accept(new Holocall.State(
                        Holocall.State.CONNECTED, Component.literal(phantomHolocallCaller)
                ));
            }
            player.playSound(HumanitySounds.GLITCH, 0.44F, 1.14F);
            pulseNativePsychosis(0.24F, 0, false);
        }

        // Type out dead-line / corrupted neural transmission inside the official Holocall box
        if (phantomHolocallAnswered && !phantomHolocallLine1Sent && elapsed >= phantomHolocallAnswerAt + 8) {
            phantomHolocallLine1Sent = true;
            if (Holocall.clientReceiver != null) {
                Holocall.clientReceiver.accept(new Holocall.Line(Component.literal("...")));
            }
        }
        if (phantomHolocallAnswered && !phantomHolocallLine2Sent && elapsed >= phantomHolocallAnswerAt + 30) {
            phantomHolocallLine2Sent = true;
            if (Holocall.clientReceiver != null) {
                Holocall.clientReceiver.accept(new Holocall.Line(Component.literal("... // 0x00 // ...")));
            }
            player.playSound(HumanitySounds.HEARTBEAT, 0.56F, 1.08F);
        }

        phantomHolocallTicks--;
        if (phantomHolocallTicks == 0) {
            if (Holocall.clientReceiver != null) {
                Holocall.clientReceiver.accept(new Holocall.State(Holocall.State.NONE, Component.empty()));
            }
            pulseNativePsychosis(0.42F, 0, false);
            player.playSound(HumanitySounds.GLITCH, 0.62F, 0.92F);
        }
    }

    public static void clear() {
        BetrayalScene.clear();
        betrayalTicks = 0;
        betrayalSubjectId = -1;
        betrayalAimTargetId = -1;
        deceptiveHudTicks = 0;
        blackoutTicks = 0;
        blackoutSnapped = false;
        echoWindowTicks = 0;
        echoWalkAccum = 0.0D;
        echoWasMoving = false;
        lastStepSound = null;
        PENDING_STEPS.clear();
        uncannyStareActive = false;
        uncannyStareAgeTicks = 0;
        uncannyNoticeTicks = 0;
        uncannyBreakCountdown = -1;
        SAVED_POSES.clear();
        motorTremorTicks = 0;
        motorTargetId = -1;
        spasmPitchKick = 0.0F;
        spasmYawKick = 0.0F;
        spasmRollKick = 0.0F;
        handShakeBurst = 0.0F;
        hijackTicks = 0;
        hijackWeaponSlot = -1;
        hijackSnapsRemaining = 0;
        if (phantomHolocallTicks > 0 && Holocall.clientReceiver != null) {
            Holocall.clientReceiver.accept(new Holocall.State(Holocall.State.NONE, Component.empty()));
        }
        phantomHolocallTicks = 0;
        phantomHolocallAnswered = false;
        phantomHolocallLine1Sent = false;
        phantomHolocallLine2Sent = false;
    }

    // ==================== NATIVE CHROMEWARE EVENT TRIGGERS ====================

    /**
     * Spawns a 100% native Create: Chromeware 3D textured player doppelganger via {@link Hallucinations#illusion}
     * using {@link Acquaintances#look} (exact skin, armor, cyberlimbs & implant colors) + glitching PsychoEyes!
     */
    private static void spawnNativePlayerDoppelganger(Minecraft mc, LocalPlayer player, int otherPlayerId) {
        Player source = player;
        if (otherPlayerId >= 0 && mc.level != null && mc.level.getEntity(otherPlayerId) instanceof Player other) {
            source = other;
        }
        GameProfile profile = source.getGameProfile();
        CompoundTag look = Acquaintances.look(source);
        Acquaintances.Known known = new Acquaintances.Known(
                profile.getId(), profile.getName(), 120, 8.0F, look
        );
        CompoundTag tag = new CompoundTag();
        tag.put(HumanityPackets.Episode.PLAYER, known.tag());
        Hallucinations.illusion(tag);
        pulseNativePsychosis(0.24F, 0, false);
    }

    private static void triggerOpticFalseHostiles(Minecraft mc, LocalPlayer player, int durationTicks) {
        if (mc.level == null) {
            return;
        }
        AABB box = player.getBoundingBox().inflate(24.0D);
        List<LivingEntity> peaceful = mc.level.getEntitiesOfClass(
                LivingEntity.class, box,
                e -> e != player && e.isAlive()
                        && (e instanceof AbstractVillager || e instanceof Animal || e instanceof IronGolem || e instanceof Player)
        );
        long ms = Math.max(2500L, durationTicks * 50L);
        int tagged = 0;
        for (LivingEntity e : peaceful) {
            KiroshiHighlights.highlight(e, ms);
            tagged++;
            if (tagged >= 8) {
                break;
            }
        }
        if (tagged > 0) {
            pulseNativePsychosis(0.24F, 0, false);
            player.playSound(NetrunningSounds.PING, 0.52F, 1.08F);
        }
    }

    private static void triggerPhantomWound(Minecraft mc, LocalPlayer player) {
        if (mc.level == null) {
            return;
        }
        player.hurtTime = 6;
        player.hurtDuration = 8;
        Vec3 look = player.getLookAngle();
        Vec3 behind = player.position().add(-look.x * 1.5D, 1.2D, -look.z * 1.5D);
        mc.level.playLocalSound(behind.x, behind.y, behind.z,
                SoundEvents.ARROW_HIT_PLAYER, SoundSource.PLAYERS, 0.65F, 0.88F, false);
        mc.level.playLocalSound(behind.x, behind.y, behind.z,
                SoundEvents.PLAYER_HURT, SoundSource.PLAYERS, 0.72F, 0.96F, false);
        deceptiveHudTicks = Math.max(deceptiveHudTicks, 32);
        deceptiveHalfHearts = Math.max(2, (int) Math.ceil(player.getHealth()) - 7);
        pulseNativePsychosis(0.32F, 0, false);
    }

    private static void triggerPhantomHolocall(Minecraft mc, LocalPlayer player, int durationTicks, int otherPlayerId) {
        if (Holocall.clientReceiver == null) {
            return;
        }
        String callerName = player.getScoreboardName();
        if (otherPlayerId >= 0 && mc.level != null && mc.level.getEntity(otherPlayerId) instanceof Player other) {
            callerName = other.getScoreboardName();
        } else if (player.getRandom().nextFloat() < 0.25F) {
            callerName = "UNKNOWN";
        }
        int total = Math.max(150, durationTicks);
        phantomHolocallCaller = callerName;
        phantomHolocallTicks = total;
        phantomHolocallMaxTicks = total;
        // Ring persistently for ~66% of the duration (~5.3-6.3s), then auto-answer for ~2.8s!
        phantomHolocallAnswerAt = (int) (total * 0.66F);
        phantomHolocallAnswered = false;
        phantomHolocallLine1Sent = false;
        phantomHolocallLine2Sent = false;

        Holocall.clientReceiver.accept(new Holocall.State(Holocall.State.INCOMING, Component.literal(callerName)));
    }

    private static void triggerBlindSpotBreach(Minecraft mc, LocalPlayer player) {
        Level level = mc.level;
        if (level == null) {
            return;
        }
        Vec3 look = player.getLookAngle();
        Vec3 backHoriz = new Vec3(-look.x, 0.0D, -look.z);
        if (backHoriz.lengthSqr() < 1.0E-4D) {
            backHoriz = new Vec3(0.0D, 0.0D, -1.0D);
        } else {
            backHoriz = backHoriz.normalize();
        }

        BlockPos foundDoor = null;
        BlockPos foundChest = null;
        BlockPos origin = player.blockPosition();
        for (int dx = -6; dx <= 6; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -6; dz <= 6; dz++) {
                    if (dx == 0 && dz == 0) continue;
                    Vec3 toBlock = new Vec3(dx, 0.0D, dz).normalize();
                    if (toBlock.dot(backHoriz) < 0.40D) continue;
                    BlockPos pos = origin.offset(dx, dy, dz);
                    Block b = level.getBlockState(pos).getBlock();
                    if (foundDoor == null && (b instanceof DoorBlock || b instanceof TrapDoorBlock || b instanceof FenceGateBlock)) {
                        foundDoor = pos;
                    } else if (foundChest == null && (b instanceof ChestBlock || b instanceof BarrelBlock || b instanceof ShulkerBoxBlock)) {
                        foundChest = pos;
                    }
                }
            }
        }

        if (foundDoor != null) {
            level.playLocalSound(foundDoor.getX() + 0.5D, foundDoor.getY() + 0.5D, foundDoor.getZ() + 0.5D,
                    SoundEvents.WOODEN_DOOR_OPEN, SoundSource.BLOCKS, 0.85F, 0.88F, false);
        } else if (foundChest != null) {
            level.playLocalSound(foundChest.getX() + 0.5D, foundChest.getY() + 0.5D, foundChest.getZ() + 0.5D,
                    SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.72F, 0.92F, false);
        } else {
            Vec3 neckBehind = player.getEyePosition().add(backHoriz.scale(1.85D));
            level.playLocalSound(neckBehind.x, neckBehind.y, neckBehind.z,
                    SoundEvents.CROSSBOW_LOADING_END.value(), SoundSource.PLAYERS, 0.55F, 1.15F, false);
        }

        Vec3 rightVec = new Vec3(-look.z, 0.0D, look.x);
        if (rightVec.lengthSqr() > 1.0E-4D) {
            rightVec = rightVec.normalize().scale(player.getRandom().nextBoolean() ? 1.1D : -1.1D);
            Vec3 sparkPos = player.getEyePosition().add(look.scale(1.3D)).add(rightVec);
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, sparkPos.x, sparkPos.y - 0.1D, sparkPos.z, 0.0D, -0.02D, 0.0D);
        }
    }

    // ==================== CLIENT RENDERING & VIEWPORT HOOKS ====================

    /**
     * Uncanny Stare (Pre): smoothly turns BOTH body AND head of every living creature within 64 blocks straight at you!
     */
    public static void onRenderLivingPre(RenderLivingEvent.Pre<?, ?> event) {
        if (isBetrayalSubject(event.getEntity())) {
            turnBetrayalSubject(event.getEntity(), event.getPartialTick());
            return;
        }
        if (!uncannyStareActive) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        LivingEntity entity = event.getEntity();
        if (player == null || entity == player || entity.distanceToSqr(player) > UNCANNY_STARE_RADIUS_SQ) {
            return;
        }

        SAVED_POSES.put(entity.getId(), new SavedEntityPose(
                entity.yBodyRot, entity.yBodyRotO,
                entity.yHeadRot, entity.yHeadRotO,
                entity.getXRot(), entity.xRotO
        ));

        Vec3 diff = player.getEyePosition().subtract(entity.getEyePosition());
        double horiz = Math.sqrt(diff.x * diff.x + diff.z * diff.z);
        if (horiz < 1.0E-4D) {
            return;
        }
        float targetYaw = (float) (Mth.atan2(diff.z, diff.x) * (180.0D / Math.PI)) - 90.0F;
        float targetPitch = Mth.clamp((float) (-(Mth.atan2(diff.y, horiz) * (180.0D / Math.PI))), -65.0F, 65.0F);

        float fadeIn = Mth.clamp(uncannyStareAgeTicks / 12.0F, 0.0F, 1.0F);
        float fadeOut = (uncannyBreakCountdown > 0 && uncannyBreakCountdown < 5)
                ? (uncannyBreakCountdown / 5.0F) : 1.0F;
        float blend = Math.min(fadeIn, fadeOut);

        float blendedBody = entity.yBodyRot + Mth.wrapDegrees(targetYaw - entity.yBodyRot) * (blend * 0.88F);
        float blendedHead = entity.yHeadRot + Mth.wrapDegrees(targetYaw - entity.yHeadRot) * blend;
        float blendedPitch = Mth.lerp(blend, entity.getXRot(), targetPitch);

        entity.yBodyRot = blendedBody;
        entity.yBodyRotO = blendedBody;
        entity.yHeadRot = blendedHead;
        entity.yHeadRotO = blendedHead;
        entity.setXRot(blendedPitch);
        entity.xRotO = blendedPitch;
    }

    /** Squares the shooter's body up to its target. {@link #onRenderLivingPost} puts the real rotation back. */
    private static void turnBetrayalSubject(LivingEntity entity, float partialTick) {
        Entity target = betrayalAimTarget();
        if (target == null || target == entity) {
            return;
        }
        SAVED_POSES.put(entity.getId(), new SavedEntityPose(
                entity.yBodyRot, entity.yBodyRotO,
                entity.yHeadRot, entity.yHeadRotO,
                entity.getXRot(), entity.xRotO
        ));
        Vec3 diff = target.getEyePosition().subtract(entity.getEyePosition());
        float targetYaw = (float) (Mth.atan2(diff.z, diff.x) * (180.0D / Math.PI)) - 90.0F;
        float bodyYaw = Mth.rotLerp(BetrayalScene.focus(partialTick), Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot), targetYaw);
        entity.yBodyRot = bodyYaw;
        entity.yBodyRotO = bodyYaw;
    }

    public static void onRenderLivingPost(RenderLivingEvent.Post<?, ?> event) {
        SavedEntityPose saved = SAVED_POSES.remove(event.getEntity().getId());
        if (saved != null) {
            LivingEntity entity = event.getEntity();
            entity.yBodyRot = saved.yBodyRot();
            entity.yBodyRotO = saved.yBodyRotO();
            entity.yHeadRot = saved.yHeadRot();
            entity.yHeadRotO = saved.yHeadRotO();
            entity.setXRot(saved.xRot());
            entity.xRotO = saved.xRotO();
        }
    }

    /**
     * Real 1st-person hand/weapon/cyberarm neurological tremor (David Martinez shaking hand!) during MOTOR_TREMOR_LOCK.
     */
    public static void onRenderHand(RenderHandEvent event) {
        if (motorTremorTicks <= 0) {
            return;
        }
        float shakeScale = ChromewarePlusConfig.cameraShakeIntensity();
        if (shakeScale <= 0.005F) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        float progress = 1.0F - ((float) motorTremorTicks / (float) Math.max(1, motorTremorMaxTicks));
        float envelope = Mth.clamp((float) Math.sin(progress * Math.PI) * 1.25F, 0.20F, 1.0F) * shakeScale;
        float amp = (0.0085F + handShakeBurst * 0.022F) * envelope;

        // High-frequency crisp nerve jitter (incommensurate frequencies -> erratic, NOT robotic sine wave)
        double t = (player.tickCount + event.getPartialTick()) * 1.65D;
        double jitterX = (Math.sin(t * 7.3D) * 0.55D + Math.sin(t * 17.1D) * 0.45D) * amp;
        double jitterY = (Math.cos(t * 9.7D) * 0.55D + Math.sin(t * 19.4D) * 0.45D) * amp;
        float twistDeg = (float) (Math.sin(t * 13.7D) * (1.8F + handShakeBurst * 4.2F) * envelope);

        PoseStack pose = event.getPoseStack();
        pose.translate(jitterX, jitterY, 0.0D);
        pose.mulPose(Axis.ZP.rotationDegrees(twistDeg));
    }

    /**
     * Camera micro-spasm hook: crisp asymmetric 2-frame neurological twitches (ZERO smooth drunk roll!).
     */
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (motorTremorTicks <= 0) {
            return;
        }
        float shakeScale = ChromewarePlusConfig.cameraShakeIntensity();
        if (shakeScale <= 0.005F) {
            return;
        }
        if (Math.abs(spasmPitchKick) > 0.02F || Math.abs(spasmYawKick) > 0.02F || Math.abs(spasmRollKick) > 0.02F) {
            event.setPitch(event.getPitch() + spasmPitchKick * shakeScale);
            event.setYaw(event.getYaw() + spasmYawKick * shakeScale);
            event.setRoll(event.getRoll() + spasmRollKick * shakeScale);
        }
    }

    // ==================== HELPERS & ACCESSORS ====================

    private static void tickPhantomEcho(Minecraft mc, LocalPlayer player) {
        int tickNow = player.tickCount;
        while (!PENDING_STEPS.isEmpty() && PENDING_STEPS.peek().playAtTick() <= tickNow) {
            PendingStep step = PENDING_STEPS.poll();
            mc.level.playLocalSound(step.x(), step.y(), step.z(), step.sound(),
                    player.getSoundSource(), step.volume(), step.pitch(), false);
        }
        if (echoWindowTicks <= 0) {
            return;
        }
        echoWindowTicks--;

        double horizSpeed = player.getDeltaMovement().horizontalDistance();
        boolean movingOnGround = player.onGround() && horizSpeed > 0.045D && !player.isShiftKeyDown();

        if (movingOnGround) {
            BlockPos below = player.getOnPos();
            BlockState state = mc.level.getBlockState(below);
            if (!state.isAir()) {
                lastStepSound = state.getSoundType(mc.level, below, player).getStepSound();
            }
            echoWalkAccum += horizSpeed;
            if (echoWalkAccum >= 1.55D && lastStepSound != null) {
                echoWalkAccum = 0.0D;
                queueEchoStep(player, tickNow + 7, 0.42F, 0.96F);
            }
            echoWasMoving = true;
        } else if (echoWasMoving) {
            echoWasMoving = false;
            echoWalkAccum = 0.0D;
            if (lastStepSound != null) {
                queueEchoStep(player, tickNow + 8, 0.58F, 0.92F);
            }
        }
    }

    private static void queueEchoStep(LocalPlayer player, int playAtTick, float volume, float pitch) {
        Vec3 look = player.getLookAngle();
        Vec3 backHoriz = new Vec3(-look.x, 0.0D, -look.z);
        if (backHoriz.lengthSqr() < 1.0E-4D) {
            backHoriz = new Vec3(0.0D, 0.0D, -1.0D);
        } else {
            backHoriz = backHoriz.normalize().scale(1.85D);
        }
        Vec3 pos = player.position().add(backHoriz);
        PENDING_STEPS.add(new PendingStep(playAtTick, lastStepSound, pos.x, pos.y, pos.z, volume, pitch));
    }

    private static void snapAimTowardTarget(Minecraft mc, LocalPlayer player, int entityId) {
        if (mc.level == null) {
            return;
        }
        Entity target = entityId >= 0 ? mc.level.getEntity(entityId) : null;
        if (target != null && target.isAlive() && target != player) {
            Vec3 diff = target.getEyePosition().subtract(player.getEyePosition());
            double horiz = Math.sqrt(diff.x * diff.x + diff.z * diff.z);
            float targetYaw = (float) (Mth.atan2(diff.z, diff.x) * (180.0D / Math.PI)) - 90.0F;
            float targetPitch = (float) (-(Mth.atan2(diff.y, horiz) * (180.0D / Math.PI)));
            player.setYRot(targetYaw);
            player.setXRot(Mth.clamp(targetPitch, -75.0F, 75.0F));
        } else {
            float yawDelta = (player.getRandom().nextBoolean() ? 1.0F : -1.0F) * (25.0F + player.getRandom().nextFloat() * 30.0F);
            player.setYRot(player.getYRot() + yawDelta);
        }
    }

    static void pulseNativePsychosis(float intensity, int attackTicks, boolean spacing) {
        float shaderScale = ChromewarePlusConfig.sparkShaderIntensity();
        if (shaderScale <= 0.01F) {
            return;
        }
        if (HumanityPackets.clientReceiver != null) {
            HumanityPackets.Episode episode = new HumanityPackets.Episode(
                    HumanityPackets.Episode.EPISODE,
                    Mth.clamp(intensity * shaderScale, 0.05F, 1.0F),
                    attackTicks,
                    spacing,
                    new CompoundTag()
            );
            HumanityPackets.clientReceiver.accept(episode);
        }
    }

    private static void highlightEntityNative(Minecraft mc, int entityId, long durationMs) {
        if (mc.level == null || entityId < 0) {
            return;
        }
        Entity entity = mc.level.getEntity(entityId);
        if (entity != null && entity.isAlive()) {
            KiroshiHighlights.highlight(entity, Math.max(1500L, durationMs));
        }
    }

    public static boolean isUncannyStareActive() {
        return uncannyStareActive;
    }

    public static boolean isBetrayalSubject(Entity entity) {
        return betrayalTicks > 0 && entity != null && entity.getId() == betrayalSubjectId;
    }

    public static Entity betrayalAimTarget() {
        if (betrayalTicks <= 0 || betrayalAimTargetId < 0) {
            return null;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return null;
        }
        Entity target = mc.level.getEntity(betrayalAimTargetId);
        return target != null ? target : mc.player;
    }

    /** Head yaw and pitch (radians, relative to the body) that look at the aim target, or null without a target. */
    public static float[] betrayalHeadAngles(LivingEntity subject) {
        Entity target = betrayalAimTarget();
        if (target == null || target == subject) {
            return null;
        }
        Vec3 diff = target.getEyePosition().subtract(subject.getEyePosition());
        double horiz = Math.max(1.0E-4D, Math.sqrt(diff.x * diff.x + diff.z * diff.z));
        float worldYawDeg = (float) (Mth.atan2(diff.z, diff.x) * (180.0D / Math.PI)) - 90.0F;
        return new float[] {
                Mth.clamp(Mth.wrapDegrees(worldYawDeg - subject.yBodyRot) * Mth.DEG_TO_RAD, -1.25F, 1.25F),
                Mth.clamp((float) -Mth.atan2(diff.y, horiz), -0.95F, 0.95F)
        };
    }

    public static ItemStack betrayalWeaponStack(LivingEntity subject) {
        if (GunCompatBridge.isGunStack(subject.getMainHandItem())) {
            return subject.getMainHandItem();
        }
        if (subject instanceof Player otherPlayer) {
            int gunSlot = GunCompatBridge.findWeaponSlotInHotbar(otherPlayer);
            if (gunSlot >= 0) {
                ItemStack found = otherPlayer.getInventory().getItem(gunSlot);
                if (GunCompatBridge.isGunStack(found)) {
                    return found;
                }
            }
        }
        if (!BetrayalScene.isCrossbowCharged()) {
            if (emptyCrossbowCache == null) {
                emptyCrossbowCache = new ItemStack(Items.CROSSBOW);
            }
            return emptyCrossbowCache;
        }
        if (loadedCrossbowCache == null) {
            loadedCrossbowCache = new ItemStack(Items.CROSSBOW);
            loadedCrossbowCache.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.of(List.of(new ItemStack(Items.ARROW))));
        }
        return loadedCrossbowCache;
    }

    public static boolean isDeceptiveHudActive() {
        return deceptiveHudTicks > 0;
    }

    public static int deceptiveHalfHearts() {
        return deceptiveHalfHearts;
    }

    public static float blackoutAlpha() {
        if (blackoutTicks <= 0 || blackoutMaxTicks <= 0) {
            return 0.0F;
        }
        float maxOpacity = ChromewarePlusConfig.blackoutMaxOpacity();
        if (maxOpacity <= 0.005F) {
            return 0.0F;
        }
        int elapsed = blackoutMaxTicks - blackoutTicks;
        if (elapsed < 4) {
            return (elapsed + 1) / 4.0F * maxOpacity;
        }
        if (elapsed < 10) {
            return maxOpacity;
        }
        int fadeTicks = Math.max(1, blackoutMaxTicks - 10);
        float remaining = (float) blackoutTicks / (float) fadeTicks;
        return Mth.clamp(remaining * remaining * maxOpacity, 0.0F, maxOpacity);
    }
}
