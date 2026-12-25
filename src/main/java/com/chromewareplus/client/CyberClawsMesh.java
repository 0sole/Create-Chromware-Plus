package com.chromewareplus.client;

import com.chromewareplus.ChromewarePlus;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import org.joml.Matrix4f;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Loads and renders Create: Chromeware format-2 4-variant arm meshes ({@code cyber_claws_mesh.json}):
 * <ul>
 *   <li>Variants: {@code right}, {@code slim_right}, {@code left}, {@code slim_left}</li>
 *   <li>Materials: {@code SKIN} (player base skin), {@code SLEEVE} (player jacket outer layer), {@code HARDWARE} (64×64 entity atlas)</li>
 *   <li>Smooth hydraulic morphing between matched-topology {@code retracted} and {@code deployed} claw poses</li>
 * </ul>
 */
public final class CyberClawsMesh {
    public static final ResourceLocation MESH_LOCATION =
            ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, "models/cyberware/cyber_claws_mesh.json");

    public enum Material {
        SKIN,
        SLEEVE,
        HARDWARE;

        static Material parse(String raw) {
            return switch (raw) {
                case "skin" -> SKIN;
                case "sleeve" -> SLEEVE;
                default -> HARDWARE;
            };
        }
    }

    public record Quad(
            Material material,
            float nx, float ny, float nz,
            float[] x, float[] y, float[] z,
            float[] u, float[] v
    ) {}

    public record ArmVariant(
            List<Quad> upper,
            List<Quad> forearm,
            List<Quad> hand,
            List<Quad> retracted,
            List<Quad> opening,
            List<Quad> deployed,
            float openingT,
            float[] hardwareBounds // [minX, minY, minZ, maxX, maxY, maxZ]
    ) {}

    private static volatile ArmVariant rightWide;
    private static volatile ArmVariant rightSlim;
    private static volatile ArmVariant leftWide;
    private static volatile ArmVariant leftSlim;
    private static volatile boolean attemptedLoad = false;

    private CyberClawsMesh() {}

    public static void invalidate() {
        attemptedLoad = false;
        rightWide = null;
        rightSlim = null;
        leftWide = null;
        leftSlim = null;
    }

    public static ArmVariant get(boolean left, boolean slim) {
        if (!attemptedLoad) {
            load();
        }
        if (left) {
            return slim ? leftSlim : leftWide;
        }
        return slim ? rightSlim : rightWide;
    }

    private static synchronized void load() {
        if (attemptedLoad) {
            return;
        }
        attemptedLoad = true;
        try {
            Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(MESH_LOCATION);
            if (res.isEmpty()) {
                ChromewarePlus.LOGGER.error("Missing Cyber Claws 3D mesh resource: {}", MESH_LOCATION);
                return;
            }
            try (InputStreamReader reader = new InputStreamReader(res.get().open(), StandardCharsets.UTF_8)) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                float openingT = root.has("opening_t") ? root.get("opening_t").getAsFloat() : 0.40F;
                JsonObject variants = root.getAsJsonObject("variants");
                rightWide = parseVariant(variants.getAsJsonObject("right"), openingT);
                rightSlim = variants.has("slim_right") ? parseVariant(variants.getAsJsonObject("slim_right"), openingT) : rightWide;
                leftWide = parseVariant(variants.getAsJsonObject("left"), openingT);
                leftSlim = variants.has("slim_left") ? parseVariant(variants.getAsJsonObject("slim_left"), openingT) : leftWide;
            }
        } catch (Exception e) {
            ChromewarePlus.LOGGER.error("Failed to load Cyber Claws 3D mesh", e);
        }
    }

    private static ArmVariant parseVariant(JsonObject obj, float openingT) {
        Map<String, List<Quad>> groups = new HashMap<>();
        for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
            List<Quad> list = new ArrayList<>();
            for (JsonElement qe : entry.getValue().getAsJsonArray()) {
                JsonObject q = qe.getAsJsonObject();
                Material mat = Material.parse(q.get("material").getAsString());
                JsonArray n = q.getAsJsonArray("normal");
                JsonArray verts = q.getAsJsonArray("vertices");
                float[] xs = new float[4], ys = new float[4], zs = new float[4], us = new float[4], vs = new float[4];
                for (int i = 0; i < 4; i++) {
                    JsonArray v = verts.get(i).getAsJsonArray();
                    xs[i] = v.get(0).getAsFloat();
                    ys[i] = v.get(1).getAsFloat();
                    zs[i] = v.get(2).getAsFloat();
                    us[i] = v.get(3).getAsFloat();
                    vs[i] = v.get(4).getAsFloat();
                }
                list.add(new Quad(mat, n.get(0).getAsFloat(), n.get(1).getAsFloat(), n.get(2).getAsFloat(), xs, ys, zs, us, vs));
            }
            groups.put(entry.getKey(), List.copyOf(list));
        }

        List<Quad> upper = groups.getOrDefault("upper", List.of());
        List<Quad> forearm = groups.getOrDefault("forearm", List.of());
        List<Quad> hand = groups.getOrDefault("hand", List.of());
        List<Quad> retracted = groups.getOrDefault("retracted", List.of());
        List<Quad> opening = groups.getOrDefault("opening", List.of());
        List<Quad> deployed = groups.getOrDefault("deployed", List.of());

        float[] bounds = computeHardwareBounds(forearm, hand, deployed);
        return new ArmVariant(upper, forearm, hand, retracted, opening, deployed, openingT, bounds);
    }

    private static float[] computeHardwareBounds(List<Quad> forearm, List<Quad> hand, List<Quad> deployed) {
        float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY, minZ = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY, maxZ = Float.NEGATIVE_INFINITY;
        for (List<Quad> group : List.of(forearm, hand, deployed)) {
            for (Quad q : group) {
                if (q.material != Material.HARDWARE) {
                    continue;
                }
                for (int i = 0; i < 4; i++) {
                    if (q.x[i] < minX) minX = q.x[i];
                    if (q.y[i] < minY) minY = q.y[i];
                    if (q.z[i] < minZ) minZ = q.z[i];
                    if (q.x[i] > maxX) maxX = q.x[i];
                    if (q.y[i] > maxY) maxY = q.y[i];
                    if (q.z[i] > maxZ) maxZ = q.z[i];
                }
            }
        }
        if (minX > maxX) {
            return new float[]{-0.15F, 0.23F, -0.15F, 0.15F, 0.80F, 0.15F};
        }
        return new float[]{minX, minY, minZ, maxX, maxY, maxZ};
    }

    /**
     * Emits quads matching the requested material filter into ONE active {@link VertexConsumer}.
     * Never hold two {@link VertexConsumer}s from {@code MultiBufferSource} simultaneously!
     */
    public static void emitPass(
            List<Quad> quads,
            boolean emitSkin,
            boolean emitSleeve,
            boolean emitHardware,
            PoseStack pose,
            VertexConsumer consumer,
            int packedLight,
            int packedOverlay
    ) {
        if (consumer == null || quads.isEmpty()) {
            return;
        }
        PoseStack.Pose entry = pose.last();
        Matrix4f m = entry.pose();
        for (Quad q : quads) {
            boolean include = switch (q.material) {
                case SKIN -> emitSkin;
                case SLEEVE -> emitSleeve;
                case HARDWARE -> emitHardware;
            };
            if (!include) {
                continue;
            }
            for (int i = 0; i < 4; i++) {
                consumer.addVertex(m, q.x[i], q.y[i], q.z[i])
                        .setColor(255, 255, 255, 255)
                        .setUv(q.u[i], q.v[i])
                        .setOverlay(packedOverlay)
                        .setLight(packedLight)
                        .setNormal(entry, q.nx, q.ny, q.nz);
            }
        }
    }

    /**
     * Smoothly interpolates matched-topology {@code retracted} and {@code deployed} quads
     * (supporting skin, sleeve, and hardware passes independently so twin skin bay doors
     * and claws animate seamlessly without ever holding two {@link VertexConsumer}s at once).
     */
    public static void emitMorphed(
            List<Quad> fromQuads,
            List<Quad> toQuads,
            float t,
            boolean emitSkin,
            boolean emitSleeve,
            boolean emitHardware,
            PoseStack pose,
            VertexConsumer consumer,
            int packedLight,
            int packedOverlay
    ) {
        if (consumer == null) {
            return;
        }
        if (t <= 0.001F || fromQuads.size() != toQuads.size()) {
            emitPass(t >= 0.5F ? toQuads : fromQuads, emitSkin, emitSleeve, emitHardware, pose, consumer, packedLight, packedOverlay);
            return;
        }
        if (t >= 0.999F) {
            emitPass(toQuads, emitSkin, emitSleeve, emitHardware, pose, consumer, packedLight, packedOverlay);
            return;
        }

        // Easing is already computed per-phase in CyberClawsClientRenderer.sampleMorph(...)
        float s = t;
        float inv = 1.0F - s;
        PoseStack.Pose entry = pose.last();
        Matrix4f m = entry.pose();
        int count = fromQuads.size();
        for (int idx = 0; idx < count; idx++) {
            Quad a = fromQuads.get(idx);
            boolean include = switch (a.material) {
                case SKIN -> emitSkin;
                case SLEEVE -> emitSleeve;
                case HARDWARE -> emitHardware;
            };
            if (!include) {
                continue;
            }
            Quad b = toQuads.get(idx);
            float nx = a.nx * inv + b.nx * s;
            float ny = a.ny * inv + b.ny * s;
            float nz = a.nz * inv + b.nz * s;
            float nLen = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (nLen > 1.0E-5F) {
                nx /= nLen;
                ny /= nLen;
                nz /= nLen;
            }
            for (int i = 0; i < 4; i++) {
                float x = a.x[i] * inv + b.x[i] * s;
                float y = a.y[i] * inv + b.y[i] * s;
                float z = a.z[i] * inv + b.z[i] * s;
                consumer.addVertex(m, x, y, z)
                        .setColor(255, 255, 255, 255)
                        .setUv(a.u[i], a.v[i])
                        .setOverlay(packedOverlay)
                        .setLight(packedLight)
                        .setNormal(entry, nx, ny, nz);
            }
        }
    }

    /**
     * 3-stage articulated morph ({@code retracted 0.0 -> opening openingT -> deployed 1.0}):
     * Stage 1 swings the twin center-split skin+sleeve doors wide open on telescoping hydraulic struts
     * while lifting the open-frame carriage; Stage 2 locks the carriage forward and launches the
     * 3 beveled curved claws cleanly out of the deep hollow bay without clipping through the doors.
     */
    public static void emitArticulated(
            ArmVariant variant,
            float t,
            boolean emitSkin,
            boolean emitSleeve,
            boolean emitHardware,
            PoseStack pose,
            VertexConsumer consumer,
            int packedLight,
            int packedOverlay
    ) {
        if (consumer == null || variant == null) {
            return;
        }
        float clamped = Math.max(0.0F, Math.min(1.0F, t));
        List<Quad> ret = variant.retracted();
        List<Quad> opn = variant.opening();
        List<Quad> dep = variant.deployed();
        float mid = variant.openingT();
        if (opn.size() == ret.size() && opn.size() == dep.size() && mid > 0.02F && mid < 0.98F) {
            if (clamped <= mid) {
                emitMorphed(ret, opn, clamped / mid, emitSkin, emitSleeve, emitHardware, pose, consumer, packedLight, packedOverlay);
            } else {
                emitMorphed(opn, dep, (clamped - mid) / (1.0F - mid), emitSkin, emitSleeve, emitHardware, pose, consumer, packedLight, packedOverlay);
            }
        } else {
            emitMorphed(ret, dep, clamped, emitSkin, emitSleeve, emitHardware, pose, consumer, packedLight, packedOverlay);
        }
    }

    public static void emitMorphedHardware(
            List<Quad> fromQuads,
            List<Quad> toQuads,
            float t,
            PoseStack pose,
            VertexConsumer consumer,
            int packedLight,
            int packedOverlay
    ) {
        emitMorphed(fromQuads, toQuads, t, false, false, true, pose, consumer, packedLight, packedOverlay);
    }
}
