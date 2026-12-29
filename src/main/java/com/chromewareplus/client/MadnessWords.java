package com.chromewareplus.client;

import net.minecraft.util.RandomSource;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;

/**
 * Which words Madness puts on the screen and how many. The texts are numbered language keys, so a resource pack can
 * add more. Holds no client state, so the game tests can check it.
 */
public final class MadnessWords {
    public static final String KEY = "madness.chromeware_plus.";
    public static final String GENERAL = "word";
    public static final String KILL = "kill";
    public static final String LAST = "last";
    /** In the final seconds only the last question is left. */
    public static final int LAST_WORD_TICKS = 60;

    private static final int DEFAULT_DENSITY = 70;
    private static final int CALM_COUNT = 13;
    private static final int FULL_COUNT = 21;
    private static final int REMEMBERED = 14;
    private static final float MEMORY_CHANCE = 0.25F;
    private static final float LOWER_CASE_CHANCE = 0.3F;
    private static final int LONGEST_CHANT_WORD = 4;
    private static final float CHANT_CHANCE = 0.3F;

    private MadnessWords() {}

    /** What a piece of chrome remembers of its previous owner. Heard only while that chrome is installed. */
    public enum Memory {
        ARMS("cyber_arm", "gorilla_arms", "mantis_blades", "monowire", "projectile_launch_system", "cyber_claws"),
        CLAWS("cyber_claws"),
        EYES("kiroshi_optics"),
        SPEED("sandevistan", "kerenzikov"),
        HEART("second_heart"),
        SMART_LINK("smart_link"),
        CYBERDECK("cyberdeck");

        private final String[] items;

        Memory(String... items) {
            this.items = items;
        }

        public String group() {
            return "memory." + name().toLowerCase(Locale.ROOT);
        }

        public static Set<Memory> of(Set<String> installedItems) {
            Set<Memory> found = EnumSet.noneOf(Memory.class);
            for (Memory memory : values()) {
                for (String item : memory.items) {
                    if (installedItems.stream().anyMatch(path -> path.startsWith(item))) {
                        found.add(memory);
                    }
                }
            }
            return found;
        }
    }

    /** All texts of a group: {@code <group>.0}, {@code <group>.1} and so on. {@code lookup} returns null for a missing key. */
    public static List<String> load(Function<String, String> lookup, String group) {
        List<String> texts = new ArrayList<>();
        for (String text; (text = lookup.apply(KEY + group + "." + texts.size())) != null; ) {
            texts.add(text);
        }
        return texts;
    }

    public static boolean onlyLastWord(int remainingTicks) {
        return remainingTicks <= LAST_WORD_TICKS;
    }

    /** How many words should be on the screen at once. {@code intensity} goes from 0 to 1. */
    public static int wantedCount(int density, float intensity) {
        return Math.round((CALM_COUNT + (FULL_COUNT - CALM_COUNT) * intensity) * density / DEFAULT_DENSITY);
    }

    public static float intensity(int ageTicks, int kills) {
        return Math.min(1.0F, ageTicks / 400.0F + kills * 0.12F);
    }

    public static String laugh(RandomSource random) {
        return (random.nextBoolean() ? "A" : "") + "HA".repeat(random.nextIntBetweenInclusive(1, 6)) + (random.nextBoolean() ? "H" : "");
    }

    /** Mixes small letters in, and now and then chants a short word without a break. */
    public static String distort(String text, Locale locale, RandomSource random) {
        String said = text.length() <= LONGEST_CHANT_WORD && random.nextFloat() < CHANT_CHANCE ? text.repeat(3) : text;
        StringBuilder mixed = new StringBuilder();
        for (int i = 0; i < said.length(); i++) {
            String letter = said.substring(i, i + 1);
            mixed.append(random.nextFloat() < LOWER_CASE_CHANCE ? letter.toLowerCase(locale) : letter);
        }
        return mixed.toString();
    }

    /** Picks texts at random without coming back to one that was just shown. */
    public static final class Picker {
        private final Deque<String> recent = new ArrayDeque<>();

        public String next(List<String> general, List<String> memories, RandomSource random) {
            List<String> pool = !memories.isEmpty() && (general.isEmpty() || random.nextFloat() < MEMORY_CHANCE) ? memories : general;
            if (pool.isEmpty()) {
                return null;
            }
            List<String> fresh = pool.stream().filter(text -> !recent.contains(text)).toList();
            if (fresh.isEmpty()) {
                fresh = pool.stream().filter(text -> !text.equals(recent.peekLast())).toList();
            }
            if (fresh.isEmpty()) {
                return pool == memories ? next(general, List.of(), random) : null;
            }
            String text = fresh.get(random.nextInt(fresh.size()));
            recent.addLast(text);
            if (recent.size() > REMEMBERED) {
                recent.removeFirst();
            }
            return text;
        }
    }
}
