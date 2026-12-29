package com.chromewareplus.client;

import com.chromeware.cyberware.ArmImplants;
import com.chromeware.cyberware.ImplantCategory;
import com.chromeware.cyberware.InstalledImplant;
import com.chromeware.cyberware.InventoryImplants;
import com.chromeware.cyberware.KiroshiOptics;
import com.chromewareplus.config.ChromewarePlusConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The words that flood the screen during Madness: loose, crooked letters that surface and sink again all around the
 * crosshair, with a light camera shake. Purely visual.
 */
public final class MadnessWordsOverlay implements LayeredDraw.Layer {
    public static final MadnessWordsOverlay INSTANCE = new MadnessWordsOverlay();

    private static final int PALE = 0xDCD6C8;
    private static final int BLOOD = 0xD0141E;
    private static final int DARK_RED = 0x8E0D14;
    private static final int GOLD = 0xE6A817;
    private static final int BLACK = 0x0A0506;
    private static final int SHADOW = 0x0C0608;
    private static final int GHOST_RED = 0xFF2030;
    private static final int GHOST_CYAN = 0x20E0E8;

    private static final String SCRAMBLE_LETTERS = "ABCDEFGHJKLMNPQRSTUVXYZ0123456789#%&?";
    /** The words are laid out for a screen this many units high, whatever the GUI scale is. */
    private static final float LAYOUT_HEIGHT = 270.0F;
    private static final int BURST_WORDS = 18;
    private static final int BURST_TICKS = 18;
    private static final int GIANT_LIFE = 34;
    /** No more than three brightness changes a second. */
    private static final int FLICKER_TICKS = 7;
    private static final int LAST_WORD_FADE = 14;
    private static final int PLACE_ATTEMPTS = 14;
    private static final float LINE_HALF_HEIGHT = 4.0F;

    private enum Style { LOOSE, PUNCH, TYPED, FLICKER, TREMBLE, GHOST, DRIFT, SCRAMBLE }

    private static final class Word {
        private String[] letters;
        private float[] offsets;
        private float[] lifts;
        private float[] turns;
        private float width;
        private float arc;
        private Style style;
        private int color;
        private float alpha;
        private float scale;
        private float tilt;
        private float x;
        private float y;
        private float driftX;
        private float driftY;
        private float halfWidth;
        private float halfHeight;
        private int born;
        private int life;
        private boolean giant;
        private boolean column;
    }

    private final RandomSource random = RandomSource.create();
    private final List<Word> words = new ArrayList<>();
    private MadnessWords.Picker picker = new MadnessWords.Picker();
    private List<String> general = List.of();
    private List<String> kills = List.of();
    private List<String> memories = List.of();
    private Locale locale = Locale.ROOT;
    private Word lastWord;
    private int clock;
    private int burstLeft;
    private int lastWordAge;
    private int lastWordFade;
    private float shake;
    private float previousShake;

    private MadnessWordsOverlay() {}

    // ==================== WHAT HAPPENS IN MADNESS ====================

    public void onStart() {
        clear();
        reload();
        burstLeft = enabled() ? Math.round(BURST_WORDS * ChromewarePlusConfig.madnessWordsDensity() / 70.0F) : 0;
        shake = 1.0F;
    }

    public void onKill() {
        shake = Math.max(shake, 0.85F);
        if (!enabled() || MadnessWords.onlyLastWord(MadnessClientHandler.remainingTicks())) {
            return;
        }
        String text = picker.next(kills, List.of(), random);
        if (text != null) {
            Word word = write(text, Style.PUNCH, random.nextInt(4) == 0 ? PALE : BLOOD, 0.95F, 3.6F + random.nextFloat() * 1.2F);
            word.life = 30;
            word.tilt *= 0.4F;
            if (!place(word, false)) {
                // A kill always gets its word; whatever was there makes room
                word.y = Minecraft.getInstance().getWindow().getGuiScaledHeight() * (random.nextBoolean() ? 0.2F : 0.76F);
                words.removeIf(other -> covers(word, other));
                words.add(word);
            }
        }
    }

    public void onLaugh() {
        if (!enabled() || MadnessWords.onlyLastWord(MadnessClientHandler.remainingTicks())) {
            return;
        }
        for (int i = random.nextIntBetweenInclusive(1, 3); i > 0; i--) {
            spawnLaugh();
        }
    }

    /** The last question goes out together with the end sound. */
    public void onEnd() {
        words.clear();
        burstLeft = 0;
        lastWordFade = LAST_WORD_FADE;
    }

    public void clear() {
        words.clear();
        general = List.of();
        picker = new MadnessWords.Picker();
        lastWord = null;
        lastWordAge = 0;
        lastWordFade = 0;
        burstLeft = 0;
        clock = 0;
        shake = 0.0F;
        previousShake = 0.0F;
    }

    public void tick(boolean active, int remainingTicks, int killCount) {
        clock++;
        words.removeIf(word -> clock - word.born >= word.life);
        previousShake = shake;
        boolean ending = !active || MadnessWords.onlyLastWord(remainingTicks);
        float intensity = MadnessWords.intensity(clock, killCount);
        shake = Mth.lerp(0.12F, shake, ending ? 0.0F : 0.22F + 0.28F * intensity);
        if (!active) {
            lastWordFade = Math.max(0, lastWordFade - 1);
            if (lastWordFade == 0) {
                lastWord = null;
                general = List.of();
            }
            return;
        }
        if (!enabled()) {
            words.clear();
            lastWord = null;
            return;
        }
        if (general.isEmpty()) {
            // Joined or changed worlds in the middle of a run: there was no start event
            reload();
        }
        if (ending) {
            tickLastWord();
            return;
        }
        lastWord = null;
        lastWordAge = 0;
        if (burstLeft > 0) {
            for (int due = Mth.ceil((float) burstLeft / Math.max(1, BURST_TICKS - clock)); due > 0; due--) {
                burstLeft--;
                spawn(intensity);
            }
            return;
        }
        int wanted = MadnessWords.wantedCount(ChromewarePlusConfig.madnessWordsDensity(), intensity);
        if (ChromewarePlusConfig.reduceFlashes()) {
            wanted = wanted * 3 / 5;
        }
        for (int tries = 0; tries < 3 && words.size() < wanted; tries++) {
            if (random.nextFloat() < 0.55F) {
                spawn(intensity);
            }
        }
    }

    private void tickLastWord() {
        burstLeft = 0;
        for (Word word : words) {
            word.life = Math.min(word.life, clock - word.born + 5);
        }
        if (lastWord == null) {
            List<String> last = MadnessWords.load(MadnessWordsOverlay::translate, MadnessWords.LAST);
            if (last.isEmpty()) {
                return;
            }
            lastWord = write(last.get(random.nextInt(last.size())), Style.TREMBLE, PALE, 0.9F, 1.5F);
            lastWord.tilt = 0.0F;
            lastWord.arc = 0.0F;
            lastWord.driftX = 0.0F;
            lastWord.driftY = 0.0F;
        }
        lastWordAge++;
    }

    private static boolean enabled() {
        return ChromewarePlusConfig.madnessWords() && ChromewarePlusConfig.madnessWordsDensity() > 0;
    }

    private static String translate(String key) {
        Language language = Language.getInstance();
        return language.has(key) ? language.getOrDefault(key) : null;
    }

    private void reload() {
        Minecraft minecraft = Minecraft.getInstance();
        locale = Locale.forLanguageTag(minecraft.getLanguageManager().getSelected().replace('_', '-'));
        general = MadnessWords.load(MadnessWordsOverlay::translate, MadnessWords.GENERAL);
        kills = MadnessWords.load(MadnessWordsOverlay::translate, MadnessWords.KILL);
        memories = new ArrayList<>();
        if (minecraft.player != null) {
            for (MadnessWords.Memory memory : MadnessWords.Memory.of(installedItems(minecraft.player))) {
                memories.addAll(MadnessWords.load(MadnessWordsOverlay::translate, memory.group()));
            }
        }
    }

    private static Set<String> installedItems(LocalPlayer player) {
        Set<String> paths = new HashSet<>();
        for (ImplantCategory category : ImplantCategory.values()) {
            for (InstalledImplant implant : InventoryImplants.get(player, category.index).sockets().values()) {
                if (implant.installed()) {
                    paths.add(path(implant.item()));
                }
            }
        }
        for (ItemStack arm : ArmImplants.items(player)) {
            if (!arm.isEmpty()) {
                paths.add(path(arm));
            }
        }
        if (KiroshiOptics.installed(player) != null) {
            // Every optic counts, not only the plain one
            paths.add("kiroshi_optics");
        }
        return paths;
    }

    private static String path(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
    }

    // ==================== NEW WORDS ====================

    private void spawn(float intensity) {
        float roll = random.nextFloat();
        if (roll < 0.10F) {
            spawnLaugh();
            return;
        }
        String text = picker.next(general, memories, random);
        if (text == null) {
            return;
        }
        if (roll < 0.15F && words.stream().noneMatch(word -> word.giant)) {
            spawnGiant(text);
        } else if (roll < 0.20F && text.length() <= 12 && words.stream().noneMatch(word -> word.column)) {
            spawnColumn(text);
        } else {
            // Mostly small and middle sizes, now and then a big one
            float size = 1.1F + (float) Math.pow(random.nextFloat(), 2.2D) * (2.4F + 1.4F * intensity);
            Word word = write(MadnessWords.distort(text, locale, random), pickStyle(), pickColor(), 0.55F + random.nextFloat() * 0.4F, size);
            place(word, random.nextFloat() < 0.08F);
        }
    }

    private void spawnLaugh() {
        String text = MadnessWords.distort(MadnessWords.laugh(random), Locale.ROOT, random);
        Style style = random.nextBoolean() ? Style.TREMBLE : Style.LOOSE;
        place(write(text, style, random.nextInt(3) == 0 ? GOLD : PALE, 0.55F + random.nextFloat() * 0.35F, 1.4F + random.nextFloat() * 1.8F), false);
    }

    private void spawnGiant(String text) {
        Minecraft minecraft = Minecraft.getInstance();
        int width = minecraft.getWindow().getGuiScaledWidth();
        int height = minecraft.getWindow().getGuiScaledHeight();
        Word word = write(text, Style.LOOSE, random.nextBoolean() ? BLOOD : PALE, 0.17F, 1.0F);
        word.scale = Math.min(width * 0.88F / word.width, height * 0.42F / (LINE_HALF_HEIGHT * 2.0F));
        word.tilt *= 0.25F;
        word.arc = 0.0F;
        word.giant = true;
        word.life = GIANT_LIFE;
        word.driftX = 0.0F;
        word.driftY = 0.0F;
        word.x = width * 0.5F;
        word.y = height * (0.3F + random.nextFloat() * 0.4F);
        measure(word);
        words.add(word);
    }

    /** One word again and again down the left or right side. */
    private void spawnColumn(String text) {
        Minecraft minecraft = Minecraft.getInstance();
        int width = minecraft.getWindow().getGuiScaledWidth();
        int height = minecraft.getWindow().getGuiScaledHeight();
        boolean left = random.nextBoolean();
        int color = pickColor();
        for (int row = 0; row < 5; row++) {
            Word word = write(MadnessWords.distort(text, locale, random), Style.LOOSE, color, 0.65F - row * 0.07F, 1.3F);
            word.tilt *= 0.2F;
            word.arc = 0.0F;
            word.driftX = 0.0F;
            word.driftY = 0.0F;
            word.column = true;
            measure(word);
            float margin = word.halfWidth + 6.0F;
            word.x = left ? margin : width - margin;
            word.y = height * (0.16F + row * 0.14F);
            word.born = clock + row * 2;
            word.life = 26 - row * 2;
            words.add(word);
        }
    }

    private Style pickStyle() {
        if (random.nextFloat() < 0.4F) {
            return Style.LOOSE;
        }
        Style style = Style.values()[random.nextInt(Style.values().length)];
        return style == Style.FLICKER && ChromewarePlusConfig.reduceFlashes() ? Style.DRIFT : style;
    }

    private int pickColor() {
        float roll = random.nextFloat();
        return roll < 0.50F ? PALE : roll < 0.74F ? BLOOD : roll < 0.83F ? DARK_RED : roll < 0.92F ? GOLD : BLACK;
    }

    private Word write(String text, Style style, int color, float alpha, float size) {
        Font font = Minecraft.getInstance().font;
        Word word = new Word();
        int length = text.length();
        word.letters = new String[length];
        word.offsets = new float[length];
        word.lifts = new float[length];
        word.turns = new float[length];
        float gap = 1.0F + random.nextFloat() * 3.0F;
        float pen = 0.0F;
        for (int i = 0; i < length; i++) {
            word.letters[i] = text.substring(i, i + 1);
            float advance = font.width(word.letters[i]);
            word.offsets[i] = pen + advance * 0.5F;
            word.lifts[i] = (random.nextFloat() - 0.5F) * 2.4F;
            word.turns[i] = (random.nextFloat() - 0.5F) * 26.0F;
            pen += advance + gap;
        }
        word.width = Math.max(1.0F, pen - gap);
        for (int i = 0; i < length; i++) {
            word.offsets[i] -= word.width * 0.5F;
        }
        word.arc = (random.nextFloat() - 0.5F) * 0.24F * word.width;
        word.style = style;
        word.color = color;
        word.alpha = alpha;
        word.scale = size * Minecraft.getInstance().getWindow().getGuiScaledHeight() / LAYOUT_HEIGHT;
        word.tilt = (random.nextFloat() - 0.5F) * 40.0F;
        float speed = (style == Style.DRIFT ? 0.9F : 0.25F) * word.scale;
        word.driftX = (random.nextFloat() - 0.5F) * speed;
        word.driftY = (random.nextFloat() - 0.5F) * speed;
        word.born = clock;
        word.life = (style == Style.TYPED || style == Style.SCRAMBLE ? 16 + length : 8) + random.nextInt(20);
        return word;
    }

    private void measure(Word word) {
        float halfWidth = word.width * 0.5F * word.scale;
        float halfHeight = (LINE_HALF_HEIGHT + 1.5F + Math.abs(word.arc) * 0.5F) * word.scale;
        float cos = Math.abs(Mth.cos(word.tilt * Mth.DEG_TO_RAD));
        float sin = Math.abs(Mth.sin(word.tilt * Mth.DEG_TO_RAD));
        word.halfWidth = halfWidth * cos + halfHeight * sin;
        word.halfHeight = halfWidth * sin + halfHeight * cos;
    }

    /** Finds a spot inside the screen, off the crosshair and not on top of another word. False if there is none. */
    private boolean place(Word word, boolean mayCrossCentre) {
        Minecraft minecraft = Minecraft.getInstance();
        float width = minecraft.getWindow().getGuiScaledWidth();
        float height = minecraft.getWindow().getGuiScaledHeight();
        word.scale = Math.min(word.scale, width * 0.5F / word.width);
        measure(word);
        if (word.halfHeight * 2.0F > height * 0.36F) {
            word.tilt *= 0.35F;
            measure(word);
        }
        if (mayCrossCentre) {
            word.alpha *= 0.4F;
        }
        for (int attempt = 0; attempt < PLACE_ATTEMPTS; attempt++) {
            word.x = Mth.lerp(random.nextFloat(), word.halfWidth + 3.0F, width - word.halfWidth - 3.0F);
            word.y = Mth.lerp(random.nextFloat(), word.halfHeight + 3.0F, height * 0.93F - word.halfHeight);
            boolean overCentre = Math.abs(word.x - width * 0.5F) < word.halfWidth + width * 0.10F
                    && Math.abs(word.y - height * 0.5F) < word.halfHeight + height * 0.11F;
            if ((mayCrossCentre || !overCentre) && words.stream().noneMatch(other -> !other.giant && covers(word, other))) {
                words.add(word);
                return true;
            }
        }
        return false;
    }

    /** True if more than about a third of the smaller word lies on the other. */
    private static boolean covers(Word a, Word b) {
        float x = Math.min(a.x + a.halfWidth, b.x + b.halfWidth) - Math.max(a.x - a.halfWidth, b.x - b.halfWidth);
        float y = Math.min(a.y + a.halfHeight, b.y + b.halfHeight) - Math.max(a.y - a.halfHeight, b.y - b.halfHeight);
        return x > 0.0F && y > 0.0F
                && x * y > 0.35F * 4.0F * Math.min(a.halfWidth * a.halfHeight, b.halfWidth * b.halfHeight);
    }

    // ==================== DRAWING ====================

    @Override
    public void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (words.isEmpty() && lastWord == null || minecraft.options.hideGui || minecraft.screen != null || minecraft.player == null) {
            return;
        }
        float now = clock + deltaTracker.getGameTimeDeltaPartialTick(true);
        for (Word word : words) {
            float age = now - word.born;
            if (age >= 0.0F) {
                float in = Mth.clamp(age / (word.giant ? 8.0F : 2.5F), 0.0F, 1.0F);
                float out = Mth.clamp((word.life - age) / (word.giant ? 10.0F : 4.0F), 0.0F, 1.0F);
                draw(graphics, minecraft.font, word, age, in * out);
            }
        }
        if (lastWord != null) {
            lastWord.x = graphics.guiWidth() * 0.5F;
            lastWord.y = graphics.guiHeight() * 0.64F;
            float fade = lastWordFade > 0 ? (float) lastWordFade / LAST_WORD_FADE : Mth.clamp((lastWordAge - 6) / 12.0F, 0.0F, 1.0F);
            draw(graphics, minecraft.font, lastWord, now, fade);
        }
        graphics.flush();
    }

    private void draw(GuiGraphics graphics, Font font, Word word, float age, float fade) {
        float alpha = word.alpha * fade;
        float scale = word.scale;
        if (word.style == Style.PUNCH) {
            float left = 1.0F - Mth.clamp(age / 4.0F, 0.0F, 1.0F);
            scale *= 1.0F + 1.1F * left * left;
        } else if (word.style == Style.FLICKER && (int) (age / FLICKER_TICKS) % 2 == 1) {
            alpha *= 0.3F;
        }
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(word.x + word.driftX * age, word.y + word.driftY * age, 0.0F);
        pose.mulPose(Axis.ZP.rotationDegrees(word.tilt));
        pose.scale(scale, scale, 1.0F);
        int shown = word.style == Style.TYPED ? Math.min(word.letters.length, 1 + (int) age) : word.letters.length;
        int solved = word.style == Style.SCRAMBLE ? (int) (age * 0.9F) - 2 : word.letters.length;
        for (int i = 0; i < shown; i++) {
            String letter = word.letters[i];
            if (letter.isBlank()) {
                continue;
            }
            if (i >= solved) {
                int index = Math.floorMod((i * 31 + (int) (age / 2.0F) * 17 + word.born), SCRAMBLE_LETTERS.length());
                letter = SCRAMBLE_LETTERS.substring(index, index + 1);
            }
            float along = word.offsets[i] / word.width;
            float x = word.offsets[i];
            float y = word.lifts[i] + word.arc * 4.0F * along * along - word.arc * 0.5F;
            float turn = word.turns[i] + (float) Math.toDegrees(Math.atan(word.arc * 8.0F * along / word.width));
            if (word.style == Style.TREMBLE) {
                x += Mth.sin(age * 2.9F + i * 2.1F) * 0.55F;
                y += Mth.sin(age * 3.7F + i * 4.3F) * 0.55F;
            }
            pose.pushPose();
            pose.translate(x, y, 0.0F);
            pose.mulPose(Axis.ZP.rotationDegrees(turn));
            float left = -font.width(letter) * 0.5F;
            if (word.style == Style.GHOST) {
                float split = 0.9F + 0.5F * Mth.sin(age * 0.8F);
                glyph(graphics, font, letter, left - split, GHOST_RED, alpha * 0.55F);
                glyph(graphics, font, letter, left + split, GHOST_CYAN, alpha * 0.45F);
            }
            if (word.color != BLACK) {
                // Keeps pale letters readable against the sky and sand
                pose.translate(0.7F, 0.7F, 0.0F);
                glyph(graphics, font, letter, left, SHADOW, alpha * 0.7F);
                pose.translate(-0.7F, -0.7F, 0.0F);
            }
            if (word.color == BLACK) {
                glyph(graphics, font, letter, left - 0.6F, BLOOD, alpha);
                glyph(graphics, font, letter, left + 0.6F, BLOOD, alpha);
            }
            glyph(graphics, font, letter, left, word.color, alpha);
            pose.popPose();
        }
        pose.popPose();
    }

    private static void glyph(GuiGraphics graphics, Font font, String letter, float x, int color, float alpha) {
        int a = Mth.clamp((int) (alpha * 255.0F), 0, 255);
        // The font draws anything fainter than this fully opaque
        if (a >= 8) {
            font.drawInBatch(letter, x, -LINE_HALF_HEIGHT, a << 24 | color, false, graphics.pose().last().pose(),
                    graphics.bufferSource(), Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        }
    }

    // ==================== SHAKE ====================

    public void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        float amount = Mth.lerp((float) event.getPartialTick(), previousShake, shake);
        if (amount < 0.01F || !ChromewarePlusConfig.madnessShake()) {
            return;
        }
        amount *= ChromewarePlusConfig.cameraShakeIntensity() * Minecraft.getInstance().options.screenEffectScale().get().floatValue();
        if (ChromewarePlusConfig.reduceFlashes()) {
            amount *= 0.4F;
        }
        float time = clock + (float) event.getPartialTick();
        event.setPitch(event.getPitch() + amount * 0.45F * (Mth.sin(time * 1.9F) + 0.6F * Mth.sin(time * 3.1F + 1.0F)));
        event.setYaw(event.getYaw() + amount * 0.45F * (Mth.sin(time * 2.3F + 2.0F) + 0.6F * Mth.sin(time * 3.7F)));
        event.setRoll(event.getRoll() + amount * 0.7F * Mth.sin(time * 1.3F + 0.5F));
    }
}
