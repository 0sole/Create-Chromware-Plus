"""
Headless / Startup .blend builder for Create: Chromeware Plus Full Arsenal Studio.
Builds separate ready-to-animate .blend projects for:
  - claws   -> tools/blender/cyber_claws_studio.blend
  - gorilla -> tools/blender/gorilla_arms_studio.blend
  - mantis  -> tools/blender/mantis_blades_studio.blend

Usage:
    blender --background --python tools/blender/build_blend.py -- --rig claws --save
    blender --background --python tools/blender/build_blend.py -- --all --save
"""

import os
import sys
import bpy

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
if SCRIPT_DIR not in sys.path:
    sys.path.insert(0, SCRIPT_DIR)

import chromeware_animator_addon as addon

RIG_FILES = {
    "claws": ("cyber_claws_studio.blend", "claws_inspect"),
    "gorilla": ("gorilla_arms_studio.blend", "gorilla_inspect"),
    "mantis": ("mantis_blades_studio.blend", "mantis_inspect"),
}


def build_one(rig_type, do_save):
    if rig_type not in RIG_FILES:
        rig_type = "claws"
    fname, default_clip = RIG_FILES[rig_type]

    # Start clean on --all multi-builds so rigs never cross-contaminate
    try:
        addon.unregister()
    except Exception:
        pass
    addon.register()

    # Embed add-on in text block with auto-register so opening the .blend activates Chromeware N-Panel!
    addon_path = os.path.join(SCRIPT_DIR, "chromeware_animator_addon.py")
    if os.path.isfile(addon_path):
        txt_name = "chromeware_animator_addon.py"
        if txt_name in bpy.data.texts:
            bpy.data.texts.remove(bpy.data.texts[txt_name])
        txt = bpy.data.texts.load(addon_path)
        txt.name = txt_name
        txt.use_module = True

    scene = bpy.context.scene
    scene.cw_project_root = addon.detect_project_root()
    scene.cw_rig_type = rig_type
    scene.cw_export_clip_name = default_clip
    addon.build_chromeware_scene(bpy.context, rig_type)

    if do_save:
        out_blend = os.path.join(SCRIPT_DIR, fname)
        bpy.ops.wm.save_as_mainfile(filepath=out_blend)
        print(f"[Chromeware Studio] Saved: {out_blend}")


def main():
    argv = sys.argv
    extra = argv[argv.index("--") + 1:] if "--" in argv else []
    rig_type = "claws"
    do_save = False
    do_all = False
    for i, tok in enumerate(extra):
        if tok == "--rig" and i + 1 < len(extra):
            rig_type = extra[i + 1]
        elif tok == "--save":
            do_save = True
        elif tok == "--all":
            do_all = True

    if do_all:
        for rt in ("claws", "gorilla", "mantis"):
            bpy.ops.wm.read_factory_settings(use_empty=False)
            build_one(rt, do_save=True)
    else:
        build_one(rig_type, do_save=do_save)


if __name__ == "__main__":
    main()
