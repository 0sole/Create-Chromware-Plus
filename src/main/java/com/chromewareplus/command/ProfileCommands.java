package com.chromewareplus.command;

import com.chromeware.cyberware.CyberwareItems;
import com.chromeware.humanity.Humanity;
import com.chromeware.humanity.HumanityRules;
import com.chromeware.mob.ChromedMobs;
import com.chromeware.surgery.Sockets;
import com.chromeware.surgery.Surgery;
import com.chromewareplus.madness.MadnessManager;
import com.chromewareplus.profile.CapacityTier;
import com.chromewareplus.profile.HiddenPsycheTier;
import com.chromewareplus.profile.HiddenTraumaData;
import com.chromewareplus.profile.NeuralProfileAttachments;
import com.chromewareplus.profile.NeuralProfileCalculator;
import com.chromewareplus.profile.NeuralProfileData;
import com.chromewareplus.profile.NeuralProfileEvents;
import com.chromewareplus.profile.ResistanceTier;
import com.chromewareplus.spark.SparkEventManager;
import com.chromewareplus.spark.SparkEventType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ProfileCommands {
    private ProfileCommands() {}

    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(
                Commands.literal("cwplus")
                        .then(Commands.literal("profile")
                                .then(Commands.literal("info")
                                        .executes(ProfileCommands::showSelf)
                                        .then(Commands.argument("target", EntityArgument.player())
                                                .requires(src -> src.hasPermission(2))
                                                .executes(ctx -> showTarget(ctx, EntityArgument.getPlayer(ctx, "target"), true))
                                        )
                                )
                                .then(Commands.literal("reroll")
                                        .requires(src -> src.hasPermission(2))
                                        .then(Commands.argument("target", EntityArgument.player())
                                                .executes(ctx -> reroll(ctx, EntityArgument.getPlayer(ctx, "target")))
                                        )
                                )
                                .then(Commands.literal("simulate")
                                        .requires(src -> src.hasPermission(2))
                                        .then(Commands.argument("count", IntegerArgumentType.integer(100, 100000))
                                                .executes(ctx -> simulate(ctx, IntegerArgumentType.getInteger(ctx, "count")))
                                        )
                                )
                        )
                        .then(Commands.literal("spark")
                                .requires(src -> src.hasPermission(2))
                                .then(Commands.literal("list")
                                        .executes(ProfileCommands::listSparks)
                                )
                                .then(Commands.literal("trigger")
                                        .then(Commands.argument("target", EntityArgument.player())
                                                .then(Commands.argument("event", StringArgumentType.word())
                                                        .suggests((ctx, builder) -> {
                                                            builder.suggest("random");
                                                            for (SparkEventType t : SparkEventType.values()) {
                                                                builder.suggest(t.serializedName());
                                                            }
                                                            return builder.buildFuture();
                                                        })
                                                        .executes(ctx -> triggerSpark(
                                                                ctx,
                                                                EntityArgument.getPlayer(ctx, "target"),
                                                                StringArgumentType.getString(ctx, "event")
                                                        ))
                                                )
                                        )
                                )
                        )
                        .then(Commands.literal("madness")
                                .requires(src -> src.hasPermission(2))
                                .then(Commands.literal("start")
                                        .then(Commands.argument("target", EntityArgument.player())
                                                .executes(ctx -> startMadness(ctx, EntityArgument.getPlayer(ctx, "target"), MadnessManager.baseDurationTicks()))
                                                .then(Commands.argument("seconds", IntegerArgumentType.integer(2, 300))
                                                        .executes(ctx -> startMadness(
                                                                ctx,
                                                                EntityArgument.getPlayer(ctx, "target"),
                                                                IntegerArgumentType.getInteger(ctx, "seconds") * 20
                                                        ))
                                                )
                                        )
                                )
                                .then(Commands.literal("stop")
                                        .then(Commands.argument("target", EntityArgument.player())
                                                .executes(ctx -> stopMadness(ctx, EntityArgument.getPlayer(ctx, "target")))
                                        )
                                )
                                .then(Commands.literal("status")
                                        .executes(ProfileCommands::madnessStatusSelf)
                                        .then(Commands.argument("target", EntityArgument.player())
                                                .executes(ctx -> madnessStatus(ctx, EntityArgument.getPlayer(ctx, "target")))
                                        )
                                )
                        )
                        .then(Commands.literal("test")
                                .requires(src -> src.hasPermission(2))
                                .then(Commands.literal("spawn_psycho")
                                        .executes(ProfileCommands::spawnCyberpsycho)
                                )
                                .then(Commands.literal("make_psycho")
                                        .executes(ProfileCommands::makeNearestPsycho)
                                )
                        )
        );
    }

    private static int startMadness(CommandContext<CommandSourceStack> ctx, ServerPlayer target, int ticks) {
        MadnessManager.start(target, ticks);
        int secs = Math.max(1, ticks / 20);
        ctx.getSource().sendSuccess(
                () -> Component.translatable("command.chromeware_plus.madness.started", target.getScoreboardName(), secs),
                true
        );
        return 1;
    }

    private static int stopMadness(CommandContext<CommandSourceStack> ctx, ServerPlayer target) {
        MadnessManager.stop(target, true);
        ctx.getSource().sendSuccess(
                () -> Component.translatable("command.chromeware_plus.madness.stopped", target.getScoreboardName()),
                true
        );
        return 1;
    }

    private static int madnessStatusSelf(CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getEntity() instanceof ServerPlayer player)) {
            ctx.getSource().sendFailure(Component.translatable("command.chromeware_plus.error.player_required"));
            return 0;
        }
        return madnessStatus(ctx, player);
    }

    private static int madnessStatus(CommandContext<CommandSourceStack> ctx, ServerPlayer target) {
        boolean active = MadnessManager.isActive(target);
        double humanity = HumanityRules.humanity(Humanity.state(target).loss());
        if (active) {
            String remSec = String.format(Locale.ROOT, "%.1fs", MadnessManager.remainingTicks(target) / 20.0D);
            int kills = MadnessManager.killsInCurrentRun(target);
            ctx.getSource().sendSuccess(
                    () -> Component.translatable("command.chromeware_plus.madness.status_active",
                            target.getScoreboardName(), remSec, kills),
                    false
            );
        } else {
            double chancePct = MadnessManager.computeTriggerChance(target, 1) * 100.0D;
            long cdSec = MadnessManager.cooldownRemainingTicks(target) / 20L;
            String humStr = String.format(Locale.ROOT, "%.1f%%", humanity);
            String chStr = String.format(Locale.ROOT, "%.2f%%", chancePct);
            ctx.getSource().sendSuccess(
                    () -> Component.translatable("command.chromeware_plus.madness.status_idle",
                            target.getScoreboardName(), humStr, chStr, cdSec),
                    false
            );
        }
        return 1;
    }

    private static int spawnCyberpsycho(CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getEntity() instanceof ServerPlayer player)) {
            ctx.getSource().sendFailure(Component.translatable("command.chromeware_plus.error.player_required"));
            return 0;
        }
        ServerLevel level = player.serverLevel();
        Vindicator mob = EntityType.VINDICATOR.create(level);
        if (mob == null) {
            return 0;
        }
        Vec3 look = player.getLookAngle();
        Vec3 spawnPos = player.position().add(look.x * 5.0D, 0.0D, look.z * 5.0D);
        mob.moveTo(spawnPos.x, player.getY(), spawnPos.z, player.getYRot() + 180.0F, 0.0F);
        level.addFreshEntity(mob);

        // Install genuine Create: Chromeware Sandevistan + Mantis Blades + Cyberpsycho flag
        ItemStack sandy = CyberwareItems.SANDEVISTAN.toStack();
        for (Surgery.Removal slot : Sockets.fitting(sandy)) {
            Sockets.install(mob, sandy.copy(), slot);
            break;
        }
        ItemStack mantis = CyberwareItems.MANTIS_BLADES.toStack();
        for (Surgery.Removal slot : Sockets.fitting(mantis)) {
            Sockets.install(mob, mantis.copy(), slot);
        }
        mob.setData(ChromedMobs.CYBERPSYCHO, true);
        ChromedMobs.refit(mob);
        mob.setCustomName(Component.literal("Cyberpsycho"));

        ctx.getSource().sendSuccess(
                () -> Component.translatable("command.chromeware_plus.test.psycho_spawned"),
                true
        );
        return 1;
    }

    private static int makeNearestPsycho(CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getEntity() instanceof ServerPlayer player)) {
            ctx.getSource().sendFailure(Component.translatable("command.chromeware_plus.error.player_required"));
            return 0;
        }
        List<Mob> mobs = player.serverLevel().getEntitiesOfClass(
                Mob.class, player.getBoundingBox().inflate(12.0D), Mob::isAlive
        );
        Mob nearest = mobs.stream().min(Comparator.comparingDouble(m -> m.distanceToSqr(player))).orElse(null);
        if (nearest == null) {
            ctx.getSource().sendFailure(Component.translatable("command.chromeware_plus.test.no_mob", 12));
            return 0;
        }
        nearest.setData(ChromedMobs.CYBERPSYCHO, true);
        ChromedMobs.refit(nearest);
        ctx.getSource().sendSuccess(
                () -> Component.translatable("command.chromeware_plus.test.psycho_made", nearest.getDisplayName()),
                true
        );
        return 1;
    }

    private static int listSparks(CommandContext<CommandSourceStack> ctx) {
        StringBuilder sb = new StringBuilder();
        SparkEventType[] all = SparkEventType.values();
        for (int i = 0; i < all.length; i++) {
            if (i > 0) sb.append(", ");
            sb.append(all[i].serializedName());
        }
        ctx.getSource().sendSuccess(
                () -> Component.translatable("command.chromeware_plus.spark.list", all.length, sb.toString()),
                false
        );
        return all.length;
    }

    private static int triggerSpark(CommandContext<CommandSourceStack> ctx, ServerPlayer target, String eventName) {
        SparkEventType type;
        if ("random".equalsIgnoreCase(eventName)) {
            SparkEventType[] all = SparkEventType.values();
            type = all[target.getRandom().nextInt(all.length)];
        } else {
            type = SparkEventType.byName(eventName);
            if (type == null) {
                ctx.getSource().sendFailure(Component.translatable("command.chromeware_plus.spark.unknown", eventName));
                return 0;
            }
        }
        SparkEventManager.trigger(target, type);
        ctx.getSource().sendSuccess(
                () -> Component.translatable("command.chromeware_plus.spark.triggered", type.serializedName(), target.getScoreboardName()),
                true
        );
        return 1;
    }

    private static int showSelf(CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getEntity() instanceof ServerPlayer player)) {
            ctx.getSource().sendFailure(Component.translatable("command.chromeware_plus.error.player_required"));
            return 0;
        }
        boolean includeHidden = ctx.getSource().hasPermission(2);
        return showTarget(ctx, player, includeHidden);
    }

    private static int showTarget(CommandContext<CommandSourceStack> ctx, ServerPlayer target, boolean includeHidden) {
        NeuralProfileData data = target.getData(NeuralProfileAttachments.NEURAL_PROFILE);
        if (!data.initialized()) {
            ctx.getSource().sendFailure(Component.translatable("command.chromeware_plus.error.not_initialized"));
            return 0;
        }

        Component capTierName = Component.translatable(data.capacityTier().translationKey());
        Component resTierName = Component.translatable(data.resistanceTier().translationKey());
        String drainFormatted = String.format(Locale.ROOT, "%.2fx", data.humanityDrainMultiplier());

        ctx.getSource().sendSuccess(() -> Component.translatable(
                "command.chromeware_plus.profile.info",
                target.getScoreboardName(),
                data.baseCapacity(),
                capTierName,
                drainFormatted,
                resTierName
        ), false);

        if (includeHidden) {
            Component hiddenTierName = Component.translatable(data.hiddenPsycheTier().translationKey());
            String curFormatted = String.format(Locale.ROOT, "%.1f", data.hiddenPsycheCurrent());
            String maxFormatted = String.format(Locale.ROOT, "%.1f", data.hiddenPsycheMax());
            String hidDrainFormatted = String.format(Locale.ROOT, "%.2fx", data.hiddenPsycheDrainMultiplier());
            HiddenTraumaData trauma = target.getData(NeuralProfileAttachments.HIDDEN_TRAUMA);
            String latentFormatted = String.format(Locale.ROOT, "%.1f", trauma.latentTrauma());
            Component depStatus = Component.translatable(trauma.medicationDependent()
                    ? "command.chromeware_plus.profile.meds_dependent" : "command.chromeware_plus.profile.meds_ok");
            String flavor = String.format(Locale.ROOT, "V:%.0f/I:%.0f/C:%.0f",
                    trauma.violenceWeight(), trauma.isolationWeight(), trauma.chromeWeight());
            Component madnessStatus = MadnessManager.isActive(target)
                    ? Component.translatable("command.chromeware_plus.profile.madness_active",
                            String.format(Locale.ROOT, "%.1f", MadnessManager.remainingTicks(target) / 20.0D))
                    : Component.literal(String.format(Locale.ROOT, "%.2f%%", MadnessManager.computeTriggerChance(target, 1) * 100.0D));

            ctx.getSource().sendSuccess(() -> Component.translatable(
                    "command.chromeware_plus.profile.hidden_info",
                    hiddenTierName,
                    curFormatted,
                    maxFormatted,
                    hidDrainFormatted
            ).append(Component.translatable("command.chromeware_plus.profile.hidden_extra",
                    latentFormatted, flavor, depStatus, madnessStatus))
                    .withStyle(ChatFormatting.GRAY), false);
        }
        return 1;
    }

    private static int reroll(CommandContext<CommandSourceStack> ctx, ServerPlayer target) {
        NeuralProfileData rolled = NeuralProfileCalculator.rollNewProfile(target.getRandom());
        NeuralProfileEvents.applyProfile(target, rolled);
        return showTarget(ctx, target, true);
    }

    private static int simulate(CommandContext<CommandSourceStack> ctx, int count) {
        RandomSource random = RandomSource.create();
        Map<CapacityTier, Integer> capCounts = new EnumMap<>(CapacityTier.class);
        Map<ResistanceTier, Integer> resCounts = new EnumMap<>(ResistanceTier.class);
        Map<HiddenPsycheTier, Integer> hidCounts = new EnumMap<>(HiddenPsycheTier.class);
        for (CapacityTier t : CapacityTier.values()) capCounts.put(t, 0);
        for (ResistanceTier t : ResistanceTier.values()) resCounts.put(t, 0);
        for (HiddenPsycheTier t : HiddenPsycheTier.values()) hidCounts.put(t, 0);

        for (int i = 0; i < count; i++) {
            NeuralProfileData p = NeuralProfileCalculator.rollNewProfile(random);
            capCounts.merge(p.capacityTier(), 1, Integer::sum);
            resCounts.merge(p.resistanceTier(), 1, Integer::sum);
            hidCounts.merge(p.hiddenPsycheTier(), 1, Integer::sum);
        }

        MutableComponent capLine = Component.translatable("command.chromeware_plus.simulate.capacity_label")
                .withStyle(ChatFormatting.AQUA);
        for (CapacityTier t : CapacityTier.values()) {
            capLine.append(" ")
                    .append(Component.translatable(t.translationKey()).withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(String.format(Locale.ROOT, "=%.1f%%", capCounts.get(t) * 100.0D / count))
                            .withStyle(ChatFormatting.GRAY));
        }

        MutableComponent resLine = Component.translatable("command.chromeware_plus.simulate.resistance_label")
                .withStyle(ChatFormatting.GREEN);
        for (ResistanceTier t : ResistanceTier.values()) {
            resLine.append(" ")
                    .append(Component.translatable(t.translationKey()).withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(String.format(Locale.ROOT, "=%.1f%%", resCounts.get(t) * 100.0D / count))
                            .withStyle(ChatFormatting.GRAY));
        }

        MutableComponent hidLine = Component.translatable("command.chromeware_plus.simulate.hidden_label")
                .withStyle(ChatFormatting.LIGHT_PURPLE);
        for (HiddenPsycheTier t : HiddenPsycheTier.values()) {
            hidLine.append(" ")
                    .append(Component.translatable(t.translationKey()).withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(String.format(Locale.ROOT, "=%.1f%%", hidCounts.get(t) * 100.0D / count))
                            .withStyle(ChatFormatting.GRAY));
        }

        ctx.getSource().sendSuccess(() -> Component.translatable("command.chromeware_plus.simulate.header", count)
                .withStyle(ChatFormatting.YELLOW), false);
        ctx.getSource().sendSuccess(() -> capLine, false);
        ctx.getSource().sendSuccess(() -> resLine, false);
        ctx.getSource().sendSuccess(() -> hidLine, false);
        return 1;
    }
}
