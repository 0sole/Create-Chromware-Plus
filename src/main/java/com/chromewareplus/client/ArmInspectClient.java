package com.chromewareplus.client;

import com.chromeware.cyberware.GorillaCombat;
import com.chromeware.mantis.MantisImplant;
import com.chromeware.monowire.MonowireImplant;
import com.chromewareplus.ChromewarePlus;
import com.chromewareplus.cyberware.CyberClawsImplant;
import com.chromewareplus.network.ArmInspectBroadcastPayload;
import com.chromewareplus.network.ArmInspectRequestPayload;
import com.mojang.blaze3d.platform.InputConstants;
import com.zigythebird.playeranim.animation.PlayerAnimResources;
import com.zigythebird.playeranimcore.animation.Animation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Client-side controller for deployed Arm Implant Inspect animations (J key by default):
 * handles keybind input, per-entity animation trigger sequences, and synced metallic
 * audio + spark cues at exact impact frames.
 */
public final class ArmInspectClient {
    public static final ResourceLocation GORILLA_INSPECT_ID =
            ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, "gorilla_inspect");
    public static final ResourceLocation GORILLA_INSPECT_RIGHT_ID =
            ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, "gorilla_inspect_right");
    public static final int GORILLA_INSPECT_TICKS = 35; // 1.73s @ 20 tps

    public static final ResourceLocation MANTIS_INSPECT_LEFT_ID =
            ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, "mantis_inspect_left");
    public static final ResourceLocation MANTIS_INSPECT_RIGHT_ID =
            ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, "mantis_inspect_right");
    public static final int MANTIS_INSPECT_TICKS = 106; // fallback @ 20 tps (5.32s)

    public static final ResourceLocation CLAWS_INSPECT_ID =
            ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, "claws_inspect");
    public static final ResourceLocation CLAWS_INSPECT_RIGHT_ID =
            ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, "claws_inspect_right");
    public static final int CLAWS_INSPECT_TICKS = 58; // 2.88s @ 20 tps

    public static final ResourceLocation MONOWIRE_INSPECT_ID =
            ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, "monowire_inspect");
    public static final ResourceLocation MONOWIRE_INSPECT_ALONE_ID =
            ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, "monowire_inspect_alone");
    private static final int MONOWIRE_INSPECT_TICKS = 80;

    public static int durationTicks(ResourceLocation clipId, int fallbackTicks) {
        Animation anim = PlayerAnimResources.getAnimation(clipId);
        if (anim != null && anim.length() > 0.0F) {
            return Math.max(1, Math.round(anim.length()));
        }
        return fallbackTicks;
    }

    public static final KeyMapping INSPECT_KEY = new KeyMapping(
            "key.chromeware_plus.inspect_arm",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_J, // H is taken by TaCZ inspect and Chromeware's Capri
            "key.categories.chromeware_plus"
    );

    private static final AtomicInteger SEQ_GEN = new AtomicInteger(1);
    private static final Map<Integer, ActiveInspect> ACTIVE = new ConcurrentHashMap<>();
    /** Bitmask per entityId (bit 0 = LEFT, bit 1 = RIGHT) tick-locked to MantisAnimation's actual inspect playback. */
    private static final Map<Integer, Integer> MANTIS_POSE_MASK = new ConcurrentHashMap<>();
    /** Bitmask per entityId (bit 0 = LEFT, bit 1 = RIGHT) tick-locked to GorillaAnimation's actual inspect playback. */
    private static final Map<Integer, Integer> GORILLA_POSE_MASK = new ConcurrentHashMap<>();
    /** Bitmask per entityId (bit 0 = LEFT, bit 1 = RIGHT) tick-locked to CyberClawsAnimation's actual inspect playback. */
    private static final Map<Integer, Integer> CLAWS_POSE_MASK = new ConcurrentHashMap<>();

    /** Bitmask per entityId (bit 0 = LEFT, bit 1 = RIGHT) tick-locked to MonowireAnimation's actual inspect playback. */
    private static final Map<Integer, Integer> MONOWIRE_POSE_MASK = new ConcurrentHashMap<>();

    private static final class ActiveInspect {
        final byte kind;
        final int seq;
        final int durationTicks;
        int elapsedTicks;

        ActiveInspect(byte kind, int seq, int durationTicks) {
            this.kind = kind;
            this.seq = seq;
            this.durationTicks = durationTicks;
            this.elapsedTicks = 0;
        }
    }

    private ArmInspectClient() {}

    public static void handleBroadcast(ArmInspectBroadcastPayload payload) {
        int duration = switch (payload.kind()) {
            case ArmInspectBroadcastPayload.KIND_GORILLA -> durationTicks(GORILLA_INSPECT_ID, GORILLA_INSPECT_TICKS);
            case ArmInspectBroadcastPayload.KIND_MANTIS -> durationTicks(MANTIS_INSPECT_LEFT_ID, MANTIS_INSPECT_TICKS);
            case ArmInspectBroadcastPayload.KIND_CLAWS -> durationTicks(CLAWS_INSPECT_ID, CLAWS_INSPECT_TICKS);
            case ArmInspectBroadcastPayload.KIND_MONOWIRE -> durationTicks(MONOWIRE_INSPECT_ID, MONOWIRE_INSPECT_TICKS);
            default -> 40;
        };
        ACTIVE.put(payload.entityId(), new ActiveInspect(payload.kind(), SEQ_GEN.getAndIncrement(), duration));
    }

    public static void setMantisInspectPoseActive(LivingEntity entity, HumanoidArm arm, boolean active) {
        if (entity == null) {
            return;
        }
        int bit = (arm == HumanoidArm.LEFT) ? 1 : 2;
        MANTIS_POSE_MASK.compute(entity.getId(), (id, cur) -> {
            int next = (cur == null ? 0 : cur);
            next = active ? (next | bit) : (next & ~bit);
            return next == 0 ? null : next;
        });
    }

    public static boolean isPlayingMantisInspect(LivingEntity entity) {
        Integer mask = MANTIS_POSE_MASK.get(entity.getId());
        return mask != null && mask != 0 && MantisImplant.deployed(entity);
    }

    public static boolean isPlayingMantisInspect(LivingEntity entity, HumanoidArm arm) {
        Integer mask = MANTIS_POSE_MASK.get(entity.getId());
        int bit = (arm == HumanoidArm.LEFT) ? 1 : 2;
        return mask != null && (mask & bit) != 0 && MantisImplant.deployed(entity, arm);
    }

    public static void setGorillaInspectPoseActive(LivingEntity entity, HumanoidArm arm, boolean active) {
        if (entity == null) {
            return;
        }
        int bit = (arm == HumanoidArm.LEFT) ? 1 : 2;
        GORILLA_POSE_MASK.compute(entity.getId(), (id, cur) -> {
            int next = (cur == null ? 0 : cur);
            next = active ? (next | bit) : (next & ~bit);
            return next == 0 ? null : next;
        });
    }

    public static boolean isPlayingGorillaInspect(LivingEntity entity) {
        Integer mask = GORILLA_POSE_MASK.get(entity.getId());
        return mask != null && mask != 0 && GorillaCombat.deployed(entity);
    }

    public static boolean isPlayingGorillaInspect(LivingEntity entity, HumanoidArm arm) {
        Integer mask = GORILLA_POSE_MASK.get(entity.getId());
        int bit = (arm == HumanoidArm.LEFT) ? 1 : 2;
        return mask != null && (mask & bit) != 0 && GorillaCombat.deployed(entity, arm);
    }

    public static void setClawsInspectPoseActive(LivingEntity entity, HumanoidArm arm, boolean active) {
        if (entity == null) {
            return;
        }
        int bit = (arm == HumanoidArm.LEFT) ? 1 : 2;
        CLAWS_POSE_MASK.compute(entity.getId(), (id, cur) -> {
            int next = (cur == null ? 0 : cur);
            next = active ? (next | bit) : (next & ~bit);
            return next == 0 ? null : next;
        });
    }

    public static boolean isPlayingClawsInspect(LivingEntity entity) {
        Integer mask = CLAWS_POSE_MASK.get(entity.getId());
        return mask != null && mask != 0 && CyberClawsImplant.deployed(entity);
    }

    public static void setMonowireInspectPoseActive(LivingEntity entity, HumanoidArm arm, boolean active) {
        int bit = (arm == HumanoidArm.LEFT) ? 1 : 2;
        MONOWIRE_POSE_MASK.compute(entity.getId(), (id, cur) -> {
            int mask = cur == null ? 0 : cur;
            int next = active ? (mask | bit) : (mask & ~bit);
            return next == 0 ? null : next;
        });
    }

    public static boolean isPlayingMonowireInspect(LivingEntity entity, HumanoidArm arm) {
        Integer mask = MONOWIRE_POSE_MASK.get(entity.getId());
        int bit = (arm == HumanoidArm.LEFT) ? 1 : 2;
        return mask != null && (mask & bit) != 0 && MonowireImplant.deployed(entity, arm);
    }

    /** Returns the wire as it is, or bent into a heart while this entity inspects its Monowire. */
    public static Vec3[] monowireHeart(LivingEntity entity, Vec3[] wire, Vec3 down, float partialTick) {
        ActiveInspect active = ACTIVE.get(entity.getId());
        if (active == null || active.kind != ArmInspectBroadcastPayload.KIND_MONOWIRE
                || !(isPlayingMonowireInspect(entity, HumanoidArm.LEFT) || isPlayingMonowireInspect(entity, HumanoidArm.RIGHT))) {
            return wire;
        }
        float ticks = active.elapsedTicks + partialTick;
        return MonowireHeart.bend(wire, down, MonowireHeart.amount(ticks / active.durationTicks), MonowireHeart.beat(ticks));
    }

    /**
     * Polls whether a newer inspect sequence has started for {@code entity} of the given {@code kind}.
     * Returns the new sequence number if newer than {@code lastSeenSeq}, otherwise returns {@code lastSeenSeq}.
     */
    public static int pollInspectSeq(LivingEntity entity, byte kind, int lastSeenSeq) {
        ActiveInspect active = ACTIVE.get(entity.getId());
        if (active != null && active.kind == kind && active.seq != lastSeenSeq && active.elapsedTicks <= 4) {
            return active.seq;
        }
        return lastSeenSeq;
    }

    public static void clientTick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            return;
        }

        // Consume inspect key presses while no GUI screen is open
        while (INSPECT_KEY.consumeClick()) {
            if (mc.screen == null && !mc.player.isSpectator() && hasInspectableArmOut(mc.player)) {
                PacketDistributor.sendToServer(ArmInspectRequestPayload.INSTANCE);
            }
        }

        if (mc.isPaused() || ACTIVE.isEmpty()) {
            return;
        }

        Iterator<Map.Entry<Integer, ActiveInspect>> it = ACTIVE.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, ActiveInspect> entry = it.next();
            ActiveInspect state = entry.getValue();
            Entity ent = level.getEntity(entry.getKey());
            if (!(ent instanceof LivingEntity living) || !living.isAlive()) {
                it.remove();
                continue;
            }

            state.elapsedTicks++;
            if (state.kind == ArmInspectBroadcastPayload.KIND_GORILLA) {
                // Cancel cues early if Gorilla Arms were retracted
                if (!GorillaCombat.deployed(living)) {
                    it.remove();
                    continue;
                }
                // User's custom 1.73s Gorilla Inspect 3x knuckle-clash impact frames:
                //   Slam #1 @ 0.73s (tick 15), Slam #2 @ 1.15s (tick 23), Slam #3 @ 1.57s (tick 31)
                if (state.elapsedTicks == 15 || state.elapsedTicks == 23 || state.elapsedTicks == 31) {
                    playGorillaFistClash(level, living, state.elapsedTicks == 31);
                }
            } else if (state.kind == ArmInspectBroadcastPayload.KIND_MANTIS) {
                if (!MantisImplant.deployed(living) || !isAllMantisResting(living)) {
                    it.remove();
                    continue;
                }
                // Synced to custom 5.32s Mantis inspect:
                //   ticks 10 & 12 -> both blades fold in (0.00s..0.65s)
                //   tick 29       -> left blade snaps back out (0.98s..1.50s)
                //   tick 91       -> right blade snaps back out (3.65s..4.60s)
                if (state.elapsedTicks == 10 || state.elapsedTicks == 12) {
                    playMantisFoldCue(level, living, state.elapsedTicks == 12);
                } else if (state.elapsedTicks == 29 || state.elapsedTicks == 91) {
                    playMantisUnfoldCue(level, living, state.elapsedTicks == 91);
                }
            } else if (state.kind == ArmInspectBroadcastPayload.KIND_CLAWS) {
                if (!CyberClawsImplant.deployed(living)
                        || CyberClawsImplant.charging(living, HumanoidArm.LEFT)
                        || CyberClawsImplant.charging(living, HumanoidArm.RIGHT)
                        || (state.elapsedTicks >= 2 && living instanceof AbstractClientPlayer && !isPlayingClawsInspect(living))) {
                    it.remove();
                    continue;
                }
                // Synced to the user's claws_inspect (claws_morph): the blades slide in until 0.32s,
                // stay inside while the hands turn over, and burst out from 0.87s to 1.05s
                if (state.elapsedTicks == 3) {
                    playClawsGrindRetractCue(level, living);
                } else if (state.elapsedTicks == 11) {
                    playClawsGrindBiteCue(level, living);
                } else if (state.elapsedTicks == 18) {
                    playClawsSnapExtendCue(level, living);
                }
            }

            if (state.elapsedTicks >= state.durationTicks) {
                it.remove();
            }
        }
    }

    private static boolean isAllMantisResting(LivingEntity entity) {
        for (var arm : net.minecraft.world.entity.HumanoidArm.values()) {
            if (MantisImplant.deployed(entity, arm) && !MantisImplant.state(entity, arm).resting()) {
                return false;
            }
        }
        return true;
    }

    private static boolean hasInspectableArmOut(LivingEntity entity) {
        return GorillaCombat.deployed(entity)
                || MantisImplant.deployed(entity)
                || (CyberClawsImplant.deployed(entity) && PlayerAnimResources.hasAnimation(CLAWS_INSPECT_ID))
                || (MonowireImplant.deployed(entity) && PlayerAnimResources.hasAnimation(MONOWIRE_INSPECT_ID));
    }

    private static void playMantisFoldCue(ClientLevel level, LivingEntity entity, boolean secondArm) {
        Vec3 pos = entity.getEyePosition().add(entity.getLookAngle().scale(0.55D)).add(0.0D, -0.22D, 0.0D);
        level.playLocalSound(pos.x, pos.y, pos.z, SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 0.30F, secondArm ? 1.62F : 1.76F, false);
        level.playLocalSound(pos.x, pos.y, pos.z, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.PLAYERS, 0.20F, secondArm ? 1.78F : 1.92F, false);
    }

    private static void playMantisUnfoldCue(ClientLevel level, LivingEntity entity, boolean secondArm) {
        Vec3 pos = entity.getEyePosition().add(entity.getLookAngle().scale(0.62D)).add(0.0D, -0.22D, 0.0D);
        level.playLocalSound(pos.x, pos.y, pos.z, SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.36F, secondArm ? 2.05F : 1.92F, false);
        level.playLocalSound(pos.x, pos.y, pos.z, SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 0.28F, secondArm ? 1.88F : 1.76F, false);
        var rand = level.getRandom();
        for (int i = 0; i < 4; i++) {
            level.addParticle(
                    ParticleTypes.ELECTRIC_SPARK,
                    pos.x, pos.y, pos.z,
                    (rand.nextDouble() - 0.5D) * 0.10D,
                    0.02D + rand.nextDouble() * 0.07D,
                    (rand.nextDouble() - 0.5D) * 0.10D
            );
        }
    }

    private static void playGorillaFistClash(ClientLevel level, LivingEntity entity, boolean secondHit) {
        Vec3 look = entity.getLookAngle();
        Vec3 pos = entity.getEyePosition().add(look.scale(0.68D)).add(0.0D, -0.26D, 0.0D);

        float pitch1 = secondHit ? 1.62F : 1.50F;
        float pitch2 = secondHit ? 1.32F : 1.22F;
        level.playLocalSound(pos.x, pos.y, pos.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.24F, pitch1, false);
        level.playLocalSound(pos.x, pos.y, pos.z, SoundEvents.NETHERITE_BLOCK_HIT, SoundSource.PLAYERS, 0.62F, pitch2, false);

        var rand = level.getRandom();
        for (int i = 0; i < 6; i++) {
            double vx = (rand.nextDouble() - 0.5D) * 0.14D;
            double vy = 0.04D + rand.nextDouble() * 0.10D;
            double vz = (rand.nextDouble() - 0.5D) * 0.14D;
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, pos.x, pos.y, pos.z, vx, vy, vz);
        }
    }

    private static void playClawsGrindRetractCue(ClientLevel level, LivingEntity entity) {
        Vec3 center = clawsCenterPos(entity, 0.56D, -0.22D);
        level.playLocalSound(center.x, center.y, center.z, SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS,
                0.28F, 1.66F, false);
        level.playLocalSound(center.x, center.y, center.z, SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS,
                0.24F, 1.62F, false);
        spawnClawsBaySparks(level, entity, 3, 0, 0.58D);
    }

    private static void playClawsGrindBiteCue(ClientLevel level, LivingEntity entity) {
        Vec3 center = clawsCenterPos(entity, 0.58D, -0.21D);
        level.playLocalSound(center.x, center.y, center.z, SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS,
                0.38F, 1.86F, false);
        spawnClawsBaySparks(level, entity, 5, 2, 0.58D);
    }

    private static void playClawsSnapExtendCue(ClientLevel level, LivingEntity entity) {
        Vec3 center = clawsCenterPos(entity, 0.64D, -0.23D);
        level.playLocalSound(center.x, center.y, center.z, SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS,
                0.34F, 1.88F, false);
        level.playLocalSound(center.x, center.y, center.z, SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS,
                0.40F, 2.08F, false);
        spawnClawsBaySparks(level, entity, 6, 2, 0.64D);
    }

    private static Vec3 clawsCenterPos(LivingEntity entity, double forward, double yOffset) {
        return entity.getEyePosition().add(entity.getLookAngle().scale(forward)).add(0.0D, yOffset, 0.0D);
    }

    private static void spawnClawsBaySparks(
            ClientLevel level, LivingEntity entity, int sparkCountPerArm, int critCountPerArm, double forward
    ) {
        Vec3 look = entity.getLookAngle();
        Vec3 right = look.cross(new Vec3(0.0D, 1.0D, 0.0D));
        if (right.lengthSqr() < 1.0E-4D) {
            right = new Vec3(1.0D, 0.0D, 0.0D);
        } else {
            right = right.normalize();
        }
        Vec3 base = clawsCenterPos(entity, forward, -0.24D);
        var rand = level.getRandom();

        for (HumanoidArm arm : HumanoidArm.values()) {
            if (!CyberClawsImplant.deployed(entity, arm)) {
                continue;
            }
            double sideSign = (arm == HumanoidArm.RIGHT) ? 1.0D : -1.0D;
            Vec3 bay = base.add(right.scale(sideSign * 0.22D));
            for (int i = 0; i < sparkCountPerArm; i++) {
                level.addParticle(
                        ParticleTypes.ELECTRIC_SPARK,
                        bay.x + (rand.nextDouble() - 0.5D) * 0.06D,
                        bay.y + (rand.nextDouble() - 0.5D) * 0.06D,
                        bay.z + (rand.nextDouble() - 0.5D) * 0.06D,
                        (rand.nextDouble() - 0.5D) * 0.11D,
                        0.02D + rand.nextDouble() * 0.08D,
                        (rand.nextDouble() - 0.5D) * 0.11D
                );
            }
            for (int i = 0; i < critCountPerArm; i++) {
                level.addParticle(
                        ParticleTypes.CRIT,
                        bay.x + (rand.nextDouble() - 0.5D) * 0.05D,
                        bay.y + (rand.nextDouble() - 0.5D) * 0.05D,
                        bay.z + (rand.nextDouble() - 0.5D) * 0.05D,
                        look.x * 0.06D + (rand.nextDouble() - 0.5D) * 0.08D,
                        0.02D + rand.nextDouble() * 0.05D,
                        look.z * 0.06D + (rand.nextDouble() - 0.5D) * 0.08D
                );
            }
        }
    }

    public static void clear() {
        ACTIVE.clear();
        MANTIS_POSE_MASK.clear();
        GORILLA_POSE_MASK.clear();
        CLAWS_POSE_MASK.clear();
        MONOWIRE_POSE_MASK.clear();
    }
}
