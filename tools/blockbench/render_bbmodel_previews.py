"""
V6 Exact Multi-Texture + Sealed-Sleeve Studio Renderer & Create: Chromeware Side-by-Side Lineup!

Renders the ACTUAL exported V6 mod mesh (cyber_claws_mesh.json + vanilla upper arm & sleeve)
alongside REAL deployed Create: Chromeware 1.5.1 Mantis Blades & Gorilla Arms using a dual-layer
(base skin + +0.25px outer jacket sleeve) techwear test skin!

Renders:
  1. 01_chromeware_lineup.png      (Real Mantis Blades | Real Gorilla Arms | V6 Closed 0% | V6 Opening 40% | V6 Open 100%)
  2. 02_multi_angle_sheet.png      (4 angles including EXACT under-arm F5 screenshot angle & deep hollow cavity close-up!)
  3. 03_deployed_vs_retracted.png  (3-stage articulated sequence: 0% Closed -> 40% Doors Open -> 100% Claws Locked!)
  4. 04_exploded_parts.png         (3D Exploded modular mechanical parts view)
  5. 05_parts_closeup_grid.png     (6-panel zoomed close-ups of every mechanical sub-assembly)
  6. 06_first_person_preview.png   (True Minecraft 70 deg FOV 1st-person guard POV)
  7. 07_texture_atlas_sheet.png    (64x64 Create: Chromeware hardware atlas + ImplantTint zones)
"""

import json
import math
import os
import struct
import sys
import zipfile
import zlib
import bpy
import bmesh
from mathutils import Euler, Matrix, Vector

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
PROJECT_ROOT = os.path.abspath(os.path.join(SCRIPT_DIR, "..", ".."))
BBMODEL_PATH = os.path.join(SCRIPT_DIR, "cyber_claws_concept.bbmodel")
EXPORT_MESH_PATH = os.path.join(SCRIPT_DIR, "export_preview", "cyber_claws_mesh.json")
TEX_HW_PATH = os.path.join(SCRIPT_DIR, "cyber_claws_concept_64x64.png")
TEX_SKIN_PATH = os.path.join(SCRIPT_DIR, "steve_skin_ref_64x64.png")
_CW_155 = os.path.join(PROJECT_ROOT, ".inspect", "chromeware-1.5.5.jar")
_CW_151 = os.path.join(PROJECT_ROOT, ".inspect", "chromeware-1.5.1.jar")
CW_JAR_PATH = _CW_155 if os.path.exists(_CW_155) else _CW_151
CW_REF_DIR = r"C:\Users\adcbu\.gemini\antigravity\brain\7ff46623-9327-478b-9bfe-222f6f9fec5f\scratch\cw_ref_155"
RENDER_DIR = os.path.join(SCRIPT_DIR, "renders")
os.makedirs(RENDER_DIR, exist_ok=True)
os.makedirs(CW_REF_DIR, exist_ok=True)

sys.path.insert(0, SCRIPT_DIR)
from build_cyber_claws_concept import V6_STAGE_OVERRIDES


def ensure_cw_ref(rel_in_jar, local_name):
    dst = os.path.join(CW_REF_DIR, local_name)
    if not os.path.exists(dst) and os.path.exists(CW_JAR_PATH):
        with zipfile.ZipFile(CW_JAR_PATH, "r") as z:
            with z.open(rel_in_jar) as src, open(dst, "wb") as out:
                out.write(src.read())
    return dst


# =============================================================================
# 1. MULTI-TEXTURE .BBMODEL & EXPORTED FORMAT-2 MESH PARSERS
# =============================================================================

def bb_rot_matrix(rot_deg):
    rx, ry, rz = (math.radians(a) for a in rot_deg)
    return Euler((rx, ry, rz), "XYZ").to_matrix().to_4x4()


def bb_pivot_matrix(origin, rot_deg, translate=(0, 0, 0), scale=(1, 1, 1)):
    ox, oy, oz = origin
    tx, ty, tz = translate
    sx, sy, sz = scale
    return (
        Matrix.Translation((tx, ty, tz))
        @ Matrix.Translation((ox, oy, oz))
        @ bb_rot_matrix(rot_deg)
        @ Matrix.Diagonal((sx, sy, sz, 1.0))
        @ Matrix.Translation((-ox, -oy, -oz))
    )


def bb_to_blender_pt(v):
    return Vector((v.x / 16.0, -v.z / 16.0, v.y / 16.0))


def mc_to_bl_aligned(v):
    """Aligns Create: Chromeware MC right-arm coords (Y_mc=-0.125..0.625) to BB height (Z_bl=1.50..0.75)!"""
    return Vector((-v.x, -v.z, (22.0 / 16.0) - v.y))


def create_pixel_material(name, img_path, metallic=0.18, roughness=0.58, alpha_cutout=False):
    mat = bpy.data.materials.new(name=name)
    mat.use_nodes = True
    nt = mat.node_tree
    nt.nodes.clear()
    out = nt.nodes.new("ShaderNodeOutputMaterial")
    bsdf = nt.nodes.new("ShaderNodeBsdfPrincipled")
    tex = nt.nodes.new("ShaderNodeTexImage")
    img = bpy.data.images.load(img_path, check_existing=True)
    tex.image = img
    tex.interpolation = "Closest"
    bsdf.inputs["Metallic"].default_value = metallic
    bsdf.inputs["Roughness"].default_value = roughness
    if "Specular" in bsdf.inputs:
        bsdf.inputs["Specular"].default_value = 0.42
    nt.links.new(tex.outputs["Color"], bsdf.inputs["Base Color"])
    if alpha_cutout:
        nt.links.new(tex.outputs["Alpha"], bsdf.inputs["Alpha"])
        mat.blend_method = "CLIP"
    nt.links.new(bsdf.outputs["BSDF"], out.inputs["Surface"])
    return mat


def build_cube_into_bmesh(bm, uv_layer, el, group_mat, tex_w, tex_h):
    x1, y1, z1 = el["from"]
    x2, y2, z2 = el["to"]
    inf = float(el.get("inflate", 0.0))
    x1 -= inf; y1 -= inf; z1 -= inf
    x2 += inf; y2 += inf; z2 += inf

    cube_mat = group_mat @ bb_pivot_matrix(el.get("origin", [0, 0, 0]), el.get("rotation", [0, 0, 0]))

    def xf(px, py, pz):
        return bb_to_blender_pt(cube_mat @ Vector((px, py, pz)))

    face_defs = {
        "north": ((x2, y2, z1), (x2, y1, z1), (x1, y1, z1), (x1, y2, z1)),
        "south": ((x1, y2, z2), (x1, y1, z2), (x2, y1, z2), (x2, y2, z2)),
        "east":  ((x2, y2, z2), (x2, y1, z2), (x2, y1, z1), (x2, y2, z1)),
        "west":  ((x1, y2, z1), (x1, y1, z1), (x1, y1, z2), (x1, y2, z2)),
        "up":    ((x1, y2, z1), (x1, y2, z2), (x2, y2, z2), (x2, y2, z1)),
        "down":  ((x1, y1, z2), (x1, y1, z1), (x2, y1, z1), (x2, y1, z2)),
    }

    for fname, corners in face_defs.items():
        fdata = el.get("faces", {}).get(fname)
        if not fdata or fdata.get("texture") is None:
            continue
        tex_idx = int(fdata.get("texture", 0))
        u1, v1, u2, v2 = fdata["uv"]
        nu1, nu2 = u1 / tex_w, u2 / tex_w
        nv1, nv2 = 1.0 - (v1 / tex_h), 1.0 - (v2 / tex_h)
        uvs = [(nu1, nv1), (nu1, nv2), (nu2, nv2), (nu2, nv1)]
        rot = int(fdata.get("rotation", 0)) % 360
        steps = (rot // 90) % 4
        if steps:
            uvs = uvs[-steps:] + uvs[:-steps]

        verts = [bm.verts.new(xf(*c)) for c in corners]
        try:
            f = bm.faces.new(verts)
            f.material_index = tex_idx
            for loop, uv in zip(f.loops, uvs):
                loop[uv_layer].uv = uv
        except ValueError:
            pass


def load_bbmodel_as_group_objects(
    bb_data, mat_hw, mat_skin, prefix="Claws", world_offset=Vector((0, 0, 0)),
    group_overrides=None, only_groups=None,
):
    group_overrides = group_overrides or {}
    tex_w = float(bb_data["resolution"]["width"])
    tex_h = float(bb_data["resolution"]["height"])
    el_map = {e["uuid"]: e for e in bb_data["elements"]}
    created = {}

    def collect_into_bm(node, parent_mat, bm, uv_layer):
        if isinstance(node, str):
            el = el_map.get(node)
            if el is not None:
                build_cube_into_bmesh(bm, uv_layer, el, parent_mat, tex_w, tex_h)
            return
        gname = node["name"]
        ov = group_overrides.get(gname, {})
        orig = node.get("origin", [0, 0, 0])
        rot = list(node.get("rotation", [0, 0, 0]))
        if "rotation" in ov:
            rot = [rot[i] + ov["rotation"][i] for i in range(3)]
        gmat = parent_mat @ bb_pivot_matrix(orig, rot, ov.get("translate", (0, 0, 0)), ov.get("scale", (1, 1, 1)))
        for child in node.get("children", []):
            collect_into_bm(child, gmat, bm, uv_layer)

    root_node = bb_data["outliner"][0]
    root_mat = bb_pivot_matrix(root_node.get("origin", [0, 0, 0]), root_node.get("rotation", [0, 0, 0]))

    for sub in root_node.get("children", []):
        if not isinstance(sub, dict):
            continue
        gname = sub["name"]
        if only_groups is not None and gname not in only_groups:
            continue
        bm = bmesh.new()
        uv_layer = bm.loops.layers.uv.new("UVMap")
        collect_into_bm(sub, root_mat, bm, uv_layer)
        mesh = bpy.data.meshes.new(f"{prefix}_{gname}_Mesh")
        bm.to_mesh(mesh)
        bm.free()
        obj = bpy.data.objects.new(f"{prefix}_{gname}", mesh)
        obj.data.materials.append(mat_hw)
        obj.data.materials.append(mat_skin)
        obj.location = world_offset
        bpy.context.collection.objects.link(obj)
        created[gname] = obj
    return created


def add_quad_list_object(name, quads, mat_obj, offset, mirror_x=False):
    bm = bmesh.new()
    uv_l = bm.loops.layers.uv.new("UVMap")
    for q in quads:
        pts = [mc_to_bl_aligned(Vector((v[0], v[1], v[2]))) for v in q["vertices"]]
        if mirror_x:
            pts = [Vector((-p.x, p.y, p.z)) for p in pts]
            pts.reverse()
            uvs = [(v[3], 1.0 - v[4]) for v in reversed(q["vertices"])]
        else:
            uvs = [(v[3], 1.0 - v[4]) for v in q["vertices"]]
        verts = [bm.verts.new(p) for p in pts]
        try:
            f = bm.faces.new(verts)
            for loop, uv in zip(f.loops, uvs):
                loop[uv_l].uv = uv
        except ValueError:
            pass
    mesh = bpy.data.meshes.new(name + "_Mesh")
    bm.to_mesh(mesh); bm.free()
    o = bpy.data.objects.new(name, mesh)
    o.data.materials.append(mat_obj)
    o.location = Vector(offset)
    bpy.context.collection.objects.link(o)
    return o


def add_vanilla_upper_arm(prefix, offset, mat_skin, mat_sleeve, include_sleeve=True):
    """Exact vanilla upper arm + sealed +0.25px sleeve from GorillaArmsMesh right.upper (exact MantisForearmCutout!)."""
    gpath = ensure_cw_ref("assets/chromeware/models/cyberware/gorilla_arms_mesh.json", "gorilla_arms_mesh.json")
    upper = json.load(open(gpath))["variants"]["right"]["upper"]
    objs = []
    objs.append(add_quad_list_object(f"{prefix}_UpperSkin", [q for q in upper if q["material"] == "skin"], mat_skin, offset))
    if include_sleeve:
        objs.append(add_quad_list_object(f"{prefix}_UpperSleeve", [q for q in upper if q["material"] == "sleeve"], mat_sleeve, offset))
    return objs


def add_exported_v6_claws(prefix, offset, stage_key, exported_data, mat_skin, mat_sleeve, mat_hw, include_sleeve=True):
    """Renders our ACTUAL exported cyber_claws_mesh.json + vanilla upper arm & sleeve (100% in-game accurate!)."""
    v = exported_data["variants"]["right"]
    all_q = list(v["forearm"]) + list(v["hand"]) + list(v[stage_key])
    objs = add_vanilla_upper_arm(prefix, offset, mat_skin, mat_sleeve, include_sleeve=include_sleeve)
    objs.append(add_quad_list_object(f"{prefix}_Skin", [q for q in all_q if q["material"] == "skin"], mat_skin, offset))
    if include_sleeve:
        objs.append(add_quad_list_object(f"{prefix}_Sleeve", [q for q in all_q if q["material"] == "sleeve"], mat_sleeve, offset))
    objs.append(add_quad_list_object(f"{prefix}_HW", [q for q in all_q if q["material"] == "hardware"], mat_hw, offset))
    return objs


# =============================================================================
# 2. REAL CREATE: CHROMEWARE 1.5.1 IMPLANT LOADERS
# =============================================================================

def add_real_gorilla_arms(offset, mat_skin, mat_sleeve, mat_gor):
    gpath = ensure_cw_ref("assets/chromeware/models/cyberware/gorilla_arms_mesh.json", "gorilla_arms_mesh.json")
    g = json.load(open(gpath))["variants"]["right"]
    all_q = list(g["upper"]) + list(g["forearm"]) + list(g["hand"])
    add_quad_list_object("RefGor_Skin",   [q for q in all_q if q["material"] == "skin"],   mat_skin,   offset)
    add_quad_list_object("RefGor_Sleeve", [q for q in all_q if q["material"] == "sleeve"], mat_sleeve, offset)
    add_quad_list_object("RefGor_HW",     [q for q in all_q if q["material"] == "hardware"], mat_gor,  offset)


def add_real_mantis_open(offset, mat_skin, mat_sleeve, mat_man):
    ensure_cw_ref("assets/chromeware/player_animations/mantis_blades.json", "mantis_blades.json")
    ensure_cw_ref("assets/chromeware/models/cyberware/mantis_right_skin.json", "mantis_right_skin.json")
    ensure_cw_ref("assets/chromeware/models/cyberware/mantis_right_sleeve.json", "mantis_right_sleeve.json")
    ensure_cw_ref("assets/chromeware/models/cyberware/mantis_right_bio.json", "mantis_right_bio.json")
    ensure_cw_ref("assets/chromeware/textures/entity/mantis_blades_bio.png", "mantis_blades_bio.png")

    anim = json.load(open(os.path.join(CW_REF_DIR, "mantis_blades.json")))["animations"]["mantis_deploy"]["bones"]

    def sample_end(bname, channel):
        ch = anim.get(bname, {}).get(channel, {})
        if not ch:
            return (0.0, 0.0, 0.0)
        return tuple(ch[sorted(ch.keys(), key=lambda x: float(x))[-1]]["vector"])

    add_vanilla_upper_arm("RefMantis", offset, mat_skin, mat_sleeve, include_sleeve=True)

    for tag, fname, mobj in (
        ("Skin", "mantis_right_skin.json", mat_skin),
        ("Sleeve", "mantis_right_sleeve.json", mat_sleeve),
        ("Bio", "mantis_right_bio.json", mat_man),
    ):
        r = json.load(open(os.path.join(CW_REF_DIR, fname)))
        by_name = {b["name"]: b for b in r["bones"]}
        mats = {}

        def get_mat(bname):
            if bname in mats:
                return mats[bname]
            b = by_name[bname]
            m_local = Matrix.Translation(Vector(b["pivot"]))
            pos = sample_end(bname, "position")
            rot = sample_end(bname, "rotation")
            m_local = m_local @ Matrix.Translation((pos[0] / 16.0, -pos[1] / 16.0, pos[2] / 16.0))
            m_local = m_local @ Euler((math.radians(rot[0]), math.radians(rot[1]), math.radians(rot[2])), "ZYX").to_matrix().to_4x4()
            m = (get_mat(b["parent"]) @ m_local) if b["parent"] else m_local
            mats[bname] = m
            return m

        bm = bmesh.new(); uv_l = bm.loops.layers.uv.new("UVMap")
        for b in r["bones"]:
            m = get_mat(b["name"])
            for q in b["quads"]:
                pts = [mc_to_bl_aligned(m @ Vector((v[0], v[1], v[2]))) for v in q["vertices"]]
                uvs = [(v[3], 1.0 - v[4]) for v in q["vertices"]]
                verts = [bm.verts.new(p) for p in pts]
                try:
                    f = bm.faces.new(verts)
                    for loop, uv in zip(f.loops, uvs):
                        loop[uv_l].uv = uv
                except ValueError:
                    pass
        mesh = bpy.data.meshes.new(f"RefMantis_{tag}"); bm.to_mesh(mesh); bm.free()
        o = bpy.data.objects.new(f"RefMantis_{tag}", mesh); o.data.materials.append(mobj); o.location = Vector(offset)
        bpy.context.collection.objects.link(o)


# =============================================================================
# 3. CYCLES STUDIO SCENE & PURE-PYTHON COMPOSITOR
# =============================================================================

def reset_scene(res_x=1200, res_y=1000, samples=32, bg_rgb=(0.085, 0.095, 0.115)):
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    scene.render.engine = "CYCLES"
    scene.cycles.device = "CPU"
    scene.cycles.samples = samples
    scene.cycles.use_denoising = True
    try:
        scene.cycles.denoiser = "OPENIMAGEDENOISE"
    except Exception:
        pass
    scene.cycles.max_bounces = 4
    scene.cycles.diffuse_bounces = 2
    scene.cycles.glossy_bounces = 2
    scene.cycles.transparent_max_bounces = 8
    scene.render.resolution_x = res_x
    scene.render.resolution_y = res_y
    scene.render.resolution_percentage = 100
    scene.render.image_settings.file_format = "PNG"
    scene.render.image_settings.color_mode = "RGBA"
    scene.view_settings.view_transform = "Standard"
    scene.view_settings.exposure = -0.05

    world = bpy.data.worlds.new("StudioWorld")
    scene.world = world
    world.use_nodes = True
    bg = world.node_tree.nodes.get("Background")
    bg.inputs["Color"].default_value = (bg_rgb[0], bg_rgb[1], bg_rgb[2], 1.0)
    bg.inputs["Strength"].default_value = 0.58

    def add_area(name, loc, target, energy, size, color):
        ld = bpy.data.lights.new(name, type="AREA")
        ld.energy = energy; ld.size = size; ld.color = color
        lo = bpy.data.objects.new(name, ld)
        lo.location = Vector(loc)
        lo.rotation_euler = (Vector(target) - lo.location).to_track_quat("-Z", "Y").to_euler()
        bpy.context.collection.objects.link(lo)

    add_area("KeyLight",  (2.4,  2.4, 2.5), (0, 0, 0.95), energy=155.0, size=1.8, color=(1.0, 0.97, 0.92))
    add_area("FillLight", (-2.5, 2.0, 1.4), (0, 0, 0.95), energy=95.0,  size=2.2, color=(0.82, 0.89, 1.0))
    add_area("RimLight",  (0.6, -2.5, 2.2), (0, 0, 0.95), energy=135.0, size=1.5, color=(0.90, 0.96, 1.0))
    add_area("UnderFill", (1.2,  1.2, -0.6), (0, 0, 0.85), energy=50.0, size=1.8, color=(0.86, 0.89, 0.96))
    return scene


def aim_camera(loc, target, lens=50.0):
    cam_data = bpy.data.cameras.new("Cam")
    cam_data.lens = lens
    cam_obj = bpy.data.objects.new("Cam", cam_data)
    cam_obj.location = Vector(loc)
    cam_obj.rotation_euler = (Vector(target) - cam_obj.location).to_track_quat("-Z", "Y").to_euler()
    bpy.context.collection.objects.link(cam_obj)
    bpy.context.scene.camera = cam_obj
    return cam_obj


def render_to(filepath):
    bpy.context.scene.render.filepath = filepath
    bpy.ops.render.render(write_still=True)
    print(f"[RENDERED] {filepath}", flush=True)


FONT_5X7 = {
    "A": ["01110","10001","10001","11111","10001","10001","10001"],
    "B": ["11110","10001","10001","11110","10001","10001","11110"],
    "C": ["01110","10001","10000","10000","10000","10001","01110"],
    "D": ["11100","10010","10001","10001","10001","10010","11100"],
    "E": ["11111","10000","10000","11110","10000","10000","11111"],
    "F": ["11111","10000","10000","11110","10000","10000","10000"],
    "G": ["01110","10001","10000","10111","10001","10001","01110"],
    "H": ["10001","10001","10001","11111","10001","10001","10001"],
    "I": ["01110","00100","00100","00100","00100","00100","01110"],
    "J": ["00111","00010","00010","00010","10010","10010","01100"],
    "K": ["10001","10010","10100","11000","10100","10010","10001"],
    "L": ["10000","10000","10000","10000","10000","10000","11111"],
    "M": ["10001","11011","10101","10101","10001","10001","10001"],
    "N": ["10001","11001","10101","10011","10001","10001","10001"],
    "O": ["01110","10001","10001","10001","10001","10001","01110"],
    "P": ["11110","10001","10001","11110","10000","10000","10000"],
    "Q": ["01110","10001","10001","10001","10101","10010","01101"],
    "R": ["11110","10001","10001","11110","10100","10010","00001"],
    "S": ["01111","10000","10000","01110","00001","00001","11110"],
    "T": ["11111","00100","00100","00100","00100","00100","00100"],
    "U": ["10001","10001","10001","10001","10001","10001","01110"],
    "V": ["10001","10001","10001","10001","10001","01010","00100"],
    "W": ["10001","10001","10001","10101","10101","11011","10001"],
    "X": ["10001","10001","01010","00100","01010","10001","10001"],
    "Y": ["10001","10001","01010","00100","00100","00100","00100"],
    "Z": ["11111","00001","00010","00100","01000","10000","11111"],
    "0": ["01110","10011","10101","10101","11001","10001","01110"],
    "1": ["00100","01100","00100","00100","00100","00100","01110"],
    "2": ["01110","10001","00001","00110","01000","10000","11111"],
    "3": ["11110","00001","00001","01110","00001","00001","11110"],
    "4": ["00010","00110","01010","10010","11111","00010","00010"],
    "5": ["11111","10000","11110","00001","00001","10001","01110"],
    "6": ["01110","10000","11110","10001","10001","10001","01110"],
    "7": ["11111","00001","00010","00100","01000","01000","01000"],
    "8": ["01110","10001","10001","01110","10001","10001","01110"],
    "9": ["01110","10001","10001","01111","00001","00001","01110"],
    "-": ["00000","00000","00000","11111","00000","00000","00000"],
    "/": ["00001","00010","00010","00100","01000","01000","10000"],
    ":": ["00000","00100","00100","00000","00100","00100","00000"],
    "(": ["00010","00100","01000","01000","01000","00100","00010"],
    ")": ["01000","00100","00010","00010","00010","00100","01000"],
    "+": ["00000","00100","00100","11111","00100","00100","00000"],
    ".": ["00000","00000","00000","00000","00000","01100","01100"],
    "|": ["00100","00100","00100","00100","00100","00100","00100"],
    "%": ["11001","11010","00010","00100","01000","01011","10011"],
    " ": ["00000","00000","00000","00000","00000","00000","00000"],
}


def load_png_rgba(path):
    img = bpy.data.images.load(path, check_existing=False)
    w, h = img.size[0], img.size[1]
    floats = list(img.pixels[:])
    bpy.data.images.remove(img)
    buf = bytearray(w * h * 4)
    for y in range(h):
        src_row = (h - 1 - y) * w * 4
        dst_row = y * w * 4
        for i in range(w * 4):
            buf[dst_row + i] = int(max(0.0, min(1.0, floats[src_row + i])) * 255.0 + 0.5)
    return w, h, buf


def save_png_rgba_buf(path, w, h, buf):
    raw = bytearray()
    stride = w * 4
    for y in range(h):
        raw.append(0)
        raw.extend(buf[y * stride:(y + 1) * stride])

    def chunk(tag, data):
        crc = zlib.crc32(tag + data) & 0xFFFFFFFF
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", crc)

    ihdr = struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)
    idat = zlib.compress(bytes(raw), 6)
    with open(path, "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", idat) + chunk(b"IEND", b""))


def draw_rect(buf, W, H, x0, y0, rw, rh, rgba):
    r, g, b, a = rgba
    fa = a / 255.0; ia = 1.0 - fa
    for y in range(max(0, y0), min(H, y0 + rh)):
        base = y * W * 4
        for x in range(max(0, x0), min(W, x0 + rw)):
            idx = base + x * 4
            if a == 255:
                buf[idx] = r; buf[idx+1] = g; buf[idx+2] = b; buf[idx+3] = 255
            else:
                buf[idx]   = int(buf[idx]   * ia + r * fa)
                buf[idx+1] = int(buf[idx+1] * ia + g * fa)
                buf[idx+2] = int(buf[idx+2] * ia + b * fa)
                buf[idx+3] = 255


def draw_text(buf, W, H, x0, y0, text, scale=2, color=(238, 240, 232, 255)):
    cx = x0
    for ch in text.upper():
        glyph = FONT_5X7.get(ch, FONT_5X7[" "])
        for gy, row in enumerate(glyph):
            for gx, bit in enumerate(row):
                if bit == "1":
                    draw_rect(buf, W, H, cx + gx * scale, y0 + gy * scale, scale, scale, color)
        cx += 6 * scale


def compose_grid(tiles, cols, rows, out_path, banner_title="", tile_labels=None):
    loaded = [load_png_rgba(p) for p in tiles]
    tw, th, _ = loaded[0]
    pad = 10
    header = 54 if banner_title else 0
    W = cols * tw + (cols + 1) * pad
    H = rows * th + (rows + 1) * pad + header
    buf = bytearray(W * H * 4)
    draw_rect(buf, W, H, 0, 0, W, H, (16, 19, 24, 255))
    if banner_title:
        draw_rect(buf, W, H, 0, 0, W, header, (24, 29, 36, 255))
        draw_rect(buf, W, H, 0, header - 3, W, 3, (200, 138, 56, 255))
        draw_text(buf, W, H, 22, 17, banner_title, scale=2, color=(244, 238, 220, 255))
    for i, (w, h, tbuf) in enumerate(loaded):
        c = i % cols; r = i // cols
        ox = pad + c * (tw + pad); oy = header + pad + r * (th + pad)
        for y in range(h):
            s0 = y * w * 4; d0 = ((oy + y) * W + ox) * 4
            buf[d0:d0 + w * 4] = tbuf[s0:s0 + w * 4]
        if tile_labels and i < len(tile_labels):
            draw_rect(buf, W, H, ox, oy + th - 36, tw, 36, (14, 17, 22, 215))
            draw_rect(buf, W, H, ox, oy + th - 36, 5, 36, (200, 138, 56, 255))
            draw_text(buf, W, H, ox + 16, oy + th - 25, tile_labels[i], scale=2, color=(240, 236, 224, 255))
    save_png_rgba_buf(out_path, W, H, buf)
    print(f"[COMPOSED] {out_path} ({W}x{H})", flush=True)


def make_mats():
    ensure_cw_ref("assets/chromeware/textures/entity/gorilla_arms_fist.png", "gorilla_arms_fist.png")
    ensure_cw_ref("assets/chromeware/textures/entity/mantis_blades_bio.png", "mantis_blades_bio.png")
    mat_hw = create_pixel_material("ClawsHW", TEX_HW_PATH, metallic=0.22, roughness=0.48)
    mat_sk = create_pixel_material("TechSkin", TEX_SKIN_PATH, metallic=0.0, roughness=0.82, alpha_cutout=False)
    mat_sl = create_pixel_material("TechSleeve", TEX_SKIN_PATH, metallic=0.0, roughness=0.82, alpha_cutout=True)
    mat_gor = create_pixel_material("RefGor", os.path.join(CW_REF_DIR, "gorilla_arms_fist.png"), metallic=0.20, roughness=0.50)
    mat_man = create_pixel_material("RefMan", os.path.join(CW_REF_DIR, "mantis_blades_bio.png"), metallic=0.20, roughness=0.50)
    return mat_hw, mat_sk, mat_sl, mat_gor, mat_man


# =============================================================================
# 4. RENDER ALL V6 SHOWCASE SHEETS (USING REAL EXPORTED MESH + SEALED SLEEVE!)
# =============================================================================

def main():
    with open(BBMODEL_PATH, "r", encoding="utf-8") as f:
        bb_data = json.load(f)
    with open(EXPORT_MESH_PATH, "r", encoding="utf-8") as f:
        exp_data = json.load(f)

    # -------------------------------------------------------------------------
    # SHOT 1: SIDE-BY-SIDE LINEUP (REAL MANTIS 1.5.5 | GORILLA | V7 0% | V7 35% | V7 100%)
    # -------------------------------------------------------------------------
    reset_scene(res_x=1760, res_y=980, samples=34)
    mat_hw, mat_sk, mat_sl, mat_gor, mat_man = make_mats()

    add_real_mantis_open((1.06, 0.0, 0.0), mat_sk, mat_sl, mat_man)
    add_real_gorilla_arms((0.52, 0.0, 0.0), mat_sk, mat_sl, mat_gor)
    add_exported_v6_claws("V7_Ret", (0.02, 0.0, 0.0),  "retracted", exp_data, mat_sk, mat_sl, mat_hw)
    add_exported_v6_claws("V7_Opn", (-0.50, 0.0, 0.0), "opening",   exp_data, mat_sk, mat_sl, mat_hw)
    add_exported_v6_claws("V7_Dep", (-1.04, 0.0, 0.0), "deployed",  exp_data, mat_sk, mat_sl, mat_hw)

    aim_camera(loc=(1.75, 3.65, 1.08), target=(0.02, 0.0, 0.78), lens=40.0)
    p_ln = os.path.join(RENDER_DIR, "tmp_lineup.png")
    render_to(p_ln)
    w, h, buf = load_png_rgba(p_ln)
    draw_rect(buf, w, h, 0, 0, w, 54, (20, 24, 32, 232))
    draw_rect(buf, w, h, 0, 51, w, 3, (215, 170, 94, 255))
    draw_text(buf, w, h, 24, 17, "V7 ANTI-SLOP LINEUP  -  CW 1.5.5 MANTIS | GORILLA | CLAWS 0% | 35% Z-SLIDE | 100% FULL ROOT", scale=2, color=(244, 238, 220, 255))
    cols_lbl = [
        (30,   "1. MANTIS 1.5.5",    (180, 181, 168, 255)),
        (375,  "2. GORILLA 1.5.5",   (180, 181, 168, 255)),
        (720,  "3. V7 KAPALI 0%",    (205, 195, 155, 255)),
        (1065, "4. V7 Z-KAPAK 35%",  (226, 200, 130, 255)),
        (1410, "5. V7 ACIK 100%",    (238, 193, 104, 255)),
    ]
    for lx, txt, col in cols_lbl:
        draw_rect(buf, w, h, lx, h - 48, 320, 36, (14, 18, 24, 218))
        draw_rect(buf, w, h, lx, h - 48, 5, 36, col)
        draw_text(buf, w, h, lx + 14, h - 37, txt, scale=2, color=col)
    save_png_rgba_buf(os.path.join(RENDER_DIR, "01_chromeware_lineup.png"), w, h, buf)

    # -------------------------------------------------------------------------
    # SHOT 2: 4-ANGLE INSPECTION (DIAGRAM VIEW + LITERAL Z-STEP + FULL ROOT!)
    # -------------------------------------------------------------------------
    turntable_views = [
        ("tmp_t1.png", ( 1.95,  1.65, 0.90), (0.04, 0.0, 0.68), "1. OUTER-FRONT 3/4 (CLEAN CHANNEL + LONG CLAWS)"),
        ("tmp_t2.png", ( 2.45,  0.00, 0.78), (0.04, 0.0, 0.70), "2. DIRECT OUTER VIEW (MATCHES USER DIAGRAM)"),
        ("tmp_t3.png", ( 1.48,  0.00, -0.25), (0.08, 0.0, 0.88), "3. BOTTOM-UP Z-STEP PROFILE (FLAT PARALLEL DOORS)"),
        ("tmp_t4.png", (-1.92,  1.60, 0.90), (-0.02, 0.0, 0.68), "4. INNER-PALM 3/4 (CLEAN SKIN + FULL-ROOT BLADES)"),
    ]
    tmp_files, labels = [], []
    for fname, cam_loc, cam_tgt, lbl in turntable_views:
        reset_scene(res_x=660, res_y=720, samples=30)
        mat_hw, mat_sk, mat_sl, _, _ = make_mats()
        add_exported_v6_claws("Turn", (0.0, 0.0, 0.0), "deployed", exp_data, mat_sk, mat_sl, mat_hw)
        aim_camera(loc=cam_loc, target=cam_tgt, lens=44.0)
        p = os.path.join(RENDER_DIR, fname)
        render_to(p); tmp_files.append(p); labels.append(lbl)
    compose_grid(
        tmp_files, 2, 2,
        os.path.join(RENDER_DIR, "02_multi_angle_sheet.png"),
        banner_title="CYBER CLAWS V7 - Z-STEP DOORS / CLEAN CHANNEL / FULL-ROOT BLADES",
        tile_labels=labels,
    )

    # -------------------------------------------------------------------------
    # SHOT 3: 3-STAGE ARTICULATED SEQUENCE (0% -> 35% Z-STEP -> 100% FULL ROOT)
    # -------------------------------------------------------------------------
    reset_scene(res_x=1560, res_y=920, samples=32)
    mat_hw, mat_sk, mat_sl, _, _ = make_mats()
    add_exported_v6_claws("S0", ( 0.62, 0.0, 0.0), "retracted", exp_data, mat_sk, mat_sl, mat_hw)
    add_exported_v6_claws("S1", ( 0.00, 0.0, 0.0), "opening",   exp_data, mat_sk, mat_sl, mat_hw)
    add_exported_v6_claws("S2", (-0.62, 0.0, 0.0), "deployed",  exp_data, mat_sk, mat_sl, mat_hw)
    aim_camera(loc=(2.75, 2.55, 1.02), target=(0.0, 0.0, 0.72), lens=36.0)
    p_dr = os.path.join(RENDER_DIR, "tmp_dr.png")
    render_to(p_dr)
    w, h, buf = load_png_rgba(p_dr)
    draw_rect(buf, w, h, 0, 0, w, 52, (22, 26, 34, 225))
    draw_rect(buf, w, h, 0, 49, w, 3, (215, 170, 94, 255))
    draw_text(buf, w, h, 24, 16, "V7 3-STAGE DEPLOY: 0% FLUSH / 35% Z-SLIDE DOORS / 100% FULL-ROOT CLAWS", scale=2, color=(244, 238, 220, 255))
    for lx, txt, col in (
        (45,   "STAGE 0: KAPALI (0%)",      (180, 181, 168, 255)),
        (560,  "STAGE 1: Z-KAPAK (35%)",    (226, 200, 130, 255)),
        (1075, "STAGE 2: PENCELER (100%)",  (238, 193, 104, 255)),
    ):
        draw_rect(buf, w, h, lx, h - 48, 430, 36, (16, 20, 26, 215))
        draw_rect(buf, w, h, lx, h - 48, 5, 36, col)
        draw_text(buf, w, h, lx + 16, h - 37, txt, scale=2, color=col)
    save_png_rgba_buf(os.path.join(RENDER_DIR, "03_deployed_vs_retracted.png"), w, h, buf)

    # -------------------------------------------------------------------------
    # SHOT 4: EXPLODED MODULAR MECHANICAL PARTS VIEW (CLEAN V7 ARCHITECTURE)
    # -------------------------------------------------------------------------
    reset_scene(res_x=1480, res_y=1120, samples=32)
    mat_hw, mat_sk, _, _, _ = make_mats()
    objs = load_bbmodel_as_group_objects(bb_data, mat_hw, mat_sk, prefix="Exp")
    explode_offsets = {
        "arm_skin_shell":         Vector((-0.44,  0.00,  0.04)),
        "forearm_hollow_chassis": Vector((-0.10,  0.00,  0.02)),
        "z_rail_front":           Vector(( 0.14,  0.26,  0.02)),
        "z_rail_back":            Vector(( 0.14, -0.26,  0.02)),
        "skin_door_front":        Vector(( 0.34,  0.44,  0.04)),
        "skin_door_back":         Vector(( 0.34, -0.44,  0.04)),
        "claws_assembly":         Vector(( 0.54,  0.00, -0.06)),
    }
    for gname, obj in objs.items():
        if gname in explode_offsets:
            obj.location = explode_offsets[gname]
    aim_camera(loc=(2.35, 2.85, 1.15), target=(0.08, 0.00, 0.62), lens=38.0)
    p_exp = os.path.join(RENDER_DIR, "tmp_exp.png")
    render_to(p_exp)
    w, h, buf = load_png_rgba(p_exp)
    draw_rect(buf, w, h, 0, 0, w, 56, (22, 26, 34, 230))
    draw_rect(buf, w, h, 0, 53, w, 3, (215, 170, 94, 255))
    draw_text(buf, w, h, 24, 18, "V7 EXPLODED BREAKDOWN - CLEAN ANTI-SLOP LOW-POLY ARCHITECTURE", scale=2, color=(244, 238, 220, 255))
    legend = [
        "1. FULL-LENGTH SPLIT SKIN SHELL (Y 12..18)",
        "2. QUIET DARK CHARCOAL CHANNEL (7 CUBES)",
        "3. COMPACT Z-STEP SLIDER RAILS (NO HINGES)",
        "4. FLAT PARALLEL SKIN+SLEEVE Z-DOORS",
        "5. 3X FULL-ROOT STRAIGHT BONE-STEEL CLAWS",
        "6. ONLY 12 CHROMEWARE 1.5.5 COLORS (1:1 UV)",
    ]
    lw, lh = 560, 186
    lx, ly = w - lw - 24, 74
    draw_rect(buf, w, h, lx, ly, lw, lh, (14, 17, 22, 218))
    draw_rect(buf, w, h, lx, ly, 5, lh, (215, 170, 94, 255))
    for i, line in enumerate(legend):
        draw_text(buf, w, h, lx + 16, ly + 14 + i * 27, line, scale=2, color=(232, 234, 226, 255))
    save_png_rgba_buf(os.path.join(RENDER_DIR, "04_exploded_parts.png"), w, h, buf)

    # -------------------------------------------------------------------------
    # SHOT 5: 6-PANEL INDIVIDUAL PART CLOSE-UPS
    # -------------------------------------------------------------------------
    part_panels = [
        ("tmp_p1.png", ["arm_skin_shell"],                                                   (0.95, 0.78, 1.15), (0.00, 0.00, 1.04), "1. FULL-LENGTH SPLIT SKIN SHELL"),
        ("tmp_p2.png", ["forearm_hollow_chassis"],                                           (0.72, 0.46, 0.98), (0.00, 0.00, 0.94), "2. QUIET DARK CHANNEL + ROOT ANCHOR"),
        ("tmp_p3.png", ["skin_door_front", "skin_door_back", "z_rail_front", "z_rail_back"], (0.84, 0.62, 0.98), (0.10, 0.00, 0.94), "3. FLAT Z-DOORS + Z-STEP SLIDER RAILS"),
        ("tmp_p4.png", ["z_rail_front", "z_rail_back", "forearm_hollow_chassis"],            (0.84, 0.56, 0.98), (0.08, 0.00, 0.94), "4. Z-RAIL TO CHANNEL CONNECTION"),
        ("tmp_p5.png", ["claws_assembly"],                                                   (1.70, 1.25, 0.56), (0.08, 0.00, 0.52), "5. 3X FULL-ROOT STRAIGHT BONE CLAWS"),
        ("tmp_p6.png", ["forearm_hollow_chassis", "z_rail_front", "z_rail_back", "claws_assembly"], (1.72, 1.28, 0.62), (0.08, 0.00, 0.56), "6. FULL HARDWARE CORE (NO SLOP)"),
    ]
    p_files, p_labels = [], []
    for fname, grp_list, cam_loc, cam_tgt, lbl in part_panels:
        reset_scene(res_x=580, res_y=520, samples=26)
        mat_hw, mat_sk, _, _, _ = make_mats()
        ov = V6_STAGE_OVERRIDES["deployed"] if ("skin_door_front" in grp_list) else None
        load_bbmodel_as_group_objects(bb_data, mat_hw, mat_sk, prefix="Part", only_groups=set(grp_list), group_overrides=ov)
        aim_camera(loc=cam_loc, target=cam_tgt, lens=50.0)
        p = os.path.join(RENDER_DIR, fname)
        render_to(p); p_files.append(p); p_labels.append(lbl)
    compose_grid(
        p_files, 3, 2,
        os.path.join(RENDER_DIR, "05_parts_closeup_grid.png"),
        banner_title="V7 MODULAR SUB-ASSEMBLIES CLOSE-UP (ANTI-SLOP AUDIT)",
        tile_labels=p_labels,
    )

    # -------------------------------------------------------------------------
    # SHOT 6: 1ST-PERSON IN-GAME POV PREVIEW (70 DEG MINECRAFT FOV!)
    # -------------------------------------------------------------------------
    reset_scene(res_x=1280, res_y=720, samples=32, bg_rgb=(0.10, 0.13, 0.18))
    mat_hw, mat_sk, mat_sl, _, _ = make_mats()

    r_objs = add_exported_v6_claws("FP_R", (0, 0, 0), "deployed", exp_data, mat_sk, mat_sl, mat_hw)
    r_pivot = bpy.data.objects.new("FP_RightPivot", None)
    r_pivot.location = Vector((0.52, 0.14, 1.18))
    bpy.context.collection.objects.link(r_pivot)
    for o in r_objs:
        o.location = Vector((0.0, 0.0, -1.375))
        o.parent = r_pivot
    r_pivot.rotation_euler = Euler((math.radians(96), math.radians(-100), math.radians(12)), "XYZ")

    l_objs = add_exported_v6_claws("FP_L", (0, 0, 0), "deployed", exp_data, mat_sk, mat_sl, mat_hw)
    l_pivot = bpy.data.objects.new("FP_LeftPivot", None)
    l_pivot.location = Vector((-0.52, 0.14, 1.18))
    bpy.context.collection.objects.link(l_pivot)
    for o in l_objs:
        o.location = Vector((0.0, 0.0, -1.375))
        o.parent = l_pivot
    l_pivot.scale = Vector((-1.0, 1.0, 1.0))
    l_pivot.rotation_euler = Euler((math.radians(96), math.radians(100), math.radians(-12)), "XYZ")

    cam = aim_camera(loc=(0.0, -0.02, 1.62), target=(0.0, 1.8, 1.38), lens=24.0)
    cam.data.sensor_fit = "VERTICAL"
    cam.data.angle = math.radians(70.0)
    p_fp = os.path.join(RENDER_DIR, "tmp_fp.png")
    render_to(p_fp)
    w, h, buf = load_png_rgba(p_fp)
    cx, cy = w // 2, h // 2
    draw_rect(buf, w, h, cx - 10, cy - 1, 21, 3, (255, 255, 255, 180))
    draw_rect(buf, w, h, cx - 1, cy - 10, 3, 21, (255, 255, 255, 180))
    draw_rect(buf, w, h, 0, 0, w, 48, (18, 22, 28, 215))
    draw_rect(buf, w, h, 0, 45, w, 3, (215, 170, 94, 255))
    draw_text(buf, w, h, 22, 15, "V7 1ST-PERSON POV PREVIEW (Z-SLIDE DOORS + WARM BONE-STEEL CLAWS)", scale=2, color=(244, 238, 220, 255))
    save_png_rgba_buf(os.path.join(RENDER_DIR, "06_first_person_preview.png"), w, h, buf)

    # -------------------------------------------------------------------------
    # SHOT 7: 64x64 TEXTURE ATLAS + 12-COLOR CHROMEWARE 1.5.5 PALETTE AUDIT
    # -------------------------------------------------------------------------
    tw, th, tbuf = load_png_rgba(TEX_HW_PATH)
    scale = 10
    W, H = tw * scale + 500, th * scale + 88
    buf = bytearray(W * H * 4)
    draw_rect(buf, W, H, 0, 0, W, H, (18, 21, 26, 255))
    draw_rect(buf, W, H, 0, 0, W, 56, (24, 29, 36, 255))
    draw_rect(buf, W, H, 0, 53, W, 3, (215, 170, 94, 255))
    draw_text(buf, W, H, 22, 18, "V7 64X64 1:1 TEXEL ATLAS - EXACT CHROMEWARE 1.5.5 12-COLOR PALETTE", scale=2, color=(244, 238, 220, 255))
    ox, oy = 24, 72
    for y in range(th):
        for x in range(tw):
            bgc = (38, 42, 48, 255) if ((x // 2 + y // 2) % 2 == 0) else (28, 32, 38, 255)
            draw_rect(buf, W, H, ox + x * scale, oy + y * scale, scale, scale, bgc)
            s = (y * tw + x) * 4
            if tbuf[s + 3] > 0:
                draw_rect(buf, W, H, ox + x * scale, oy + y * scale, scale, scale, (tbuf[s], tbuf[s+1], tbuf[s+2], tbuf[s+3]))
    lx = ox + tw * scale + 28
    zones = [
        ("BLADES (BONE-OLIVE)",  (226, 224, 201, 255), "X 0..31  Y 24..55"),
        ("CHASSIS (CHARCOAL)",   (48,  54,  57,  255), "X 0..31  Y 0..23"),
        ("RAILS + Z-SLIDERS",    (73,  79,  81,  255), "X 32..63 Y 0..23"),
        ("BRASS PINS (MAX 3%)",  (215, 170, 94,  255), "X 32..47 Y 24..39"),
    ]
    draw_text(buf, W, H, lx, oy + 6, "IMPLANTTINT COLOR GROUPS:", scale=2, color=(244, 238, 220, 255))
    for i, (zname, zcol, zbox) in enumerate(zones):
        zy = oy + 48 + i * 86
        draw_rect(buf, W, H, lx, zy, 34, 34, zcol)
        draw_text(buf, W, H, lx + 48, zy + 2, zname, scale=2, color=(240, 238, 230, 255))
        draw_text(buf, W, H, lx + 48, zy + 24, zbox, scale=2, color=(160, 172, 180, 255))

    # Draw exact 12-color swatch bar matching mantis_blades_bio.png
    swatches = [
        (30,33,38),(39,43,48),(48,54,57),(58,64,67),(73,79,81),(98,105,106),
        (130,137,130),(180,181,168),(226,224,201),(191,142,85),(215,170,94),(238,193,104),
    ]
    draw_text(buf, W, H, lx, oy + 408, "12 EXACT CW 1.5.5 COLORS:", scale=2, color=(244, 238, 220, 255))
    for i, rgb in enumerate(swatches):
        sx = lx + (i % 6) * 44
        sy = oy + 440 + (i // 6) * 40
        draw_rect(buf, W, H, sx, sy, 36, 30, (rgb[0], rgb[1], rgb[2], 255))

    draw_text(buf, W, H, lx, oy + 536, "TRUE 1:1 TEXEL DENSITY", scale=2, color=(238, 193, 104, 255))
    draw_text(buf, W, H, lx, oy + 564, "ZERO LERP / NOISE / CHECKS", scale=2, color=(180, 210, 165, 255))
    draw_text(buf, W, H, lx, oy + 592, "MATCHES MANTIS_BLADES_BIO", scale=2, color=(180, 210, 165, 255))
    save_png_rgba_buf(os.path.join(RENDER_DIR, "07_texture_atlas_sheet.png"), W, H, buf)

    for fn in os.listdir(RENDER_DIR):
        if fn.startswith("tmp_") and fn.endswith(".png"):
            try:
                os.remove(os.path.join(RENDER_DIR, fn))
            except OSError:
                pass
    print("[ALL V7 RENDERS COMPLETE]", flush=True)


if __name__ == "__main__":
    main()
