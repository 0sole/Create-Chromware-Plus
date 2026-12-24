package com.chromewareplus.command;

import com.chromewareplus.profile.CapacityTier;
import com.chromewareplus.profile.HiddenPsycheTier;
import com.chromewareplus.profile.NeuralProfileAttachments;
import com.chromewareplus.profile.NeuralProfileCalculator;
import com.chromewareplus.profile.NeuralProfileData;
import com.chromewareplus.profile.NeuralProfileEvents;
import com.chromewareplus.profile.ResistanceTier;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

public final class ProfileCommands {
    private ProfileCommands() {}

    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(
                Commands.literal("cwplus")
                        .then(Commands.literal("profile")
                                .then(Commands.literal("info")
                                        .executes(ctx -> showSelf(ctx))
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
        );
    }

    private static int showSelf(CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getEntity() instanceof ServerPlayer player)) {
            ctx.getSource().sendFailure(Component.literal("This command must be run by a player or specify a target."));
            return 0;
        }
        boolean includeHidden = ctx.getSource().hasPermission(2);
        return showTarget(ctx, player, includeHidden);
    }

    private static int showTarget(CommandContext<CommandSourceStack> ctx, ServerPlayer target, boolean includeHidden) {
        NeuralProfileData data = target.getData(NeuralProfileAttachments.NEURAL_PROFILE);
        if (!data.initialized()) {
            ctx.getSource().sendFailure(Component.literal("Player has no initialized neural profile yet."));
            return 0;
        }

        ctx.getSource().sendSuccess(() -> Component.literal(String.format(
                Locale.ROOT,
                "§b[Chromeware Plus]§r %s — Capacity: §e%d§r (%s) | Humanity Drain: §e%.2fx§r (%s)",
                target.getScoreboardName(),
                data.baseCapacity(),
                data.capacityTier().getSerializedName(),
                data.humanityDrainMultiplier(),
                data.resistanceTier().getSerializedName()
        )), false);

        if (includeHidden) {
            ctx.getSource().sendSuccess(() -> Component.literal(String.format(
                    Locale.ROOT,
                    "§8[Admin / Hidden Psyche]§7 Tier: %s | Value: %.1f / %.1f | Hidden Drain: %.2fx",
                    data.hiddenPsycheTier().getSerializedName(),
                    data.hiddenPsycheCurrent(),
                    data.hiddenPsycheMax(),
                    data.hiddenPsycheDrainMultiplier()
            )), false);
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

        StringBuilder capLine = new StringBuilder("§bCapacity:§r ");
        for (CapacityTier t : CapacityTier.values()) {
            capLine.append(String.format(Locale.ROOT, "%s=%.1f%% ", t.getSerializedName(), capCounts.get(t) * 100.0D / count));
        }
        StringBuilder resLine = new StringBuilder("§aResistance:§r ");
        for (ResistanceTier t : ResistanceTier.values()) {
            resLine.append(String.format(Locale.ROOT, "%s=%.1f%% ", t.getSerializedName(), resCounts.get(t) * 100.0D / count));
        }
        StringBuilder hidLine = new StringBuilder("§dHiddenPsyche:§r ");
        for (HiddenPsycheTier t : HiddenPsycheTier.values()) {
            hidLine.append(String.format(Locale.ROOT, "%s=%.1f%% ", t.getSerializedName(), hidCounts.get(t) * 100.0D / count));
        }

        ctx.getSource().sendSuccess(() -> Component.literal("§e=== Neural Profile Simulation (" + count + " rolls) ==="), false);
        ctx.getSource().sendSuccess(() -> Component.literal(capLine.toString()), false);
        ctx.getSource().sendSuccess(() -> Component.literal(resLine.toString()), false);
        ctx.getSource().sendSuccess(() -> Component.literal(hidLine.toString()), false);
        return 1;
    }
}
