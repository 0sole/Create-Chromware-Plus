bl_info = {
    "name": "Create: Chromeware Plus — Full Arsenal Pro IK/FK Studio",
    "author": "Create: Chromeware Plus",
    "version": (3, 0, 0),
    "blender": (3, 6, 0),
    "location": "View3D > Sidebar (N) > Chromeware",
    "description": (
        "Side-by-side 1st-Person & 3rd-Person Blender studio with 2-bone IK + Elbow Pole + FK Auto-Bend + "
        "physical 3D mechanism slider bones (Claw_Slide / Fist_Clench / Mantis_Deploy) and 1-click PlayerAnimationLib JSON import/export."
    ),
    "category": "Animation",
}

import json
import math
import os
import shutil
import tempfile
import zipfile

import bpy
from bpy.app.handlers import persistent
from bpy.props import (
    BoolProperty,
    EnumProperty,
    FloatProperty,
    IntProperty,
    StringProperty,
)
from mathutils import Euler, Matrix, Quaternion, Vector

# =============================================================================
# 1. EXACT MINECRAFT <-> BLENDER COORDINATE MATH
# =============================================================================
# Minecraft PlayerModel space (meters/blocks):
#   +X = Player's Left, +Y = Down, +Z = Back (-Z = Forward)
#   Shoulder origin: (0, 0, 0), Left shoulder: (+5/16, +2/16, 0), Right shoulder: (-5/16, +2/16, 0)
#
# Blender World space (meters, right-handed Z-up, player standing on Z=0):
#   +X = Player's Right (-mc_x)
#   +Y = Forward        (-mc_z)
#   +Z = Up             (-mc_y + FLOOR_OFFSET)
#
# Similarity matrix P = [[-1, 0, 0], [0, 0, -1], [0, -1, 0]]
# det(P) = +1 (pure proper rotation) and P = P^-1 = P^T!

FLOOR_OFFSET = 1.50           # 24px player height -> feet sit on Z = 0
FP_SCALE = 0.9375             # MonowireFirstPerson.PLAYER_SKIN_SCALE
SHOULDER_X = 5.0 / 16.0       # 0.3125m
SHOULDER_Y_DOWN = 2.0 / 16.0  # 0.125m
UPPER_LEN = 6.0 / 16.0        # 0.375m shoulder -> elbow
FOREARM_LEN = 4.0 / 16.0      # 0.250m elbow -> wrist/knuckles
WRIST_LEN = UPPER_LEN + FOREARM_LEN  # 0.625m shoulder -> hand control pivot
STAGE_3P_X = 6.0              # Live 3rd-person preview stage offset (+X well outside 1P camera margin)
MECH_TRAVEL = 0.25            # 25cm physical bone slide travel (0.0m = 0%, 0.25m = 100%)

P_MAT = Matrix((
    (-1.0, 0.0, 0.0),
    (0.0, 0.0, -1.0),
    (0.0, -1.0, 0.0),
))

# Exact in-game Guard poses (Left-arm convention)
GUARD_POSES = {
    "claws": {
        "arm": (-76.0, 18.0, -16.0),
        "cam_rot": (-34.0, -14.0, -22.0),
        "cam_pos": (1.45, -3.15, -4.15),
        "morph": 1.0,
    },
    "gorilla": {
        "arm": (-100.7, 14.0, 10.0),
        "cam_rot": (-92.3, 57.4, -77.7),
        "cam_pos": (6.97, -4.98, -6.84),
        "morph": 1.0,
    },
    "mantis": {
        "arm": (-80.1, 22.8, -18.0),
        "cam_rot": (-28.0, -14.0, -18.0),
        "cam_pos": (2.20, -3.15, -4.35),
        "morph": 1.0,
    },
}

MECH_BONE_PREFIX = {
    "claws": "Claw_Slide",
    "gorilla": "Fist_Clench",
    "mantis": "Mantis_Deploy",
}

MANTIS_LONG_BONES = ("long1", "long2", "long3", "long4", "long5")
MANTIS_LONG_BASE_Y = -2.76


def mech_bone_name(rig_type, side):
    return f"{MECH_BONE_PREFIX.get(rig_type, 'Claw_Slide')}_{side}"


def get_mech_morph(rig, side):
    """Reads 0.0..1.0 morph directly from the physical 3D mechanism slider bone's local Y slide."""
    if not rig or rig.type != 'ARMATURE':
        return 1.0
    rtype = rig.get("cw_rig_type", "claws")
    pb = rig.pose.bones.get(mech_bone_name(rtype, side))
    if pb is not None:
        return max(0.0, min(1.0, float(pb.location.y) / MECH_TRAVEL))
    pb_ik = rig.pose.bones.get(f"IK_Hand_{side}")
    return max(0.0, min(1.0, float(pb_ik.get("morph", 1.0)))) if pb_ik else 1.0


def set_mech_morph(rig, side, value01, insert_key=False, frame=1):
    """Sets 0.0..1.0 morph onto the physical 3D mechanism slider bone (and syncs IK_Hand['morph'])."""
    val = max(0.0, min(1.0, float(value01)))
    rtype = rig.get("cw_rig_type", "claws")
    pb = rig.pose.bones.get(mech_bone_name(rtype, side))
    if pb is not None:
        pb.location = Vector((0.0, val * MECH_TRAVEL, 0.0))
        if insert_key:
            pb.keyframe_insert("location", index=1, frame=frame)
    pb_ik = rig.pose.bones.get(f"IK_Hand_{side}")
    if pb_ik is not None:
        pb_ik["morph"] = val


def mc_point_to_blender_local(vx, vy, vz, mirror_x=False):
    if mirror_x:
        vx = -vx
    return (-vx, -vz, -vy)


def mc_zyx_deg_to_mc_mat(rx_deg, ry_deg, rz_deg):
    rx = math.radians(rx_deg)
    ry = math.radians(ry_deg)
    rz = math.radians(rz_deg)
    return (
        Matrix.Rotation(rz, 3, 'Z')
        @ Matrix.Rotation(ry, 3, 'Y')
        @ Matrix.Rotation(rx, 3, 'X')
    )


def mc_zyx_deg_to_blender_mat(rx_deg, ry_deg, rz_deg):
    return P_MAT @ mc_zyx_deg_to_mc_mat(rx_deg, ry_deg, rz_deg) @ P_MAT


def blender_mat_to_mc_zyx_deg(mat3, prev_deg=None):
    m = P_MAT @ mat3 @ P_MAT
    sy = max(-1.0, min(1.0, -m[2][0]))
    ry1 = math.asin(sy)
    cy = math.cos(ry1)
    if abs(cy) > 1e-5:
        rx1 = math.atan2(m[2][1], m[2][2])
        rz1 = math.atan2(m[1][0], m[0][0])
    else:
        rz1 = math.radians(prev_deg[2]) if prev_deg else 0.0
        rx1 = math.atan2(-m[1][2], m[1][1])

    cand1 = [math.degrees(rx1), math.degrees(ry1), math.degrees(rz1)]
    if prev_deg is None:
        return cand1

    # Evaluate BOTH mathematically identical ZYX branches (normal + across +/-90 deg gimbal boundary)
    # and pick whichever is continuous with prev_deg so 60 FPS exports NEVER flip 180 deg!
    ry2 = (180.0 - cand1[1]) if cand1[1] >= 0.0 else (-180.0 - cand1[1])
    cand2 = [cand1[0] + 180.0, ry2, cand1[2] + 180.0]

    best = None
    best_dist = float("inf")
    for cand in (cand1, cand2):
        unwrapped = list(cand)
        dist = 0.0
        for i in range(3):
            while unwrapped[i] - prev_deg[i] > 180.0:
                unwrapped[i] -= 360.0
            while unwrapped[i] - prev_deg[i] < -180.0:
                unwrapped[i] += 360.0
            d = unwrapped[i] - prev_deg[i]
            dist += d * d
        if dist < best_dist:
            best_dist = dist
            best = unwrapped
    return best


def mc_cam_pos_to_blender_loc(px, py, pz):
    return Vector((-px / 16.0, -pz / 16.0, py / 16.0))


def blender_loc_to_mc_cam_pos(loc):
    return [-loc.x * 16.0, loc.z * 16.0, -loc.y * 16.0]


def bone_world_rot_delta(pose_bone):
    return pose_bone.matrix.to_3x3() @ pose_bone.bone.matrix_local.to_3x3().transposed()


def set_bone_world_rot_delta(pose_bone, rot_delta_3x3):
    r0 = pose_bone.bone.matrix_local.to_3x3()
    basis = r0.transposed() @ rot_delta_3x3 @ r0
    if pose_bone.rotation_mode == 'QUATERNION':
        pose_bone.rotation_quaternion = basis.to_quaternion()
    else:
        pose_bone.rotation_euler = basis.to_euler(pose_bone.rotation_mode)


def keyframe_bone_rot(pose_bone, frame):
    if pose_bone.rotation_mode == 'QUATERNION':
        pose_bone.keyframe_insert("rotation_quaternion", frame=frame)
    else:
        pose_bone.keyframe_insert("rotation_euler", frame=frame)


def set_bone_world_head_delta(pose_bone, world_delta_vec):
    r0 = pose_bone.bone.matrix_local.to_3x3()
    pose_bone.location = r0.transposed() @ world_delta_vec


def r3(v):
    val = round(float(v), 3)
    return 0.0 if abs(val) < 1e-6 else val


def fmt_time_key(t):
    v = round(float(t), 4)
    if abs(v) < 1e-6:
        return "0.0"
    s = f"{v:.4f}".rstrip("0").rstrip(".")
    return s if "." in s else (s + ".0")


# =============================================================================
# 2. PROJECT PATH DISCOVERY & ASSET LOADERS
# =============================================================================

def detect_project_root():
    candidates = []
    if "__file__" in globals() and __file__:
        d = os.path.dirname(os.path.abspath(__file__))
        candidates.extend([
            os.path.abspath(os.path.join(d, "..", "..")),
            os.path.abspath(os.path.join(d, "..")),
            d,
        ])
    if bpy.data.filepath:
        bd = os.path.dirname(os.path.abspath(bpy.data.filepath))
        candidates.extend([
            os.path.abspath(os.path.join(bd, "..", "..")),
            os.path.abspath(os.path.join(bd, "..")),
            bd,
        ])
    candidates.append(os.path.expanduser("~/OneDrive/Desktop/Create Chromware Plus"))

    for c in candidates:
        marker = os.path.join(c, "src", "main", "resources", "assets", "chromeware_plus")
        if os.path.isdir(marker):
            return c
    return candidates[0] if candidates else ""


def get_project_root(context):
    p = context.scene.cw_project_root.strip() if hasattr(context.scene, "cw_project_root") else ""
    if p and os.path.isdir(os.path.join(p, "src", "main", "resources")):
        return p
    return detect_project_root()


def get_chromeware_jar(root):
    p = os.path.join(root, ".inspect", "chromeware-1.5.1.jar")
    return p if os.path.isfile(p) else None


def read_jar_json(jar_path, inner_path):
    if not jar_path or not os.path.isfile(jar_path):
        return None
    try:
        with zipfile.ZipFile(jar_path, "r") as zf:
            with zf.open(inner_path) as f:
                return json.loads(f.read().decode("utf-8"))
    except Exception:
        return None


def extract_jar_image(jar_path, inner_path, name):
    if name in bpy.data.images:
        return bpy.data.images[name]
    if not jar_path or not os.path.isfile(jar_path):
        return None
    try:
        with zipfile.ZipFile(jar_path, "r") as zf:
            raw = zf.read(inner_path)
        tmp = os.path.join(tempfile.gettempdir(), f"cwplus_{name}.png")
        with open(tmp, "wb") as out:
            out.write(raw)
        img = bpy.data.images.load(tmp, check_existing=True)
        img.name = name
        try:
            img.pack()
        except Exception:
            pass
        return img
    except Exception:
        return None


def load_disk_image(path, name):
    if name in bpy.data.images:
        return bpy.data.images[name]
    if not path or not os.path.isfile(path):
        return None
    img = bpy.data.images.load(path, check_existing=True)
    img.name = name
    try:
        img.pack()
    except Exception:
        pass
    return img


def get_or_create_steve_skin():
    name = "CW_Steve_Skin"
    if name in bpy.data.images:
        return bpy.data.images[name]
    img = bpy.data.images.new(name, width=64, height=64, alpha=True)
    pixels = [0.0] * (64 * 64 * 4)

    def hval(x, y):
        n = math.sin(x * 127.1 + y * 311.7) * 43758.5453
        return n - math.floor(n)

    def put_mc_px(mx, my, r, g, b, a=255):
        by = 63 - (my & 63)
        bx = mx & 63
        idx = (by * 64 + bx) * 4
        pixels[idx] = max(0.0, min(1.0, r / 255.0))
        pixels[idx + 1] = max(0.0, min(1.0, g / 255.0))
        pixels[idx + 2] = max(0.0, min(1.0, b / 255.0))
        pixels[idx + 3] = max(0.0, min(1.0, a / 255.0))

    for y in range(64):
        for x in range(64):
            n = (hval(x, y) - 0.5) * 14.0
            put_mc_px(x, y, 198 + n, 146 + n * 0.85, 114 + n * 0.72)

    # Head (0..32, 0..16): hair top/sides/back, clean face at x=8..16, y=8..16
    for y in range(16):
        for x in range(32):
            n = (hval(x, y) - 0.5) * 12.0
            is_top_hair = (y < 8 and 8 <= x < 16)
            is_bangs = (8 <= y < 10 and 8 <= x < 16)
            is_back_hair = (8 <= y < 14 and 24 <= x < 32)
            is_side_hair = (8 <= y < 11 and ((0 <= x < 8) or (16 <= x < 24)))
            if is_top_hair or is_bangs or is_back_hair or is_side_hair:
                put_mc_px(x, y, 64 + n, 44 + n, 32 + n)
            else:
                put_mc_px(x, y, 200 + n, 148 + n * 0.8, 114 + n * 0.7)
    for ex in (9, 14):
        put_mc_px(ex, 12, 240, 240, 245)
    for ex in (10, 13):
        put_mc_px(ex, 12, 65, 55, 130)
    # Nose & mouth
    for nx in (11, 12):
        put_mc_px(nx, 13, 170, 118, 88)
        put_mc_px(nx, 14, 120, 74, 54)

    # Torso (16..40, 16..32)
    for y in range(16, 32):
        for x in range(16, 40):
            n = (hval(x, y) - 0.5) * 14.0
            put_mc_px(x, y, 42 + n * 0.6, 134 + n * 0.7, 148 + n * 0.7)

    # Legs (0..16, 16..32)
    for y in range(16, 32):
        for x in range(16):
            n = (hval(x, y) - 0.5) * 14.0
            put_mc_px(x, y, 52 + n * 0.6, 58 + n * 0.6, 118 + n * 0.7)

    # Right Arm (40..56, 16..32) & Left Arm (32..48, 48..64)
    for (u0, v0) in ((40, 16), (32, 48)):
        for dy in range(16):
            for dx in range(16):
                x, y = u0 + dx, v0 + dy
                n = (hval(x, y) - 0.5) * 16.0
                if dy < 4:
                    if dx < 8:
                        put_mc_px(x, y, 42 + n * 0.6, 134 + n * 0.6, 148 + n * 0.6)
                    else:
                        put_mc_px(x, y, 186 + n, 134 + n * 0.8, 102 + n * 0.7)
                elif dy < 8:
                    cuff = -16.0 if dy == 7 else 0.0
                    put_mc_px(x, y, 42 + n * 0.6 + cuff, 134 + n * 0.7 + cuff, 148 + n * 0.7 + cuff)
                else:
                    edge = -10.0 if (dx in (0, 4, 8, 12) or dy == 15) else 0.0
                    wrist = -12.0 if dy == 8 else 0.0
                    put_mc_px(
                        x, y,
                        204 + n + edge + wrist,
                        150 + n * 0.85 + edge + wrist,
                        116 + n * 0.7 + edge + wrist,
                    )

    img.pixels.foreach_set(pixels)
    img.update()
    try:
        img.pack()
    except Exception:
        pass
    return img


def get_or_create_pixel_material(mat_name, image, metallic=0.0, roughness=0.65, alpha=1.0):
    if mat_name in bpy.data.materials:
        mat = bpy.data.materials[mat_name]
        if image:
            for node in mat.node_tree.nodes:
                if node.type == 'TEX_IMAGE':
                    node.image = image
                    node.interpolation = 'Closest'
        return mat

    mat = bpy.data.materials.new(name=mat_name)
    mat.use_nodes = True
    nt = mat.node_tree
    nt.nodes.clear()

    out = nt.nodes.new("ShaderNodeOutputMaterial")
    out.location = (320, 0)
    bsdf = nt.nodes.new("ShaderNodeBsdfPrincipled")
    bsdf.location = (40, 0)
    bsdf.inputs["Metallic"].default_value = metallic
    bsdf.inputs["Roughness"].default_value = roughness
    if "Specular IOR Level" in bsdf.inputs:
        bsdf.inputs["Specular IOR Level"].default_value = 0.35
    elif "Specular" in bsdf.inputs:
        bsdf.inputs["Specular"].default_value = 0.35

    if image is not None:
        tex = nt.nodes.new("ShaderNodeTexImage")
        tex.location = (-260, 0)
        tex.image = image
        tex.interpolation = 'Closest'
        nt.links.new(tex.outputs["Color"], bsdf.inputs["Base Color"])
        if alpha < 0.99:
            bsdf.inputs["Alpha"].default_value = alpha
        else:
            nt.links.new(tex.outputs["Alpha"], bsdf.inputs["Alpha"])
        # Make this image texture node active so Workbench Solid->Texture displays it too!
        nt.nodes.active = tex
    else:
        bsdf.inputs["Base Color"].default_value = (0.55, 0.58, 0.65, 1.0)
        bsdf.inputs["Alpha"].default_value = alpha

    nt.links.new(bsdf.outputs["BSDF"], out.inputs["Surface"])
    if hasattr(mat, "blend_method"):
        mat.blend_method = 'BLEND' if alpha < 0.99 else 'CLIP'
    return mat


# =============================================================================
# 3. MESH & CUSTOM BONE WIDGET BUILDERS
# =============================================================================

def build_quads_mesh(name, quads, mirror_x=False, mat=None, deployed_quads=None):
    verts, faces, uvs = [], [], []
    for q in quads:
        pts = q["vertices"]
        if len(pts) != 4:
            continue
        base = len(verts)
        order = (0, 3, 2, 1) if mirror_x else (0, 1, 2, 3)
        for idx in order:
            v = pts[idx]
            verts.append(mc_point_to_blender_local(v[0], v[1], v[2], mirror_x=mirror_x))
            uvs.append((v[3], 1.0 - v[4]))
        faces.append((base, base + 1, base + 2, base + 3))

    mesh = bpy.data.meshes.new(name)
    mesh.from_pydata(verts, [], faces)
    uv_layer = mesh.uv_layers.new(name="UVMap")
    for loop_idx, loop in enumerate(mesh.loops):
        uv_layer.data[loop_idx].uv = uvs[loop.vertex_index]
    mesh.update()

    obj = bpy.data.objects.new(name, mesh)
    if mat is not None:
        obj.data.materials.append(mat)

    if deployed_quads and len(deployed_quads) == len(quads):
        obj.shape_key_add(name="Basis", from_mix=False)
        sk = obj.shape_key_add(name="ClawOpen", from_mix=False)
        vi = 0
        for q in deployed_quads:
            pts = q["vertices"]
            if len(pts) != 4:
                continue
            order = (0, 3, 2, 1) if mirror_x else (0, 1, 2, 3)
            for idx in order:
                v = pts[idx]
                sk.data[vi].co = Vector(mc_point_to_blender_local(v[0], v[1], v[2], mirror_x=mirror_x))
                vi += 1
        sk.value = 1.0

    return obj


def build_mc_box_mesh(name, x0, y0, z0, x1, y1, z1, u_base, v_base, bw, bh, bd, mat=None):
    tw, th = 64.0, 64.0

    def uv_rect(px, py, pw, ph):
        return (
            (px / tw, py / th),
            ((px + pw) / tw, py / th),
            ((px + pw) / tw, (py + ph) / th),
            (px / tw, (py + ph) / th),
        )

    face_defs = [
        ([(x1, y0, z0), (x0, y0, z0), (x0, y1, z0), (x1, y1, z0)], uv_rect(u_base + bd, v_base + bd, bw, bh)),
        ([(x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)], uv_rect(u_base + bd + bw + bd, v_base + bd, bw, bh)),
        ([(x0, y0, z0), (x0, y0, z1), (x0, y1, z1), (x0, y1, z0)], uv_rect(u_base, v_base + bd, bd, bh)),
        ([(x1, y0, z1), (x1, y0, z0), (x1, y1, z0), (x1, y1, z1)], uv_rect(u_base + bd + bw, v_base + bd, bd, bh)),
        ([(x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1)], uv_rect(u_base + bd, v_base, bw, bd)),
        ([(x0, y1, z1), (x1, y1, z1), (x1, y1, z0), (x0, y1, z0)], uv_rect(u_base + bd + bw, v_base, bw, bd)),
    ]
    quads = [
        {"vertices": [[pts[i][0], pts[i][1], pts[i][2], uvs[i][0], uvs[i][1]] for i in range(4)]}
        for pts, uvs in face_defs
    ]
    return build_quads_mesh(name, quads, mirror_x=False, mat=mat)


def build_wire_box_widget(name, sx, sy, sz, offset=(0.0, 0.0, 0.0)):
    if name in bpy.data.objects:
        return bpy.data.objects[name]
    hx, hy, hz = sx * 0.5, sy * 0.5, sz * 0.5
    ox, oy, oz = offset
    verts = [
        (ox - hx, oy - hy, oz - hz), (ox + hx, oy - hy, oz - hz),
        (ox + hx, oy + hy, oz - hz), (ox - hx, oy + hy, oz - hz),
        (ox - hx, oy - hy, oz + hz), (ox + hx, oy - hy, oz + hz),
        (ox + hx, oy + hy, oz + hz), (ox - hx, oy + hy, oz + hz),
    ]
    edges = [
        (0, 1), (1, 2), (2, 3), (3, 0),
        (4, 5), (5, 6), (6, 7), (7, 4),
        (0, 4), (1, 5), (2, 6), (3, 7),
    ]
    mesh = bpy.data.meshes.new(name + "_Mesh")
    mesh.from_pydata(verts, edges, [])
    mesh.update()
    return bpy.data.objects.new(name, mesh)


def build_wire_diamond_widget(name, r=0.14):
    if name in bpy.data.objects:
        return bpy.data.objects[name]
    verts = [(r, 0, 0), (-r, 0, 0), (0, r, 0), (0, -r, 0), (0, 0, r), (0, 0, -r)]
    edges = [
        (0, 2), (2, 1), (1, 3), (3, 0),
        (0, 4), (1, 4), (2, 4), (3, 4),
        (0, 5), (1, 5), (2, 5), (3, 5),
    ]
    mesh = bpy.data.meshes.new(name + "_Mesh")
    mesh.from_pydata(verts, edges, [])
    mesh.update()
    return bpy.data.objects.new(name, mesh)


def build_wire_arrow_widget(name, length=0.22, width=0.09):
    """Sleek 3D arrow slider widget pointing along bone +Y (shows exact slide direction!)."""
    if name in bpy.data.objects:
        return bpy.data.objects[name]
    w = width * 0.5
    hw = width * 1.15
    L = length
    verts = [
        (-w, 0.0, 0.0), (w, 0.0, 0.0),
        (w, L * 0.62, 0.0), (hw, L * 0.62, 0.0),
        (0.0, L, 0.0),
        (-hw, L * 0.62, 0.0), (-w, L * 0.62, 0.0),
        # Cross fin in Z so arrow reads clearly from any angle!
        (0.0, 0.0, -w), (0.0, 0.0, w),
        (0.0, L * 0.62, w), (0.0, L * 0.62, hw),
        (0.0, L * 0.62, -hw), (0.0, L * 0.62, -w),
    ]
    edges = [
        (0, 1), (1, 2), (2, 3), (3, 4), (4, 5), (5, 6), (6, 0),
        (7, 8), (8, 9), (9, 10), (10, 4), (4, 11), (11, 12), (12, 7),
    ]
    mesh = bpy.data.meshes.new(name + "_Mesh")
    mesh.from_pydata(verts, edges, [])
    mesh.update()
    return bpy.data.objects.new(name, mesh)


def build_wire_arm_ctrl_widget(name, hand_y=WRIST_LEN, sx=0.29, sy=0.18, sz=0.29, ring_r=0.16, segs=16):
    """Unified shoulder-pivoted arm control cage: collar ring at shoulder (y=0) + rails + hand cage at wrist (y=hand_y)."""
    if name in bpy.data.objects:
        return bpy.data.objects[name]
    verts, edges = [], []
    # 1) Shoulder pivot ring at y = 0.0 (shows exact fixed pivot on teal sleeve!)
    for i in range(segs):
        a = (i / segs) * math.tau
        verts.append((math.cos(a) * ring_r, 0.0, math.sin(a) * ring_r))
        edges.append((i, (i + 1) % segs))
    # 2) Hand/fist wireframe cage centered at y = hand_y (always visible & clickable in 1P!)
    base = len(verts)
    hx, hy, hz = sx * 0.5, sy * 0.5, sz * 0.5
    oy = hand_y + 0.02
    box_pts = [
        (-hx, oy - hy, -hz), (hx, oy - hy, -hz),
        (hx, oy + hy, -hz), (-hx, oy + hy, -hz),
        (-hx, oy - hy, hz), (hx, oy - hy, hz),
        (hx, oy + hy, hz), (-hx, oy + hy, hz),
    ]
    verts.extend(box_pts)
    edges.extend([
        (base + 0, base + 1), (base + 1, base + 2), (base + 2, base + 3), (base + 3, base + 0),
        (base + 4, base + 5), (base + 5, base + 6), (base + 6, base + 7), (base + 7, base + 4),
        (base + 0, base + 4), (base + 1, base + 5), (base + 2, base + 6), (base + 3, base + 7),
    ])
    # 3) Two clean side rails connecting shoulder ring to hand box
    edges.append((0, base + 1))             # +X rail
    edges.append((segs // 2, base + 0))     # -X rail
    mesh = bpy.data.meshes.new(name + "_Mesh")
    mesh.from_pydata(verts, edges, [])
    mesh.update()
    return bpy.data.objects.new(name, mesh)


def build_mc_crosshair_mesh(col_ref, cam_obj):
    """Creates a crisp high-contrast Minecraft '+' HUD crosshair locked to the dead center of MC_FirstPerson_Cam."""
    for old_name in ("MC_Crosshair", "MC_Crosshair_Outline"):
        old = bpy.data.objects.get(old_name)
        if old:
            bpy.data.objects.remove(old, do_unlink=True)

    def make_unlit_mat(mat_name, rgba):
        mat = bpy.data.materials.get(mat_name)
        if mat is None:
            mat = bpy.data.materials.new(mat_name)
        mat.use_nodes = True
        nt = mat.node_tree
        nt.nodes.clear()
        out = nt.nodes.new("ShaderNodeOutputMaterial")
        em = nt.nodes.new("ShaderNodeEmission")
        em.inputs["Color"].default_value = rgba
        em.inputs["Strength"].default_value = 1.0
        nt.links.new(em.outputs["Emission"], out.inputs["Surface"])
        mat.diffuse_color = rgba
        return mat

    def make_plus_obj(obj_name, arm_half, thick_half, z_off, mat):
        # Two crisp overlapping rectangles forming a pixel-sharp '+' in camera XY plane (facing +Z toward camera)
        a, t = arm_half, thick_half
        verts = [
            # Horizontal bar
            (-a, -t, 0.0), (a, -t, 0.0), (a, t, 0.0), (-a, t, 0.0),
            # Vertical bar
            (-t, -a, 0.0), (t, -a, 0.0), (t, a, 0.0), (-t, a, 0.0),
        ]
        faces = [(0, 1, 2, 3), (4, 5, 6, 7)]
        mesh = bpy.data.meshes.new(obj_name + "_Mesh")
        mesh.from_pydata(verts, [], faces)
        mesh.update()
        obj = bpy.data.objects.new(obj_name, mesh)
        obj.data.materials.append(mat)
        obj.parent = cam_obj
        obj.location = Vector((0.0, 0.0, z_off))
        obj.show_in_front = True
        obj.hide_select = True
        obj.hide_render = False
        link_only(obj, col_ref)
        return obj

    mat_white = make_unlit_mat("CW_Mat_CrosshairWhite", (1.0, 1.0, 1.0, 1.0))
    mat_dark = make_unlit_mat("CW_Mat_CrosshairDark", (0.04, 0.04, 0.05, 1.0))
    # At dist=0.45m, 70 deg vertical FOV => screen height = 0.630m.
    # Minecraft vanilla '+' crosshair (~3.0% of screen height = 0.019m span, crisp dark 1px outline behind!)
    outline = make_plus_obj("MC_Crosshair_Outline", arm_half=0.0112, thick_half=0.0022, z_off=-0.452, mat=mat_dark)
    cross = make_plus_obj("MC_Crosshair", arm_half=0.0100, thick_half=0.0013, z_off=-0.450, mat=mat_white)
    return cross, outline


def apply_camera_fov_and_crosshair(scene):
    cam_obj = bpy.data.objects.get("MC_FirstPerson_Cam")
    fov_deg = max(30.0, min(110.0, float(getattr(scene, "cw_camera_fov", 70.0))))
    if cam_obj and cam_obj.data:
        cam_data = cam_obj.data
        cam_data.lens_unit = 'FOV'
        cam_data.sensor_fit = 'VERTICAL'
        cam_data.sensor_height = 24.0
        cam_data.sensor_width = 24.0 * (16.0 / 9.0)
        cam_data.angle = math.radians(fov_deg)
    show_cross = bool(getattr(scene, "cw_show_crosshair", True))
    scale_fac = math.tan(math.radians(fov_deg * 0.5)) / math.tan(math.radians(35.0))
    for cname in ("MC_Crosshair", "MC_Crosshair_Outline"):
        co = bpy.data.objects.get(cname)
        if co:
            co.hide_viewport = not show_cross
            co.hide_render = not show_cross
            co.scale = Vector((scale_fac, scale_fac, 1.0))


def build_wire_ring_widget(name, radius=0.19, segs=20):
    if name in bpy.data.objects:
        return bpy.data.objects[name]
    verts, edges = [], []
    for i in range(segs):
        a = (i / segs) * math.tau
        verts.append((math.cos(a) * radius, 0.0, math.sin(a) * radius))
        edges.append((i, (i + 1) % segs))
    mesh = bpy.data.meshes.new(name + "_Mesh")
    mesh.from_pydata(verts, edges, [])
    mesh.update()
    return bpy.data.objects.new(name, mesh)


# =============================================================================
# 4. MANTIS 21-BONE DEPLOY CACHE & LIVE MECHANISM DRIVER
# =============================================================================

_MANTIS_DEPLOY_CACHE = {}


def load_mantis_deploy_data(root):
    if root in _MANTIS_DEPLOY_CACHE:
        return _MANTIS_DEPLOY_CACHE[root]
    jar = get_chromeware_jar(root)
    data = read_jar_json(jar, "assets/chromeware/player_animations/mantis_blades.json")
    if not data or "animations" not in data:
        return None
    anims = data["animations"]
    deploy = anims.get("mantis_deploy")
    if not deploy:
        return None
    length = float(deploy.get("animation_length", 0.8))
    bones_raw = deploy.get("bones", {})

    # Store Left and Right tracks separately from mantis_left_* and mantis_right_* (NEVER overwrite!)
    tracks = {"L": {}, "R": {}}
    for bname, bdata in bones_raw.items():
        if bname.startswith("mantis_right_"):
            side_key = "R"
            suffix = bname[len("mantis_right_"):]
        elif bname.startswith("mantis_left_"):
            side_key = "L"
            suffix = bname[len("mantis_left_"):]
        else:
            continue
        if suffix == "view":
            continue
        rot_keys, pos_keys = [], []
        for ch, target in (("rotation", rot_keys), ("position", pos_keys)):
            ch_map = bdata.get(ch)
            if isinstance(ch_map, dict):
                for ts, val in ch_map.items():
                    vec = val["vector"] if isinstance(val, dict) and "vector" in val else val
                    if isinstance(vec, list) and len(vec) == 3:
                        target.append((float(ts), [float(vec[0]), float(vec[1]), float(vec[2])]))
                target.sort(key=lambda item: item[0])
        tracks[side_key][suffix] = {"rot": rot_keys, "pos": pos_keys}

    parsed = {"length": length, "tracks": tracks}
    _MANTIS_DEPLOY_CACHE[root] = parsed
    return parsed


def sample_track(keys, t, default):
    if not keys:
        return list(default)
    if len(keys) == 1 or t <= keys[0][0]:
        return list(keys[0][1])
    if t >= keys[-1][0]:
        return list(keys[-1][1])
    for i in range(len(keys) - 1):
        t0, v0 = keys[i]
        t1, v1 = keys[i + 1]
        if t <= t1:
            u = (t - t0) / max(1e-6, t1 - t0)
            return [v0[j] + (v1[j] - v0[j]) * u for j in range(3)]
    return list(keys[-1][1])


def sample_mantis_bone_mc(deploy_data, suffix, morph01, is_left):
    side_key = "L" if is_left else "R"
    if not deploy_data or suffix not in deploy_data["tracks"].get(side_key, {}):
        return [0.0, 0.0, 0.0], [0.0, 0.0, 0.0]
    tr = deploy_data["tracks"][side_key][suffix]
    t = max(0.0, min(1.0, morph01)) * deploy_data["length"]
    pos = sample_track(tr["pos"], t, (0.0, 0.0, 0.0))
    rot = sample_track(tr["rot"], t, (0.0, 0.0, 0.0))
    return pos, rot


def update_rig_morphs(scene):
    """Syncs Claws Shape Keys, Gorilla Open/Fist meshes, and Mantis 21-bone chains on BOTH 1P & 3P from the physical slider bones!"""
    rig = bpy.data.objects.get("Chromeware_Rig")
    if not rig or rig.type != 'ARMATURE':
        return
    rig_type = rig.get("cw_rig_type", "claws")
    root = scene.cw_project_root if hasattr(scene, "cw_project_root") else detect_project_root()

    for side, is_left in (("L", True), ("R", False)):
        morph = get_mech_morph(rig, side)

        for view_tag in ("1P", "3P"):
            if rig_type == "claws":
                claw_obj = bpy.data.objects.get(f"CW_Claws_Blades_{view_tag}_{side}")
                if claw_obj and claw_obj.data.shape_keys and "ClawOpen" in claw_obj.data.shape_keys.key_blocks:
                    sk = claw_obj.data.shape_keys.key_blocks["ClawOpen"]
                    # Driver updates it automatically, but also enforce cleanly for headless scripts
                    if not claw_obj.data.shape_keys.animation_data:
                        sk.value = morph

            elif rig_type == "gorilla":
                open_obj = bpy.data.objects.get(f"CW_Gorilla_Open_{view_tag}_{side}")
                fist_obj = bpy.data.objects.get(f"CW_Gorilla_Fist_{view_tag}_{side}")
                show_fist = morph >= 0.5
                for parent_o, hide in ((open_obj, show_fist), (fist_obj, not show_fist)):
                    if parent_o:
                        parent_o.hide_viewport = hide
                        parent_o.hide_render = hide
                        for ch in parent_o.children:
                            ch.hide_viewport = hide
                            ch.hide_render = hide

        if rig_type == "mantis":
            deploy_data = load_mantis_deploy_data(root)
            for obj in bpy.data.objects:
                if obj.get("cw_mantis_side") != side:
                    continue
                suffix = obj.get("cw_mantis_suffix")
                if not suffix:
                    continue
                base_loc = Vector(obj.get("cw_base_loc", (0.0, 0.0, 0.0)))
                base_rot_mc = obj.get("cw_base_rot_mc", (0.0, 0.0, 0.0))
                pos_px, rot_deg = sample_mantis_bone_mc(deploy_data, suffix, morph, is_left)
                b_delta = Vector((-pos_px[0] / 16.0, -pos_px[2] / 16.0, pos_px[1] / 16.0))
                obj.location = base_loc + b_delta
                rx = math.degrees(base_rot_mc[0]) + rot_deg[0]
                ry = math.degrees(base_rot_mc[1]) + rot_deg[1]
                rz = math.degrees(base_rot_mc[2]) + rot_deg[2]
                obj.rotation_mode = 'QUATERNION'
                obj.rotation_quaternion = mc_zyx_deg_to_blender_mat(rx, ry, rz).to_quaternion()


@persistent
def cw_frame_change_handler(scene, depsgraph=None):
    try:
        update_rig_morphs(scene)
    except Exception:
        pass


# =============================================================================
# 5. PRO IK/FK AUTO-BEND RIG + PHYSICAL MECHANISM BONES + DUAL 1P/3P LAYOUT
# =============================================================================

def clear_collection(col_name):
    col = bpy.data.collections.get(col_name)
    if col is not None:
        for obj in list(col.objects):
            bpy.data.objects.remove(obj, do_unlink=True)
        bpy.data.collections.remove(col)
    col = bpy.data.collections.new(col_name)
    bpy.context.scene.collection.children.link(col)
    return col


def link_only(obj, col):
    for c in list(obj.users_collection):
        c.objects.unlink(obj)
    col.objects.link(obj)


def parent_mesh_to_bone_at_head(obj, rig, bone_name):
    obj.parent = rig
    obj.parent_type = 'BONE'
    obj.parent_bone = bone_name
    bone = rig.data.bones[bone_name]
    r0 = bone.matrix_local.to_3x3().to_4x4()
    obj.matrix_parent_inverse = Matrix.Translation((0.0, -bone.length, 0.0)) @ r0.inverted()


def set_pose_bone_color(pb, palette):
    """Sets bone color across Blender 3.6 (bone_groups) AND Blender 4.0+/5.0 (pb.color.palette)."""
    try:
        if hasattr(pb, "color"):
            pb.color.palette = palette
            return
    except Exception:
        pass
    try:
        rig = pb.id_data
        bg_name = f"CW_{palette}"
        bg = rig.pose.bone_groups.get(bg_name)
        if bg is None:
            bg = rig.pose.bone_groups.new(name=bg_name)
            bg.color_set = palette
        pb.bone_group = bg
    except Exception:
        pass


def wire_claw_shape_key_driver(blades_obj, rig, slider_bone_name):
    """Wires a 100% security-safe native C Blender Driver (AVERAGE + polynomial 4.0*y) — NEVER blocked by Auto-Run Python!"""
    if not blades_obj.data.shape_keys or "ClawOpen" not in blades_obj.data.shape_keys.key_blocks:
        return
    sk = blades_obj.data.shape_keys.key_blocks["ClawOpen"]
    sk.slider_min = 0.0
    sk.slider_max = 1.0
    fc = sk.driver_add("value")
    drv = fc.driver
    drv.type = 'AVERAGE'
    var = drv.variables.new()
    var.name = "y"
    var.type = 'TRANSFORMS'
    tgt = var.targets[0]
    tgt.id = rig
    tgt.bone_target = slider_bone_name
    tgt.transform_type = 'LOC_Y'
    tgt.transform_space = 'LOCAL_SPACE'
    mod = fc.modifiers.new('GENERATOR')
    mod.mode = 'POLYNOMIAL'
    mod.poly_order = 1
    mod.coefficients[0] = 0.0
    mod.coefficients[1] = 1.0 / MECH_TRAVEL


def wire_gorilla_visibility_driver(obj, rig, slider_bone_name, hide_when_clenched):
    """100% native C Driver (AVERAGE + GENERATOR) toggling Gorilla Open/Fist even without Auto-Run Python!"""
    for prop in ("hide_viewport", "hide_render"):
        fc = obj.driver_add(prop)
        drv = fc.driver
        drv.type = 'AVERAGE'
        var = drv.variables.new()
        var.name = "y"
        var.type = 'TRANSFORMS'
        tgt = var.targets[0]
        tgt.id = rig
        tgt.bone_target = slider_bone_name
        tgt.transform_type = 'LOC_Y'
        tgt.transform_space = 'LOCAL_SPACE'
        mod = fc.modifiers.new('GENERATOR')
        mod.mode = 'POLYNOMIAL'
        mod.poly_order = 1
        # At y=0 (Open): Open.hide=-0.49 (False/visible), Fist.hide=+1.51 (True/hidden)
        # At y=0.25 (Fist): Open.hide=+1.51 (True/hidden), Fist.hide=-0.49 (False/visible)
        if hide_when_clenched:
            mod.coefficients[0] = -0.49
            mod.coefficients[1] = 2.0 / MECH_TRAVEL
        else:
            mod.coefficients[0] = 1.51
            mod.coefficients[1] = -2.0 / MECH_TRAVEL


def attach_implant_meshes(rig, rig_type, root, jar_path, mat_skin, col_1p, col_3p):
    targets = [
        ("1P", "L", True, "FP_Arm_L", col_1p),
        ("1P", "R", False, "FP_Arm_R", col_1p),
        ("3P", "L", True, "Arm_3P_L", col_3p),
        ("3P", "R", False, "Arm_3P_R", col_3p),
    ]

    if rig_type == "claws":
        claws_mesh_path = os.path.join(
            root, "src", "main", "resources", "assets", "chromeware_plus",
            "models", "cyberware", "cyber_claws_mesh.json"
        )
        claws_tex_path = os.path.join(
            root, "src", "main", "resources", "assets", "chromeware_plus",
            "textures", "entity", "cyber_claws.png"
        )
        claws_img = load_disk_image(claws_tex_path, "CW_Tex_Claws")
        mat_claws = get_or_create_pixel_material("CW_Mat_Claws", claws_img, metallic=0.65, roughness=0.32)

        mesh_json = None
        if os.path.isfile(claws_mesh_path):
            with open(claws_mesh_path, "r", encoding="utf-8") as f:
                mesh_json = json.load(f)

        for vtag, side, is_left, bname, col in targets:
            u0, v0 = (32, 48) if is_left else (40, 16)
            arm_skin = build_mc_box_mesh(
                f"CW_SkinArm_{vtag}_{side}", -2/16, -2/16, -2/16, 2/16, 10/16, 2/16, u0, v0, 4, 12, 4, mat_skin
            )
            arm_skin.hide_select = True
            link_only(arm_skin, col)
            parent_mesh_to_bone_at_head(arm_skin, rig, bname)

            if mesh_json and "variants" in mesh_json:
                var = mesh_json["variants"]["right"]
                static_q = list(var.get("forearm", [])) + list(var.get("hand", []))
                if static_q:
                    hw_obj = build_quads_mesh(f"CW_Claws_Static_{vtag}_{side}", static_q, mirror_x=is_left, mat=mat_claws)
                    hw_obj.hide_select = True
                    link_only(hw_obj, col)
                    parent_mesh_to_bone_at_head(hw_obj, rig, bname)
                ret_q = var.get("retracted", [])
                dep_q = var.get("deployed", [])
                if ret_q:
                    blades = build_quads_mesh(
                        f"CW_Claws_Blades_{vtag}_{side}", ret_q, mirror_x=is_left, mat=mat_claws, deployed_quads=dep_q
                    )
                    blades.hide_select = True
                    link_only(blades, col)
                    parent_mesh_to_bone_at_head(blades, rig, bname)
                    wire_claw_shape_key_driver(blades, rig, mech_bone_name("claws", side))

    elif rig_type == "gorilla":
        g_open_json = read_jar_json(jar_path, "assets/chromeware/models/cyberware/gorilla_arms_mesh.json")
        g_fist_json = read_jar_json(jar_path, "assets/chromeware/models/cyberware/gorilla_arms_fist_mesh.json")
        img_open = extract_jar_image(jar_path, "assets/chromeware/textures/entity/gorilla_arms.png", "CW_Tex_GorillaOpen")
        img_fist = extract_jar_image(jar_path, "assets/chromeware/textures/entity/gorilla_arms_fist.png", "CW_Tex_GorillaFist")
        mat_g_open = get_or_create_pixel_material("CW_Mat_GorillaOpen", img_open, metallic=0.60, roughness=0.38)
        mat_g_fist = get_or_create_pixel_material("CW_Mat_GorillaFist", img_fist, metallic=0.65, roughness=0.35)

        for vtag, side, is_left, bname, col in targets:
            vkey = "left" if is_left else "right"
            if g_open_json and g_fist_json:
                for tag, gjson, hmat in (("Open", g_open_json, mat_g_open), ("Fist", g_fist_json, mat_g_fist)):
                    var = gjson["variants"][vkey]
                    all_q = list(var.get("upper", [])) + list(var.get("forearm", [])) + list(var.get("hand", []))
                    skin_q = [q for q in all_q if q.get("material") == "skin"]
                    hw_q = [q for q in all_q if q.get("material") == "hardware"]
                    parent_empty = bpy.data.objects.new(f"CW_Gorilla_{tag}_{vtag}_{side}", None)
                    parent_empty.empty_display_size = 0.01
                    parent_empty.hide_select = True
                    link_only(parent_empty, col)
                    parent_mesh_to_bone_at_head(parent_empty, rig, bname)
                    hide_on_fist = (tag == "Open")
                    g_slider = mech_bone_name("gorilla", side)
                    wire_gorilla_visibility_driver(parent_empty, rig, g_slider, hide_on_fist)
                    if skin_q:
                        s_obj = build_quads_mesh(f"CW_Gorilla_{tag}_Skin_{vtag}_{side}", skin_q, mirror_x=is_left, mat=mat_skin)
                        s_obj.parent = parent_empty
                        s_obj.hide_select = True
                        link_only(s_obj, col)
                        wire_gorilla_visibility_driver(s_obj, rig, g_slider, hide_on_fist)
                    if hw_q:
                        h_obj = build_quads_mesh(f"CW_Gorilla_{tag}_Hw_{vtag}_{side}", hw_q, mirror_x=is_left, mat=hmat)
                        h_obj.parent = parent_empty
                        h_obj.hide_select = True
                        link_only(h_obj, col)
                        wire_gorilla_visibility_driver(h_obj, rig, g_slider, hide_on_fist)
            else:
                u0, v0 = (32, 48) if is_left else (40, 16)
                fb = build_mc_box_mesh(
                    f"CW_Gorilla_FB_{vtag}_{side}", -2.3/16, -2/16, -2.3/16, 2.3/16, 10/16, 2.3/16, u0, v0, 4, 12, 4, mat_skin
                )
                fb.hide_select = True
                link_only(fb, col)
                parent_mesh_to_bone_at_head(fb, rig, bname)

    elif rig_type == "mantis":
        img_mantis = extract_jar_image(
            jar_path, "assets/chromeware/textures/entity/mantis_blades_bio.png", "CW_Tex_MantisBio"
        )
        mat_mantis = get_or_create_pixel_material("CW_Mat_Mantis", img_mantis, metallic=0.72, roughness=0.28)

        for vtag, side, is_left, bname, col in targets:
            u0, v0 = (32, 48) if is_left else (40, 16)
            prefix = "mantis_left_" if is_left else "mantis_right_"
            upper = build_mc_box_mesh(
                f"CW_Mantis_Upper_{vtag}_{side}", -2/16, -2/16, -2/16, 2/16, 4/16, 2/16, u0, v0, 4, 6, 4, mat_skin
            )
            upper.hide_select = True
            link_only(upper, col)
            parent_mesh_to_bone_at_head(upper, rig, bname)

            bio_json = read_jar_json(jar_path, f"assets/chromeware/models/cyberware/{prefix}bio.json")
            skin_json = read_jar_json(jar_path, f"assets/chromeware/models/cyberware/{prefix}skin.json")

            if bio_json and "bones" in bio_json:
                skin_by_name = {}
                if skin_json and "bones" in skin_json:
                    for sb in skin_json["bones"]:
                        skin_by_name[sb["name"]] = sb.get("quads", [])

                holders = {}
                for b in bio_json["bones"]:
                    bn = b["name"]
                    suffix = bn[len(prefix):] if bn.startswith(prefix) else bn
                    holder = bpy.data.objects.new(f"CW_MantisBone_{vtag}_{side}_{suffix}", None)
                    holder.empty_display_size = 0.01
                    holder.hide_select = True
                    piv = b.get("pivot", [0.0, 0.0, 0.0])
                    rot = b.get("rotation", [0.0, 0.0, 0.0])
                    b_loc = Vector(mc_point_to_blender_local(piv[0], piv[1], piv[2], mirror_x=False))
                    holder.location = b_loc
                    holder["cw_mantis_side"] = side
                    holder["cw_mantis_suffix"] = suffix
                    holder["cw_base_loc"] = tuple(b_loc)
                    holder["cw_base_rot_mc"] = tuple(rot)
                    link_only(holder, col)
                    holders[bn] = holder

                for b in bio_json["bones"]:
                    bn = b["name"]
                    holder = holders[bn]
                    pname = b.get("parent")
                    if pname and pname in holders:
                        holder.parent = holders[pname]
                    else:
                        parent_mesh_to_bone_at_head(holder, rig, bname)

                    bio_q = b.get("quads", [])
                    if bio_q:
                        bo = build_quads_mesh(f"CW_MantisBio_{vtag}_{side}_{bn}", bio_q, mirror_x=False, mat=mat_mantis)
                        bo.parent = holder
                        bo.hide_select = True
                        link_only(bo, col)

                    sq = skin_by_name.get(bn, [])
                    if sq:
                        so = build_quads_mesh(f"CW_MantisSkin_{vtag}_{side}_{bn}", sq, mirror_x=False, mat=mat_skin)
                        so.parent = holder
                        so.hide_select = True
                        link_only(so, col)
            else:
                fb = build_mc_box_mesh(
                    f"CW_Mantis_FB_{vtag}_{side}", -2/16, -2/16, -2/16, 2/16, 10/16, 2/16, u0, v0, 4, 12, 4, mat_skin
                )
                fb.hide_select = True
                link_only(fb, col)
                parent_mesh_to_bone_at_head(fb, rig, bname)


def apply_pose_from_mc(rig, is_left, arm_deg, cam_rot_deg, cam_pos_px, morph01, insert_key=False, frame=1):
    side = "L" if is_left else "R"
    r_arm = mc_zyx_deg_to_blender_mat(*arm_deg)
    r_cam = mc_zyx_deg_to_blender_mat(*cam_rot_deg)
    r_fp = r_arm @ r_cam

    # IK_Hand now pivots directly at the SHOULDER (s_pos) so rotating tilts the hand while keeping shoulder fixed!
    shoulder_delta = mc_cam_pos_to_blender_loc(*cam_pos_px)

    pb_ik = rig.pose.bones[f"IK_Hand_{side}"]
    pb_ik.rotation_mode = 'QUATERNION'
    set_bone_world_head_delta(pb_ik, shoulder_delta)
    set_bone_world_rot_delta(pb_ik, r_fp)

    set_mech_morph(rig, side, morph01, insert_key=insert_key, frame=frame)

    pb_fk_u = rig.pose.bones[f"FK_Upper_{side}"]
    pb_fk_f = rig.pose.bones[f"FK_Forearm_{side}"]
    pb_fk_h = rig.pose.bones[f"FK_Hand_{side}"]
    pb_3p = rig.pose.bones[f"Arm_3P_{side}"]
    for pb_q in (pb_fk_u, pb_fk_f, pb_fk_h, pb_3p):
        pb_q.rotation_mode = 'QUATERNION'
    set_bone_world_head_delta(pb_fk_u, shoulder_delta)
    set_bone_world_rot_delta(pb_fk_u, r_arm)
    pb_fk_f.rotation_quaternion = Quaternion((1.0, 0.0, 0.0, 0.0))
    pb_fk_h.rotation_quaternion = Quaternion((1.0, 0.0, 0.0, 0.0))
    set_bone_world_rot_delta(pb_3p, r_arm)

    if insert_key:
        pb_ik.keyframe_insert("location", frame=frame)
        keyframe_bone_rot(pb_ik, frame)
        pb_fk_u.keyframe_insert("location", frame=frame)
        keyframe_bone_rot(pb_fk_u, frame)
        keyframe_bone_rot(pb_fk_f, frame)
        keyframe_bone_rot(pb_fk_h, frame)
        keyframe_bone_rot(pb_3p, frame)


def apply_guard_pose(rig, rig_type, insert_key=False, frame=1):
    gp = GUARD_POSES.get(rig_type, GUARD_POSES["claws"])
    ax, ay, az = gp["arm"]
    cx, cy, cz = gp["cam_rot"]
    px, py, pz = gp["cam_pos"]
    m = gp["morph"]
    apply_pose_from_mc(rig, True, (ax, ay, az), (cx, cy, cz), (px, py, pz), m, insert_key=insert_key, frame=frame)
    apply_pose_from_mc(rig, False, (ax, -ay, -az), (cx, -cy, -cz), (-px, py, pz), m, insert_key=insert_key, frame=frame)


def apply_rig_mode_constraints(scene):
    rig = bpy.data.objects.get("Chromeware_Rig")
    if not rig or rig.type != 'ARMATURE':
        return
    ik_w = float(scene.cw_ik_fk)
    auto_bend = float(scene.cw_auto_bend)
    use_ik_3p = bool(scene.cw_3p_follows_ik)
    rtype = rig.get("cw_rig_type", "claws")

    for side in ("L", "R"):
        pb_fk_f = rig.pose.bones.get(f"FK_Forearm_{side}")
        if pb_fk_f and "CW_AutoBend" in pb_fk_f.constraints:
            pb_fk_f.constraints["CW_AutoBend"].influence = auto_bend
        pb_fk_h = rig.pose.bones.get(f"FK_Hand_{side}")
        if pb_fk_h and "CW_AutoBend" in pb_fk_h.constraints:
            pb_fk_h.constraints["CW_AutoBend"].influence = auto_bend * 0.45

        pb_w = rig.pose.bones.get(f"Wrist_Out_{side}")
        if pb_w and "CW_IK_Blend" in pb_w.constraints:
            pb_w.constraints["CW_IK_Blend"].influence = ik_w

        pb_3p = rig.pose.bones.get(f"Arm_3P_{side}")
        if pb_3p:
            if "CW_3P_FK" in pb_3p.constraints:
                pb_3p.constraints["CW_3P_FK"].influence = 1.0 - ik_w
            if "CW_3P_IK" in pb_3p.constraints:
                pb_3p.constraints["CW_3P_IK"].influence = ik_w if use_ik_3p else 0.0

        in_ik = ik_w >= 0.5
        m_name = mech_bone_name(rtype, side)
        for bname, show in (
            (f"IK_Hand_{side}", in_ik),
            (f"Pole_Elbow_{side}", False),
            (f"IK_Upper_{side}", False),
            (f"IK_Forearm_{side}", False),
            (f"Arm_3P_{side}", in_ik and not use_ik_3p),
            (f"FK_Upper_{side}", not in_ik),
            (f"FK_Forearm_{side}", not in_ik),
            (f"FK_Hand_{side}", not in_ik),
            (m_name, True),
        ):
            if bname in rig.data.bones:
                rig.data.bones[bname].hide = not show


def _activate_chromeware_npanel(area):
    """Best-effort selection of the 'Chromeware' sidebar tab in Blender 3.6+."""
    for reg in area.regions:
        if reg.type == 'UI':
            try:
                if hasattr(reg, "active_panel_category"):
                    reg.active_panel_category = "Chromeware"
            except Exception:
                pass


def configure_all_workspaces(context, cam_1p):
    """
    Configures EVERY Blender workspace (especially Animation & Layout) into a full studio:
      - Top-Left 3D View  : Exact 1st-Person Minecraft Camera (70 deg FOV, MATERIAL textures, visible bones, Chromeware N-Panel)
      - Top-Right 3D View : Live 3rd-Person Full Steve Character (X = +4.0m, MATERIAL textures, visible bones)
      - Animation Bottom  : Dope Sheet (left) + Graph Editor (right) for live Bezier curve polishing!
      - Global keyframe defaults set to BEZIER + AUTO_CLAMPED for buttery-smooth animation!
    """
    try:
        context.preferences.edit.keyframe_new_interpolation_type = 'BEZIER'
        context.preferences.edit.keyframe_new_handle_type = 'AUTO_CLAMPED'
    except Exception:
        pass

    # Local 3D gizmo axes + individual bone pivots -> smooth 360-deg rotation in EVERY direction!
    try:
        if context.scene and context.scene.transform_orientation_slots:
            context.scene.transform_orientation_slots[0].type = 'LOCAL'
        if context.scene and context.scene.tool_settings:
            context.scene.tool_settings.transform_pivot_point = 'INDIVIDUAL_ORIGINS'
    except Exception:
        pass

    screens = set()
    for ws in bpy.data.workspaces:
        for sc in ws.screens:
            screens.add(sc)
    cur_sc = getattr(context, "screen", None)
    if cur_sc:
        screens.add(cur_sc)

    win = getattr(context, "window", None)
    if win is None and bpy.context.window_manager and bpy.context.window_manager.windows:
        win = bpy.context.window_manager.windows[0]

    anim_ws = bpy.data.workspaces.get("Animation")
    if win and anim_ws and win.workspace != anim_ws:
        try:
            win.workspace = anim_ws
        except Exception:
            pass

    for screen in screens:
        v3d_areas = [a for a in screen.areas if a.type == 'VIEW_3D']
        if not v3d_areas:
            continue

        # Split single VIEW_3D on the active screen so Layout also has 1P | 3P
        if win and screen == win.screen and len(v3d_areas) == 1:
            main_area = v3d_areas[0]
            win_reg = next((r for r in main_area.regions if r.type == 'WINDOW'), None)
            if win_reg:
                try:
                    with context.temp_override(window=win, screen=screen, area=main_area, region=win_reg):
                        bpy.ops.screen.area_split(direction='VERTICAL', factor=0.52)
                except Exception:
                    pass
            v3d_areas = [a for a in screen.areas if a.type == 'VIEW_3D']

        v3d_areas.sort(key=lambda a: a.x)
        left_area = v3d_areas[0]
        right_area = v3d_areas[-1] if len(v3d_areas) >= 2 else None

        # LEFT Viewport -> 1st-Person Camera + RGB 3D Rotate/Move Gizmo () + Visible Bones + Material Textures!
        for space in left_area.spaces:
            if space.type == 'VIEW_3D':
                space.shading.type = 'MATERIAL'
                space.shading.color_type = 'TEXTURE'
                if cam_1p is not None:
                    space.camera = cam_1p
                space.region_3d.view_perspective = 'CAMERA'
                # Clean ~78% viewport framing with just enough bottom strip for the shoulder pivot & RGB Rotate Circles ()!
                space.region_3d.view_camera_zoom = 16.0
                space.region_3d.view_camera_offset = (0.0, -0.07)
                space.lock_camera = False
                space.overlay.show_overlays = True
                space.overlay.show_bones = True
                space.overlay.show_floor = False
                space.overlay.show_axis_x = False
                space.overlay.show_axis_y = False
                space.show_gizmo = True
                space.show_gizmo_context = True
                space.show_gizmo_object_translate = True
                space.show_gizmo_object_rotate = True
                space.show_gizmo_object_scale = False
                space.show_region_ui = True
                space.show_region_tool_header = True
        _activate_chromeware_npanel(left_area)

        # RIGHT Viewport -> Live 3rd-Person Character + RGB 3D Rotate/Move Gizmo () + Textures + Rig!
        if right_area and right_area != left_area:
            for space in right_area.spaces:
                if space.type == 'VIEW_3D':
                    space.shading.type = 'MATERIAL'
                    space.shading.color_type = 'TEXTURE'
                    space.region_3d.view_perspective = 'PERSP'
                    space.region_3d.view_location = Vector((STAGE_3P_X, 0.0, 1.18))
                    space.region_3d.view_distance = 2.75
                    space.region_3d.view_rotation = Euler(
                        (math.radians(78.0), 0.0, math.radians(-145.0)), 'XYZ'
                    ).to_quaternion()
                    space.overlay.show_overlays = True
                    space.overlay.show_bones = True
                    space.overlay.show_floor = True
                    space.show_gizmo = True
                    space.show_gizmo_context = True
                    space.show_gizmo_object_translate = True
                    space.show_gizmo_object_rotate = True
                    space.show_gizmo_object_scale = False
                    space.show_region_ui = False

        # In Animation screen: split Dope Sheet into Dope Sheet (left) + Graph Editor (right)!
        is_anim_screen = anim_ws is not None and any(s == screen for s in anim_ws.screens)
        dope_areas = [a for a in screen.areas if a.type == 'DOPESHEET_EDITOR']
        graph_areas = [a for a in screen.areas if a.type == 'GRAPH_EDITOR']
        for da in dope_areas:
            for sp in da.spaces:
                if sp.type == 'DOPESHEET_EDITOR':
                    sp.dopesheet.show_only_selected = False
                    sp.show_sliders = True
        if is_anim_screen and win and screen == win.screen and dope_areas and not graph_areas:
            da = dope_areas[0]
            dreg = next((r for r in da.regions if r.type == 'WINDOW'), None)
            if dreg:
                before = set(screen.areas)
                try:
                    with context.temp_override(window=win, screen=screen, area=da, region=dreg):
                        bpy.ops.screen.area_split(direction='VERTICAL', factor=0.52)
                    after = [a for a in screen.areas if a not in before]
                    if after:
                        after[0].type = 'GRAPH_EDITOR'
                        for sp in after[0].spaces:
                            if sp.type == 'GRAPH_EDITOR':
                                sp.dopesheet.show_only_selected = True
                except Exception:
                    pass


def schedule_gui_workspace_setup():
    """2-stage startup timer so Blender GUI finishes switching into Animation tab, then splits Dope Sheet + Graph Editor!"""
    if bpy.app.background:
        return
    state = {"step": 0}

    def _tick():
        try:
            cam = bpy.data.objects.get("MC_FirstPerson_Cam")
            rig = bpy.data.objects.get("Chromeware_Rig")
            if not cam or not rig:
                return None
            _register_keymaps()
            configure_all_workspaces(bpy.context, cam)
            update_rig_morphs(bpy.context.scene)
            if state["step"] == 0:
                state["step"] = 1
                return 0.25  # Run stage 2 right after win.workspace = Animation takes effect!
            # Stage 2: ensure rig is active in POSE mode with IK_Hand_L ready to grab
            if bpy.context.active_object != rig:
                bpy.context.view_layer.objects.active = rig
                rig.select_set(True)
            if rig.mode != 'POSE':
                try:
                    bpy.ops.object.mode_set(mode='POSE')
                except Exception:
                    pass
        except Exception:
            pass
        return None

    try:
        bpy.app.timers.register(_tick, first_interval=0.15)
    except Exception:
        pass


def build_chromeware_scene(context, rig_type):
    scene = context.scene
    root = get_project_root(context)
    jar_path = get_chromeware_jar(root)

    if bpy.context.active_object and bpy.context.active_object.mode != 'OBJECT':
        bpy.ops.object.mode_set(mode='OBJECT')

    # Clean default Cube/Light/Camera on fresh scenes
    for def_name in ("Cube", "Light", "Camera"):
        o = bpy.data.objects.get(def_name)
        if o:
            bpy.data.objects.remove(o, do_unlink=True)

    col_1p = clear_collection("Chromeware_1P_Stage")
    col_3p = clear_collection("Chromeware_3P_Stage")
    col_ref = clear_collection("Chromeware_Reference")
    col_widgets = clear_collection("Chromeware_Widgets")
    col_widgets.hide_viewport = True
    col_widgets.hide_render = True

    scene.render.fps = 60
    scene.render.fps_base = 1.0
    scene.frame_start = 1
    scene.frame_end = 121
    scene.frame_current = 1
    scene.render.resolution_x = 1280
    scene.render.resolution_y = 720
    scene.render.engine = 'BLENDER_EEVEE'

    # Nice dark studio world background (pleasant contrast for metallic blades & claws)
    if scene.world is None:
        scene.world = bpy.data.worlds.new("Chromeware_World")
    scene.world.use_nodes = True
    bg_node = scene.world.node_tree.nodes.get("Background")
    if bg_node:
        bg_node.inputs[0].default_value = (0.09, 0.10, 0.13, 1.0)
        bg_node.inputs[1].default_value = 0.85

    # --- Materials ---
    skin_img = get_or_create_steve_skin()
    mat_skin = get_or_create_pixel_material("CW_Mat_Skin", skin_img, metallic=0.0, roughness=0.80)

    # --- 1. Full Solid 3rd-Person Steve Character at STAGE_3P_X (+4.0m) ---
    head = build_mc_box_mesh("Player_3P_Head", -4/16, -8/16, -4/16, 4/16, 0.0, 4/16, 0, 0, 8, 8, 8, mat_skin)
    torso = build_mc_box_mesh("Player_3P_Torso", -4/16, 0.0, -2/16, 4/16, 12/16, 2/16, 16, 16, 8, 12, 4, mat_skin)
    leg_l = build_mc_box_mesh("Player_3P_Leg_L", 0.0, 12/16, -2/16, 4/16, 24/16, 2/16, 0, 16, 4, 12, 4, mat_skin)
    leg_r = build_mc_box_mesh("Player_3P_Leg_R", -4/16, 12/16, -2/16, 0.0, 24/16, 2/16, 0, 16, 4, 12, 4, mat_skin)
    for part in (head, torso, leg_l, leg_r):
        part.location = Vector((STAGE_3P_X, 0.0, FLOOR_OFFSET))
        part.hide_select = True
        link_only(part, col_3p)

    # --- 2. Exact Minecraft 1st-Person Camera (70 deg Vertical Hand FOV, exact 16:9 aspect!) ---
    cam_data = bpy.data.cameras.new("MC_FirstPerson_Cam")
    cam_data.lens_unit = 'FOV'
    cam_data.sensor_fit = 'VERTICAL'
    cam_data.sensor_height = 24.0
    cam_data.sensor_width = 24.0 * (16.0 / 9.0)
    cam_data.angle = math.radians(float(getattr(scene, "cw_camera_fov", 70.0)))
    cam_data.clip_start = 0.02
    cam_data.clip_end = 100.0
    cam_data.passepartout_alpha = 0.78
    cam_obj = bpy.data.objects.new("MC_FirstPerson_Cam", cam_data)
    cam_obj.location = Vector((0.0, -0.240 / FP_SCALE, FLOOR_OFFSET + 0.250 / FP_SCALE))
    cam_obj.rotation_euler = Euler((math.radians(90.0), 0.0, 0.0), 'XYZ')
    cam_obj.lock_location = (True, True, True)
    cam_obj.lock_rotation = (True, True, True)
    link_only(cam_obj, col_1p)
    scene.camera = cam_obj

    # Dedicated 3rd-Person Hero Camera (for 1-click renders & visual verification!)
    cam3_data = bpy.data.cameras.new("MC_ThirdPerson_Cam")
    cam3_data.lens = 45.0
    cam3_obj = bpy.data.objects.new("MC_ThirdPerson_Cam", cam3_data)
    cam3_obj.location = Vector((STAGE_3P_X - 1.45, 2.05, 1.72))
    aim_dir = Vector((STAGE_3P_X, 0.15, 1.25)) - cam3_obj.location
    cam3_obj.rotation_euler = aim_dir.to_track_quat('-Z', 'Y').to_euler()
    cam3_obj.hide_select = True
    link_only(cam3_obj, col_3p)

    # Crisp White + Outlined Minecraft '+' Crosshair HUD reference locked to 1P camera center!
    build_mc_crosshair_mesh(col_ref, cam_obj)
    apply_camera_fov_and_crosshair(scene)

    # Studio Lighting covering BOTH 1P and 3P stages cleanly
    for lname, ltype, energy, loc, rot in (
        ("Key_Sun", 'SUN', 3.0, (2.0, -2.0, 4.0), (math.radians(48), math.radians(16), math.radians(-30))),
        ("Fill_1P", 'POINT', 40.0, (-1.2, 1.0, 2.2), (0, 0, 0)),
        ("Rim_1P", 'POINT', 30.0, (1.2, 1.4, 2.0), (0, 0, 0)),
        ("Fill_3P", 'POINT', 50.0, (STAGE_3P_X - 1.5, 1.8, 2.4), (0, 0, 0)),
        ("Rim_3P", 'POINT', 35.0, (STAGE_3P_X + 1.6, 1.2, 2.2), (0, 0, 0)),
    ):
        ld = bpy.data.lights.new(lname, type=ltype)
        ld.energy = energy
        lo = bpy.data.objects.new(lname, ld)
        lo.location = Vector(loc)
        lo.rotation_euler = Euler(rot, 'XYZ')
        lo.hide_select = True
        link_only(lo, col_ref)

    # --- 3. Build PRO IK/FK Auto-Bend + Physical Mechanism Armature ---
    arm_data = bpy.data.armatures.new("Chromeware_Rig_Data")
    arm_data.display_type = 'STICK'
    rig = bpy.data.objects.new("Chromeware_Rig", arm_data)
    rig["cw_rig_type"] = rig_type
    rig.show_in_front = True
    link_only(rig, col_1p)

    bpy.context.view_layer.objects.active = rig
    rig.select_set(True)
    bpy.ops.object.mode_set(mode='EDIT')

    eb = arm_data.edit_bones
    for side, sx, is_left in (("L", -SHOULDER_X, True), ("R", SHOULDER_X, False)):
        s_pos = Vector((sx, 0.0, FLOOR_OFFSET - SHOULDER_Y_DOWN))
        e_pos = s_pos + Vector((0.0, 0.0, -UPPER_LEN))
        w_pos = s_pos + Vector((0.0, 0.0, -WRIST_LEN))
        h_tip = w_pos + Vector((0.0, 0.0, -0.18))
        # Natural behind-and-below elbow pole (paired with pole_angle = -90 deg -> ZERO twist!)
        pole_pos = e_pos + Vector(((-0.10 if is_left else 0.10), -0.58, -0.25))

        # A) FK Auto-Bend Chain: FK_Upper -> FK_Forearm -> FK_Hand
        b_fk_u = eb.new(f"FK_Upper_{side}")
        b_fk_u.head = s_pos; b_fk_u.tail = e_pos; b_fk_u.roll = 0.0

        b_fk_f = eb.new(f"FK_Forearm_{side}")
        b_fk_f.head = e_pos; b_fk_f.tail = w_pos; b_fk_f.roll = 0.0
        b_fk_f.parent = b_fk_u; b_fk_f.use_connect = True

        b_fk_h = eb.new(f"FK_Hand_{side}")
        b_fk_h.head = w_pos; b_fk_h.tail = h_tip; b_fk_h.roll = 0.0
        b_fk_h.parent = b_fk_f; b_fk_h.use_connect = True

        # B) Main 1P Arm Handle (PIVOTED AT SHOULDER s_pos -> rotating tilts hand/fist while shoulder STAYS FIXED!)
        b_ik_h = eb.new(f"IK_Hand_{side}")
        b_ik_h.head = s_pos; b_ik_h.tail = w_pos; b_ik_h.roll = 0.0

        b_pole = eb.new(f"Pole_Elbow_{side}")
        b_pole.head = pole_pos; b_pole.tail = pole_pos + Vector((0.0, -0.16, 0.0)); b_pole.roll = 0.0

        # C) Internal IK helper bones (kept for compatibility, hidden)
        b_ik_u = eb.new(f"IK_Upper_{side}")
        b_ik_u.head = s_pos; b_ik_u.tail = e_pos; b_ik_u.roll = 0.0

        b_ik_f = eb.new(f"IK_Forearm_{side}")
        b_ik_f.head = e_pos; b_ik_f.tail = w_pos; b_ik_f.roll = 0.0
        b_ik_f.parent = b_ik_u; b_ik_f.use_connect = True

        # D) 1P Blended Shoulder Pivot & Exact Rigid 1P Arm Output (FP_Arm_*)
        b_w_out = eb.new(f"Wrist_Out_{side}")
        b_w_out.head = s_pos; b_w_out.tail = w_pos; b_w_out.roll = 0.0

        b_fp = eb.new(f"FP_Arm_{side}")
        b_fp.head = s_pos; b_fp.tail = e_pos; b_fp.roll = 0.0
        b_fp.parent = b_w_out; b_fp.use_connect = False

        # E) PHYSICAL 3D MECHANISM SLIDER BONE (Claw_Slide / Fist_Clench / Mantis_Deploy)!
        # Positioned right above & beside the outer wrist (+Y in rest = TOP in 1P view!), pointing toward fingertips!
        # Drag along local Y (0.0m = closed/retracted, 0.25m = fully extended/open) and press I to keyframe!
        out_x = -0.20 if is_left else 0.20
        m_head = s_pos + Vector((out_x, 0.16, -0.44))
        b_mech = eb.new(mech_bone_name(rig_type, side))
        b_mech.head = m_head
        b_mech.tail = m_head + Vector((0.0, 0.0, -0.22))  # Local +Y points straight down arm toward fingertips!
        b_mech.roll = 0.0
        b_mech.parent = b_fp
        b_mech.use_connect = False

        # F) Live 3rd-Person Stage Arm Output (Anchored on 3P Player Shoulder at STAGE_3P_X!)
        s3_pos = s_pos + Vector((STAGE_3P_X, 0.0, 0.0))
        e3_pos = s3_pos + Vector((0.0, 0.0, -UPPER_LEN))
        b_3p = eb.new(f"Arm_3P_{side}")
        b_3p.head = s3_pos; b_3p.tail = e3_pos; b_3p.roll = 0.0

    bpy.ops.object.mode_set(mode='OBJECT')

    # --- 4. Full-Scale Shoulder-Pivoted Custom Color-Coded Shapes (use_custom_shape_bone_size=False!) ---
    w_hand = build_wire_arm_ctrl_widget("WGT_IK_Hand", hand_y=WRIST_LEN, sx=0.29, sy=0.18, sz=0.29, ring_r=0.16)
    w_pole = build_wire_diamond_widget("WGT_Pole_Elbow", 0.10)
    w_fk = build_wire_ring_widget("WGT_FK_Ring", 0.18)
    w_arrow = build_wire_arrow_widget("WGT_Mech_Slider", length=0.22, width=0.10)
    for w in (w_hand, w_pole, w_fk, w_arrow):
        link_only(w, col_widgets)

    for side in ("L", "R"):
        pb_ik_h = rig.pose.bones[f"IK_Hand_{side}"]
        pb_pole = rig.pose.bones[f"Pole_Elbow_{side}"]
        pb_ik_u = rig.pose.bones[f"IK_Upper_{side}"]
        pb_ik_f = rig.pose.bones[f"IK_Forearm_{side}"]
        pb_fk_u = rig.pose.bones[f"FK_Upper_{side}"]
        pb_fk_f = rig.pose.bones[f"FK_Forearm_{side}"]
        pb_fk_h = rig.pose.bones[f"FK_Hand_{side}"]
        pb_w_out = rig.pose.bones[f"Wrist_Out_{side}"]
        pb_fp = rig.pose.bones[f"FP_Arm_{side}"]
        pb_3p = rig.pose.bones[f"Arm_3P_{side}"]
        pb_mech = rig.pose.bones[mech_bone_name(rig_type, side)]

        # Custom shapes at TRUE meter scale + QUATERNION for gimbal-free 360-deg rotation in EVERY direction!
        pb_ik_h.custom_shape = w_hand
        pb_ik_h.use_custom_shape_bone_size = False
        pb_ik_h.rotation_mode = 'QUATERNION'
        pb_ik_h.lock_scale = (True, True, True)
        set_pose_bone_color(pb_ik_h, 'THEME09' if side == "L" else 'THEME04')

        pb_pole.custom_shape = w_pole
        pb_pole.use_custom_shape_bone_size = False
        pb_pole.lock_rotation = (True, True, True)
        pb_pole.lock_scale = (True, True, True)
        set_pose_bone_color(pb_pole, 'THEME04')

        # 3P Shoulder Control Bone (anchored on 3P Steve shoulder — ONLY rotates if user explicitly wants to pose 3P!)
        pb_3p.custom_shape = w_fk
        pb_3p.use_custom_shape_bone_size = False
        pb_3p.rotation_mode = 'QUATERNION'
        pb_3p.lock_location = (True, True, True)
        pb_3p.lock_scale = (True, True, True)
        set_pose_bone_color(pb_3p, 'THEME03')

        # Physical Mechanism Slider Bone (Claw_Slide / Fist_Clench / Mantis_Deploy): Big Bright Red/Orange 3D Arrow!
        pb_mech.custom_shape = w_arrow
        pb_mech.use_custom_shape_bone_size = False
        pb_mech.lock_location = (True, False, True)  # ONLY slides along arm length (local Y)!
        pb_mech.lock_rotation = (True, True, True)
        pb_mech.lock_scale = (True, True, True)
        set_pose_bone_color(pb_mech, 'THEME01')
        c_lim = pb_mech.constraints.new('LIMIT_LOCATION')
        c_lim.name = "CW_Slide_Limit"
        c_lim.owner_space = 'LOCAL'
        c_lim.use_min_x = c_lim.use_max_x = True; c_lim.min_x = c_lim.max_x = 0.0
        c_lim.use_min_z = c_lim.use_max_z = True; c_lim.min_z = c_lim.max_z = 0.0
        c_lim.use_min_y = c_lim.use_max_y = True; c_lim.min_y = 0.0; c_lim.max_y = MECH_TRAVEL
        c_lim.use_transform_limit = True

        # Visible elbow-bend guide bones (non-selectable so you never accidentally grab them)
        set_pose_bone_color(pb_ik_u, 'THEME08')
        set_pose_bone_color(pb_ik_f, 'THEME08')
        pb_ik_u.bone.hide_select = True
        pb_ik_f.bone.hide_select = True

        for pb in (pb_fk_u, pb_fk_f, pb_fk_h):
            pb.custom_shape = w_fk
            pb.use_custom_shape_bone_size = False
            pb.rotation_mode = 'QUATERNION'
            pb.lock_scale = (True, True, True)
            set_pose_bone_color(pb, 'THEME03')
        pb_fk_f.lock_location = (True, True, True)
        pb_fk_h.lock_location = (True, True, True)

        # Native 2-Bone IK Solver with VERIFIED pole_angle = -90 deg (ZERO 3P arm twist!)
        c_ik = pb_ik_f.constraints.new('IK')
        c_ik.name = "CW_Arm_IK"
        c_ik.target = rig
        c_ik.subtarget = f"IK_Hand_{side}"
        c_ik.pole_target = rig
        c_ik.pole_subtarget = f"Pole_Elbow_{side}"
        c_ik.pole_angle = math.radians(-90.0)
        c_ik.chain_count = 2
        c_ik.use_stretch = False
        pb_ik_f.ik_stiffness_y = 0.35

        # FK Auto-Bend Chain: rotating FK_Upper automatically bends FK_Forearm & FK_Hand!
        c_ab1 = pb_fk_f.constraints.new('COPY_ROTATION')
        c_ab1.name = "CW_AutoBend"
        c_ab1.target = rig
        c_ab1.subtarget = f"FK_Upper_{side}"
        c_ab1.target_space = 'LOCAL'
        c_ab1.owner_space = 'LOCAL'
        c_ab1.mix_mode = 'ADD'
        c_ab1.influence = float(scene.cw_auto_bend)

        c_ab2 = pb_fk_h.constraints.new('COPY_ROTATION')
        c_ab2.name = "CW_AutoBend"
        c_ab2.target = rig
        c_ab2.subtarget = f"FK_Forearm_{side}"
        c_ab2.target_space = 'LOCAL'
        c_ab2.owner_space = 'LOCAL'
        c_ab2.mix_mode = 'ADD'
        c_ab2.influence = float(scene.cw_auto_bend) * 0.45

        # 1P Blended Shoulder Pivot Output (FK Shoulder+Hand <-> Shoulder-Pivoted IK_Hand)
        c_w_fkloc = pb_w_out.constraints.new('COPY_LOCATION')
        c_w_fkloc.name = "CW_FK_Loc"
        c_w_fkloc.target = rig
        c_w_fkloc.subtarget = f"FK_Upper_{side}"
        c_w_fkloc.influence = 1.0

        c_w_fkrot = pb_w_out.constraints.new('COPY_ROTATION')
        c_w_fkrot.name = "CW_FK_Rot"
        c_w_fkrot.target = rig
        c_w_fkrot.subtarget = f"FK_Hand_{side}"
        c_w_fkrot.influence = 1.0

        c_w_ik = pb_w_out.constraints.new('COPY_TRANSFORMS')
        c_w_ik.name = "CW_IK_Blend"
        c_w_ik.target = rig
        c_w_ik.subtarget = f"IK_Hand_{side}"
        c_w_ik.influence = float(scene.cw_ik_fk)

        # 3P Stage Shoulder Arm Output: stays locked steady when cw_3p_follows_ik=False; copies IK_Hand cleanly when True!
        c_3p_fk = pb_3p.constraints.new('COPY_ROTATION')
        c_3p_fk.name = "CW_3P_FK"
        c_3p_fk.target = rig
        c_3p_fk.subtarget = f"FK_Upper_{side}"
        c_3p_fk.influence = 1.0 - float(scene.cw_ik_fk)

        c_3p_ik = pb_3p.constraints.new('COPY_ROTATION')
        c_3p_ik.name = "CW_3P_IK"
        c_3p_ik.target = rig
        c_3p_ik.subtarget = f"IK_Hand_{side}"
        c_3p_ik.influence = float(scene.cw_ik_fk) if scene.cw_3p_follows_ik else 0.0

        # Hide purely internal wiring bones
        for hidden_b in (pb_w_out, pb_fp):
            hidden_b.bone.hide = True

    # --- 5. Attach Real Implant Meshes to BOTH 1P and 3P Stages! ---
    attach_implant_meshes(rig, rig_type, root, jar_path, mat_skin, col_1p, col_3p)

    # Apply Guard Pose & sync constraints/morphs
    apply_guard_pose(rig, rig_type, insert_key=True, frame=1)
    apply_rig_mode_constraints(scene)
    update_rig_morphs(scene)

    # Enter Pose Mode with IK_Hand_L selected
    bpy.context.view_layer.objects.active = rig
    rig.select_set(True)
    bpy.ops.object.mode_set(mode='POSE')
    for pb in rig.pose.bones:
        sel = (pb.name == "IK_Hand_L")
        if hasattr(pb, "select"):
            pb.select = sel
        else:
            pb.bone.select = sel
    rig.data.bones.active = rig.data.bones["IK_Hand_L"]

    # Configure ALL workspaces (including Animation & Layout!) with textures + visible rigs + 1P|3P split!
    configure_all_workspaces(context, cam_obj)
    return rig


# =============================================================================
# 6. BLENDER 3.6 - 5.0 SAFE F-CURVE SMOOTHING
# =============================================================================

def iter_action_fcurves(action):
    if action is None:
        return
    if hasattr(action, "fcurves") and action.fcurves:
        for fc in action.fcurves:
            yield fc
        return
    if hasattr(action, "layers"):
        for layer in action.layers:
            for strip in getattr(layer, "strips", []):
                for bag in getattr(strip, "channelbags", []):
                    for fc in getattr(bag, "fcurves", []):
                        yield fc


def smooth_action_curves(rig):
    if not rig or not rig.animation_data or not rig.animation_data.action:
        return 0
    count = 0
    for fc in iter_action_fcurves(rig.animation_data.action):
        for kp in fc.keyframe_points:
            kp.interpolation = 'BEZIER'
            kp.handle_left_type = 'AUTO_CLAMPED'
            kp.handle_right_type = 'AUTO_CLAMPED'
            count += 1
        fc.update()
    return count


# =============================================================================
# 7. IMPORT EXISTING JSON CLIP INTO BLENDER ACTION
# =============================================================================

def list_available_json_clips(root):
    items = []
    anim_dir = os.path.join(root, "src", "main", "resources", "assets", "chromeware_plus", "player_animations")
    if not os.path.isdir(anim_dir):
        return [("NONE", "(Klip bulunamadı)", "")]
    for fname in sorted(os.listdir(anim_dir)):
        if not fname.endswith(".json"):
            continue
        fpath = os.path.join(anim_dir, fname)
        try:
            with open(fpath, "r", encoding="utf-8") as f:
                data = json.load(f)
            for cname in data.get("animations", {}).keys():
                if cname.endswith("_rear"):
                    continue
                items.append((f"{fname}::{cname}", f"{cname}  [{fname}]", fpath))
        except Exception:
            pass
    return items if items else [("NONE", "(Klip bulunamadı)", "")]


def read_bone_track(bone_dict, channel):
    out = []
    ch = bone_dict.get(channel) if isinstance(bone_dict, dict) else None
    if not isinstance(ch, dict):
        return out
    for ts, val in ch.items():
        vec = val["vector"] if isinstance(val, dict) and "vector" in val else val
        if isinstance(vec, list) and len(vec) == 3:
            out.append((float(ts), [float(vec[0]), float(vec[1]), float(vec[2])]))
    out.sort(key=lambda x: x[0])
    return out


def import_clip_into_rig(context, spec):
    rig = bpy.data.objects.get("Chromeware_Rig")
    if not rig or rig.type != 'ARMATURE':
        return False, "Önce 'Sahneyi Kur' ile rig oluştur!"
    if "::" not in spec:
        return False, "Geçerli klip seçilmedi."

    fname, cname = spec.split("::", 1)
    root = get_project_root(context)
    fpath = os.path.join(root, "src", "main", "resources", "assets", "chromeware_plus", "player_animations", fname)
    with open(fpath, "r", encoding="utf-8") as f:
        data = json.load(f)

    anims = data.get("animations", {})
    anim = anims.get(cname)
    if not anim:
        return False, f"Klip bulunamadı: {cname}"

    scene = context.scene
    fps = scene.render.fps
    length = float(anim.get("animation_length", 1.0))
    total_frames = max(2, int(round(length * fps)))
    scene.frame_start = 1
    scene.frame_end = 1 + total_frames
    scene.cw_export_clip_name = cname
    scene.cw_export_loop = bool(anim.get("loop", False))

    if not rig.animation_data:
        rig.animation_data_create()
    action = bpy.data.actions.new(name=f"CW_{cname}")
    rig.animation_data.action = action

    right_anim = None
    if cname.endswith("_left") and (cname[:-5] + "_right") in anims:
        right_anim = anims[cname[:-5] + "_right"]
    elif (cname + "_right") in anims:
        right_anim = anims[cname + "_right"]

    def get_tracks(a, is_right_clip):
        bones = a.get("bones", {})
        arm_bone = bones.get("right_arm") if is_right_clip and "right_arm" in bones else bones.get("left_arm", {})
        cam_bone = {}
        for cand in ("claws_camera", "gorilla_camera", "mantis_right_view" if is_right_clip else "mantis_left_view", "mantis_camera"):
            if cand in bones:
                cam_bone = bones[cand]
                break
        morph_bone = bones.get("claws_morph", {})
        return (
            read_bone_track(arm_bone, "rotation"),
            read_bone_track(cam_bone, "rotation"),
            read_bone_track(cam_bone, "position"),
            read_bone_track(morph_bone, "position"),
        )

    l_arm_r, l_cam_r, l_cam_p, l_morph = get_tracks(anim, False)
    r_tracks = get_tracks(right_anim, True) if right_anim else None

    step = 1 if total_frames <= 30 else 3
    frames = list(range(0, total_frames + 1, step))
    if frames[-1] != total_frames:
        frames.append(total_frames)

    for f_off in frames:
        t = (f_off / float(total_frames)) * length
        frame = 1 + f_off
        ar = sample_track(l_arm_r, t, (0, 0, 0))
        cr = sample_track(l_cam_r, t, (0, 0, 0))
        cp = sample_track(l_cam_p, t, (0, 0, 0))
        mp = sample_track(l_morph, t, (0, 16, 0))[1] / 16.0 if l_morph else 1.0
        apply_pose_from_mc(rig, True, ar, cr, cp, mp, insert_key=True, frame=frame)

        if r_tracks:
            rar = sample_track(r_tracks[0], t, (0, 0, 0))
            rcr = sample_track(r_tracks[1], t, (0, 0, 0))
            rcp = sample_track(r_tracks[2], t, (0, 0, 0))
            rmp = sample_track(r_tracks[3], t, (0, 16, 0))[1] / 16.0 if r_tracks[3] else 1.0
            apply_pose_from_mc(rig, False, rar, rcr, rcp, rmp, insert_key=True, frame=frame)
        else:
            apply_pose_from_mc(
                rig, False, (ar[0], -ar[1], -ar[2]), (cr[0], -cr[1], -cr[2]), (-cp[0], cp[1], cp[2]),
                mp, insert_key=True, frame=frame
            )

    scene.cw_ik_fk = 1.0
    scene.cw_3p_follows_ik = False
    apply_rig_mode_constraints(scene)
    smooth_action_curves(rig)
    scene.frame_set(1)
    update_rig_morphs(scene)
    return True, f"'{cname}' Blender'a yüklendi ({length:.2f}sn, {len(frames)} keyframe)."


# =============================================================================
# 8. 1-CLICK PLAYERANIMATIONLIB JSON EXPORTER
# =============================================================================

def sample_rig_to_tracks(scene, rig, is_left, mirror_into_left_convention, rear_offset, include_morph, include_mantis, root):
    f_start = scene.frame_start
    f_end = max(f_start + 1, scene.frame_end)
    fps = float(scene.render.fps) / float(scene.render.fps_base)
    length_sec = (f_end - f_start) / fps

    side = "L" if is_left else "R"
    rtype = rig.get("cw_rig_type", "claws")
    m_bname = mech_bone_name(rtype, side)
    rest_head = rig.pose.bones[f"FP_Arm_{side}"].bone.head_local.copy()

    arm_rot_map, cam_rot_map, cam_pos_map, morph_pos_map, mantis_tracks = {}, {}, {}, {}, {}
    deploy_data = load_mantis_deploy_data(root) if include_mantis else None
    mantis_prefix = "mantis_left_" if is_left else "mantis_right_"

    prev_arm_deg = None
    prev_cam_deg = None
    saved_frame = scene.frame_current
    depsgraph = bpy.context.evaluated_depsgraph_get()

    for f in range(f_start, f_end + 1):
        scene.frame_set(f)
        depsgraph.update()
        rig_eval = rig.evaluated_get(depsgraph)
        epb_fp = rig_eval.pose.bones[f"FP_Arm_{side}"]
        epb_3p = rig_eval.pose.bones[f"Arm_3P_{side}"]
        epb_mech = rig_eval.pose.bones.get(m_bname)

        t_sec = (f - f_start) / fps
        t_key = fmt_time_key(t_sec)

        r_arm = bone_world_rot_delta(epb_3p)
        r_fp = bone_world_rot_delta(epb_fp)
        r_cam = r_arm.transposed() @ r_fp
        loc_delta = epb_fp.head - rest_head
        morph = max(0.0, min(1.0, float(epb_mech.location.y) / MECH_TRAVEL)) if epb_mech else 1.0

        ar = blender_mat_to_mc_zyx_deg(r_arm, prev_arm_deg)
        cr = blender_mat_to_mc_zyx_deg(r_cam, prev_cam_deg)
        cp = blender_loc_to_mc_cam_pos(loc_delta)
        prev_arm_deg = ar
        prev_cam_deg = cr

        ar_out, cr_out, cp_out = list(ar), list(cr), list(cp)
        if mirror_into_left_convention:
            ar_out[1] = -ar_out[1]; ar_out[2] = -ar_out[2]
            cr_out[1] = -cr_out[1]; cr_out[2] = -cr_out[2]
            cp_out[0] = -cp_out[0]
        if rear_offset:
            ar_out[0] += 3.0; ar_out[1] += 3.0; ar_out[2] += 1.0
            cr_out[0] -= 3.0; cr_out[1] += 2.0; cr_out[2] += 2.0
            cp_out[0] += 0.15; cp_out[1] -= 0.15; cp_out[2] += 0.15

        arm_rot_map[t_key] = {"vector": [r3(ar_out[0]), r3(ar_out[1]), r3(ar_out[2])]}
        cam_rot_map[t_key] = {"vector": [r3(cr_out[0]), r3(cr_out[1]), r3(cr_out[2])]}
        cam_pos_map[t_key] = {"vector": [r3(cp_out[0]), r3(cp_out[1]), r3(cp_out[2])]}

        if include_morph:
            morph_pos_map[t_key] = {"vector": [0.0, r3(morph * 16.0), 0.0]}

        if include_mantis and deploy_data:
            side_tracks = deploy_data["tracks"].get(side, {})
            for suffix, tr in side_tracks.items():
                full_name = mantis_prefix + suffix
                if full_name not in mantis_tracks:
                    mantis_tracks[full_name] = {}
                p_px, r_deg = sample_mantis_bone_mc(deploy_data, suffix, morph, is_left)
                if tr["rot"]:
                    mantis_tracks[full_name].setdefault("rotation", {})[t_key] = {
                        "vector": [r3(r_deg[0]), r3(r_deg[1]), r3(r_deg[2])]
                    }
                if tr["pos"]:
                    mantis_tracks[full_name].setdefault("position", {})[t_key] = {
                        "vector": [r3(p_px[0]), r3(p_px[1]), r3(p_px[2])]
                    }
            tip_pos, _ = sample_mantis_bone_mc(deploy_data, "tip", morph, is_left)
            ratio = abs(tip_pos[1]) / 2.65 if abs(tip_pos[1]) > 1e-4 else 0.0
            long_y = r3(MANTIS_LONG_BASE_Y * min(1.0, ratio))
            for lb in MANTIS_LONG_BONES:
                full_name = mantis_prefix + lb
                mantis_tracks.setdefault(full_name, {}).setdefault("position", {})[t_key] = {
                    "vector": [0.0, long_y, 0.0]
                }

    scene.frame_set(saved_frame)
    return length_sec, arm_rot_map, cam_rot_map, cam_pos_map, morph_pos_map, mantis_tracks


def export_animation_to_mod(context):
    scene = context.scene
    rig = bpy.data.objects.get("Chromeware_Rig")
    if not rig or rig.type != 'ARMATURE':
        return False, "Önce 'Sahneyi Kur' ile rig oluştur!"

    rig_type = rig.get("cw_rig_type", "claws")
    root = get_project_root(context)
    clip_name = scene.cw_export_clip_name.strip().lower().replace(" ", "_")
    if not clip_name:
        return False, "Geçerli bir klip adı yaz!"

    target_choice = scene.cw_export_target
    if target_choice == 'AUTO':
        target_file = "arm_inspect.json" if (rig_type in ("gorilla", "mantis") or clip_name.endswith("_inspect")) else "cyber_claws.json"
    elif target_choice == 'CLAWS':
        target_file = "cyber_claws.json"
    else:
        target_file = "arm_inspect.json"

    anim_dir = os.path.join(root, "src", "main", "resources", "assets", "chromeware_plus", "player_animations")
    os.makedirs(anim_dir, exist_ok=True)
    out_path = os.path.join(anim_dir, target_file)

    if os.path.isfile(out_path):
        with open(out_path, "r", encoding="utf-8") as f:
            doc = json.load(f)
    else:
        doc = {"format_version": "1.8.0", "animations": {}}
    if "animations" not in doc:
        doc["animations"] = {}

    loop = bool(scene.cw_export_loop)
    indep_lr = bool(scene.cw_export_indep_lr)
    export_morph = bool(scene.cw_export_morph) and (rig_type == "claws")
    written_names = []

    if rig_type == "mantis":
        base = clip_name[:-5] if clip_name.endswith("_left") else (clip_name[:-6] if clip_name.endswith("_right") else clip_name)
        for is_left, suffix in ((True, "_left"), (False, "_right")):
            ln, ar, cr, cp, _, m_tracks = sample_rig_to_tracks(
                scene, rig, is_left=is_left, mirror_into_left_convention=False,
                rear_offset=False, include_morph=False, include_mantis=True, root=root,
            )
            arm_bone_key = "left_arm" if is_left else "right_arm"
            view_bone_key = "mantis_left_view" if is_left else "mantis_right_view"
            bones = {
                arm_bone_key: {"rotation": ar},
                view_bone_key: {"rotation": cr, "position": cp},
            }
            bones.update(m_tracks)
            mp = "mantis_left_" if is_left else "mantis_right_"
            for empty_b in ("frame", "forearm", "hand", "plate_guide_mount", "plate_guide_head"):
                bones.setdefault(mp + empty_b, {})
            out_name = base + suffix
            doc["animations"][out_name] = {"loop": loop, "animation_length": r3(ln), "bones": bones}
            written_names.append(out_name)
    else:
        cam_bone_key = "gorilla_camera" if rig_type == "gorilla" else "claws_camera"
        ln, ar, cr, cp, mp_map, _ = sample_rig_to_tracks(
            scene, rig, is_left=True, mirror_into_left_convention=False,
            rear_offset=False, include_morph=export_morph, include_mantis=False, root=root,
        )
        bones = {
            "left_arm": {"rotation": ar},
            cam_bone_key: {"rotation": cr, "position": cp},
        }
        if export_morph and mp_map:
            bones["claws_morph"] = {"position": mp_map}

        doc["animations"][clip_name] = {"loop": loop, "animation_length": r3(ln), "bones": bones}
        written_names.append(clip_name)

        if rig_type == "claws" and not indep_lr and not clip_name.endswith("_rear") and not clip_name.endswith("_inspect"):
            ln_r, ar_r, cr_r, cp_r, mp_r, _ = sample_rig_to_tracks(
                scene, rig, is_left=True, mirror_into_left_convention=False,
                rear_offset=True, include_morph=export_morph, include_mantis=False, root=root,
            )
            r_bones = {"left_arm": {"rotation": ar_r}, cam_bone_key: {"rotation": cr_r, "position": cp_r}}
            if export_morph and mp_r:
                r_bones["claws_morph"] = {"position": mp_r}
            doc["animations"][clip_name + "_rear"] = {"loop": loop, "animation_length": r3(ln_r), "bones": r_bones}
            written_names.append(clip_name + "_rear")

        if indep_lr and rig_type == "claws" and not clip_name.endswith("_right"):
            ln_r, ar_r, cr_r, cp_r, mp_r, _ = sample_rig_to_tracks(
                scene, rig, is_left=False, mirror_into_left_convention=True,
                rear_offset=False, include_morph=export_morph, include_mantis=False, root=root,
            )
            r_bones = {"left_arm": {"rotation": ar_r}, cam_bone_key: {"rotation": cr_r, "position": cp_r}}
            if export_morph and mp_r:
                r_bones["claws_morph"] = {"position": mp_r}
            doc["animations"][clip_name + "_right"] = {"loop": loop, "animation_length": r3(ln_r), "bones": r_bones}
            written_names.append(clip_name + "_right")

    with open(out_path, "w", encoding="utf-8") as f:
        json.dump(doc, f, indent=2)

    copied_build = False
    if scene.cw_copy_to_build:
        build_anim_dir = os.path.join(root, "build", "resources", "main", "assets", "chromeware_plus", "player_animations")
        if os.path.isdir(build_anim_dir):
            shutil.copy2(out_path, os.path.join(build_anim_dir, target_file))
            copied_build = True

    fps = float(scene.render.fps) / float(scene.render.fps_base)
    dur = (max(scene.frame_start + 1, scene.frame_end) - scene.frame_start) / fps
    ticks = max(1, round(dur * 20.0))
    extra = " + build/resources güncellendi (oyunda F3+T ile canlı yenile!)" if copied_build else ""
    return True, f"Kaydedildi: {', '.join(written_names)} -> {target_file} ({dur:.2f}sn / {ticks} tick){extra}"


# =============================================================================
# 9. OPERATORS & SIDEBAR N-PANEL UI
# =============================================================================

class CW_OT_BuildRig(bpy.types.Operator):
    bl_idname = "chromeware.build_rig"
    bl_label = "Sahneyi Kur (1P Sol + 3P Sağ)"
    bl_description = "Seçili implant için çift ekranlı Pro IK/FK + fiziksel mekanizma kemikli sahneyi kurar"
    bl_options = {'REGISTER', 'UNDO'}

    def execute(self, context):
        rig_type = context.scene.cw_rig_type
        build_chromeware_scene(context, rig_type)
        self.report({'INFO'}, f"Çift ekranlı Pro Rig hazır: {rig_type}")
        return {'FINISHED'}


class CW_OT_SetupSplit(bpy.types.Operator):
    bl_idname = "chromeware.setup_split"
    bl_label = "1P | 3P Ekran & Texture Düzelt"
    bl_description = "Tüm sekmelerde (Layout & Animation) texture, kemik, Dope Sheet + Graph Editor ve 1P/3P kameralarını hizalar"

    def execute(self, context):
        cam = bpy.data.objects.get("MC_FirstPerson_Cam")
        if not cam:
            self.report({'WARNING'}, "Önce sahneyi kur!")
            return {'CANCELLED'}
        configure_all_workspaces(context, cam)
        schedule_gui_workspace_setup()
        return {'FINISHED'}


class CW_OT_ToggleMech(bpy.types.Operator):
    bl_idname = "chromeware.toggle_mech"
    bl_label = "Aç / Kapa"
    bl_description = "Mekanizma sürgü kemiğini 0% (Kapalı) veya 100% (Açık) yapıp mevcut kareye keyframe koyar"
    bl_options = {'REGISTER', 'UNDO'}

    side: StringProperty(default="BOTH")
    target_val: FloatProperty(default=1.0)

    def execute(self, context):
        rig = bpy.data.objects.get("Chromeware_Rig")
        if not rig:
            return {'CANCELLED'}
        f = context.scene.frame_current
        sides = ("L", "R") if self.side == "BOTH" else (self.side,)
        for s in sides:
            set_mech_morph(rig, s, self.target_val, insert_key=True, frame=f)
        update_rig_morphs(context.scene)
        context.view_layer.update()
        return {'FINISHED'}


class CW_OT_ApplyGuard(bpy.types.Operator):
    bl_idname = "chromeware.apply_guard"
    bl_label = "Guard Pozu"
    bl_description = "Mevcut kareye oyun içi Guard duruşunu uygular (pürüzsüz başlangıç/bitiş)"
    bl_options = {'REGISTER', 'UNDO'}

    def execute(self, context):
        rig = bpy.data.objects.get("Chromeware_Rig")
        if not rig:
            self.report({'WARNING'}, "Önce rig oluştur!")
            return {'CANCELLED'}
        apply_guard_pose(rig, rig.get("cw_rig_type", "claws"), insert_key=True, frame=context.scene.frame_current)
        update_rig_morphs(context.scene)
        self.report({'INFO'}, f"Kare {context.scene.frame_current} -> Guard pozu uygulandı.")
        return {'FINISHED'}


class CW_OT_SmoothCurves(bpy.types.Operator):
    bl_idname = "chromeware.smooth_curves"
    bl_label = "Eğrileri Yumuşat (Auto Bezier)"
    bl_description = "Tüm keyframe'leri duraksamasız Auto-Clamped Bezier eğrisine çevirir"
    bl_options = {'REGISTER', 'UNDO'}

    def execute(self, context):
        rig = bpy.data.objects.get("Chromeware_Rig")
        n = smooth_action_curves(rig)
        self.report({'INFO'}, f"{n} keyframe noktası akıcı Auto-Clamped Bezier yapıldı!")
        return {'FINISHED'}


class CW_OT_MirrorPoseLtoR(bpy.types.Operator):
    bl_idname = "chromeware.mirror_l_to_r"
    bl_label = "Sol → Sağ Ayna"
    bl_description = "Sol kolun IK, FK ve Mekanizma pozunu simetrik olarak Sağ kola kopyalar"
    bl_options = {'REGISTER', 'UNDO'}

    def execute(self, context):
        rig = bpy.data.objects.get("Chromeware_Rig")
        if not rig:
            return {'CANCELLED'}
        f = context.scene.frame_current
        for prefix in ("IK_Hand_", "FK_Upper_", "FK_Forearm_", "FK_Hand_", "Pole_Elbow_", "Arm_3P_"):
            pl = rig.pose.bones.get(prefix + "L")
            pr = rig.pose.bones.get(prefix + "R")
            if not pl or not pr:
                continue
            pr.location = Vector((-pl.location.x, pl.location.y, pl.location.z))
            pr.rotation_mode = pl.rotation_mode
            if pl.rotation_mode == 'QUATERNION':
                q = pl.rotation_quaternion
                pr.rotation_quaternion = Quaternion((q.w, q.x, -q.y, -q.z))
            else:
                pr.rotation_euler = Euler((pl.rotation_euler.x, -pl.rotation_euler.y, -pl.rotation_euler.z), pl.rotation_mode)
            if not all(pr.lock_location):
                pr.keyframe_insert("location", frame=f)
            if not all(pr.lock_rotation):
                keyframe_bone_rot(pr, f)
        set_mech_morph(rig, "R", get_mech_morph(rig, "L"), insert_key=True, frame=f)
        update_rig_morphs(context.scene)
        self.report({'INFO'}, "Sol kol + mekanizma Sağ kola aynalandı.")
        return {'FINISHED'}


class CW_OT_KeyAllRig(bpy.types.Operator):
    bl_idname = "chromeware.key_all"
    bl_label = "Tüm Kontrolleri Keyframe'le (I)"
    bl_description = "Mevcut karede iki kolun IK/FK, 3P Omuz ve Mekanizma (Claw/Fist/Mantis) pozlarını kaydeder"
    bl_options = {'REGISTER', 'UNDO'}

    def execute(self, context):
        rig = bpy.data.objects.get("Chromeware_Rig")
        if not rig:
            return {'CANCELLED'}
        f = context.scene.frame_current
        rtype = rig.get("cw_rig_type", "claws")
        for side in ("L", "R"):
            for bname in (
                f"IK_Hand_{side}", f"Pole_Elbow_{side}", f"Arm_3P_{side}",
                f"FK_Upper_{side}", f"FK_Forearm_{side}", f"FK_Hand_{side}",
                mech_bone_name(rtype, side),
            ):
                pb = rig.pose.bones.get(bname)
                if not pb:
                    continue
                if bname == mech_bone_name(rtype, side):
                    pb.keyframe_insert("location", index=1, frame=f)
                    continue
                if not all(pb.lock_location):
                    pb.keyframe_insert("location", frame=f)
                if not all(pb.lock_rotation):
                    keyframe_bone_rot(pb, f)
        smooth_action_curves(rig)
        self.report({'INFO'}, f"Kare {f}: Sol + Sağ kol + mekanizma tek tuşla kaydedildi (I)!")
        return {'FINISHED'}


POSE_CLIPBOARD_PATH = os.path.join(tempfile.gettempdir(), "cwplus_pose_clipboard.json")


def capture_universal_pose(rig):
    """Captures universal Minecraft 1P + 3P + Mechanism pose (works identically on OLD wrist-pivot & NEW shoulder-pivot rigs!)."""
    deps = bpy.context.evaluated_depsgraph_get()
    re = rig.evaluated_get(deps)
    out = {"rig_type": rig.get("cw_rig_type", "claws"), "sides": {}}
    for side in ("L", "R"):
        rest_head = rig.pose.bones[f"FP_Arm_{side}"].bone.head_local.copy()
        ep_fp = re.pose.bones[f"FP_Arm_{side}"]
        ep_3p = re.pose.bones[f"Arm_3P_{side}"]
        r_arm = bone_world_rot_delta(ep_3p)
        r_fp = bone_world_rot_delta(ep_fp)
        r_cam = r_arm.transposed() @ r_fp
        out["sides"][side] = {
            "arm": blender_mat_to_mc_zyx_deg(r_arm),
            "cam_rot": blender_mat_to_mc_zyx_deg(r_cam),
            "cam_pos": blender_loc_to_mc_cam_pos(ep_fp.head - rest_head),
            "morph": get_mech_morph(re, side),
        }
    return out


def apply_universal_pose(rig, pose_data, frame):
    sides = pose_data.get("sides", {})
    for side, is_left in (("L", True), ("R", False)):
        sd = sides.get(side)
        if not sd:
            continue
        apply_pose_from_mc(
            rig, is_left,
            sd["arm"], sd["cam_rot"], sd["cam_pos"], sd.get("morph", 1.0),
            insert_key=True, frame=frame,
        )
    smooth_action_curves(rig)
    update_rig_morphs(bpy.context.scene)


def list_available_blend_files(root):
    items = []
    anim_dir = os.path.join(root, "animations")
    if os.path.isdir(anim_dir):
        for fname in sorted(os.listdir(anim_dir)):
            if fname.endswith(".blend"):
                items.append((fname, fname, os.path.join(anim_dir, fname)))
    return items if items else [("NONE", "(animations/ boş)", "")]


def grab_pose_from_blend(context, blend_fname, target_frame):
    """Loads a single frame pose from ANY old (wrist-pivot) or new (shoulder-pivot) .blend in animations/ with 0.000 deg error!"""
    rig = bpy.data.objects.get("Chromeware_Rig")
    if not rig or rig.type != 'ARMATURE':
        return False, "Önce sahneyi kur!"
    if not blend_fname or blend_fname == "NONE":
        return False, "Geçerli bir .blend dosyası seçilmedi."
    root = get_project_root(context)
    blend_path = os.path.join(root, "animations", blend_fname)
    if not os.path.isfile(blend_path):
        return False, f"Dosya bulunamadı: {blend_fname}"

    loaded_acts = []
    loaded_arms = []
    try:
        with bpy.data.libraries.load(blend_path, link=False) as (data_from, data_to):
            arm_cands = [n for n in data_from.armatures if "Chromeware" in n] or list(data_from.armatures[:1])
            act_cands = [n for n in data_from.actions if "Chromeware" in n] or list(data_from.actions[:1])
            data_to.armatures = arm_cands
            data_to.actions = act_cands
        loaded_arms = [a for a in data_to.armatures if a is not None]
        loaded_acts = [a for a in data_to.actions if a is not None]
        if not loaded_arms or not loaded_acts:
            return False, f"{blend_fname} içinde Chromeware rig/aksiyon bulunamadı."

        old_arm = loaded_arms[0]
        old_act = loaded_acts[0]

        # Resolve target_frame: 0 means last keyframed frame in the action!
        all_kf = [kp.co.x for fc in old_act.fcurves for kp in fc.keyframe_points]
        f_eval = float(round(max(all_kf))) if (target_frame <= 0 and all_kf) else float(max(1, target_frame))

        def eval_fc(bname, prop, idx, default):
            dp = f'pose.bones["{bname}"].{prop}'
            for fc in old_act.fcurves:
                if fc.data_path == dp and fc.array_index == idx:
                    return float(fc.evaluate(f_eval))
            return default

        def has_fc(bname, prop):
            dp = f'pose.bones["{bname}"].{prop}'
            return any(fc.data_path == dp for fc in old_act.fcurves)

        def read_bone_rot_local(bname):
            if has_fc(bname, "rotation_quaternion"):
                q = Quaternion((
                    eval_fc(bname, "rotation_quaternion", 0, 1.0),
                    eval_fc(bname, "rotation_quaternion", 1, 0.0),
                    eval_fc(bname, "rotation_quaternion", 2, 0.0),
                    eval_fc(bname, "rotation_quaternion", 3, 0.0),
                ))
                if q.magnitude > 1e-6:
                    q.normalize()
                return q.to_matrix()
            if has_fc(bname, "rotation_euler"):
                e = Euler((
                    eval_fc(bname, "rotation_euler", 0, 0.0),
                    eval_fc(bname, "rotation_euler", 1, 0.0),
                    eval_fc(bname, "rotation_euler", 2, 0.0),
                ), 'XYZ')
                return e.to_matrix()
            return Matrix.Identity(3)

        rtype = rig.get("cw_rig_type", "claws")
        cur_f = context.scene.frame_current
        gp_arm = GUARD_POSES.get(rtype, GUARD_POSES["claws"])["arm"]

        for side, is_left in (("L", True), ("R", False)):
            ik_name = f"IK_Hand_{side}"
            old_b = old_arm.bones.get(ik_name)
            if not old_b:
                continue
            r0 = old_b.matrix_local.to_3x3()
            loc = Vector((
                eval_fc(ik_name, "location", 0, 0.0),
                eval_fc(ik_name, "location", 1, 0.0),
                eval_fc(ik_name, "location", 2, 0.0),
            ))
            rot_local = read_bone_rot_local(ik_name)
            r_fp = r0 @ rot_local @ r0.transposed()
            head_delta = r0 @ loc

            # Auto-detect WRIST_OLD vs SHOULDER pivot and convert cleanly to universal shoulder_delta!
            shoulder_z = FLOOR_OFFSET - SHOULDER_Y_DOWN
            is_wrist_old = abs(old_b.head_local.z - shoulder_z) > 0.05
            if is_wrist_old:
                wrist_rest = old_b.head_local.copy()
                s_pos = Vector((old_b.head_local.x, 0.0, shoulder_z))
                wrist_world = wrist_rest + head_delta
                p_fp = wrist_world - (r_fp @ Vector((0.0, 0.0, -WRIST_LEN)))
                shoulder_delta = p_fp - s_pos
            else:
                shoulder_delta = head_delta

            # Read 3P shoulder arm rotation (fallback to guard pose if unkeyed)
            b3_name = f"Arm_3P_{side}"
            old_b3 = old_arm.bones.get(b3_name)
            if old_b3 and (has_fc(b3_name, "rotation_quaternion") or has_fc(b3_name, "rotation_euler")):
                r0_3 = old_b3.matrix_local.to_3x3()
                r_arm = r0_3 @ read_bone_rot_local(b3_name) @ r0_3.transposed()
            else:
                ax, ay, az = gp_arm
                r_arm = mc_zyx_deg_to_blender_mat(ax, ay if is_left else -ay, az if is_left else -az)

            # Read mechanism slide (check all 3 possible mechanism prefixes!)
            morph = 1.0
            for mpref in ("Claw_Slide", "Fist_Clench", "Mantis_Deploy"):
                mb = f"{mpref}_{side}"
                if has_fc(mb, "location"):
                    morph = max(0.0, min(1.0, eval_fc(mb, "location", 1, MECH_TRAVEL) / MECH_TRAVEL))
                    break

            r_cam = r_arm.transposed() @ r_fp
            apply_pose_from_mc(
                rig, is_left,
                blender_mat_to_mc_zyx_deg(r_arm),
                blender_mat_to_mc_zyx_deg(r_cam),
                blender_loc_to_mc_cam_pos(shoulder_delta),
                morph,
                insert_key=True, frame=cur_f,
            )

        smooth_action_curves(rig)
        update_rig_morphs(context.scene)
        return True, f"'{blend_fname}' Kare {int(round(f_eval))} pozu -> Kare {cur_f} üzerine sorunsuz aktarıldı!"
    finally:
        for a in loaded_acts:
            try:
                bpy.data.actions.remove(a)
            except Exception:
                pass
        for ar in loaded_arms:
            try:
                bpy.data.armatures.remove(ar)
            except Exception:
                pass


class CW_OT_CopyPoseFile(bpy.types.Operator):
    bl_idname = "chromeware.copy_pose_file"
    bl_label = "Poz Kopyala (Pano)"
    bl_description = "Mevcut karenin 1P + 3P + Mekanizma pozunu başka Blender penceresine aktarmak için panoya kopyalar"

    def execute(self, context):
        rig = bpy.data.objects.get("Chromeware_Rig")
        if not rig:
            self.report({'WARNING'}, "Rig bulunamadı!")
            return {'CANCELLED'}
        data = capture_universal_pose(rig)
        with open(POSE_CLIPBOARD_PATH, "w", encoding="utf-8") as f:
            json.dump(data, f, indent=2)
        self.report({'INFO'}, f"Kare {context.scene.frame_current} pozu panoya kopyalandı (her dosyaya yapıştırabilirsin)!")
        return {'FINISHED'}


class CW_OT_PastePoseFile(bpy.types.Operator):
    bl_idname = "chromeware.paste_pose_file"
    bl_label = "Poz Yapıştır (Pano)"
    bl_description = "Panodaki pozu mevcut kareye (eski/yeni rig otomatik dönüştürerek) yapıştırır ve keyframe'ler"
    bl_options = {'REGISTER', 'UNDO'}

    def execute(self, context):
        rig = bpy.data.objects.get("Chromeware_Rig")
        if not rig or not os.path.isfile(POSE_CLIPBOARD_PATH):
            self.report({'WARNING'}, "Önce 'Poz Kopyala (Pano)' yap veya aşağıdan .blend dosyasından çek!")
            return {'CANCELLED'}
        with open(POSE_CLIPBOARD_PATH, "r", encoding="utf-8") as f:
            data = json.load(f)
        apply_universal_pose(rig, data, context.scene.frame_current)
        self.report({'INFO'}, f"Panodaki poz Kare {context.scene.frame_current} üzerine yapıştırıldı!")
        return {'FINISHED'}


class CW_OT_GrabBlendPose(bpy.types.Operator):
    bl_idname = "chromeware.grab_blend_pose"
    bl_label = "Eski .blend Karesini Bu Kareye Çek"
    bl_description = "animations/ klasöründeki eski veya yeni herhangi bir .blend dosyasının seçili karesini anlık mevcut kareye (hata olmadan) aktarır"
    bl_options = {'REGISTER', 'UNDO'}

    def execute(self, context):
        ok, msg = grab_pose_from_blend(context, context.scene.cw_blend_pose_file, context.scene.cw_blend_pose_frame)
        self.report({'INFO' if ok else 'ERROR'}, msg)
        return {'FINISHED' if ok else 'CANCELLED'}


class CW_OT_ImportClip(bpy.types.Operator):
    bl_idname = "chromeware.import_clip"
    bl_label = "Mevcut Klibi Yükle"
    bl_description = "Seçili oyun içi JSON animasyonunu Blender Action olarak yükler"
    bl_options = {'REGISTER', 'UNDO'}

    def execute(self, context):
        ok, msg = import_clip_into_rig(context, context.scene.cw_import_clip)
        self.report({'INFO' if ok else 'ERROR'}, msg)
        return {'FINISHED' if ok else 'CANCELLED'}


class CW_OT_ExportClip(bpy.types.Operator):
    bl_idname = "chromeware.export_clip"
    bl_label = "Tek Tıkla Mod JSON'a Aktar"
    bl_description = "1P + 3P + mekanizma pozlarını 60 FPS akıcı PlayerAnimationLib JSON olarak moda yazar"

    def execute(self, context):
        ok, msg = export_animation_to_mod(context)
        self.report({'INFO' if ok else 'ERROR'}, msg)
        return {'FINISHED' if ok else 'CANCELLED'}


def _on_rig_param_changed(self, context):
    apply_rig_mode_constraints(context.scene)


def _on_camera_param_changed(self, context):
    apply_camera_fov_and_crosshair(context.scene)


def _import_clip_items(self, context):
    return list_available_json_clips(get_project_root(context))


def _blend_pose_items(self, context):
    return list_available_blend_files(get_project_root(context))


class CW_PT_StudioPanel(bpy.types.Panel):
    bl_label = "Chromeware Pro Rig"
    bl_idname = "VIEW3D_PT_chromeware_studio"
    bl_space_type = 'VIEW_3D'
    bl_region_type = 'UI'
    bl_category = "Chromeware"

    def draw(self, context):
        layout = self.layout
        scene = context.scene
        rig = bpy.data.objects.get("Chromeware_Rig")

        box = layout.box()
        box.label(text="1. Sahne & Çift Ekran (1P | 3P)", icon='ARMATURE_DATA')
        box.prop(scene, "cw_project_root", text="Mod Klasörü")
        box.prop(scene, "cw_rig_type", text="İmplant")
        r_cam = box.row(align=True)
        r_cam.prop(scene, "cw_camera_fov", text="Oyun FOV (°)")
        r_cam.prop(scene, "cw_show_crosshair", text="Cross (+)", toggle=True)
        box.operator("chromeware.build_rig", icon='OUTLINER_OB_ARMATURE')
        box.operator("chromeware.setup_split", icon='SPLIT_HORIZONTAL')

        box2 = layout.box()
        box2.label(text="2. 3D Gizmo () · IK · Omuz Kilidi", icon='CON_KINEMATIC')
        space = context.space_data
        if space and space.type == 'VIEW_3D':
            rg = box2.row(align=True)
            rg.prop(space, "show_gizmo_object_rotate", text="Döndür ()", icon='GIZMO', toggle=True)
            rg.prop(space, "show_gizmo_object_translate", text="Taşı ✛", icon='ORIENTATION_LOCAL', toggle=True)
            if scene.transform_orientation_slots:
                box2.prop(scene.transform_orientation_slots[0], "type", text="Eksen")
        box2.prop(scene, "cw_ik_fk", text="FK (0)  ↔  IK El (1)", slider=True)
        box2.prop(scene, "cw_auto_bend", text="Üst→Alt Bükülme (FK)", slider=True)
        box2.prop(scene, "cw_3p_follows_ik", text="3P Omuz da Eli Takip Etsin (Kapalı = Sabit)")
        box2.prop(scene.tool_settings, "use_keyframe_insert_auto", text="Otomatik Keyframe Kaydı (Auto-Key)", icon='REC')

        row = box2.row(align=True)
        row.operator("chromeware.apply_guard", icon='POSE_HLT')
        row.operator("chromeware.mirror_l_to_r", icon='MOD_MIRROR')
        rp = box2.row(align=True)
        rp.operator("chromeware.copy_pose_file", icon='COPYDOWN')
        rp.operator("chromeware.paste_pose_file", icon='PASTEDOWN')
        box2.operator("chromeware.key_all", icon='KEY_HLT')
        box2.operator("chromeware.smooth_curves", icon='IPO_BEZIER')

        # Physical Mechanism Bone Controls (direct 3D arrow bone + quick Open/Close buttons!)
        if rig and rig.type == 'ARMATURE':
            mbox = layout.box()
            rtype = rig.get("cw_rig_type", "claws")
            mname = MECH_BONE_PREFIX.get(rtype, "Claw_Slide")
            lbl = "Pençe Sürgüsü" if rtype == "claws" else ("Mantis 21-Kemik Sürgüsü" if rtype == "mantis" else "Gorilla Yumruk Sürgüsü")
            mbox.label(text=f"{lbl} (Kırmızı Ok: {mname}_L/R)", icon='MOD_BUILD')
            for side, title in (("L", "Sol"), ("R", "Sağ")):
                pb = rig.pose.bones.get(mech_bone_name(rtype, side))
                if pb:
                    r = mbox.row(align=True)
                    r.prop(pb, "location", index=1, text=f"{title} ({int(round(get_mech_morph(rig, side)*100))}%)")
            rb = mbox.row(align=True)
            o_close = rb.operator("chromeware.toggle_mech", text="İçeri Çek (0%)", icon='REMOVE')
            o_close.side = "BOTH"; o_close.target_val = 0.0
            o_open = rb.operator("chromeware.toggle_mech", text="Tam Aç (100%)", icon='ADD')
            o_open.side = "BOTH"; o_open.target_val = 1.0

        box3 = layout.box()
        box3.label(text="3. Eski .blend / JSON Poz & Klip Al", icon='IMPORT')
        box3.prop(scene, "cw_blend_pose_file", text=".blend")
        r3b = box3.row(align=True)
        r3b.prop(scene, "cw_blend_pose_frame", text="Kare (0=Son)")
        box3.operator("chromeware.grab_blend_pose", icon='PASTEDOWN')
        box3.separator()
        box3.prop(scene, "cw_import_clip", text="JSON")
        box3.operator("chromeware.import_clip", icon='ACTION')

        box4 = layout.box()
        box4.label(text="4. Oyun İçi JSON Dışa Aktar", icon='EXPORT')
        box4.prop(scene, "cw_export_clip_name", text="Klip Adı")
        box4.prop(scene, "cw_export_target", text="Dosya")
        row4 = box4.row(align=True)
        row4.prop(scene, "cw_export_loop", text="Döngü")
        row4.prop(scene, "cw_export_indep_lr", text="Bağımsız L/R")
        if rig and rig.get("cw_rig_type") == "claws":
            box4.prop(scene, "cw_export_morph", text="Pençe Açılımını (claws_morph) Aktar")
        box4.prop(scene, "cw_copy_to_build", text="F3+T Canlı Yenile (build/ kopyala)")

        fps = float(scene.render.fps) / float(scene.render.fps_base)
        dur = max(0.01, (scene.frame_end - scene.frame_start) / fps)
        box4.label(text=f"Süre: {dur:.2f} sn ({round(dur * 20)} tick @ 60 FPS)", icon='TIME')
        box4.operator("chromeware.export_clip", icon='FILE_TICK')


CLASSES = (
    CW_OT_BuildRig,
    CW_OT_SetupSplit,
    CW_OT_ToggleMech,
    CW_OT_ApplyGuard,
    CW_OT_SmoothCurves,
    CW_OT_MirrorPoseLtoR,
    CW_OT_KeyAllRig,
    CW_OT_CopyPoseFile,
    CW_OT_PastePoseFile,
    CW_OT_GrabBlendPose,
    CW_OT_ImportClip,
    CW_OT_ExportClip,
    CW_PT_StudioPanel,
)


_ADDON_KEYMAPS = []


def _register_keymaps():
    _unregister_keymaps()
    try:
        wm = bpy.context.window_manager
        kc = wm.keyconfigs.addon if wm else None
        if not kc:
            return
        km = kc.keymaps.new(name='Pose', space_type='EMPTY')
        # Single-tap 'I' in Pose Mode -> INSTANTLY keyframes BOTH Left & Right arms + mechanisms (NO menu, NO selecting both!)
        kmi = km.keymap_items.new("chromeware.key_all", type='I', value='PRESS')
        _ADDON_KEYMAPS.append((km, kmi))
        # Shift+I preserves Blender's standard Insert Keyframe menu if ever needed
        kmi_menu = km.keymap_items.new("anim.keyframe_insert_menu", type='I', value='PRESS', shift=True)
        _ADDON_KEYMAPS.append((km, kmi_menu))
    except Exception:
        pass


def _unregister_keymaps():
    for km, kmi in _ADDON_KEYMAPS:
        try:
            km.keymap_items.remove(kmi)
        except Exception:
            pass
    _ADDON_KEYMAPS.clear()


def register():
    for cls in CLASSES:
        bpy.utils.register_class(cls)
    _register_keymaps()

    bpy.types.Scene.cw_project_root = StringProperty(
        name="Mod Klasörü",
        subtype='DIR_PATH',
        default=detect_project_root(),
    )
    bpy.types.Scene.cw_rig_type = EnumProperty(
        name="İmplant Rig",
        items=[
            ('claws', "Siber Pençe (Cyber Claws)", "Bio-Flesh Cyber Claws + canlı Claw_Slide sürgü kemiği"),
            ('gorilla', "Gorilla Arms", "Create: Chromeware Gorilla Arms + Fist_Clench sürgü kemiği"),
            ('mantis', "Mantis Blades", "Create: Chromeware 21-kemikli Mantis Blades + Mantis_Deploy sürgü kemiği"),
        ],
        default='claws',
    )
    bpy.types.Scene.cw_camera_fov = FloatProperty(
        name="Oyun FOV",
        description="Minecraft 1. Şahıs Dikey FOV (Minecraft el/implant kamerası oyun içinde 70° sabitlenir)",
        min=30.0, max=110.0, default=70.0, step=100, precision=0,
        update=_on_camera_param_changed,
    )
    bpy.types.Scene.cw_show_crosshair = BoolProperty(
        name="1P Crosshair (+)",
        description="1. Şahıs kamera ortasında Minecraft '+' nişangah referansını göster",
        default=True,
        update=_on_camera_param_changed,
    )
    bpy.types.Scene.cw_ik_fk = FloatProperty(
        name="IK / FK Karışımı",
        description="1.0 = El tutamacını (IK_Hand) sürükle, dirsek otomatik bükülsün · 0.0 = Üst kol (FK_Upper) döndür, alt kol otomatik bükülsün",
        min=0.0, max=1.0, default=1.0,
        update=_on_rig_param_changed,
    )
    bpy.types.Scene.cw_auto_bend = FloatProperty(
        name="Otomatik Bükülme",
        description="FK modunda üst kolu (FK_Upper) çevirdiğinde ön kol ve elin kendiliğinden bükülme oranı",
        min=0.0, max=1.0, default=0.38,
        update=_on_rig_param_changed,
    )
    bpy.types.Scene.cw_3p_follows_ik = BoolProperty(
        name="3P Omuz Takibi",
        description="Kapalıyken 1P eli döndürüp taşırken 3P omuz SABİT kalır; açınca 3P omuz da 1P eli takip eder",
        default=False,
        update=_on_rig_param_changed,
    )
    bpy.types.Scene.cw_blend_pose_file = EnumProperty(
        name="Eski .blend Dosyası",
        description="animations/ klasöründeki eski veya yeni bir .blend dosyasından poz çek",
        items=_blend_pose_items,
    )
    bpy.types.Scene.cw_blend_pose_frame = IntProperty(
        name="Kaynak Kare",
        description="Çekilecek kare numarası (0 yazarsan o animasyonun SON karesini otomatik alır!)",
        min=0, max=10000, default=0,
    )
    bpy.types.Scene.cw_import_clip = EnumProperty(
        name="Mevcut Klip",
        items=_import_clip_items,
    )
    bpy.types.Scene.cw_export_clip_name = StringProperty(
        name="Klip Adı",
        default="claws_inspect",
    )
    bpy.types.Scene.cw_export_target = EnumProperty(
        name="Hedef JSON",
        items=[
            ('AUTO', "Otomatik (İmplanta Göre)", "Pençe -> cyber_claws.json, İnceleme/Gorilla/Mantis -> arm_inspect.json"),
            ('CLAWS', "cyber_claws.json", "Siber Pençe animasyon dosyasına yaz"),
            ('INSPECT', "arm_inspect.json", "H-tuşu inceleme dosyasına yaz"),
        ],
        default='AUTO',
    )
    bpy.types.Scene.cw_export_loop = BoolProperty(name="Döngü", default=False)
    bpy.types.Scene.cw_export_indep_lr = BoolProperty(
        name="Bağımsız L/R",
        description="Sol ve Sağ kolu ayrı ayrı dışa aktar (asimetrik inceleme animasyonları için)",
        default=True,
    )
    bpy.types.Scene.cw_export_morph = BoolProperty(
        name="Pençe Morph Aktar",
        description="Claw_Slide_L/R kemiğinin açılım eğrisini claws_morph ile doğrudan oyuna aktarır",
        default=True,
    )
    bpy.types.Scene.cw_copy_to_build = BoolProperty(
        name="build/ Kopyala",
        description="Oyun açıkken F3+T ile anında yenilemek için build/resources içine de kopyalar",
        default=True,
    )

    if cw_frame_change_handler not in bpy.app.handlers.frame_change_post:
        bpy.app.handlers.frame_change_post.append(cw_frame_change_handler)
    if cw_frame_change_handler not in bpy.app.handlers.depsgraph_update_post:
        bpy.app.handlers.depsgraph_update_post.append(cw_frame_change_handler)

    # When opened in Blender GUI, automatically activate Animation tab + Dope Sheet + Graph Editor + Material textures!
    schedule_gui_workspace_setup()


def unregister():
    _unregister_keymaps()
    for hlist in (bpy.app.handlers.frame_change_post, bpy.app.handlers.depsgraph_update_post):
        if cw_frame_change_handler in hlist:
            hlist.remove(cw_frame_change_handler)

    for prop in (
        "cw_project_root", "cw_rig_type", "cw_camera_fov", "cw_show_crosshair",
        "cw_ik_fk", "cw_auto_bend", "cw_3p_follows_ik",
        "cw_blend_pose_file", "cw_blend_pose_frame",
        "cw_import_clip", "cw_export_clip_name", "cw_export_target", "cw_export_loop",
        "cw_export_indep_lr", "cw_export_morph", "cw_copy_to_build",
    ):
        if hasattr(bpy.types.Scene, prop):
            delattr(bpy.types.Scene, prop)

    for cls in reversed(CLASSES):
        bpy.utils.unregister_class(cls)


if __name__ == "__main__":
    try:
        unregister()
    except Exception:
        pass
    register()
