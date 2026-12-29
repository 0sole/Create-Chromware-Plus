package com.chromewareplus.client;

import com.chromewareplus.ChromewarePlus;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.zigythebird.playeranimcore.animation.Animation;
import com.zigythebird.playeranimcore.loading.UniversalAnimLoader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Completes our clips with the motions that belong to Create: Chromeware, taken from the installed mod each time the
 * animations load: the {@code pose_*} body bones of the Gorilla Arms clips and the blade mechanism of the Mantis inspect.
 * Our own Cyber Claws body motion is added here too, because the Blender exporter rewrites whole clips and would drop it.
 */
// Breen, olabildiğince senin orijinal kodunu gizlemeye çalıştım. Buradaki gövde hareketleri senin, o yüzden depoya koymadım, oyuncunun kurulu Chromeware'inden okunuyor. -sole
// (Breen, I tried to keep your original work out of here as much as I could. These body motions are yours, so they are read from the player's installed Chromeware instead of being shipped. -sole)
public final class BaseMotions {
    /** Our own track in the Mantis clips: how far the blade is out, as positionY 0..16. */
    private static final String BLADE_CURVE = "mantis_open";
    private static final String POSE_PREFIX = "pose_";
    private static final String LONG_BLADE = "long";

    /** The second Monowire in the other arm: the same clip without the hand that holds the wire. */
    private static final String MONOWIRE_INSPECT = "monowire_inspect";

    private BaseMotions() {}

    /** Runs right after PlayerAnimationLib filled {@code animations}. Clips that cannot be completed play without the base motion. */
    public static void complete(ResourceManager resources, Map<ResourceLocation, Animation> animations) {
        List<String> incomplete = new ArrayList<>();
        try {
            JsonObject gorilla = read(resources, ChromewarePlus.MOD_ID, "gorilla_arms");
            incomplete.addAll(addBodyPoses(gorilla, readBase(resources, "gorilla_arms")));
            put(gorilla, animations);
            JsonObject inspect = read(resources, ChromewarePlus.MOD_ID, "arm_inspect");
            incomplete.addAll(addBlades(inspect, readBase(resources, "mantis_blades")));
            addMonowirePair(inspect);
            put(inspect, animations);
            JsonObject claws = read(resources, ChromewarePlus.MOD_ID, "cyber_claws");
            incomplete.addAll(addClawsBody(claws, readFile(resources, "body_motions/cyber_claws.json", ChromewarePlus.MOD_ID)));
            put(claws, animations);
        } catch (IOException | RuntimeException e) {
            ChromewarePlus.LOGGER.warn("Could not add Create: Chromeware's body motions to our clips", e);
        }
        if (!incomplete.isEmpty()) {
            ChromewarePlus.LOGGER.warn("The installed Create: Chromeware has no matching motion for {}", incomplete);
        }
    }

    private static void put(JsonObject clips, Map<ResourceLocation, Animation> animations) {
        UniversalAnimLoader.loadAnimations(clips).forEach((name, clip) ->
                animations.put(ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, name), clip));
    }

    private static JsonObject read(ResourceManager resources, String namespace, String file) throws IOException {
        return readFile(resources, "player_animations/" + file + ".json", namespace);
    }

    private static JsonObject readFile(ResourceManager resources, String path, String namespace) throws IOException {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(namespace, path);
        try (Reader reader = resources.openAsReader(id)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static JsonObject readBase(ResourceManager resources, String file) {
        try {
            return read(resources, "chromeware", file);
        } catch (IOException | RuntimeException e) {
            return new JsonObject();
        }
    }

    /** Copies the body bones of each base clip into our clip of the same name. Returns the clips without any. */
    public static List<String> addBodyPoses(JsonObject ours, JsonObject base) {
        List<String> incomplete = new ArrayList<>();
        for (Map.Entry<String, JsonElement> clip : ours.getAsJsonObject("animations").entrySet()) {
            JsonObject bones = clip.getValue().getAsJsonObject().getAsJsonObject("bones");
            boolean found = false;
            for (Map.Entry<String, JsonElement> bone : baseBones(base, clip.getKey()).entrySet()) {
                if (bone.getKey().startsWith(POSE_PREFIX)) {
                    bones.add(bone.getKey(), bone.getValue().deepCopy());
                    found = true;
                }
            }
            if (!found) {
                incomplete.add(clip.getKey());
            }
        }
        return incomplete;
    }

    /** Fills in the body motion a claw clip does not bring itself, stretched to its length. Returns the clips without any. */
    public static List<String> addClawsBody(JsonObject claws, JsonObject body) {
        List<String> incomplete = new ArrayList<>();
        JsonObject motions = body.getAsJsonObject("animations");
        for (Map.Entry<String, JsonElement> entry : claws.getAsJsonObject("animations").entrySet()) {
            JsonObject clip = entry.getValue().getAsJsonObject();
            JsonObject motion = motions.getAsJsonObject(entry.getKey());
            if (motion == null) {
                incomplete.add(entry.getKey());
                continue;
            }
            float stretch = clip.get("animation_length").getAsFloat() / motion.get("animation_length").getAsFloat();
            JsonObject bones = clip.getAsJsonObject("bones");
            for (Map.Entry<String, JsonElement> bone : motion.getAsJsonObject("bones").entrySet()) {
                if (!bones.has(bone.getKey())) {
                    bones.add(bone.getKey(), stretched(bone.getValue().getAsJsonObject(), stretch));
                }
            }
        }
        return incomplete;
    }

    private static JsonObject stretched(JsonObject bone, float stretch) {
        if (Math.abs(stretch - 1.0F) < 1.0E-4F) {
            return bone.deepCopy();
        }
        JsonObject result = new JsonObject();
        for (Map.Entry<String, JsonElement> channel : bone.entrySet()) {
            JsonObject track = new JsonObject();
            for (Map.Entry<String, JsonElement> key : channel.getValue().getAsJsonObject().entrySet()) {
                track.add(Float.toString(Float.parseFloat(key.getKey()) * stretch), key.getValue().deepCopy());
            }
            result.add(channel.getKey(), track);
        }
        return result;
    }

    public static void addMonowirePair(JsonObject inspect) {
        JsonObject clips = inspect.getAsJsonObject("animations");
        if (clips.has(MONOWIRE_INSPECT)) {
            JsonObject alone = clips.getAsJsonObject(MONOWIRE_INSPECT).deepCopy();
            alone.getAsJsonObject("bones").remove("left_arm");
            alone.getAsJsonObject("bones").remove("offhand_view");
            clips.add(MONOWIRE_INSPECT + "_alone", alone);
        }
    }

    /** Replaces the blade curve of our Mantis inspect clips with the base deploy mechanism, opened as far as the curve says. */
    public static List<String> addBlades(JsonObject ours, JsonObject base) {
        List<String> incomplete = new ArrayList<>();
        for (Map.Entry<String, JsonElement> clip : ours.getAsJsonObject("animations").entrySet()) {
            JsonObject bones = clip.getValue().getAsJsonObject().getAsJsonObject("bones");
            JsonElement curve = bones.remove(BLADE_CURVE);
            if (curve == null) {
                continue;
            }
            String prefix = clip.getKey().endsWith("_left") ? "mantis_left_" : "mantis_right_";
            try {
                JsonObject blades = blades(keys(curve.getAsJsonObject().get("position")), base, prefix);
                for (Map.Entry<String, JsonElement> bone : blades.entrySet()) {
                    if (!bones.has(bone.getKey())) { // the view bone is ours
                        bones.add(bone.getKey(), bone.getValue());
                    }
                }
            } catch (RuntimeException e) {
                incomplete.add(clip.getKey());
            }
        }
        return incomplete;
    }

    private static JsonObject blades(TreeMap<Float, float[]> curve, JsonObject base, String prefix) {
        JsonObject deploy = baseBones(base, "mantis_deploy");
        float length = base.getAsJsonObject("animations").getAsJsonObject("mantis_deploy").get("animation_length").getAsFloat();
        TreeMap<Float, float[]> tip = keys(deploy.getAsJsonObject(prefix + "tip").get("position"));
        JsonObject blades = new JsonObject();
        for (Map.Entry<String, JsonElement> bone : deploy.entrySet()) {
            if (!bone.getKey().startsWith(prefix)) {
                continue;
            }
            JsonObject moved = new JsonObject();
            for (Map.Entry<String, JsonElement> channel : bone.getValue().getAsJsonObject().entrySet()) {
                TreeMap<Float, float[]> track = keys(channel.getValue());
                boolean followsTip = bone.getKey().startsWith(prefix + LONG_BLADE);
                JsonObject resampled = new JsonObject();
                curve.forEach((time, open) -> {
                    float at = open[1] / 16.0F * length;
                    // The long blade slides out together with the tip, not one segment after the other
                    float[] value = followsTip
                            ? scaled(track.lastEntry().getValue(), sample(tip, at)[1] / tip.lastEntry().getValue()[1])
                            : sample(track, at);
                    resampled.add(time.toString(), vector(value));
                });
                moved.add(channel.getKey(), resampled);
            }
            blades.add(bone.getKey(), moved);
        }
        return blades;
    }

    /** Empty if the installed Chromeware has no such clip. */
    private static JsonObject baseBones(JsonObject base, String clip) {
        JsonObject clips = base.getAsJsonObject("animations");
        return clips != null && clips.has(clip) ? clips.getAsJsonObject(clip).getAsJsonObject("bones") : new JsonObject();
    }

    private static TreeMap<Float, float[]> keys(JsonElement track) {
        TreeMap<Float, float[]> keys = new TreeMap<>();
        for (Map.Entry<String, JsonElement> key : track.getAsJsonObject().entrySet()) {
            JsonArray vector = key.getValue().getAsJsonObject().getAsJsonArray("vector");
            keys.put(Float.parseFloat(key.getKey()),
                    new float[]{vector.get(0).getAsFloat(), vector.get(1).getAsFloat(), vector.get(2).getAsFloat()});
        }
        return keys;
    }

    private static float[] sample(TreeMap<Float, float[]> track, float time) {
        Map.Entry<Float, float[]> before = track.floorEntry(time);
        Map.Entry<Float, float[]> after = track.ceilingEntry(time);
        if (before == null || after == null) {
            return (before == null ? after : before).getValue();
        }
        float span = after.getKey() - before.getKey();
        float part = span > 0.0F ? (time - before.getKey()) / span : 0.0F;
        float[] value = new float[3];
        for (int axis = 0; axis < 3; axis++) {
            value[axis] = before.getValue()[axis] + (after.getValue()[axis] - before.getValue()[axis]) * part;
        }
        return value;
    }

    private static float[] scaled(float[] vector, float factor) {
        return new float[]{vector[0] * factor, vector[1] * factor, vector[2] * factor};
    }

    private static JsonObject vector(float[] value) {
        JsonArray vector = new JsonArray();
        for (float axis : value) {
            vector.add(axis);
        }
        JsonObject key = new JsonObject();
        key.add("vector", vector);
        return key;
    }
}
