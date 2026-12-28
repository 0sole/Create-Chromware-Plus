package com.chromewareplus.item;

import com.chromeware.augment.AugmentItem;
import com.chromewareplus.combat.ArmorShred;
import com.chromewareplus.config.ChromewarePlusConfig;
import com.chromewareplus.cyberware.CyberClawsImplant;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Builds tooltips in Create: Chromeware 1.5.5's exact {@code ImplantTooltips} visual language:
 * <ul>
 *   <li>Category header right under item name in {@link ChatFormatting#DARK_GRAY}</li>
 *   <li>42-character word-wrapped {@link ChatFormatting#GRAY} descriptions with inline
 *       {@link ChatFormatting#GREEN} bonuses and {@link ChatFormatting#RED} drawbacks</li>
 *   <li>Native stat lines ({@code Damage}, {@code Attack Speed}, {@code Cyberware Capacity})</li>
 *   <li>Native augment slot summary ({@code Augments: x/y} + {@link ChatFormatting#GOLD} fitted names)</li>
 * </ul>
 */
public final class ChromewareStyleTooltips {
    private static final int WRAP_WIDTH = 42;

    public static final Style CATEGORY = Style.EMPTY.withColor(ChatFormatting.DARK_GRAY);
    public static final Style TEXT = Style.EMPTY.withColor(ChatFormatting.GRAY);
    public static final Style GOOD = Style.EMPTY.withColor(ChatFormatting.GREEN);
    public static final Style BAD = Style.EMPTY.withColor(ChatFormatting.RED);
    public static final Style NEUTRAL = Style.EMPTY.withColor(TextColor.fromRgb(0xF1DB79));
    public static final Style VALUE = Style.EMPTY.withColor(ChatFormatting.WHITE);
    public static final Style AUGMENT = Style.EMPTY.withColor(ChatFormatting.GOLD);

    private ChromewareStyleTooltips() {}

    public static List<Component> describeCyberClaws(ItemStack stack) {
        List<Component> out = new ArrayList<>();
        out.add(Component.translatable("tooltip.chromeware_plus.kind.arms").withStyle(CATEGORY));

        // Description section (wrapped to 42 chars, matching Mantis Blades / Gorilla Arms)
        List<Component> desc = new ArrayList<>();
        boolean armorRipper = CyberClawsImplant.hasAugment(stack, ModItems.CLAWS_ARMOR_RIPPER.get());
        double armorPen = CyberClawsImplant.maxArmorPenalty()
                * (armorRipper ? CyberClawsImplant.armorRipperPenaltyMultiplier() : 1.0D);
        int armorPenPct = (int) Math.round(armorPen * 100.0D);
        Component armorPenTag = Component.translatable("format.chromeware_plus.pct_neg", armorPenPct).withStyle(BAD);
        wrapInto(Component.translatable("tooltip.chromeware_plus.cyber_claws.desc1", armorPenTag).withStyle(TEXT), desc);
        wrapInto(Component.translatable("tooltip.chromeware_plus.cyber_claws.desc2").withStyle(TEXT), desc);
        if (CyberClawsImplant.hasBloodlustAugment(stack)) {
            wrapInto(Component.translatable("tooltip.chromeware_plus.cyber_claws.desc_bloodlust").withStyle(TEXT), desc);
        }
        if (armorRipper) {
            wrapInto(Component.translatable("tooltip.chromeware_plus.cyber_claws.desc_armor_ripper").withStyle(TEXT), desc);
        }
        if (CyberClawsImplant.hasAugment(stack, ModItems.CLAWS_BIO_SIPHON.get())) {
            wrapInto(Component.translatable("tooltip.chromeware_plus.cyber_claws.desc_bio_siphon").withStyle(TEXT), desc);
        }
        addSection(out, desc);

        // Stats section (exact Chromeware arm_stats + implant_stats layout)
        List<Component> stats = new ArrayList<>();
        String dmgStr = formatNumber(CyberClawsImplant.rawDamage());
        String spdStr = formatNumber(20.0D / Math.max(1, CyberClawsImplant.slashCooldownTicks()));
        int cap = CyberClawsImplant.totalCapacityCost(stack);

        stats.add(labelValue("tooltip.chromeware_plus.stat.damage", dmgStr, VALUE));
        stats.add(labelValue("tooltip.chromeware_plus.stat.attack_speed", spdStr, VALUE));
        stats.add(labelValue("tooltip.chromeware_plus.stat.capacity", Integer.toString(cap), BAD));
        addSection(out, stats);

        // Augments section (exact Chromeware augment_slots + GOLD Augment: <name>)
        if (AugmentItem.takesAugments(stack)) {
            List<ItemStack> fitted = AugmentItem.installed(stack);
            int maxSlots = AugmentItem.slots(stack);
            List<Component> augSection = new ArrayList<>();
            augSection.add(Component.translatable("tooltip.chromeware_plus.augment_slots", fitted.size(), maxSlots).withStyle(TEXT));
            for (ItemStack aug : fitted) {
                augSection.add(Component.translatable("tooltip.chromeware_plus.augment_fitted", aug.getHoverName()).withStyle(AUGMENT));
            }
            addSection(out, augSection);
        }

        return out;
    }

    public static List<Component> describeSmartLink(ItemStack stack) {
        List<Component> out = new ArrayList<>();
        out.add(Component.translatable("tooltip.chromeware_plus.kind.hands").withStyle(CATEGORY));

        List<Component> desc = new ArrayList<>();
        wrapInto(Component.translatable("tooltip.chromeware_plus.smart_link.desc1").withStyle(TEXT), desc);

        double dmgMult = ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.smartLinkDamageMultiplier.get()
                : 0.80D;
        int deltaPct = (int) Math.round((dmgMult - 1.0D) * 100.0D);
        if (deltaPct != 0) {
            Style style = deltaPct > 0 ? GOOD : BAD;
            String fmtKey = deltaPct > 0 ? "format.chromeware_plus.pct_pos" : "format.chromeware_plus.pct_neg";
            Component pctTag = Component.translatable(fmtKey, Math.abs(deltaPct)).withStyle(style);
            wrapInto(Component.translatable("tooltip.chromeware_plus.smart_link.desc2", pctTag).withStyle(TEXT), desc);
        }
        wrapInto(Component.translatable("tooltip.chromeware_plus.smart_link.desc3").withStyle(TEXT), desc);
        addSection(out, desc);

        List<Component> stats = new ArrayList<>();
        stats.add(labelValue("tooltip.chromeware_plus.stat.capacity", Integer.toString(SmartLinkItem.capacityCost()), BAD));
        addSection(out, stats);

        return out;
    }

    public static List<Component> describeClawAugment(AugmentItem item) {
        List<Component> out = new ArrayList<>();
        Component targetName = item.target();
        out.add(Component.translatable("tooltip.chromeware_plus.augment_category", targetName).withStyle(CATEGORY));

        // Description + stats (exact Chromeware augment stats layout)
        List<Component> desc = new ArrayList<>();
        List<Component> stats = new ArrayList<>();
        if (item == ModItems.CLAWS_ARMOR_RIPPER.get()) {
            wrapInto(Component.translatable("tooltip.chromeware_plus.claws_armor_ripper.desc",
                    goodReduction(ArmorShred.shredPerHit()), goodReduction(ArmorShred.maxShred()),
                    Component.literal(formatNumber(ArmorShred.shredTicks() / 20.0D)).withStyle(VALUE)
            ).withStyle(TEXT), desc);
            stats.add(Component.translatable("tooltip.chromeware_plus.stat.armor_penalty",
                    goodReduction(1.0D - CyberClawsImplant.armorRipperPenaltyMultiplier())).withStyle(TEXT));
        } else if (item == ModItems.CLAWS_BIO_SIPHON.get()) {
            wrapInto(Component.translatable("tooltip.chromeware_plus.claws_bio_siphon.desc").withStyle(TEXT), desc);
            stats.add(labelValue("tooltip.chromeware_plus.stat.heal_hit", "+" + formatNumber(CyberClawsImplant.bioSiphonHitHeal()), GOOD));
            stats.add(labelValue("tooltip.chromeware_plus.stat.heal_kill", "+" + formatNumber(CyberClawsImplant.bioSiphonKillHeal()), GOOD));
        } else {
            wrapInto(Component.translatable("tooltip.chromeware_plus.claws_bloodlust.desc").withStyle(TEXT), desc);
            Component bleedPct = Component.translatable("format.chromeware_plus.pct_pos", 100).withStyle(GOOD);
            stats.add(Component.translatable("tooltip.chromeware_plus.stat.bleed_chance", bleedPct).withStyle(TEXT));
        }
        addSection(out, desc);

        int cap = CyberClawsImplant.augmentCapacityCost(item);
        if (cap > 0) {
            stats.add(labelValue("tooltip.chromeware_plus.stat.capacity", "+" + cap, BAD));
        }
        addSection(out, stats);

        // Applicable on
        List<Component> applicable = new ArrayList<>();
        Component whiteTarget = targetName.copy().withStyle(VALUE);
        wrapInto(Component.translatable("tooltip.chromeware_plus.applicable_on", whiteTarget).withStyle(TEXT), applicable);
        addSection(out, applicable);

        // Augment Table hint (matches Chromeware's bottom section)
        List<Component> help = new ArrayList<>();
        wrapInto(Component.translatable("tooltip.chromeware_plus.augment_table_help").withStyle(TEXT), help);
        addSection(out, help);

        return out;
    }

    private static Component goodReduction(double share) {
        return Component.translatable("format.chromeware_plus.pct_neg", (int) Math.round(share * 100.0D)).withStyle(GOOD);
    }

    private static MutableComponent labelValue(String labelKey, String value, Style valueStyle) {
        return Component.translatable(labelKey, Component.literal(value).withStyle(valueStyle)).withStyle(TEXT);
    }

    private static void addSection(List<Component> target, List<Component> section) {
        if (section.isEmpty()) {
            return;
        }
        if (!target.isEmpty()) {
            target.add(Component.empty());
        }
        target.addAll(section);
    }

    /**
     * Preserves inline styled spans (e.g. colored percentages) while word-wrapping cleanly at {@link #WRAP_WIDTH} chars,
     * matching Create: Chromeware's {@code ImplantTooltips.wrap}.
     */
    private static void wrapInto(Component component, List<Component> out) {
        List<StyledWord> words = new ArrayList<>();
        boolean[] pendingSpace = {false};
        component.visit((style, str) -> {
            if (str == null || str.isEmpty()) {
                return java.util.Optional.empty();
            }
            int i = 0;
            while (i < str.length()) {
                if (str.charAt(i) == '\n') {
                    words.add(new StyledWord("\n", style, false));
                    pendingSpace[0] = false;
                    i++;
                    continue;
                }
                while (i < str.length() && str.charAt(i) == ' ') {
                    pendingSpace[0] = true;
                    i++;
                }
                int start = i;
                while (i < str.length() && str.charAt(i) != ' ' && str.charAt(i) != '\n') {
                    i++;
                }
                if (i > start) {
                    words.add(new StyledWord(str.substring(start, i), style, pendingSpace[0]));
                    pendingSpace[0] = false;
                }
            }
            return java.util.Optional.empty();
        }, Style.EMPTY);

        MutableComponent line = Component.empty();
        int lineLen = 0;
        for (StyledWord w : words) {
            if ("\n".equals(w.text)) {
                if (lineLen > 0) {
                    out.add(line);
                    line = Component.empty();
                    lineLen = 0;
                }
                continue;
            }
            int extra = (lineLen > 0 && w.spaceBefore) ? 1 : 0;
            if (lineLen > 0 && lineLen + extra + w.text.length() > WRAP_WIDTH) {
                out.add(line);
                line = Component.empty();
                lineLen = 0;
                extra = 0;
            }
            if (extra > 0) {
                line.append(Component.literal(" ").withStyle(TEXT));
                lineLen++;
            }
            line.append(Component.literal(w.text).withStyle(w.style));
            lineLen += w.text.length();
        }
        if (lineLen > 0) {
            out.add(line);
        }
    }

    private record StyledWord(String text, Style style, boolean spaceBefore) {}

    private static String formatNumber(double value) {
        double rounded = Math.round(value * 100.0D) / 100.0D;
        if (Math.abs(rounded - Math.rint(rounded)) < 1.0E-4D) {
            return Long.toString(Math.round(rounded));
        }
        String s = String.format(Locale.ROOT, "%.2f", rounded);
        if (s.endsWith("0")) {
            s = s.substring(0, s.length() - 1);
        }
        return s;
    }
}
