"""
V8 Preview Exporter & Blender Cycles Comparison Renderer (Preview Only — Never modifies src/ or V7!).
Renders V8 alongside REAL Create: Chromeware 1.5.5 Mantis Blades, Gorilla Arms, AND V7!
"""

import json
import math
import os
import sys
import bpy
from mathutils import Euler, Vector

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, SCRIPT_DIR)

import build_cyber_claws_v8 as v8_builder
import export_to_chromeware as exp_mod
import render_bbmodel_previews as ren

V8_BBMODEL = os.path.join(SCRIPT_DIR, "cyber_claws_v8.bbmodel")
V8_TEX = os.path.join(SCRIPT_DIR, "cyber_claws_v8_64x64.png")
V7_TEX = os.path.join(SCRIPT_DIR, "cyber_claws_concept_64x64.png")
V7_MESH = os.path.join(SCRIPT_DIR, "export_preview", "cyber_claws_v7_mesh.json")
V8_MESH = os.path.join(SCRIPT_DIR, "export_preview", "cyber_claws_v8_mesh.json")
V8_RENDERS = os.path.join(SCRIPT_DIR, "renders_v8")
os.makedirs(V8_RENDERS, exist_ok=True)


def export_v8_preview_mesh():
    with open(V8_BBMODEL, "r", encoding="utf-8") as f:
        bb_data = json.load(f)
    # Temporarily bind V8 overrides into export_to_chromeware converter
    old_ov = exp_mod.V6_STAGE_OVERRIDES
    exp_mod.V6_STAGE_OVERRIDES = v8_builder.V8_STAGE_OVERRIDES
    try:
        mesh_json = exp_mod.convert_v6_to_format2(bb_data, include_upper_arm=False)
    finally:
        exp_mod.V6_STAGE_OVERRIDES = old_ov
    os.makedirs(os.path.dirname(V8_MESH), exist_ok=True)
    with open(V8_MESH, "w", encoding="utf-8") as f:
        json.dump(mesh_json, f, separators=(",", ":"))
    print(f"V8 Exported preview mesh -> {V8_MESH}", flush=True)
    for vname, bkts in mesh_json["variants"].items():
        print(f"  {vname:10s}: upper={len(bkts['upper'])}, forearm={len(bkts['forearm'])}, hand={len(bkts['hand'])}, ret={len(bkts['retracted'])}, open={len(bkts['opening'])}, dep={len(bkts['deployed'])}", flush=True)
    return bb_data, mesh_json


def make_v8_mats():
    mat_v7, mat_sk, mat_sl, mat_gor, mat_man = ren.make_mats()
    mat_v8 = ren.create_pixel_material("ClawsV8HW", V8_TEX, metallic=0.22, roughness=0.48)
    return mat_v8, mat_v7, mat_sk, mat_sl, mat_gor, mat_man


def main():
    bb_data, v8_exp = export_v8_preview_mesh()
    with open(V7_MESH, "r", encoding="utf-8") as f:
        v7_exp = json.load(f)

    # -------------------------------------------------------------------------
    # SHOT 1: 6-ARM LINEUP (MANTIS 1.5.5 | GORILLA | V7 | V8 0% | V8 35% | V8 100%)
    # -------------------------------------------------------------------------
    ren.reset_scene(res_x=1920, res_y=980, samples=34)
    mat_v8, mat_v7, mat_sk, mat_sl, mat_gor, mat_man = make_v8_mats()

    ren.add_real_mantis_open((1.45, 0.0, 0.0), mat_sk, mat_sl, mat_man)
    ren.add_real_gorilla_arms((0.88, 0.0, 0.0), mat_sk, mat_sl, mat_gor)
    ren.add_exported_v6_claws("V7_Dep", (0.32, 0.0, 0.0),  "deployed",  v7_exp, mat_sk, mat_sl, mat_v7)
    ren.add_exported_v6_claws("V8_Ret", (-0.26, 0.0, 0.0), "retracted", v8_exp, mat_sk, mat_sl, mat_v8)
    ren.add_exported_v6_claws("V8_Opn", (-0.84, 0.0, 0.0), "opening",   v8_exp, mat_sk, mat_sl, mat_v8)
    ren.add_exported_v6_claws("V8_Dep", (-1.42, 0.0, 0.0), "deployed",  v8_exp, mat_sk, mat_sl, mat_v8)

    ren.aim_camera(loc=(1.95, 4.35, 1.05), target=(0.02, 0.0, 0.78), lens=38.0)
    p1 = os.path.join(V8_RENDERS, "tmp_v8_lineup.png")
    ren.render_to(p1)
    w, h, buf = ren.load_png_rgba(p1)
    ren.draw_rect(buf, w, h, 0, 0, w, 54, (20, 24, 32, 232))
    ren.draw_rect(buf, w, h, 0, 51, w, 3, (215, 170, 94, 255))
    ren.draw_text(buf, w, h, 24, 17, "V8 vs V7 LINEUP - MANTIS 1.5.5 | GORILLA | V7 DUZ | V8 0% | V8 35% | V8 100%", scale=2, color=(244, 238, 220, 255))
    cols_lbl = [
        (24,   "1. MANTIS 1.5.5",  (180, 181, 168, 255)),
        (340,  "2. GORILLA 1.5.5", (180, 181, 168, 255)),
        (656,  "3. V7 (YEDEK)",    (205, 195, 155, 255)),
        (972,  "4. V8 KAPALI 0%",  (205, 200, 170, 255)),
        (1288, "5. V8 MENTE 35%",  (226, 200, 130, 255)),
        (1604, "6. V8 ACIK 100%",  (238, 193, 104, 255)),
    ]
    for lx, txt, col in cols_lbl:
        ren.draw_rect(buf, w, h, lx, h - 48, 294, 36, (14, 18, 24, 218))
        ren.draw_rect(buf, w, h, lx, h - 48, 5, 36, col)
        ren.draw_text(buf, w, h, lx + 14, h - 37, txt, scale=2, color=col)
    ren.save_png_rgba_buf(os.path.join(V8_RENDERS, "v8_01_lineup_vs_v7.png"), w, h, buf)

    # -------------------------------------------------------------------------
    # SHOT 2: 4-ANGLE VERIFICATION OF ALL 3 USER IMAGES!
    # -------------------------------------------------------------------------
    views = [
        ("tmp_a1.png", ( 2.05,  1.65, 0.90), (0.06, 0.0, 0.72), "1. OUTER-FRONT 3/4 (TILTED DOORS + ANGLED CLAWS)"),
        ("tmp_a2.png", ( 0.16,  2.55, 0.80), (0.16, 0.0, 0.76), "2. SIDE PROFILE (MATCHES USER DRAWING - OVER WRIST)"),
        ("tmp_a3.png", (-0.18,  1.25, 1.18), (0.10, 0.12, 0.98), "3. CENTER HINGE GAP CLOSE-UP (EXACT RED-BOX ANGLE)"),
        ("tmp_a4.png", ( 0.65,  0.45, -0.45),(0.02, 0.0, 0.84), "4. BOTTOM-UP FIST CHECK (100% SOLID - ZERO HOLE)"),
    ]
    tfiles, tlabels = [], []
    for fname, cam_loc, cam_tgt, lbl in views:
        ren.reset_scene(res_x=680, res_y=720, samples=30)
        mat_v8, _, mat_sk, mat_sl, _, _ = make_v8_mats()
        ren.add_exported_v6_claws("V8T", (0.0, 0.0, 0.0), "deployed", v8_exp, mat_sk, mat_sl, mat_v8)
        ren.aim_camera(loc=cam_loc, target=cam_tgt, lens=44.0)
        p = os.path.join(V8_RENDERS, fname)
        ren.render_to(p); tfiles.append(p); tlabels.append(lbl)
    ren.compose_grid(
        tfiles, 2, 2,
        os.path.join(V8_RENDERS, "v8_02_multi_angle_sheet.png"),
        banner_title="CYBER CLAWS V8 - SOLID FIST / CENTER HINGE / ANGLED OUTWARD CLAWS",
        tile_labels=tlabels,
    )

    # -------------------------------------------------------------------------
    # SHOT 3: V8 3-STAGE SEQUENCE (0% -> 35% -> 100%)
    # -------------------------------------------------------------------------
    ren.reset_scene(res_x=1560, res_y=920, samples=32)
    mat_v8, _, mat_sk, mat_sl, _, _ = make_v8_mats()
    ren.add_exported_v6_claws("S0", ( 0.64, 0.0, 0.0), "retracted", v8_exp, mat_sk, mat_sl, mat_v8)
    ren.add_exported_v6_claws("S1", ( 0.00, 0.0, 0.0), "opening",   v8_exp, mat_sk, mat_sl, mat_v8)
    ren.add_exported_v6_claws("S2", (-0.64, 0.0, 0.0), "deployed",  v8_exp, mat_sk, mat_sl, mat_v8)
    ren.aim_camera(loc=(2.75, 2.55, 1.02), target=(0.04, 0.0, 0.74), lens=36.0)
    p3 = os.path.join(V8_RENDERS, "tmp_v8_3st.png")
    ren.render_to(p3)
    w, h, buf = ren.load_png_rgba(p3)
    ren.draw_rect(buf, w, h, 0, 0, w, 52, (22, 26, 34, 225))
    ren.draw_rect(buf, w, h, 0, 49, w, 3, (215, 170, 94, 255))
    ren.draw_text(buf, w, h, 24, 16, "V8 3-STAGE DEPLOY: 0% SOLID FIST / 35% HINGED DOORS / 100% ANGLED CLAWS", scale=2, color=(244, 238, 220, 255))
    for lx, txt, col in (
        (45,   "STAGE 0: KAPALI (0%)",      (180, 181, 168, 255)),
        (560,  "STAGE 1: MENTESELI (35%)",  (226, 200, 130, 255)),
        (1075, "STAGE 2: ACILI (100%)",     (238, 193, 104, 255)),
    ):
        ren.draw_rect(buf, w, h, lx, h - 48, 430, 36, (16, 20, 26, 215))
        ren.draw_rect(buf, w, h, lx, h - 48, 5, 36, col)
        ren.draw_text(buf, w, h, lx + 16, h - 37, txt, scale=2, color=col)
    ren.save_png_rgba_buf(os.path.join(V8_RENDERS, "v8_03_3stage_deploy.png"), w, h, buf)

    # -------------------------------------------------------------------------
    # SHOT 4: 6-PANEL V8 SUB-ASSEMBLY CLOSE-UPS
    # -------------------------------------------------------------------------
    panels = [
        ("tmp_p1.png", ["arm_skin_shell"],                                            (0.95, 0.78, 1.12), (0.00, 0.00, 1.02), "1. SOLID FIST + WRIST-STOP SHELL"),
        ("tmp_p2.png", ["forearm_hollow_chassis"],                                    (0.72, 0.46, 1.04), (0.00, 0.00, 1.00), "2. QUIET WRIST-BOUNDED DARK BAY"),
        ("tmp_p3.png", ["skin_door_front", "skin_door_back", "hinge_front", "hinge_back"], (0.86, 0.64, 1.04), (0.10, 0.00, 1.00), "3. TILTED DOORS + CENTER HINGES"),
        ("tmp_p4.png", ["forearm_hollow_chassis", "hinge_front", "hinge_back"],       (0.84, 0.62, 1.04), (0.08, 0.00, 1.00), "4. CENTRAL HINGE ARMS + BRASS PIN"),
        ("tmp_p5.png", ["claws_assembly"],                                            (1.65, 1.35, 0.65), (0.16, 0.00, 0.60), "5. 3X OUTWARD-ANGLED BONE CLAWS"),
        ("tmp_p6.png", ["forearm_hollow_chassis", "hinge_front", "hinge_back", "claws_assembly"], (1.68, 1.38, 0.70), (0.16, 0.00, 0.64), "6. FULL V8 HARDWARE CORE"),
    ]
    pfiles, plabels = [], []
    for fname, grp_list, cam_loc, cam_tgt, lbl in panels:
        ren.reset_scene(res_x=580, res_y=520, samples=26)
        mat_v8, _, mat_sk, _, _, _ = make_v8_mats()
        ov = v8_builder.V8_STAGE_OVERRIDES["deployed"]
        ren.load_bbmodel_as_group_objects(bb_data, mat_v8, mat_sk, prefix="V8P", only_groups=set(grp_list), group_overrides=ov)
        ren.aim_camera(loc=cam_loc, target=cam_tgt, lens=48.0)
        p = os.path.join(V8_RENDERS, fname)
        ren.render_to(p); pfiles.append(p); plabels.append(lbl)
    ren.compose_grid(
        pfiles, 3, 2,
        os.path.join(V8_RENDERS, "v8_04_parts_closeup.png"),
        banner_title="V8 MODULAR SUB-ASSEMBLIES - SOLID FIST + CENTER HINGE + ANGLED CLAWS",
        tile_labels=plabels,
    )

    # -------------------------------------------------------------------------
    # SHOT 5: V8 1ST-PERSON IN-GAME POV (70 DEG FOV)
    # -------------------------------------------------------------------------
    ren.reset_scene(res_x=1280, res_y=720, samples=32, bg_rgb=(0.10, 0.13, 0.18))
    mat_v8, _, mat_sk, mat_sl, _, _ = make_v8_mats()

    r_objs = ren.add_exported_v6_claws("FP_R", (0, 0, 0), "deployed", v8_exp, mat_sk, mat_sl, mat_v8)
    r_pivot = bpy.data.objects.new("FP_RightPivot", None)
    r_pivot.location = Vector((0.54, 0.14, 1.18))
    bpy.context.collection.objects.link(r_pivot)
    for o in r_objs:
        o.location = Vector((0.0, 0.0, -1.375))
        o.parent = r_pivot
    r_pivot.rotation_euler = Euler((math.radians(96), math.radians(-102), math.radians(10)), "XYZ")

    l_objs = ren.add_exported_v6_claws("FP_L", (0, 0, 0), "deployed", v8_exp, mat_sk, mat_sl, mat_v8)
    l_pivot = bpy.data.objects.new("FP_LeftPivot", None)
    l_pivot.location = Vector((-0.54, 0.14, 1.18))
    bpy.context.collection.objects.link(l_pivot)
    for o in l_objs:
        o.location = Vector((0.0, 0.0, -1.375))
        o.parent = l_pivot
    l_pivot.scale = Vector((-1.0, 1.0, 1.0))
    l_pivot.rotation_euler = Euler((math.radians(96), math.radians(102), math.radians(-10)), "XYZ")

    cam = ren.aim_camera(loc=(0.0, -0.02, 1.62), target=(0.0, 1.8, 1.38), lens=24.0)
    cam.data.sensor_fit = "VERTICAL"
    cam.data.angle = math.radians(70.0)
    p_fp = os.path.join(V8_RENDERS, "tmp_v8_fp.png")
    ren.render_to(p_fp)
    w, h, buf = ren.load_png_rgba(p_fp)
    cx, cy = w // 2, h // 2
    ren.draw_rect(buf, w, h, cx - 10, cy - 1, 21, 3, (255, 255, 255, 180))
    ren.draw_rect(buf, w, h, cx - 1, cy - 10, 3, 21, (255, 255, 255, 180))
    ren.draw_rect(buf, w, h, 0, 0, w, 48, (18, 22, 28, 215))
    ren.draw_rect(buf, w, h, 0, 45, w, 3, (215, 170, 94, 255))
    ren.draw_text(buf, w, h, 22, 15, "V8 1ST-PERSON POV (SOLID FIST + TILTED HINGED DOORS + ANGLED BONE CLAWS)", scale=2, color=(244, 238, 220, 255))
    ren.save_png_rgba_buf(os.path.join(V8_RENDERS, "v8_05_first_person.png"), w, h, buf)

    for fn in os.listdir(V8_RENDERS):
        if fn.startswith("tmp_") and fn.endswith(".png"):
            try:
                os.remove(os.path.join(V8_RENDERS, fn))
            except OSError:
                pass
    print("[ALL V8 RENDERS COMPLETE]", flush=True)


if __name__ == "__main__":
    main()
