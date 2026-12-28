package com.chromewareplus.client;

import com.chromeware.humanity.HumanitySounds;
import com.chromewareplus.compat.GunCompatBridge;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * Stages the "Betrayal Spark": the subject loads a crossbow, aims at you and shoots a bolt that is not there.
 * Everything here exists only on the hallucinating client. The bolt never deals damage.
 */
public final class BetrayalScene {
    private static final int LOAD_START = 6;
    private static final int LOAD_END = 24;
    private static final int SHOT = 50;
    /** Ticks from one shot to the next; the reload starts right after a shot. */
    private static final int CYCLE = 50;
    /** The last ticks of the hallucination, kept free of shots so the arms can come down. */
    private static final int LOWER_TICKS = 8;
    private static final double BOLT_SPEED = 2.2D;
    private static final int BOLT_MAX_TICKS = 24;

    private static int age;
    private static int duration;
    private static Arrow bolt;
    private static Vec3 boltVelocity = Vec3.ZERO;
    private static int boltTicks;
    private static ModelPart villagerArms;

    private BetrayalScene() {}

    static void start(int durationTicks) {
        age = 0;
        duration = durationTicks;
        bolt = null;
    }

    static void clear() {
        age = 0;
        duration = 0;
        bolt = null;
    }

    static void tick(LocalPlayer player, Entity subject) {
        tickBolt(player);
        if (age >= duration) {
            return;
        }
        age++;
        if (!(subject instanceof LivingEntity gunman) || !gunman.isAlive()) {
            return;
        }
        boolean gun = GunCompatBridge.isGunStack(SparkClientHandler.betrayalWeaponStack(gunman));
        int cycleTick = cycleTick(age);
        if (cycleTick == SHOT) {
            shoot(player, gunman, gun);
        } else if (!gun && willShoot(age)) {
            if (cycleTick == LOAD_START) {
                playAt(gunman, SoundEvents.CROSSBOW_LOADING_START.value(), 1.0F, 1.0F);
            } else if (cycleTick == (LOAD_START + LOAD_END) / 2) {
                playAt(gunman, SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), 1.0F, 1.0F);
            } else if (cycleTick == LOAD_END) {
                playAt(gunman, SoundEvents.CROSSBOW_LOADING_END.value(), 1.0F, 1.0F);
            }
        }
    }

    /** Position inside the current load, aim and shoot cycle: 1..50, where 50 is the shot itself. 0 once no shot is left. */
    private static int cycleTick(int atAge) {
        return willShoot(atAge) ? Math.floorMod(atAge - 1, CYCLE) + 1 : 0;
    }

    private static boolean willShoot(int atAge) {
        int nextShot = Mth.positiveCeilDiv(Math.max(1, atAge), CYCLE) * CYCLE;
        return nextShot <= duration - LOWER_TICKS;
    }

    static boolean isCrossbowCharged() {
        int cycleTick = cycleTick(age);
        return cycleTick >= LOAD_END && cycleTick < SHOT;
    }

    private static void shoot(LocalPlayer player, LivingEntity gunman, boolean gun) {
        Entity target = SparkClientHandler.betrayalAimTarget();
        if (target == null || target == gunman) {
            return;
        }
        Vec3 chest = target.getEyePosition().subtract(0.0D, target.getBbHeight() * 0.18D, 0.0D);
        Vec3 shoulder = gunman.getEyePosition().subtract(0.0D, 0.3D, 0.0D);
        Vec3 dir = chest.subtract(shoulder).normalize();
        Vec3 muzzle = shoulder.add(dir.scale(0.9D));

        playAt(gunman, gun ? SoundEvents.FIREWORK_ROCKET_BLAST : SoundEvents.CROSSBOW_SHOOT, 1.2F, gun ? 0.7F : 1.0F);
        player.level().addParticle(gun ? ParticleTypes.FLASH : ParticleTypes.CRIT, muzzle.x, muzzle.y, muzzle.z, 0.0D, 0.0D, 0.0D);

        bolt = new Arrow(EntityType.ARROW, player.level());
        boltVelocity = dir.scale(BOLT_SPEED);
        boltTicks = 0;
        float yaw = (float) (Mth.atan2(dir.x, dir.z) * Mth.RAD_TO_DEG);
        float pitch = (float) (Mth.atan2(dir.y, dir.horizontalDistance()) * Mth.RAD_TO_DEG);
        bolt.setPos(muzzle);
        bolt.setOldPosAndRot();
        bolt.setYRot(yaw);
        bolt.setXRot(pitch);
        bolt.yRotO = yaw;
        bolt.xRotO = pitch;
    }

    private static void tickBolt(LocalPlayer player) {
        if (bolt == null) {
            return;
        }
        Vec3 from = bolt.position();
        HitResult wall = player.level().clip(new ClipContext(
                from, from.add(boltVelocity), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player
        ));
        Vec3 to = wall.getLocation();
        if (player.getBoundingBox().inflate(0.15D).clip(from, to).isPresent() || player.getBoundingBox().contains(from)) {
            feelHit(player);
            bolt = null;
        } else if (wall.getType() != HitResult.Type.MISS) {
            player.level().playLocalSound(to.x, to.y, to.z, SoundEvents.ARROW_HIT, SoundSource.NEUTRAL, 0.8F, 1.1F, false);
            bolt = null;
        } else if (++boltTicks >= BOLT_MAX_TICKS) {
            bolt = null;
        } else {
            bolt.xo = bolt.xOld = from.x;
            bolt.yo = bolt.yOld = from.y;
            bolt.zo = bolt.zOld = from.z;
            bolt.setPos(to);
        }
    }

    /** Flinch, pain sound and a glitch, but no health is lost: the wound is in your head. */
    private static void feelHit(LocalPlayer player) {
        double towardX = -boltVelocity.x;
        double towardZ = -boltVelocity.z;
        player.animateHurt((float) (Mth.atan2(towardZ, towardX) * Mth.RAD_TO_DEG) - player.getYRot());
        player.playSound(SoundEvents.ARROW_HIT, 1.0F, 1.1F);
        player.playSound(SoundEvents.PLAYER_HURT, 0.9F, 1.0F);
        player.playSound(HumanitySounds.GLITCH, 0.60F, 1.05F);
        SparkClientHandler.pulseNativePsychosis(0.55F, 0, false);
    }

    private static void playAt(Entity source, SoundEvent sound, float volume, float pitch) {
        source.level().playLocalSound(source.getX(), source.getEyeY(), source.getZ(), sound, SoundSource.NEUTRAL, volume, pitch, false);
    }

    // ==================== RENDERING ====================

    static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (bolt == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 at = bolt.getPosition(partialTick).subtract(event.getCamera().getPosition());
        int light = LevelRenderer.getLightColor(bolt.level(), BlockPos.containing(bolt.position()));
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        mc.getEntityRenderDispatcher().render(bolt, at.x, at.y, at.z, bolt.getYRot(), partialTick, new PoseStack(), buffers, light);
        buffers.endBatch();
    }

    /** How far the subject has turned toward its target, 0..1: eases in at the start and out at the end. */
    static float focus(float partialTick) {
        float t = age + partialTick;
        return smooth(Math.min(t / LOAD_START, (duration - t) / LOWER_TICKS));
    }

    /**
     * Villagers only have one folded-arms part, so while they hold the weapon that part is hidden and two free arms,
     * cut from the same villager textures, are drawn in an illager's crossbow pose.
     */
    public static void renderVillagerArms(
            LivingEntity villager, PoseStack pose, MultiBufferSource buffers, int light, float partialTick
    ) {
        if (villager.isInvisible()) {
            return;
        }
        if (villagerArms == null) {
            villagerArms = bakeVillagerArms();
        }
        ModelPart right = villagerArms.getChild("right_arm");
        ModelPart left = villagerArms.getChild("left_arm");
        ItemStack weapon = SparkClientHandler.betrayalWeaponStack(villager);
        poseArms(villager, right, left, GunCompatBridge.isGunStack(weapon), partialTick);

        int overlay = LivingEntityRenderer.getOverlayCoords(villager, 0.0F);
        renderArms(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(villager).getTextureLocation(villager),
                pose, buffers, light, overlay);
        if (villager instanceof Villager citizen) {
            renderArms(clothing("type", BuiltInRegistries.VILLAGER_TYPE.getKey(citizen.getVillagerData().getType())),
                    pose, buffers, light, overlay);
            VillagerProfession profession = citizen.getVillagerData().getProfession();
            if (profession != VillagerProfession.NONE) {
                renderArms(clothing("profession", BuiltInRegistries.VILLAGER_PROFESSION.getKey(profession)),
                        pose, buffers, light, overlay);
            }
        }

        // Same hand placement as ItemInHandLayer
        pose.pushPose();
        right.translateAndRotate(pose);
        pose.mulPose(Axis.XP.rotationDegrees(-90.0F));
        pose.mulPose(Axis.YP.rotationDegrees(180.0F));
        pose.translate(1.0F / 16.0F, 0.125F, -0.625F);
        Minecraft.getInstance().getEntityRenderDispatcher().getItemInHandRenderer().renderItem(
                villager, weapon, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, false, pose, buffers, light
        );
        pose.popPose();
    }

    private static void renderArms(
            ResourceLocation texture, PoseStack pose, MultiBufferSource buffers, int light, int overlay
    ) {
        VertexConsumer vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
        villagerArms.render(pose, vertices, light, overlay);
    }

    private static ResourceLocation clothing(String folder, ResourceLocation id) {
        return id.withPath(path -> "textures/entity/villager/" + folder + "/" + path + ".png");
    }

    private static void poseArms(LivingEntity villager, ModelPart right, ModelPart left, boolean gun, float partialTick) {
        float[] look = SparkClientHandler.betrayalHeadAngles(villager);
        float yaw = look == null ? 0.0F : look[0];
        float pitch = look == null ? 0.0F : look[1];

        // Vanilla crossbow hold
        float rightX = -Mth.HALF_PI + 0.1F + pitch;
        float rightY = -0.3F + yaw;
        float leftX = -1.5F + pitch;
        float leftY = 0.6F + yaw;

        int cycleTick = cycleTick(age);
        if (!gun && cycleTick > 0 && cycleTick < SHOT) {
            // Vanilla crossbow charge, blended in after a shot and out once the string is locked
            float c = cycleTick + partialTick;
            float pull = Mth.clamp((c - LOAD_START) / (LOAD_END - LOAD_START), 0.0F, 1.0F);
            float loading = smooth(Math.min((c - 1.0F) / (LOAD_START - 1), (LOAD_END + 6 - c) / 6.0F));
            rightX = Mth.lerp(loading, rightX, -0.97F);
            rightY = Mth.lerp(loading, rightY, -0.8F);
            leftX = Mth.lerp(loading, leftX, Mth.lerp(pull, -0.97F, -Mth.HALF_PI));
            leftY = Mth.lerp(loading, leftY, Mth.lerp(pull, 0.4F, 0.85F));
        }

        float sinceShot = age >= SHOT ? (age - SHOT) % CYCLE + partialTick : Float.MAX_VALUE;
        if (sinceShot < 6.0F) {
            float kick = 0.28F * (1.0F - sinceShot / 6.0F);
            rightX -= kick;
            leftX -= kick;
        }

        // Unfold from, and settle back into, the folded-arms position
        float raised = focus(partialTick);
        right.xRot = Mth.lerp(raised, -0.75F, rightX);
        right.yRot = Mth.lerp(raised, -0.6F, rightY);
        left.xRot = Mth.lerp(raised, -0.75F, leftX);
        left.yRot = Mth.lerp(raised, 0.6F, leftY);
    }

    private static float smooth(float value) {
        float v = Mth.clamp(value, 0.0F, 1.0F);
        return v * v * (3.0F - 2.0F * v);
    }

    private static ModelPart bakeVillagerArms() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(44, 22).addBox(-3.0F, -2.0F, -2.0F, 4.0F, 8.0F, 4.0F)
                .texOffs(40, 38).addBox(-3.0F, 6.0F, -2.0F, 4.0F, 4.0F, 4.0F), PartPose.offset(-5.0F, 2.0F, 0.0F));
        mesh.getRoot().addOrReplaceChild("left_arm", CubeListBuilder.create().mirror()
                .texOffs(44, 22).addBox(-1.0F, -2.0F, -2.0F, 4.0F, 8.0F, 4.0F)
                .texOffs(40, 38).addBox(-1.0F, 6.0F, -2.0F, 4.0F, 4.0F, 4.0F), PartPose.offset(5.0F, 2.0F, 0.0F));
        return LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }
}
