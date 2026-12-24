package com.chromewareplus.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

import java.util.List;

/**
 * Matches Create: Chromeware's exact ImplantTooltips color and section language:
 * - Category header: DARK_GRAY
 * - Body text: GRAY
 * - Positive stats: GREEN
 * - Negative stats / drawbacks: RED
 * - Special / neutral accents: #F1DB79 (Chromeware's 15850873 brass-gold)
 * - Numeric values: WHITE
 */
public final class ChromewareStyleTooltips {
    public static final Style CATEGORY = Style.EMPTY.withColor(ChatFormatting.DARK_GRAY);
    public static final Style TEXT = Style.EMPTY.withColor(ChatFormatting.GRAY);
    public static final Style GOOD = Style.EMPTY.withColor(ChatFormatting.GREEN);
    public static final Style BAD = Style.EMPTY.withColor(ChatFormatting.RED);
    public static final Style NEUTRAL = Style.EMPTY.withColor(TextColor.fromRgb(0xF1DB79));
    public static final Style VALUE = Style.EMPTY.withColor(ChatFormatting.WHITE);

    private ChromewareStyleTooltips() {}

    public static void addCategory(List<Component> tooltip, String translationKey) {
        tooltip.add(Component.translatable(translationKey).withStyle(CATEGORY));
    }

    public static void addBlank(List<Component> tooltip) {
        tooltip.add(Component.empty());
    }

    public static MutableComponent statLine(String highlight, Style highlightStyle, String descKey) {
        return Component.literal(highlight).withStyle(highlightStyle)
                .append(Component.literal(" ").withStyle(TEXT))
                .append(Component.translatable(descKey).withStyle(TEXT));
    }

    public static void addCapacity(List<Component> tooltip, int capacityCost) {
        addBlank(tooltip);
        tooltip.add(
                Component.translatable("tooltip.chromeware_plus.capacity_label").withStyle(TEXT)
                        .append(Component.literal(" " + capacityCost).withStyle(NEUTRAL))
        );
    }
}
