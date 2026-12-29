package com.chromewareplus.gametest;

import com.chromeware.augment.AugmentItem;
import com.chromeware.cyberware.CyberwareItems;
import com.chromeware.cyberware.CyberwareStats;
import com.chromeware.cyberware.Implant;
import com.chromeware.cyberware.ImplantEffects;
import com.chromeware.cyberware.PlayerData;
import com.chromeware.humanity.Humanity;
import com.chromeware.humanity.HumanityState;
import com.chromeware.surgery.Sockets;
import com.chromewareplus.ChromewarePlus;
import com.chromewareplus.client.BaseMotions;
import com.chromewareplus.client.MonowireHeart;
import com.chromewareplus.cyberware.ArmInspectManager;
import com.chromewareplus.network.ArmInspectBroadcastPayload;
import com.chromewareplus.client.MadnessWords;
import com.chromewareplus.client.ScreenProjection;
import com.chromewareplus.combat.ArmorShred;
import com.chromewareplus.combat.CombatEvents;
import com.chromewareplus.combat.ScannerSight;
import com.chromewareplus.combat.ShotPlayback;
import com.chromewareplus.combat.SmartLinkTarget;
import com.chromewareplus.cyberware.CyberClawsImplant;
import com.chromewareplus.item.ModItems;
import com.chromewareplus.madness.MadnessManager;
import com.chromewareplus.madness.MadnessState;
import com.chromewareplus.profile.NeuralProfileAttachments;
import com.chromewareplus.profile.NeuralProfileCalculator;
import com.chromewareplus.profile.NeuralProfileData;
import com.chromewareplus.profile.NeuralProfileEvents;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import org.joml.Matrix4f;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Map;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Server-side regression tests, run with {@code gradlew runGameTestServer -PnoLocalTestMods}.
 * Excluded from the released jar.
 * Tests that need a planned route run in batches of their own: only a few routes are searched per server tick.
 */
@GameTestHolder(ChromewarePlus.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PlusGameTests {
    private static final String EMPTY = "gametest_empty";
    /** The bit {@code ImplantEffects.scanning} reads. */
    private static final int SCANNING_FLAG = 2;
    private static final double EPSILON = 1.0E-6D;
    /** Weaving around trees counts a little; steering that changes its mind every tick gets 27 and more. */
    private static final int MAX_SWAY = 20;

    private PlusGameTests() {}

    @GameTest(template = EMPTY)
    public static void humanityLossIsScaledOnce(GameTestHelper helper) {
        ServerPlayer player = newPlayer(helper);
        double expected = 4.0D * player.getData(NeuralProfileAttachments.NEURAL_PROFILE).humanityDrainMultiplier();

        double before = Humanity.state(player).temporary();
        Humanity.lose(player, 4.0D);
        assertClose(helper, "temporary humanity loss", expected, Humanity.state(player).temporary() - before);
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void madnessDiscountsActiveImplantUse(GameTestHelper helper) {
        ServerPlayer player = newPlayer(helper);
        // Chromeware scales use loss by used capacity / capacity limit, so a player without chrome never pays any
        ItemStack implant = CyberwareItems.SANDEVISTAN.toStack();
        Sockets.put(player, Sockets.fitting(implant).getFirst(), implant);

        double normal = useLossFromOneUse(player);
        helper.assertTrue(normal > 0.0D, "Using an implant should cost humanity, but cost " + normal);

        player.setData(NeuralProfileAttachments.MADNESS_STATE, new MadnessState(true, 200, 200, 0));
        double inMadness = useLossFromOneUse(player);
        assertClose(helper, "implant use loss in Madness", normal * MadnessManager.humanityDrainMultiplier(), inMadness);
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void madnessSurvivesRelog(GameTestHelper helper) {
        ServerPlayer player = newPlayer(helper);
        try {
            MadnessManager.start(player, 200);
            MadnessManager.onPlayerLogout(new PlayerEvent.PlayerLoggedOutEvent(player));
            MadnessManager.onPlayerLogin(new PlayerEvent.PlayerLoggedInEvent(player));
            int remaining = MadnessManager.remainingTicks(player);
            helper.assertTrue(remaining > 0, "Madness should continue after a relog, but " + remaining + " ticks were left");
        } finally {
            MadnessManager.onPlayerLogout(new PlayerEvent.PlayerLoggedOutEvent(player));
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void loginKeepsAdminCapacity(GameTestHelper helper) {
        ServerPlayer player = newPlayer(helper);
        int base = player.getData(NeuralProfileAttachments.NEURAL_PROFILE).baseCapacity();

        NeuralProfileEvents.onPlayerLogin(new PlayerEvent.PlayerLoggedInEvent(player));
        helper.assertValueEqual(player.getData(PlayerData.CAPACITY_LIMIT), base, "capacity after first login");

        player.setData(PlayerData.CAPACITY_LIMIT, base + 7);
        NeuralProfileEvents.onPlayerLogin(new PlayerEvent.PlayerLoggedInEvent(player));
        helper.assertValueEqual(player.getData(PlayerData.CAPACITY_LIMIT), base + 7, "admin capacity after relog");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void onlyShotsCountAsRanged(GameTestHelper helper) {
        ServerPlayer player = newPlayer(helper);
        DamageSources sources = helper.getLevel().damageSources();
        Arrow arrow = new Arrow(EntityType.ARROW, helper.getLevel());

        helper.assertTrue(CombatEvents.isRangedAttack(sources.arrow(arrow, player)), "An arrow is a ranged attack");
        helper.assertFalse(CombatEvents.isRangedAttack(sources.explosion(null, player)), "An explosion is not a ranged attack");
        helper.assertFalse(CombatEvents.isRangedAttack(sources.indirectMagic(player, player)), "Magic is not a ranged attack");
        helper.assertFalse(CombatEvents.isRangedAttack(sources.playerAttack(player)), "A melee hit is not a ranged attack");
        helper.succeed();
    }

    private static ServerPlayer newPlayer(GameTestHelper helper) {
        UUID id = UUID.randomUUID();
        FakePlayer player = new FakePlayer(helper.getLevel(), new GameProfile(id, "test_" + id.toString().substring(0, 8)));
        NeuralProfileData profile = NeuralProfileCalculator.rollNewProfile(player.getRandom());
        player.setData(NeuralProfileAttachments.NEURAL_PROFILE, profile);
        return player;
    }

    /** The corridor leaves only the straight line open, so both curved arcs end in a trunk. */
    @GameTest(template = EMPTY, timeoutTicks = 60)
    public static void smartShotsFlyBetweenTrees(GameTestHelper helper) {
        smartShotHits(helper, 40, false, List.of(new BlockPos(-1, 0, 4), new BlockPos(-2, 0, 4), new BlockPos(-3, 0, 4),
                new BlockPos(1, 0, 4), new BlockPos(2, 0, 4), new BlockPos(3, 0, 4)));
    }

    /** The target stands behind a wall that blocks every launch arc, so the shot has to swerve in flight. */
    @GameTest(template = EMPTY, timeoutTicks = 60, batch = "cover_swerve")
    public static void smartShotsSwerveAroundCover(GameTestHelper helper) {
        smartShotHits(helper, 60, false, List.of(new BlockPos(-2, 0, 7), new BlockPos(-1, 0, 7), new BlockPos(0, 0, 7),
                new BlockPos(1, 0, 7), new BlockPos(2, 0, 7)));
    }

    /** The shooter stands right behind a wall on flat ground: the shot has to leave cover before it can curve in. */
    @GameTest(template = EMPTY, timeoutTicks = 60, batch = "cover_leave")
    public static void smartShotsLeaveCover(GameTestHelper helper) {
        smartShotHits(helper, 120, true, List.of(new BlockPos(-2, 0, 2), new BlockPos(-1, 0, 2), new BlockPos(0, 0, 2),
                new BlockPos(1, 0, 2), new BlockPos(2, 0, 2)));
    }

    /** Behind a wall a target only counts while the scanner of a Stalker optic shows it. */
    @GameTest(template = EMPTY, timeoutTicks = 60)
    public static void scannerLocksThroughWalls(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO).above(100);
        ChunkPos.rangeClosed(new ChunkPos(origin), 1).forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, true));
        BlockPos.betweenClosed(origin.offset(-2, -1, 4), origin.offset(2, 4, 4))
                .forEach(pos -> level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
        helper.runAfterDelay(20, () -> {
            ServerPlayer shooter = newPlayer(helper);
            shooter.setPos(Vec3.atBottomCenterOf(origin));
            shooter.setYRot(0.0F);
            shooter.setXRot(0.0F);
            shooter.setYHeadRot(0.0F);
            install(shooter, Implant.STALKER.stack());
            Zombie zombie = new Zombie(EntityType.ZOMBIE, level);
            zombie.setNoAi(true);
            zombie.setNoGravity(true);
            zombie.setPos(Vec3.atBottomCenterOf(origin.offset(0, 0, 10)));
            level.addFreshEntity(zombie);

            ScannerSight.update(shooter);
            LivingEntity scannerOff = CombatEvents.findLookedAtTarget(level, shooter, 48.0D);
            shooter.setData(PlayerData.CATALOGUE_FLAGS, SCANNING_FLAG);
            ScannerSight.update(shooter);
            LivingEntity scannerOn = CombatEvents.findLookedAtTarget(level, shooter, 48.0D);
            zombie.discard();
            helper.assertTrue(scannerOff == null, "The wall should hide the target while the scanner is off");
            helper.assertTrue(scannerOn == zombie, "The scanner should lock the target behind the wall, got " + scannerOn);
            helper.succeed();
        });
    }

    /** Behind a wall right in front of the shooter: ignored with the scanner off, locked and hit around the wall with it on. */
    @GameTest(template = EMPTY, timeoutTicks = 60, batch = "cover_scanned")
    public static void smartShotsReachScannedTargetsBehindCover(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO).above(80);
        ChunkPos.rangeClosed(new ChunkPos(origin), 1).forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, true));
        for (int x = -3; x <= 3; x++) {
            for (int y = -3; y <= 4; y++) {
                level.setBlockAndUpdate(origin.offset(x, y, 1), Blocks.STONE.defaultBlockState());
            }
        }
        helper.runAfterDelay(20, () -> {
            ServerPlayer shooter = newPlayer(helper);
            shooter.setPos(Vec3.atBottomCenterOf(origin));
            shooter.setYRot(0.0F);
            shooter.setXRot(0.0F);
            install(shooter, ModItems.SMART_LINK.toStack());
            install(shooter, Implant.STALKER.stack());
            Zombie zombie = new Zombie(EntityType.ZOMBIE, level);
            zombie.setNoAi(true);
            zombie.setNoGravity(true);
            zombie.setPos(Vec3.atBottomCenterOf(origin.offset(0, 0, 5)));
            level.addFreshEntity(zombie);

            ScannerSight.update(shooter);
            helper.assertTrue(CombatEvents.findLookedAtTarget(level, shooter, 48.0D) == null, "A wall must hide the target while the scanner is off");
            ImplantEffects.toggleScan(shooter);
            ScannerSight.update(shooter);
            helper.assertTrue(CombatEvents.findLookedAtTarget(level, shooter, 48.0D) == zombie, "The scanner should reveal the target behind the wall");
            ImplantEffects.toggleScan(shooter);
            helper.assertTrue(CombatEvents.findLookedAtTarget(level, shooter, 48.0D) == null, "The lock must end when the scanner goes off");
            ImplantEffects.toggleScan(shooter);

            Arrow arrow = new Arrow(EntityType.ARROW, level);
            arrow.setOwner(shooter);
            arrow.setPos(shooter.getEyePosition());
            arrow.setDeltaMovement(new Vec3(0.0D, 0.0D, 3.0D));
            level.addFreshEntity(arrow);
            for (int tick = 0; tick < 80 && arrow.isAlive() && zombie.getHealth() >= zombie.getMaxHealth(); tick++) {
                arrow.tick();
                CombatEvents.onServerTick(new ServerTickEvent.Post(() -> true, level.getServer()));
            }
            boolean hit = zombie.getHealth() < zombie.getMaxHealth();
            Vec3 end = arrow.position().subtract(shooter.getEyePosition());
            arrow.discard();
            zombie.discard();
            helper.assertTrue(hit, "The shot from cover missed and ended at " + end + " from the shooter");
            helper.succeed();
        });
    }

    /** Gun bullets expire after a few ticks, so a slowed one has to age by distance or it never reaches its target. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void slowedShotsAgeByDistance(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO).above(140);
        ChunkPos.rangeClosed(new ChunkPos(origin.offset(0, 0, 25)), 3)
                .forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, true));
        helper.runAfterDelay(20, () -> {
            ServerPlayer shooter = newPlayer(helper);
            shooter.setPos(Vec3.atBottomCenterOf(origin));
            Zombie zombie = new Zombie(EntityType.ZOMBIE, level);
            zombie.setNoAi(true);
            zombie.setNoGravity(true);
            zombie.setPos(Vec3.atBottomCenterOf(origin.offset(0, 0, 55)));
            level.addFreshEntity(zombie);
            Snowball shot = new Snowball(EntityType.SNOWBALL, level);
            shot.setOwner(shooter);
            shot.setPos(shooter.getEyePosition());
            double originalSpeed = 10.0D;
            shot.setDeltaMovement(new Vec3(0.0D, 0.0D, originalSpeed));
            level.addFreshEntity(shot);
            CombatEvents.launch(level, shot, shooter, zombie);
            double cruise = shot.getDeltaMovement().length();
            helper.runAfterDelay(40, () -> {
                boolean alive = shot.isAlive();
                int age = shot.tickCount;
                double flown = shot.position().distanceTo(shooter.getEyePosition());
                double path = Mth.atan2(shot.getX() - shot.xo, shot.getZ() - shot.zo) * Mth.RAD_TO_DEG;
                double off = Math.abs(Mth.wrapDegrees(shot.getYRot() - path));
                shot.discard();
                zombie.discard();
                helper.assertTrue(alive && flown > 20.0D, "The slowed shot should still be flying, but ended after " + flown + " blocks");
                double expected = 40.0D * cruise / originalSpeed;
                helper.assertTrue(Math.abs(age - expected) <= 2.0D, "Expected an age of about " + expected + " but was " + age);
                helper.assertTrue(off < 0.1D, "The shot points " + off + " degrees off its path");
                helper.succeed();
            });
        });
    }

    /** More players fire from right behind a wall in one tick than routes are searched per tick: the rest have to wait for theirs. */
    @GameTest(template = EMPTY, timeoutTicks = 160, batch = "cover_crowd")
    public static void crowdedShotsAllLeaveCover(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO).above(160);
        int lanes = 5;
        int spacing = 11;
        ChunkPos.rangeClosed(new ChunkPos(origin.offset(lanes * spacing / 2, 0, 6)), 3)
                .forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, true));
        BlockPos.betweenClosed(origin.offset(-5, -1, -5), origin.offset(lanes * spacing, -1, 16))
                .forEach(pos -> level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
        for (int lane = 0; lane < lanes; lane++) {
            BlockPos start = origin.offset(lane * spacing, 0, 0);
            BlockPos.betweenClosed(start.offset(-3, 0, 1), start.offset(3, 4, 1))
                    .forEach(pos -> level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
        }
        helper.runAfterDelay(20, () -> {
            List<Zombie> targets = new ArrayList<>();
            List<Arrow> arrows = new ArrayList<>();
            for (int lane = 0; lane < lanes; lane++) {
                BlockPos start = origin.offset(lane * spacing, 0, 0);
                ServerPlayer shooter = newPlayer(helper);
                shooter.setPos(Vec3.atBottomCenterOf(start));
                Zombie target = new Husk(EntityType.HUSK, level); // daylight would hurt a zombie
                target.setNoAi(true);
                target.setNoGravity(true);
                target.setPos(Vec3.atBottomCenterOf(start.offset(0, 0, 12)));
                level.addFreshEntity(target);
                targets.add(target);
                Arrow arrow = new Arrow(EntityType.ARROW, level);
                arrow.setOwner(shooter);
                arrow.setPos(shooter.getEyePosition());
                arrow.setDeltaMovement(new Vec3(0.0D, -0.05D, 1.0D).normalize().scale(3.0D));
                level.addFreshEntity(arrow);
                CombatEvents.launch(level, arrow, shooter, target);
                arrows.add(arrow);
            }
            helper.runAfterDelay(80, () -> {
                StringBuilder missed = new StringBuilder();
                for (int lane = 0; lane < lanes; lane++) {
                    if (targets.get(lane).getHealth() >= targets.get(lane).getMaxHealth()) {
                        missed.append(" lane ").append(lane).append(" ended at ")
                                .append(arrows.get(lane).position().subtract(Vec3.atBottomCenterOf(origin.offset(lane * spacing, 0, 0))));
                    }
                    arrows.get(lane).discard();
                    targets.get(lane).discard();
                }
                helper.assertTrue(missed.isEmpty(), "Shots missed:" + missed);
                helper.succeed();
            });
        });
    }

    /** Points come in bunches (none, two, one per tick), but the client has to show an even flight. */
    @GameTest(template = EMPTY)
    public static void playbackSmoothsUnevenArrival(GameTestHelper helper) {
        ShotPlayback playback = new ShotPlayback(Vec3.ZERO);
        int[] arrivals = {2, 0, 2, 1, 0, 2, 1, 1, 0, 2, 1, 0, 2};
        int sent = 0;
        for (int tick = 0; tick < arrivals.length; tick++) {
            for (int i = 0; i < arrivals[tick]; i++) {
                playback.add(new Vec3(++sent, 0.0D, 0.0D));
            }
            playback.step();
            assertClose(helper, "Step in tick " + tick, 1.0D, playback.to().x - playback.from().x);
        }
        helper.succeed();
    }

    /**
     * Bullets on 40 blocks through a forest, half of them fired far off the target, with the gravity and drag TaCZ
     * gives its bullets. They have to arrive without swaying back and forth.
     */
    @GameTest(template = EMPTY, timeoutTicks = 260, batch = "far_shots")
    public static void farShotsFlySmoothly(GameTestHelper helper) {
        farShots(helper, 200, 7L, 130);
    }

    @GameTest(template = EMPTY, timeoutTicks = 260, batch = "far_shots_dense")
    public static void farShotsFindTheWayThroughDenseForest(GameTestHelper helper) {
        farShots(helper, 215, 21L, 200);
    }

    private static void farShots(GameTestHelper helper, int height, long seed, int trees) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO).above(height);
        int shots = 12;
        int width = shots * 6;
        ChunkPos.rangeClosed(new ChunkPos(origin.offset(width / 2, 0, 20)), 5)
                .forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, true));
        BlockPos.betweenClosed(origin.offset(-8, -1, -8), origin.offset(width + 8, -1, 48))
                .forEach(pos -> level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
        java.util.Random random = new java.util.Random(seed);
        for (int tree = 0; tree < trees; tree++) {
            BlockPos root = origin.offset(random.nextInt(width + 12) - 6, 0, 5 + random.nextInt(31));
            int trunk = 3 + random.nextInt(3);
            BlockPos.betweenClosed(root.offset(-2, trunk, -2), root.offset(2, trunk + 1, 2))
                    .forEach(pos -> level.setBlockAndUpdate(pos, Blocks.OAK_PLANKS.defaultBlockState()));
            BlockPos.betweenClosed(root, root.above(trunk))
                    .forEach(pos -> level.setBlockAndUpdate(pos, Blocks.OAK_LOG.defaultBlockState()));
        }
        List<Zombie> targets = new ArrayList<>();
        List<Snowball> bullets = new ArrayList<>();
        List<List<Vec3>> paths = new ArrayList<>();
        helper.runAfterDelay(20, () -> {
            for (int lane = 0; lane < shots; lane++) {
                BlockPos start = origin.offset(lane * 6, 0, 0);
                ServerPlayer shooter = newPlayer(helper);
                shooter.setPos(Vec3.atBottomCenterOf(start));
                Zombie target = new Husk(EntityType.HUSK, level);
                target.setNoAi(true);
                target.setNoGravity(true);
                target.setPos(Vec3.atBottomCenterOf(start.offset(0, 0, 40)));
                level.addFreshEntity(target);
                targets.add(target);
                Snowball bullet = new Snowball(EntityType.SNOWBALL, level);
                bullet.setOwner(shooter);
                bullet.setPos(shooter.getEyePosition());
                double aside = lane % 2 == 0 ? 0.0D : lane % 4 == 1 ? 1.2D : -1.2D;
                bullet.setDeltaMovement(new Vec3(aside, 0.1D, 1.0D).normalize().scale(10.0D));
                level.addFreshEntity(bullet);
                CombatEvents.launch(level, bullet, shooter, target);
                bullets.add(bullet);
                paths.add(new ArrayList<>(List.of(bullet.position())));
            }
        });
        // Runs between the entity tick and the steering, where a real bullet has just been slowed and pulled down
        helper.onEachTick(() -> {
            for (int lane = 0; lane < bullets.size(); lane++) {
                Snowball bullet = bullets.get(lane);
                if (!bullet.isRemoved()) {
                    paths.get(lane).add(bullet.position());
                    bullet.setDeltaMovement(bullet.getDeltaMovement().scale(0.98D).subtract(0.0D, 0.15D, 0.0D));
                }
            }
        });
        helper.runAfterDelay(200, () -> {
            StringBuilder report = new StringBuilder();
            int swayTotal = 0;
            int missed = 0;
            for (int lane = 0; lane < shots; lane++) {
                List<Vec3> path = paths.get(lane);
                int sway = countSway(path);
                double length = 0.0D;
                for (int i = 1; i < path.size(); i++) {
                    length += path.get(i).distanceTo(path.get(i - 1));
                }
                double left = path.getLast().distanceTo(targets.get(lane).getBoundingBox().getCenter());
                swayTotal += sway;
                missed += left > 2.5D ? 1 : 0;
                report.append(String.format(java.util.Locale.ROOT, "%n  lane %d: sway %d, length %.1f, ticks %d, ended %.1f from the target",
                        lane, sway, length, path.size() - 1, left));
                bullets.get(lane).discard();
                targets.get(lane).discard();
            }
            ChromewarePlus.LOGGER.info("Far shots, forest {}: sway {}, missed {}{}", seed, swayTotal, missed, report);
            helper.assertTrue(missed == 0, missed + " far shots missed:" + report);
            helper.assertTrue(swayTotal <= MAX_SWAY, "Far shots sway:" + report);
            helper.succeed();
        });
    }

    /** How often a path turns one way and then right back within three ticks, by more than two degrees each time. */
    private static int countSway(List<Vec3> path) {
        int count = 0;
        for (boolean vertical : new boolean[]{false, true}) {
            double before = Double.NaN;
            int lastSign = 0;
            int lastTurn = -10;
            for (int i = 1; i < path.size(); i++) {
                Vec3 step = path.get(i).subtract(path.get(i - 1));
                if (step.lengthSqr() < 1.0E-3D) {
                    continue;
                }
                double angle = Mth.RAD_TO_DEG * (vertical
                        ? Math.atan2(step.y, step.horizontalDistance()) : Math.atan2(step.x, step.z));
                double turn = Double.isNaN(before) ? 0.0D : Mth.wrapDegrees(angle - before);
                before = angle;
                if (Math.abs(turn) > 2.0D) {
                    int sign = turn > 0.0D ? 1 : -1;
                    count += sign == -lastSign && i - lastTurn <= 3 ? 1 : 0;
                    lastSign = sign;
                    lastTurn = i;
                }
            }
        }
        return count;
    }

    @GameTest(template = EMPTY)
    public static void slipsComeMoreOftenAsHumanityFalls(GameTestHelper helper) {
        assertClose(helper, "Pause at the threshold", 1800.0D, SmartLinkTarget.pauseTicks(60.0D, 60.0D, 1800.0D, 400.0D));
        assertClose(helper, "Pause halfway", 1100.0D, SmartLinkTarget.pauseTicks(30.0D, 60.0D, 1800.0D, 400.0D));
        assertClose(helper, "Pause at zero", 400.0D, SmartLinkTarget.pauseTicks(0.0D, 60.0D, 1800.0D, 400.0D));
        helper.succeed();
    }

    /** Never at 60% Humanity, about every 90 s right below it, every 20 s at 0 and in Cyberpsychosis, 2-3 s each time. */
    @GameTest(template = EMPTY, timeoutTicks = 60, batch = "slips")
    public static void lowHumanityMakesTheTargetSlip(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO).above(180);
        ChunkPos.rangeClosed(new ChunkPos(origin), 1).forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, true));
        helper.runAfterDelay(20, () -> {
            Husk husk = spawnStill(level, new Husk(EntityType.HUSK, level), origin.offset(0, 0, 10));
            Villager villager = spawnStill(level, new Villager(EntityType.VILLAGER, level), origin.offset(3, 0, 10));
            try {
                assertSlips(helper, "60% Humanity", slipShooter(helper, origin, 60.0F), husk, 0, 0);
                assertSlips(helper, "59.9% Humanity", slipShooter(helper, origin, 59.9F), husk, 1340, 2260);
                assertSlips(helper, "0% Humanity", slipShooter(helper, origin, 0.0F), husk, 290, 510);
                ServerPlayer psycho = slipShooter(helper, origin, 90.0F);
                Humanity.forcePsychosis(psycho, 1000);
                helper.assertTrue(Humanity.psychotic(psycho), "The player should be in Cyberpsychosis");
                assertSlips(helper, "Cyberpsychosis", psycho, husk, 290, 510);

                ServerPlayer treated = slipShooter(helper, origin, 0.0F);
                for (int i = 0; i < 400 && !SmartLinkTarget.isDrifted(treated); i++) {
                    refreshTarget(treated);
                }
                helper.assertTrue(SmartLinkTarget.isDrifted(treated), "A slip should have come by now");
                setHumanity(treated, 0.0F, 200);
                refreshTarget(treated);
                helper.assertTrue(SmartLinkTarget.current(treated) == husk, "Immunosuppressants should end the slip at once");
                CombatEvents.onPlayerLogout(new PlayerEvent.PlayerLoggedOutEvent(treated));
            } finally {
                husk.discard();
                villager.discard();
            }
            helper.succeed();
        });
    }

    private static ServerPlayer slipShooter(GameTestHelper helper, BlockPos origin, float humanity) {
        ServerPlayer shooter = newPlayer(helper);
        shooter.setPos(Vec3.atBottomCenterOf(origin));
        shooter.setYRot(0.0F);
        shooter.setXRot(0.0F);
        shooter.setYHeadRot(0.0F);
        shooter.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        install(shooter, ModItems.SMART_LINK.toStack());
        setHumanity(shooter, humanity, 0);
        return shooter;
    }

    /** Plays through five of the longest pauses; {@code maxPause} 0 means there must be no slip at all. */
    private static void assertSlips(GameTestHelper helper, String name, ServerPlayer shooter, LivingEntity locked, int minPause, int maxPause) {
        int slips = 0;
        int lastEnd = 0;
        int start = -1;
        int lastDrifted = 0;
        for (int tick = 2; tick <= Math.max(3000, maxPause * 5); tick += 2) {
            refreshTarget(shooter);
            boolean drifted = SmartLinkTarget.isDrifted(shooter);
            helper.assertTrue(drifted || SmartLinkTarget.current(shooter) == locked, name + ": the lock got lost");
            if (drifted) {
                helper.assertTrue(maxPause > 0, name + ": the lock must stay steady");
                if (start < 0) {
                    int pause = tick - lastEnd;
                    // The end of a slip can look like a pause already, because the last hop may go back to the locked target
                    helper.assertTrue(pause >= minPause && pause <= maxPause + 60, name + ": pause of " + pause + " ticks");
                    start = tick;
                    slips++;
                }
                lastDrifted = tick;
                helper.assertTrue(tick - start < 62, name + ": a slip lasted " + (tick - start) + " ticks");
            } else if (start >= 0 && tick - lastDrifted > 62) {
                lastEnd = lastDrifted;
                start = -1;
            }
        }
        CombatEvents.onPlayerLogout(new PlayerEvent.PlayerLoggedOutEvent(shooter));
        helper.assertTrue(maxPause == 0 || slips >= 4, name + ": only " + slips + " slips");
    }

    /** A baby zombie right behind a trunk, looked at just past its side: only the running scanner may lock it. */
    @GameTest(template = EMPTY, timeoutTicks = 60, batch = "trunk")
    public static void hiddenTargetsNeedTheRunningScanner(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO).above(160);
        ChunkPos.rangeClosed(new ChunkPos(origin), 1).forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, true));
        for (int y = -1; y <= 3; y++) {
            level.setBlockAndUpdate(origin.offset(0, y, 3), Blocks.BIRCH_LOG.defaultBlockState());
        }
        helper.runAfterDelay(20, () -> {
            ServerPlayer shooter = newPlayer(helper);
            shooter.setPos(Vec3.atBottomCenterOf(origin));
            shooter.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
            install(shooter, ModItems.SMART_LINK.toStack());
            install(shooter, Implant.STALKER.stack());
            Zombie zombie = new Zombie(EntityType.ZOMBIE, level);
            zombie.setBaby(true);
            spawnStill(level, zombie, origin.offset(0, 0, 4));
            zombie.setPos(zombie.position().add(0.3D, 0.0D, 0.0D));
            shooter.lookAt(EntityAnchorArgument.Anchor.EYES, zombie.position().add(0.55D, 0.5D, 0.0D));
            try {
                refreshTarget(shooter);
                helper.assertTrue(SmartLinkTarget.current(shooter) == null, "The trunk hides the zombie while the scanner is off");

                ImplantEffects.toggleScan(shooter);
                refreshTarget(shooter);
                helper.assertTrue(SmartLinkTarget.current(shooter) == zombie, "The running scanner should lock the hidden zombie");
                ImplantEffects.toggleScan(shooter);
                refreshTarget(shooter);
                helper.assertTrue(SmartLinkTarget.current(shooter) == null, "The lock must drop at once when the scanner goes off");

                zombie.setPos(zombie.position().add(1.0D, 0.0D, 0.0D));
                refreshTarget(shooter);
                helper.assertTrue(SmartLinkTarget.current(shooter) == zombie, "Beside the trunk it is in plain sight");
                zombie.setPos(zombie.position().add(-1.0D, 0.0D, 0.0D));
                refreshTarget(shooter);
                helper.assertTrue(SmartLinkTarget.current(shooter) == null, "The lock must drop when it hides again");
            } finally {
                CombatEvents.onPlayerLogout(new PlayerEvent.PlayerLoggedOutEvent(shooter));
                zombie.discard();
            }
            helper.succeed();
        });
    }

    /** In Madness the target keeps hopping between the locked husk and the villager, and a shot goes where it points. */
    @GameTest(template = EMPTY, timeoutTicks = 60, batch = "drift")
    public static void madnessMakesTheTargetHop(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO).above(140);
        ChunkPos.rangeClosed(new ChunkPos(origin), 1).forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, true));
        helper.runAfterDelay(20, () -> {
            ServerPlayer shooter = newPlayer(helper);
            shooter.setPos(Vec3.atBottomCenterOf(origin));
            shooter.setYRot(0.0F);
            shooter.setXRot(0.0F);
            shooter.setYHeadRot(0.0F);
            shooter.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
            install(shooter, ModItems.SMART_LINK.toStack());
            Husk husk = spawnStill(level, new Husk(EntityType.HUSK, level), origin.offset(0, 0, 10));
            Wolf pet = spawnStill(level, new Wolf(EntityType.WOLF, level), origin.offset(-3, 0, 10));
            pet.setTame(true, false);
            pet.setOwnerUUID(UUID.randomUUID());
            ServerPlayer bystander = newPlayer(helper);
            bystander.setPos(Vec3.atBottomCenterOf(origin.offset(-5, 0, 10)));
            level.addFreshEntity(bystander);
            Villager villager = null;
            Arrow arrow = null;
            try {
                refreshTarget(shooter);
                helper.assertTrue(SmartLinkTarget.current(shooter) == husk, "The husk should be locked, got " + SmartLinkTarget.current(shooter));

                shooter.setData(NeuralProfileAttachments.MADNESS_STATE, new MadnessState(true, 200, 200, 0));
                for (int i = 0; i < 300; i++) {
                    refreshTarget(shooter);
                    helper.assertTrue(SmartLinkTarget.current(shooter) == husk, "Without a bystander the lock must stay on the husk");
                }

                villager = spawnStill(level, new Villager(EntityType.VILLAGER, level), origin.offset(3, 0, 10));
                List<LivingEntity> candidates = SmartLinkTarget.driftCandidates(shooter, husk);
                helper.assertTrue(candidates.equals(List.of(villager)), "Only the villager may be hit by mistake, got " + candidates);
                int onVillager = 0;
                for (int i = 0; i < 600; i++) {
                    refreshTarget(shooter);
                    LivingEntity target = SmartLinkTarget.current(shooter);
                    helper.assertTrue(target == husk || target == villager, "Hopped to " + target);
                    onVillager += target == villager ? 1 : 0;
                }
                helper.assertTrue(onVillager > 120 && onVillager < 480, "Half the time should go to the villager, got " + onVillager + " of 600");

                for (int i = 0; i < 600 && !SmartLinkTarget.isDrifted(shooter); i++) {
                    refreshTarget(shooter);
                }
                arrow = new Arrow(EntityType.ARROW, level);
                arrow.setOwner(shooter);
                arrow.setPos(shooter.getEyePosition());
                arrow.setDeltaMovement(new Vec3(0.0D, 0.0D, 3.0D));
                level.addFreshEntity(arrow);
                for (int tick = 0; tick < 80 && arrow.isAlive() && villager.getHealth() >= villager.getMaxHealth(); tick++) {
                    arrow.tick();
                    CombatEvents.onServerTick(new ServerTickEvent.Post(() -> true, level.getServer()));
                }
                helper.assertTrue(villager.getHealth() < villager.getMaxHealth(), "The shot should hit the marked villager");
                helper.assertTrue(husk.getHealth() >= husk.getMaxHealth(), "The husk was not marked");

                setHumanity(shooter, 0.0F, 200);
                refreshTarget(shooter);
                helper.assertTrue(SmartLinkTarget.current(shooter) == husk, "Immunosuppressants should steady the lock");
                shooter.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                refreshTarget(shooter);
                helper.assertTrue(SmartLinkTarget.current(shooter) == null, "Putting the bow away should end the lock");
            } finally {
                CombatEvents.onPlayerLogout(new PlayerEvent.PlayerLoggedOutEvent(shooter));
                husk.discard();
                pet.discard();
                bystander.discard();
                if (villager != null) {
                    villager.discard();
                }
                if (arrow != null) {
                    arrow.discard();
                }
            }
            helper.succeed();
        });
    }

    private static <T extends net.minecraft.world.entity.Mob> T spawnStill(ServerLevel level, T mob, BlockPos pos) {
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.setPos(Vec3.atBottomCenterOf(pos));
        level.addFreshEntity(mob);
        return mob;
    }

    private static void refreshTarget(ServerPlayer player) {
        player.tickCount += 2;
        CombatEvents.onPlayerTick(new PlayerTickEvent.Post(player));
    }

    private static void setHumanity(ServerPlayer player, float humanity, int doseTicks) {
        player.setData(Humanity.VIEW, new HumanityState.View(100.0F - humanity, 0.0F, 0.0F, 0.0F, 0, doseTicks, false, 0L));
    }

    /** A 90 degree view of 200 x 100: what is 10 ahead spans 10 up and down. */
    @GameTest(template = EMPTY)
    public static void markerSitsOnItsTarget(GameTestHelper helper) {
        Matrix4f view = new Matrix4f();
        Matrix4f projection = new Matrix4f().perspective((float) Math.toRadians(90.0D), 2.0F, 0.05F, 100.0F);
        ScreenProjection ahead = ScreenProjection.of(view, projection, new Vec3(0.0D, 0.0D, -10.0D), 2.0D, 200.0F, 100.0F);
        helper.assertTrue(near(ahead.x(), 100.0F) && near(ahead.y(), 50.0F) && near(ahead.halfHeight(), 5.0F), "Straight ahead: " + ahead);
        ScreenProjection upRight = ScreenProjection.of(view, projection, new Vec3(10.0D, 5.0D, -10.0D), 2.0D, 200.0F, 100.0F);
        helper.assertTrue(near(upRight.x(), 150.0F) && near(upRight.y(), 25.0F), "Up and right: " + upRight);
        helper.assertTrue(ScreenProjection.of(view, projection, new Vec3(0.0D, 0.0D, 10.0D), 2.0D, 200.0F, 100.0F) == null, "Behind the camera");
        helper.succeed();
    }

    private static boolean near(float actual, float expected) {
        return Math.abs(actual - expected) < 0.01F;
    }

    private static void install(ServerPlayer player, ItemStack implant) {
        Sockets.put(player, Sockets.fitting(implant).getFirst(), implant);
    }

    /** Fires twice, because the side a shot curves to alternates. The scene floats at {@code height} above the test. */
    private static void smartShotHits(GameTestHelper helper, int height, boolean floor, List<BlockPos> trunks) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO).above(height);
        ChunkPos.rangeClosed(new ChunkPos(origin), 1).forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, true));
        for (BlockPos trunk : trunks) {
            for (int y = -1; y < 5; y++) {
                level.setBlockAndUpdate(origin.offset(trunk).above(y), Blocks.OAK_LOG.defaultBlockState());
            }
        }
        if (floor) {
            BlockPos.betweenClosed(origin.offset(-7, -1, -7), origin.offset(7, -1, 14))
                    .forEach(pos -> level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
        }
        helper.runAfterDelay(20, () -> {
            ServerPlayer shooter = newPlayer(helper);
            shooter.setPos(Vec3.atBottomCenterOf(origin));
            for (int shot = 1; shot <= 2; shot++) {
                Zombie zombie = new Zombie(EntityType.ZOMBIE, level);
                zombie.setNoAi(true);
                zombie.setNoGravity(true);
                zombie.setPos(Vec3.atBottomCenterOf(origin.offset(0, 0, 12)));
                level.addFreshEntity(zombie);
                Arrow arrow = new Arrow(EntityType.ARROW, level);
                arrow.setOwner(shooter);
                arrow.setPos(shooter.getEyePosition());
                arrow.setDeltaMovement(new Vec3(0.0D, -0.05D, 1.0D).normalize().scale(3.0D));
                level.addFreshEntity(arrow);
                CombatEvents.launch(level, arrow, shooter, zombie);
                for (int tick = 0; tick < 80 && arrow.isAlive() && zombie.getHealth() >= zombie.getMaxHealth(); tick++) {
                    arrow.tick();
                    CombatEvents.onServerTick(new ServerTickEvent.Post(() -> true, level.getServer()));
                }
                boolean hit = zombie.getHealth() < zombie.getMaxHealth();
                Vec3 end = arrow.position().subtract(shooter.getEyePosition());
                arrow.discard();
                zombie.discard();
                helper.assertTrue(hit, "Shot " + shot + " missed and ended at " + end + " from the shooter");
            }
            helper.succeed();
        });
    }

    /** Each hit deepens the crack up to the cap, and the armor comes back once the claws stop hitting. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void armorRipperCracksAndRecovers(GameTestHelper helper) {
        Zombie zombie = new Zombie(EntityType.ZOMBIE, helper.getLevel());
        zombie.setNoAi(true);
        zombie.setNoGravity(true);
        zombie.setInvulnerable(true);
        zombie.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(0, 1, 0))));
        zombie.getAttribute(Attributes.ARMOR).setBaseValue(10.0D);
        helper.getLevel().addFreshEntity(zombie);
        double whole = zombie.getAttributeValue(Attributes.ARMOR);
        ArmorShred.hit(zombie);
        assertClose(helper, "Armor after one hit", whole * (1.0D - ArmorShred.shredPerHit()), zombie.getAttributeValue(Attributes.ARMOR));
        for (int hit = 0; hit < 9; hit++) {
            ArmorShred.hit(zombie);
        }
        assertClose(helper, "Armor after ten hits", whole * (1.0D - ArmorShred.maxShred()), zombie.getAttributeValue(Attributes.ARMOR));
        helper.runAfterDelay(ArmorShred.shredTicks() + 5, () -> {
            double recovered = zombie.getAttributeValue(Attributes.ARMOR);
            zombie.discard();
            assertClose(helper, "Armor after recovering", whole, recovered);
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY)
    public static void clawAugmentsCostCapacity(GameTestHelper helper) {
        ItemStack claws = ModItems.CYBER_CLAWS.toStack();
        helper.assertTrue(AugmentItem.fit(claws, ModItems.CLAWS_ARMOR_RIPPER.toStack()), "Armor Ripper should fit");
        helper.assertTrue(AugmentItem.fit(claws, ModItems.CLAWS_BIO_SIPHON.toStack()), "Bio-Siphon should fit next to Armor Ripper");
        int expected = CyberClawsImplant.capacityCost()
                + CyberClawsImplant.augmentCapacityCost(ModItems.CLAWS_ARMOR_RIPPER.get())
                + CyberClawsImplant.augmentCapacityCost(ModItems.CLAWS_BIO_SIPHON.get());
        helper.assertTrue(CyberwareStats.get(claws).capacity() == expected,
                "Expected capacity " + expected + " but was " + CyberwareStats.get(claws).capacity());
        helper.assertTrue(!AugmentItem.fit(claws, ModItems.CLAWS_BLOODLUST.toStack()), "A third augment must not fit");
        helper.succeed();
    }

    /** Create: Chromeware's motions must come from the installed mod, never from our own files. */
    @GameTest(template = EMPTY)
    public static void clipsTakeBaseMotionsFromChromeware(GameTestHelper helper) throws IOException {
        JsonObject gorilla = clips(ChromewarePlus.MOD_ID, "gorilla_arms");
        for (String clip : gorilla.getAsJsonObject("animations").keySet()) {
            helper.assertTrue(bones(gorilla, clip).keySet().stream().noneMatch(bone -> bone.startsWith("pose_")),
                    clip + " ships body motions of Create: Chromeware");
        }
        helper.assertTrue(BaseMotions.addBodyPoses(gorilla, clips("chromeware", "gorilla_arms")).isEmpty(),
                "Every Gorilla clip should find its body motion");
        helper.assertTrue(bones(gorilla, "gorilla_jab").has("pose_chest"), "The jab should move the chest");

        JsonObject inspect = clips(ChromewarePlus.MOD_ID, "arm_inspect");
        JsonObject withoutBase = inspect.deepCopy();
        for (String side : List.of("left", "right")) {
            helper.assertTrue(bones(inspect, "mantis_inspect_" + side).keySet().stream()
                            .noneMatch(bone -> bone.startsWith("mantis_" + side) && !bone.endsWith("_view")),
                    "The Mantis inspect ships blade motions of Create: Chromeware");
        }
        helper.assertTrue(BaseMotions.addBlades(inspect, clips("chromeware", "mantis_blades")).isEmpty(),
                "Both Mantis inspects should find the blade motion");
        for (String side : List.of("left", "right")) {
            JsonObject bones = bones(inspect, "mantis_inspect_" + side);
            helper.assertTrue(bones.has("mantis_" + side + "_blade") && !bones.has("mantis_open"), "The blades should move");
            helper.assertTrue(bones.getAsJsonObject("mantis_" + side + "_view").has("rotation"), "Our own view must stay");
        }
        helper.assertTrue(BaseMotions.addBlades(withoutBase, new JsonObject()).size() == 2,
                "Without the base clip both inspects are reported, not broken");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void madnessWordsNeverRepeatInARow(GameTestHelper helper) {
        RandomSource random = RandomSource.create(5L);
        List<String> general = List.of("A", "B", "C", "D", "E", "F", "G", "H");
        MadnessWords.Picker picker = new MadnessWords.Picker();
        String last = null;
        int memories = 0;
        for (int i = 0; i < 2000; i++) {
            String text = picker.next(general, List.of("M"), random);
            helper.assertTrue(text != null && !text.equals(last), "The word " + text + " came twice in a row");
            memories += text.equals("M") ? 1 : 0;
            last = text;
        }
        helper.assertTrue(memories > 50, "Memories of installed chrome should come up, but came " + memories + " times");
        helper.assertTrue(new MadnessWords.Picker().next(List.of(), List.of(), random) == null, "No texts, no word");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void madnessMemoriesNeedTheirChrome(GameTestHelper helper) {
        helper.assertTrue(MadnessWords.Memory.of(Set.of()).isEmpty(), "No chrome, no memories");
        helper.assertValueEqual(MadnessWords.Memory.of(Set.of("sandevistan_apogee", "second_heart")),
                Set.of(MadnessWords.Memory.SPEED, MadnessWords.Memory.HEART), "memories of a Sandevistan and a Second Heart");
        helper.assertValueEqual(MadnessWords.Memory.of(Set.of("cyber_claws")),
                Set.of(MadnessWords.Memory.ARMS, MadnessWords.Memory.CLAWS), "memories of Cyber Claws");
        // Renamed items would silently never match
        for (String item : List.of("cyber_arm", "gorilla_arms", "mantis_blades", "monowire", "projectile_launch_system",
                "kiroshi_optics", "sandevistan", "kerenzikov", "second_heart", "cyberdeck")) {
            helper.assertTrue(BuiltInRegistries.ITEM.containsKey(ResourceLocation.fromNamespaceAndPath("chromeware", item)), "Create: Chromeware has no " + item);
        }
        for (String item : List.of("cyber_claws", "smart_link")) {
            helper.assertTrue(BuiltInRegistries.ITEM.containsKey(ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, item)), "There is no " + item);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void madnessWordCountFollowsTheSettings(GameTestHelper helper) {
        helper.assertValueEqual(MadnessWords.wantedCount(0, 1.0F), 0, "words at density 0");
        helper.assertValueEqual(MadnessWords.wantedCount(70, 1.0F), 21, "words at full intensity");
        helper.assertTrue(MadnessWords.wantedCount(70, 0.0F) < MadnessWords.wantedCount(70, 1.0F), "Words should build up");
        helper.assertTrue(MadnessWords.intensity(0, 0) == 0.0F && MadnessWords.intensity(9999, 50) == 1.0F, "Intensity stays between 0 and 1");
        helper.assertTrue(MadnessWords.onlyLastWord(60) && !MadnessWords.onlyLastWord(61), "Only the last 3 seconds belong to the last question");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void madnessWordsMatchInBothLanguages(GameTestHelper helper) throws IOException {
        JsonObject turkish = lang("tr_tr");
        JsonObject english = lang("en_us");
        List<String> groups = new ArrayList<>(List.of(MadnessWords.GENERAL, MadnessWords.KILL, MadnessWords.LAST));
        for (MadnessWords.Memory memory : MadnessWords.Memory.values()) {
            groups.add(memory.group());
        }
        int loaded = 0;
        for (String group : groups) {
            int count = MadnessWords.load(key -> turkish.has(key) ? turkish.get(key).getAsString() : null, group).size();
            helper.assertTrue(count > 0, "No Turkish texts for " + group);
            helper.assertValueEqual(MadnessWords.load(key -> english.has(key) ? english.get(key).getAsString() : null, group).size(), count, "English texts for " + group);
            loaded += count;
        }
        for (JsonObject language : List.of(turkish, english)) {
            helper.assertValueEqual((int) language.keySet().stream().filter(key -> key.startsWith(MadnessWords.KEY)).count(), loaded, "texts reached by the loader");
        }
        helper.assertValueEqual("I\u0130".toLowerCase(Locale.forLanguageTag("tr-tr")), "\u0131i", "Turkish small letters");
        helper.succeed();
    }

    private static JsonObject lang(String language) throws IOException {
        try (InputStream in = ChromewarePlus.class.getResourceAsStream("/assets/" + ChromewarePlus.MOD_ID + "/lang/" + language + ".json")) {
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @GameTest(template = EMPTY)
    public static void armClipsLeaveAndReturnToRest(GameTestHelper helper) throws IOException {
        JsonObject gorilla = clips(ChromewarePlus.MOD_ID, "gorilla_arms");
        for (String strike : List.of("gorilla_jab", "gorilla_hook", "gorilla_uppercut", "gorilla_yield")) {
            for (String clip : List.of(strike, strike + "_rear")) {
                assertReturns(helper, gorilla, clip, "left_arm", "rotation");
                assertReturns(helper, gorilla, clip, "gorilla_camera", "rotation");
                assertReturns(helper, gorilla, clip, "gorilla_camera", "position");
            }
        }
        JsonObject claws = clips(ChromewarePlus.MOD_ID, "cyber_claws");
        for (String clip : List.of("claws_guard", "claws_slash_1", "claws_slash_2", "claws_slash_3", "claws_yield", "claws_charge_hold")) {
            for (String variant : List.of(clip, clip + "_rear")) {
                assertReturns(helper, claws, variant, "claws_camera", "rotation");
                assertReturns(helper, claws, variant, "claws_camera", "position");
            }
        }
        // One clip has to start where the one before it ended
        for (String variant : List.of("", "_rear")) {
            assertFollows(helper, claws, "claws_deploy" + variant, "claws_guard" + variant);
            assertFollows(helper, claws, "claws_charge" + variant, "claws_charge_hold" + variant);
            assertFollows(helper, claws, "claws_charge" + variant, "claws_heavy" + variant);
            assertFollows(helper, claws, "claws_heavy" + variant, "claws_guard" + variant);
            assertFollows(helper, claws, "claws_guard" + variant, "claws_retract" + variant);
        }
        assertFollows(helper, claws, "claws_inspect", "claws_guard");
        assertFollows(helper, claws, "claws_inspect_right", "claws_guard_rear");
        // Seen from outside, an inspect used to hold the arms still
        JsonObject inspect = clips(ChromewarePlus.MOD_ID, "arm_inspect");
        for (String clip : List.of("gorilla_inspect", "gorilla_inspect_right", "mantis_inspect_left", "mantis_inspect_right")) {
            String arm = clip.equals("mantis_inspect_right") ? "right_arm" : "left_arm";
            assertReturns(helper, inspect, clip, arm, "rotation");
            long poses = bones(inspect, clip).getAsJsonObject(arm).getAsJsonObject("rotation").entrySet().stream()
                    .map(key -> key.getValue().toString()).distinct().count();
            helper.assertTrue(poses > 20, "The arm should move in " + clip + ", but has " + poses + " poses");
        }
        helper.succeed();
    }

    private static void assertFollows(GameTestHelper helper, JsonObject clips, String before, String after) {
        for (String channel : List.of("rotation", "position")) {
            JsonObject ending = bones(clips, before).getAsJsonObject("claws_camera").getAsJsonObject(channel);
            JsonObject starting = bones(clips, after).getAsJsonObject("claws_camera").getAsJsonObject(channel);
            for (int axis = 0; axis < 3; axis++) {
                float end = ending.getAsJsonObject(List.copyOf(ending.keySet()).getLast()).getAsJsonArray("vector").get(axis).getAsFloat();
                float start = starting.getAsJsonObject(List.copyOf(starting.keySet()).getFirst()).getAsJsonArray("vector").get(axis).getAsFloat();
                helper.assertTrue(Math.abs(end - start) < 0.1F, before + " ends at " + end + " but " + after + " starts at " + start + " (" + channel + ")");
            }
        }
    }

    /** The Blender exporter writes claw clips without body motion, so it has to come from its own file. */
    @GameTest(template = EMPTY)
    public static void clawClipsKeepTheirBodyMotion(GameTestHelper helper) throws IOException {
        JsonObject body;
        try (InputStream in = ChromewarePlus.class.getResourceAsStream("/assets/" + ChromewarePlus.MOD_ID + "/body_motions/cyber_claws.json")) {
            body = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
        JsonObject claws = clips(ChromewarePlus.MOD_ID, "cyber_claws");
        JsonObject slower = claws.deepCopy();
        helper.assertTrue(BaseMotions.addClawsBody(claws, body).isEmpty(), "Every claw clip should find its body motion");
        for (String clip : claws.getAsJsonObject("animations").keySet()) {
            helper.assertTrue(bones(claws, clip).has("pose_chest"), clip + " should move the chest");
        }
        JsonObject slash = slower.getAsJsonObject("animations").getAsJsonObject("claws_slash_1");
        slash.addProperty("animation_length", 0.68F);
        BaseMotions.addClawsBody(slower, body);
        float last = bones(slower, "claws_slash_1").getAsJsonObject("pose_chest").getAsJsonObject("rotation").keySet().stream()
                .map(Float::parseFloat).max(Float::compare).orElse(0.0F);
        helper.assertTrue(Math.abs(last - 0.68F) < 0.01F, "The body should move as long as the arm, but ends at " + last);
        helper.succeed();
    }

    /** A new inspect must not start while the clip still runs. */
    @GameTest(template = EMPTY)
    public static void inspectCooldownsCoverTheClips(GameTestHelper helper) throws IOException {
        Map<String, Byte> kinds = Map.of(
                "gorilla_inspect", ArmInspectBroadcastPayload.KIND_GORILLA,
                "mantis_inspect_left", ArmInspectBroadcastPayload.KIND_MANTIS,
                "claws_inspect", ArmInspectBroadcastPayload.KIND_CLAWS,
                "monowire_inspect", ArmInspectBroadcastPayload.KIND_MONOWIRE);
        for (String file : List.of("arm_inspect", "cyber_claws")) {
            JsonObject clips = clips(ChromewarePlus.MOD_ID, file).getAsJsonObject("animations");
            for (Map.Entry<String, Byte> kind : kinds.entrySet()) {
                if (clips.has(kind.getKey())) {
                    int ticks = Math.round(clips.getAsJsonObject(kind.getKey()).get("animation_length").getAsFloat() * 20.0F);
                    helper.assertTrue(ArmInspectManager.cooldownTicks(kind.getValue()) >= ticks, kind.getKey() + " runs " + ticks + " ticks");
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void monowireBendsIntoAHeart(GameTestHelper helper) {
        Vec3 down = new Vec3(0.0, -1.0, 0.0);
        Vec3[] wire = new Vec3[41];
        for (int i = 0; i < wire.length; i++) {
            wire[i] = new Vec3(0.2 - 0.01 * i, 0.0, 0.0);
        }
        helper.assertTrue(MonowireHeart.bend(wire, down, 0.0F, 1.0F) == wire, "Without an inspect the wire stays as it is");
        Vec3[] heart = MonowireHeart.bend(wire, down, 1.0F, 1.0F);
        helper.assertValueEqual(heart.length, wire.length, "points");
        helper.assertTrue(heart[0].distanceTo(wire[0]) < 1.0E-6 && heart[40].distanceTo(wire[40]) < 1.0E-6, "Both hands keep the wire");
        for (int i = 0; i <= 20; i++) {
            Vec3 mirrored = new Vec3(-heart[40 - i].x, heart[40 - i].y, heart[40 - i].z);
            helper.assertTrue(heart[i].distanceTo(mirrored) < 1.0E-6, "The heart should be symmetric at point " + i);
        }
        double top = Arrays.stream(heart).mapToDouble(point -> point.y).max().orElseThrow();
        helper.assertTrue(top - heart[20].y > 0.02, "The heart needs a dip between its two halves");
        helper.assertTrue(MonowireHeart.amount(0.0F) == 0.0F && MonowireHeart.amount(0.5F) == 1.0F && MonowireHeart.amount(1.0F) == 0.0F,
                "The heart forms and dissolves inside the clip");
        // One hand straight above the other must not produce NaN
        Vec3[] upright = {Vec3.ZERO, new Vec3(0.0, 0.2, 0.0), new Vec3(0.0, 0.4, 0.0)};
        helper.assertTrue(MonowireHeart.bend(upright, down, 1.0F, 1.0F) == upright, "An upright wire stays straight");
        helper.succeed();
    }

    private static void assertReturns(GameTestHelper helper, JsonObject clips, String clip, String bone, String channel) {
        JsonObject track = bones(clips, clip).getAsJsonObject(bone).getAsJsonObject(channel);
        List<String> times = List.copyOf(track.keySet());
        for (int axis = 0; axis < 3; axis++) {
            float first = track.getAsJsonObject(times.getFirst()).getAsJsonArray("vector").get(axis).getAsFloat();
            float last = track.getAsJsonObject(times.getLast()).getAsJsonArray("vector").get(axis).getAsFloat();
            helper.assertTrue(Math.abs(first - last) < 0.1F, clip + " " + bone + " " + channel + " starts at " + first + " but ends at " + last);
        }
    }

    private static JsonObject clips(String namespace, String file) throws IOException {
        String path = "/assets/" + namespace + "/player_animations/" + file + ".json";
        try (InputStream in = (namespace.equals(ChromewarePlus.MOD_ID) ? ChromewarePlus.class : Humanity.class).getResourceAsStream(path)) {
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static JsonObject bones(JsonObject clips, String clip) {
        return clips.getAsJsonObject("animations").getAsJsonObject(clip).getAsJsonObject("bones");
    }

    private static double useLossFromOneUse(ServerPlayer player) {
        double before = player.getData(Humanity.USE_LOSS);
        Humanity.used(player, 10);
        return player.getData(Humanity.USE_LOSS) - before;
    }

    private static void assertClose(GameTestHelper helper, String what, double expected, double actual) {
        helper.assertTrue(Math.abs(expected - actual) < EPSILON, what + ": expected " + expected + " but was " + actual);
    }
}
