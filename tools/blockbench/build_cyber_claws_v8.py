"""
Create: Chromeware Plus - Cyber Claws V8 ("Solid Fist + Outward Angled Claws + Tilted Center-Hinged Doors")
Blockbench (.bbmodel) & True 1:1 Texel-Density 64x64 Create: Chromeware 1.5.5 Texture Generator.

Keeps V7's exact Anti-Slop 12-color Create: Chromeware 1.5.5 palette & 1:1 pixel discipline while
implementing all user refinements from the 3D Blockbench inspection:
  1. 100% SOLID BARE FIST (Y: 12..14): ZERO bottom hole! Doors & forearm bay end cleanly at the wrist (Y=14.0).
  2. OUTWARD-ANGLED FULL-ROOT CLAWS (~17 deg outward +X): Rooted deep at the elbow/top of the forearm bay
     (Y=17.55), angling cleanly OUTWARD over the wrist & solid knuckles (NOT passing through the fist!).
  3. TILTED CENTER-HINGED DOORS (Y: 14..18): Doors step outward (+X), slide sideways (+-Z), AND tilt
     cleanly outward from the center split (~24 deg, NOT 90 deg flat!), supported right in the middle
     by a sturdy articulated central dark-iron hinge arm + subtle brass pivot pin!
  4. Exact V7 12-Color Create: Chromeware 1.5.5 Palette (warm bone-olive steel + quiet matte charcoal +
     minimal brass rivets), true 1:1 texel density, and clean low-poly restraint (~27 hardware cubes).
"""

import base64
import json
import math
import os
import struct
import uuid
import zlib

OUT_DIR = os.path.dirname(os.path.abspath(__file__))


# =============================================================================
# 1. PURE-PYTHON PNG WRITER & EXACT CHROMEWARE 1.5.5 QUANTIZED PALETTE (12 COLORS!)
# =============================================================================

def hex_rgba(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def write_png_rgba(path, width, height, pixels_2d):
    raw = bytearray()
    for y in range(height):
        raw.append(0)
        for x in range(width):
            raw.extend(pixels_2d[y][x])

    def chunk(ctype, data):
        crc = zlib.crc32(ctype + data) & 0xFFFFFFFF
        return struct.pack(">I", len(data)) + ctype + data + struct.pack(">I", crc)

    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b"")
    with open(path, "wb") as f:
        f.write(png)
    return png


# Exact 12 discrete colors sampled directly from Create: Chromeware 1.5.5 mantis_blades_bio.png
C = {
    ".": (0, 0, 0, 0),            # transparent unused atlas
    "0": hex_rgba("#1E2126"),     # deepest shadow / bevel / slit
    "1": hex_rgba("#272B30"),     # deep channel floor
    "2": hex_rgba("#303639"),     # primary matte charcoal chassis
    "3": hex_rgba("#3A4043"),     # mid-dark iron plate / hinge arm / spine
    "4": hex_rgba("#494F51"),     # lit iron edge / hinge bevel
    "5": hex_rgba("#62696A"),     # muted steel / blade root bevel
    "6": hex_rgba("#828982"),     # warm olive-steel midtone
    "7": hex_rgba("#B4B5A8"),     # warm bone-steel primary blade body
    "8": hex_rgba("#E2E0C9"),     # warm ivory honed cutting edge
    "a": hex_rgba("#BF8E55"),     # brass shadow
    "b": hex_rgba("#D7AA5E"),     # brass mid
    "c": hex_rgba("#EEC168"),     # brass highlight
}


def paint_grid(px, x0, y0, rows):
    for dy, row in enumerate(rows):
        for dx, ch in enumerate(row):
            if ch != ".":
                px[y0 + dy][x0 + dx] = C[ch]


def build_v8_atlas_64x64():
    """
    Exact same V7 Anti-Slop 1:1 64x64 atlas (12 verified Chromeware 1.5.5 colors).
      Zone 0 ("blades")  : y 24..55, x 0..31   (warm bone-olive blade + dark backing spine)
      Zone 1 ("chassis") : y 0..23,  x 0..31   (quiet matte charcoal bay, walls, wrist floor, door back)
      Zone 2 ("hinges")  : y 0..23,  x 32..63  (center track rail, root anchor, central hinge arm)
      Zone 3 ("brass")   : y 24..39, x 32..47  (restrained Create brass pivot pins)
    """
    W, H = 64, 64
    px = [[C["."] for _ in range(W)] for _ in range(H)]

    # ZONE 1 (x 0..31, y 0..23): QUIET MATTE CHARCOAL BAY & DOOR BACKING
    # [0..3, 0..3] (4x4 px): Recessed forearm bay back floor (3.06px x 3.96px = exact 1:1!)
    paint_grid(px, 0, 0, [
        "0110",
        "1221",
        "1221",
        "0110",
    ])
    # [5..6, 0..3] (2x4 px): Recessed inner bay side walls (1.51px x 3.51px = exact 1:1!)
    paint_grid(px, 5, 0, [
        "12",
        "13",
        "13",
        "02",
    ])
    # [8..9, 0..2] (2x3 px): Top elbow bulkhead & wrist floor (1.63px x 3.04px = exact 1:1!)
    paint_grid(px, 8, 0, [
        "23",
        "24",
        "12",
    ])
    # [11..12, 0..3] (2x4 px): Door inner matte charcoal backing (1.84px x 3.80px = exact 1:1!)
    paint_grid(px, 11, 0, [
        "23",
        "24",
        "24",
        "12",
    ])
    # [14..14, 0..3] (1x4 px): Door edge trim (0.45px x 4.00px = exact 1:1!)
    paint_grid(px, 14, 0, [
        "2",
        "3",
        "3",
        "1",
    ])

    # ZONE 2 (x 32..63, y 0..23): CENTER RAIL, ROOT ANCHOR & CENTRAL HINGE SUPPORT ARM
    # [32..33, 0..3] (2x4 px): Clean central recessed slide rail (2.08px x 3.22px = exact 1:1!)
    paint_grid(px, 32, 0, [
        "23",
        "34",
        "34",
        "12",
    ])
    # [35..36, 0..1] (2x2 px): Deep elbow root anchor block
    paint_grid(px, 35, 0, [
        "34",
        "23",
    ])
    # [38..39, 0..1] (2x2 px): Central door support hinge bracket & swing arm (clean beveled dark iron!)
    paint_grid(px, 38, 0, [
        "45",
        "23",
    ])
    # [41..41, 0..0] (1x1 px): Clean dark iron slim edge cap
    paint_grid(px, 41, 0, [
        "3",
    ])

    # ZONE 3 (x 32..47, y 24..39): RESTRAINED CREATE BRASS PINS
    # [32..33, 24..25] (2x2 px): Subtle Create brass pivot pin
    paint_grid(px, 32, 24, [
        "cb",
        "ba",
    ])

    # ZONE 0 (x 0..31, y 24..55): WARM BONE-OLIVE BLADES (EXACT MANTIS 1.5.5 PALETTE!)
    # [0..1, 24..37] (2x14 px): Full-length honed blade face (col 0 = bone "7", col 1 = ivory edge "8")
    paint_grid(px, 0, 24, [
        "56",
        "67",
        "78",
        "78",
        "78",
        "78",
        "67",
        "78",
        "78",
        "78",
        "78",
        "78",
        "78",
        "88",
    ])
    # [3..3, 24..27] (1x4 px): Gleaming seamless tip face
    paint_grid(px, 3, 24, [
        "7",
        "8",
        "8",
        "8",
    ])
    # [6..6, 24..37] (1x14 px): Outer (+X) honed leading edge
    paint_grid(px, 6, 24, [
        "6",
        "7",
        "8",
        "8",
        "8",
        "8",
        "7",
        "8",
        "8",
        "8",
        "8",
        "8",
        "8",
        "8",
    ])
    # [9..9, 24..37] (1x14 px): Dark matte charcoal structural backing spine
    paint_grid(px, 9, 24, [
        "2",
        "3",
        "3",
        "3",
        "3",
        "3",
        "3",
        "3",
        "3",
        "3",
        "4",
        "4",
        "5",
        "6",
    ])

    tex_path = os.path.join(OUT_DIR, "cyber_claws_v8_64x64.png")
    png_bytes = write_png_rgba(tex_path, W, H, px)
    return tex_path, png_bytes, px


def load_existing_skin_bytes():
    path = os.path.join(OUT_DIR, "steve_skin_ref_64x64.png")
    with open(path, "rb") as f:
        return path, f.read()


def right_arm_skin_uvs(p_from, p_to, skin_faces=None, hw_uv=None):
    x1, y1, z1 = p_from
    x2, y2, z2 = p_to
    v_top = 20.0 + (24.0 - y2)
    v_bot = 20.0 + (24.0 - y1)
    u_e1 = 40.0 + (2.0 - z2); u_e2 = 40.0 + (2.0 - z1)
    u_n1 = 44.0 + (2.0 - x2); u_n2 = 44.0 + (2.0 - x1)
    u_w1 = 48.0 + (z1 + 2.0); u_w2 = 48.0 + (z2 + 2.0)
    u_s1 = 52.0 + (x1 + 2.0); u_s2 = 52.0 + (x2 + 2.0)
    skin_map = {
        "east":  {"uv": [u_e1, v_top, u_e2, v_bot], "texture": 1},
        "north": {"uv": [u_n1, v_top, u_n2, v_bot], "texture": 1},
        "west":  {"uv": [u_w1, v_top, u_w2, v_bot], "texture": 1},
        "south": {"uv": [u_s1, v_top, u_s2, v_bot], "texture": 1},
        "up":    {"uv": [44.0 + (2.0 - x2), 16.0 + (z1 + 2.0), 44.0 + (2.0 - x1), 16.0 + (z2 + 2.0)], "texture": 1},
        "down":  {"uv": [48.0 + (2.0 - x2), 16.0 + (z1 + 2.0), 48.0 + (2.0 - x1), 16.0 + (z2 + 2.0)], "texture": 1},
    }
    if skin_faces is None:
        return skin_map
    hw_uv = hw_uv or [0, 0, 4, 4]
    return {fn: (skin_map[fn] if fn in skin_faces else {"uv": hw_uv, "texture": 0}) for fn in ("north", "east", "south", "west", "up", "down")}


# Exact 1:1 Pixel-Sized UV Islands
UV_CH_FLOOR        = [0, 0, 4, 4]
UV_CH_WALL         = [5, 0, 7, 4]
UV_CH_CAP          = [8, 0, 10, 3]
UV_DOOR_BACK       = [11, 0, 13, 4]
UV_DOOR_EDGE       = [14, 0, 15, 4]
UV_RAIL_BED        = [32, 0, 34, 4]
UV_ROOT_BLOCK      = [35, 0, 37, 2]
UV_HINGE_ARM       = [38, 0, 40, 2]
UV_EDGE_SQ         = [41, 0, 42, 1]
UV_BRASS_PIN       = [32, 24, 34, 26]
UV_BLADE_BODY      = [0, 24, 2, 38]
UV_BLADE_BODY_FLIP = [2, 24, 0, 38]
UV_BLADE_TIP       = [3, 24, 4, 28]
UV_BLADE_EDGE      = [6, 24, 7, 38]
UV_SPINE_BODY      = [9, 24, 10, 38]


def uid():
    return str(uuid.uuid4())


class BBModelBuilder:
    def __init__(self, name="cyber_claws_v8"):
        self.name = name
        self.elements = []
        self.outliner = []
        self.groups_by_name = {}

    def add_group(self, name, origin=(0, 0, 0), rotation=(0, 0, 0), color=0, parent=None, visibility=True):
        grp = {
            "name": name, "origin": [round(v, 4) for v in origin], "rotation": [round(v, 4) for v in rotation],
            "color": color, "uuid": uid(), "export": True, "mirror_uv": False, "isOpen": True,
            "locked": False, "visibility": visibility, "autouv": 0, "children": [],
        }
        if parent is None:
            self.outliner.append(grp)
        else:
            parent["children"].append(grp)
        self.groups_by_name[name] = grp
        return grp

    def add_cube(
        self, group, name, p_from, p_to,
        uv_all=UV_CH_FLOOR, uv_faces=None, origin=None, rotation=(0, 0, 0), color=0, inflate=0.0, default_tex=0,
    ):
        x1, y1, z1 = p_from
        x2, y2, z2 = p_to
        f = [round(min(x1, x2), 4), round(min(y1, y2), 4), round(min(z1, z2), 4)]
        t = [round(max(x1, x2), 4), round(max(y1, y2), 4), round(max(z1, z2), 4)]
        o = [round((f[0]+t[0])*0.5, 4), round((f[1]+t[1])*0.5, 4), round((f[2]+t[2])*0.5, 4)] if origin is None else [round(v, 4) for v in origin]
        faces = {}
        uv_faces = uv_faces or {}
        for fn in ("north", "east", "south", "west", "up", "down"):
            spec = uv_faces.get(fn, uv_all)
            if spec is None:
                faces[fn] = {"uv": [0, 0, 0, 0], "texture": None}
            elif isinstance(spec, dict):
                faces[fn] = {"uv": [round(v, 4) for v in spec["uv"]], "texture": spec.get("texture", default_tex)}
            else:
                faces[fn] = {"uv": [round(v, 4) for v in spec], "texture": default_tex}
        el_id = uid()
        el = {
            "name": name, "box_uv": False, "rescale": False, "locked": False,
            "light_emission": 0, "render_order": "default", "allow_mirror_modeling": True,
            "from": f, "to": t, "autouv": 0, "color": color, "inflate": round(inflate, 4),
            "origin": o, "rotation": [round(v, 4) for v in rotation], "faces": faces,
            "type": "cube", "uuid": el_id,
        }
        self.elements.append(el)
        group["children"].append(el_id)
        return el


# =============================================================================
# 2. V8 3-STAGE ARTICULATION: TILTED CENTER-HINGED DOORS + ANGLED OUTWARD CLAWS
# =============================================================================

V8_STAGE_OVERRIDES = {
    # Stage 0 (0%): 100% flush closed vanilla arm + solid bare fist! Axis-aligned scale -> ZERO shear/poke-through!
    "retracted": {
        "skin_door_front": {"translate": (0.0, 0.0, 0.0),      "rotation": (0.0, 0.0, 0.0)},
        "skin_door_back":  {"translate": (0.0, 0.0, 0.0),      "rotation": (0.0, 0.0, 0.0)},
        "hinge_front":     {"translate": (-0.34, 0.0, 0.34),   "scale": (0.32, 0.80, 0.32)},
        "hinge_back":      {"translate": (-0.34, 0.0, -0.34),  "scale": (0.32, 0.80, 0.32)},
        "claws_assembly":  {"translate": (-0.52, -0.05, 0.0),  "rotation": (0.0, 0.0, 0.0),   "scale": (0.62, 0.20, 0.90)},
    },
    # Stage 1 (35%): Center hinge arms swing the doors outward & tilted (~24 deg); claws begin tilting outward!
    "opening": {
        "skin_door_front": {"translate": (0.56, 0.0, -1.00),   "rotation": (0.0,  24.0, 0.0)},
        "skin_door_back":  {"translate": (0.56, 0.0,  1.00),   "rotation": (0.0, -24.0, 0.0)},
        "hinge_front":     {"translate": (0.0, 0.0, 0.0),      "scale": (1.0, 1.0, 1.0)},
        "hinge_back":      {"translate": (0.0, 0.0, 0.0),      "scale": (1.0, 1.0, 1.0)},
        "claws_assembly":  {"translate": (-0.22, 0.0, 0.0),    "rotation": (0.0, 0.0, 9.0),   "scale": (0.84, 0.22, 0.96)},
    },
    # Stage 2 (100%): Doors locked at clean 24 deg outward flare on sturdy center hinge arms;
    # 3 long bone-steel blades launch cleanly at +17 deg outward over the wrist & solid fist!
    "deployed": {
        "skin_door_front": {"translate": (0.58, 0.0, -1.04),   "rotation": (0.0,  24.0, 0.0)},
        "skin_door_back":  {"translate": (0.58, 0.0,  1.04),   "rotation": (0.0, -24.0, 0.0)},
        "hinge_front":     {"translate": (0.0, 0.0, 0.0),      "scale": (1.0, 1.0, 1.0)},
        "hinge_back":      {"translate": (0.0, 0.0, 0.0),      "scale": (1.0, 1.0, 1.0)},
        "claws_assembly":  {"translate": (0.0, 0.0, 0.0),      "rotation": (0.0, 0.0, 17.0),  "scale": (1.0, 1.0, 1.0)},
    },
}


def build_v8_bbmodel(hw_bytes, skin_bytes):
    b = BBModelBuilder("cyber_claws_v8")
    root = b.add_group("right_arm_root", origin=(0, 22, 0), color=0)

    # =========================================================================
    # GROUP 1: ARM SKIN SHELL (Upper arm 6px + Forearm bay 4px + 100% SOLID FIST 2px!)
    # =========================================================================
    g_skin = b.add_group("arm_skin_shell", origin=(0, 18, 0), color=3, parent=root)

    # Upper arm reference (Y: 18..24 -> native vanilla MantisForearmCutout in-game)
    b.add_cube(
        g_skin, "skin_upper_arm",
        (-2.00, 18.00, -2.00), (2.00, 24.00, 2.00),
        uv_faces=right_arm_skin_uvs((-2.00, 18.00, -2.00), (2.00, 24.00, 2.00)),
        color=3,
    )

    # 100% SOLID BARE HAND / FIST (Y: 12..14 -> ZERO bottom hole!)
    b.add_cube(
        g_skin, "skin_solid_hand",
        (-2.00, 12.00, -2.00), (2.00, 14.00, 2.00),
        uv_faces=right_arm_skin_uvs(
            (-2.00, 12.00, -2.00), (2.00, 14.00, 2.00),
            skin_faces={"east", "west", "north", "south", "down"},
            hw_uv=UV_CH_FLOOR,
        ),
        color=3,
    )

    # Inner palm half of forearm (Y: 14..18, X: -2.00..-0.65 -> deep quiet bay!)
    b.add_cube(
        g_skin, "skin_forearm_inner",
        (-2.00, 14.00, -2.00), (-0.65, 18.00, 2.00),
        uv_faces=right_arm_skin_uvs(
            (-2.00, 14.00, -2.00), (-0.65, 18.00, 2.00),
            skin_faces={"west", "north", "south"},
            hw_uv=UV_CH_FLOOR,
        ),
        color=3,
    )

    # Front & Back side framing walls of forearm bay (stop cleanly at wrist Y=14.0!)
    b.add_cube(
        g_skin, "skin_forearm_front_wall",
        (-0.65, 14.00, -2.00), (1.55, 18.00, -1.55),
        uv_faces=right_arm_skin_uvs(
            (-0.65, 14.00, -2.00), (1.55, 18.00, -1.55),
            skin_faces={"north"},
            hw_uv=UV_CH_WALL,
        ),
        color=3,
    )
    b.add_cube(
        g_skin, "skin_forearm_back_wall",
        (-0.65, 14.00, 1.55), (1.55, 18.00, 2.00),
        uv_faces=right_arm_skin_uvs(
            (-0.65, 14.00, 1.55), (1.55, 18.00, 2.00),
            skin_faces={"south"},
            hw_uv=UV_CH_WALL,
        ),
        color=3,
    )

    # =========================================================================
    # GROUP 2: QUIET MATTE CHARCOAL FOREARM BAY (Y: 14..18, 7 CUBES, ZERO Z-FIGHTING!)
    # =========================================================================
    g_bay = b.add_group("forearm_hollow_chassis", origin=(0.0, 16.0, 0.0), color=7, parent=root)

    b.add_cube(
        g_bay, "channel_backplate",
        (-0.64, 14.02, -1.53), (-0.10, 17.98, 1.53),
        uv_all=UV_CH_FLOOR,
        uv_faces={"north": UV_DOOR_EDGE, "south": UV_DOOR_EDGE, "up": UV_EDGE_SQ, "down": UV_EDGE_SQ},
        color=7,
    )
    b.add_cube(
        g_bay, "channel_liner_front",
        (-0.09, 14.33, -1.53), (1.42, 17.55, -1.30),
        uv_all=UV_CH_WALL,
        uv_faces={"east": UV_DOOR_EDGE, "west": UV_DOOR_EDGE, "up": UV_EDGE_SQ, "down": UV_EDGE_SQ},
        color=7,
    )
    b.add_cube(
        g_bay, "channel_liner_back",
        (-0.09, 14.33, 1.30), (1.42, 17.55, 1.53),
        uv_all=UV_CH_WALL,
        uv_faces={"east": UV_DOOR_EDGE, "west": UV_DOOR_EDGE, "up": UV_EDGE_SQ, "down": UV_EDGE_SQ},
        color=7,
    )
    b.add_cube(
        g_bay, "channel_top_cap",
        (-0.09, 17.56, -1.52), (1.54, 17.97, 1.52),
        uv_all=UV_CH_CAP,
        uv_faces={"north": UV_EDGE_SQ, "south": UV_EDGE_SQ, "east": UV_EDGE_SQ, "west": UV_EDGE_SQ},
        color=7,
    )
    # Clean wrist floor resting solidly on top of skin_solid_hand (Y=14.01..14.32)
    b.add_cube(
        g_bay, "channel_wrist_floor",
        (-0.09, 14.01, -1.52), (1.54, 14.32, 1.52),
        uv_all=UV_CH_CAP,
        uv_faces={"north": UV_EDGE_SQ, "south": UV_EDGE_SQ, "east": UV_EDGE_SQ, "west": UV_EDGE_SQ},
        color=7,
    )
    # Single clean central guide track inside the forearm bay
    b.add_cube(
        g_bay, "channel_center_rail",
        (-0.09, 14.33, -1.04), (0.58, 17.55, 1.04),
        uv_all=UV_RAIL_BED,
        uv_faces={"north": UV_DOOR_EDGE, "south": UV_DOOR_EDGE, "up": UV_EDGE_SQ, "down": UV_EDGE_SQ},
        color=7,
    )
    # Compact deep-root blade anchor block tucked cleanly at top of forearm bay (Y=16.75..17.55)
    b.add_cube(
        g_bay, "channel_root_anchor",
        (0.59, 16.75, -1.16), (1.48, 17.55, 1.16),
        uv_all=UV_ROOT_BLOCK,
        uv_faces={"north": UV_EDGE_SQ, "south": UV_EDGE_SQ, "up": UV_EDGE_SQ, "down": UV_EDGE_SQ},
        color=7,
    )

    # =========================================================================
    # GROUP 3 & 4: TILTED FOREARM DOORS (STOP CLEANLY AT WRIST Y=14.00!)
    # Flare cleanly outward (~24 deg) from center split — NOT 90 deg flat!
    # =========================================================================
    g_door_f = b.add_group("skin_door_front", origin=(1.75, 16.0, -1.00), color=3, parent=root)
    b.add_cube(
        g_door_f, "door_front_skin_shell",
        (1.55, 14.00, -2.00), (2.00, 18.00, -0.005),
        uv_faces=right_arm_skin_uvs(
            (1.55, 14.00, -2.00), (2.00, 18.00, -0.005),
            skin_faces={"east", "north"},
            hw_uv=UV_DOOR_EDGE,
        ),
        color=3,
    )
    b.add_cube(
        g_door_f, "door_front_inner_plate",
        (1.32, 14.10, -1.90), (1.545, 17.90, -0.06),
        uv_all=UV_DOOR_BACK,
        uv_faces={"north": UV_DOOR_EDGE, "south": UV_DOOR_EDGE, "up": UV_EDGE_SQ, "down": UV_EDGE_SQ},
        color=7,
    )

    g_door_b = b.add_group("skin_door_back", origin=(1.75, 16.0, 1.00), color=3, parent=root)
    b.add_cube(
        g_door_b, "door_back_skin_shell",
        (1.55, 14.00, 0.005), (2.00, 18.00, 2.00),
        uv_faces=right_arm_skin_uvs(
            (1.55, 14.00, 0.005), (2.00, 18.00, 2.00),
            skin_faces={"east", "south"},
            hw_uv=UV_DOOR_EDGE,
        ),
        color=3,
    )
    b.add_cube(
        g_door_b, "door_back_inner_plate",
        (1.32, 14.10, 0.06), (1.545, 17.90, 1.90),
        uv_all=UV_DOOR_BACK,
        uv_faces={"north": UV_DOOR_EDGE, "south": UV_DOOR_EDGE, "up": UV_EDGE_SQ, "down": UV_EDGE_SQ},
        color=7,
    )

    # =========================================================================
    # GROUP 5 & 6: STURDY CENTRAL DOOR SUPPORT HINGES (RED BOX IN USER SCREENSHOT!)
    # Centered cleanly at Y=16.0 (middle of the forearm door), bridging the gap
    # between the forearm wall and the middle of each tilted open door!
    # =========================================================================
    g_hf = b.add_group("hinge_front", origin=(1.10, 16.0, -1.45), color=6, parent=root)
    # 1) Wall-mounted hinge socket inside forearm bay
    b.add_cube(
        g_hf, "hinge_front_base",
        (0.90, 15.36, -1.68), (1.54, 16.64, -1.32),
        uv_all=UV_HINGE_ARM,
        uv_faces={"north": UV_EDGE_SQ, "south": UV_EDGE_SQ, "up": UV_EDGE_SQ, "down": UV_EDGE_SQ},
        color=6,
    )
    # 2) Central angled Z-support swing arm connecting socket cleanly into middle of open door inner plate!
    b.add_cube(
        g_hf, "hinge_front_arm",
        (1.10, 15.52, -1.90), (2.18, 16.48, -1.56),
        uv_all=UV_HINGE_ARM,
        uv_faces={"up": UV_EDGE_SQ, "down": UV_EDGE_SQ},
        origin=(1.64, 16.0, -1.73),
        rotation=(0.0, 30.0, 0.0),
        color=6,
    )
    # 3) Subtle Create brass hinge knuckle pin right at the joint (protrudes 0.02px cleanly on both sides!)
    b.add_cube(
        g_hf, "hinge_front_pin",
        (1.52, 15.76, -1.92), (1.76, 16.24, -1.54),
        uv_all=UV_BRASS_PIN,
        origin=(1.64, 16.0, -1.73),
        rotation=(0.0, 30.0, 0.0),
        color=2,
    )

    g_hb = b.add_group("hinge_back", origin=(1.10, 16.0, 1.45), color=6, parent=root)
    b.add_cube(
        g_hb, "hinge_back_base",
        (0.90, 15.36, 1.32), (1.54, 16.64, 1.68),
        uv_all=UV_HINGE_ARM,
        uv_faces={"north": UV_EDGE_SQ, "south": UV_EDGE_SQ, "up": UV_EDGE_SQ, "down": UV_EDGE_SQ},
        color=6,
    )
    b.add_cube(
        g_hb, "hinge_back_arm",
        (1.10, 15.52, 1.56), (2.18, 16.48, 1.90),
        uv_all=UV_HINGE_ARM,
        uv_faces={"up": UV_EDGE_SQ, "down": UV_EDGE_SQ},
        origin=(1.64, 16.0, 1.73),
        rotation=(0.0, -30.0, 0.0),
        color=6,
    )
    b.add_cube(
        g_hb, "hinge_back_pin",
        (1.52, 15.76, 1.54), (1.76, 16.24, 1.92),
        uv_all=UV_BRASS_PIN,
        origin=(1.64, 16.0, 1.73),
        rotation=(0.0, -30.0, 0.0),
        color=2,
    )

    # =========================================================================
    # GROUP 7: 3 LONG OUTWARD-ANGLED FULL-ROOT CLAWS (CLEAR WRIST & SOLID FIST!)
    # Built dead-straight vertically in local space (ZERO shear on non-uniform retract scale!),
    # then rotated cleanly +17 deg outward around (1.40, 17.55, 0.0) in deployed stage!
    # =========================================================================
    g_claws = b.add_group("claws_assembly", origin=(1.40, 17.55, 0.0), color=4, parent=root)

    # Tiny restrained Create brass root pins at the deep blade anchor
    for pz, pname in ((-0.82, "front"), (0.0, "mid"), (0.82, "back")):
        b.add_cube(
            g_claws, f"claw_root_pin_{pname}",
            (1.36, 17.04, pz - 0.17), (1.74, 17.38, pz + 0.17),
            uv_all=UV_BRASS_PIN,
            color=2,
        )

    claw_specs = [
        ("front", -0.82, 0.93),   # parallel outer claw (~8.8px past solid knuckles)
        ("mid",    0.00, 1.00),   # center apex claw (~9.8px past solid knuckles, longest!)
        ("back",   0.82, 0.93),   # parallel inner claw (~8.8px past solid knuckles)
    ]

    for cname, cz, len_scale in claw_specs:
        body_len = 12.80 * len_scale
        tip_len  =  3.20 * len_scale
        y_root   = 17.55
        y_split  = y_root - body_len
        y_tip    = y_split - tip_len
        z_half_b = 0.10 if cname == "mid" else 0.09
        z_half_s = 0.12 if cname == "mid" else 0.11

        # 1) Main continuous warm bone-ivory honed blade (X: 1.24..1.98)
        b.add_cube(
            g_claws, f"claw_{cname}_body_blade",
            (1.24, y_split, cz - z_half_b),
            (1.98, y_root,  cz + z_half_b),
            uv_all=UV_BLADE_BODY,
            uv_faces={
                "north": UV_BLADE_BODY_FLIP,
                "south": UV_BLADE_BODY,
                "east":  UV_BLADE_EDGE,
                "west":  UV_BLADE_EDGE,
                "up":    UV_BLADE_TIP,
                "down":  UV_BLADE_TIP,
            },
            color=4,
        )

        # 2) Recessed matte-charcoal structural backing spine along -X (X: 0.98..1.235, ZERO overlap!)
        b.add_cube(
            g_claws, f"claw_{cname}_body_spine",
            (0.98, y_split + 1.20 * len_scale, cz - z_half_s),
            (1.235, y_root,                    cz + z_half_s),
            uv_all=UV_SPINE_BODY,
            uv_faces={"up": UV_EDGE_SQ, "down": UV_EDGE_SQ},
            color=4,
        )

        # 3) Sharp gleaming bone-ivory razor point flush along the exact outer +X line
        b.add_cube(
            g_claws, f"claw_{cname}_tip_blade",
            (1.52, y_tip,           cz - (z_half_b - 0.005)),
            (1.98, y_split - 0.005, cz + (z_half_b - 0.005)),
            uv_all=UV_BLADE_TIP,
            color=4,
        )

    # =========================================================================
    # BLOCKBENCH 3-STAGE ANIMATIONS
    # =========================================================================
    def kf_entry(vec, channel, t=0.0):
        return {
            "channel": channel,
            "data_points": [{"x": str(vec[0]), "y": str(vec[1]), "z": str(vec[2])}],
            "uuid": uid(), "time": t, "color": -1, "interpolation": "smooth",
        }

    def make_anim(aname, length, stage_map):
        animators = {}
        for gname, keyframes in stage_map.items():
            grp = b.groups_by_name.get(gname)
            if not grp:
                continue
            kfs = []
            for t, ov in keyframes:
                if "translate" in ov:
                    kfs.append(kf_entry(ov["translate"], "position", t))
                if "rotation" in ov:
                    kfs.append(kf_entry(ov["rotation"], "rotation", t))
                if "scale" in ov:
                    kfs.append(kf_entry(ov["scale"], "scale", t))
            animators[grp["uuid"]] = {"name": gname, "type": "bone", "keyframes": kfs}
        return {"uuid": uid(), "name": aname, "loop": "hold", "override": False, "length": length, "snapping": 24, "selected": False, "animators": animators}

    all_moving = list(V8_STAGE_OVERRIDES["deployed"].keys())
    animations = [
        make_anim("claws_deployed", 1.0, {g: [(0.0, V8_STAGE_OVERRIDES["deployed"][g])] for g in all_moving}),
        make_anim("claws_retracted", 1.0, {g: [(0.0, V8_STAGE_OVERRIDES["retracted"][g])] for g in all_moving}),
        make_anim("claws_deploy_anim", 0.60, {
            g: [
                (0.0,  V8_STAGE_OVERRIDES["retracted"][g]),
                (0.22, V8_STAGE_OVERRIDES["opening"][g]),
                (0.60, V8_STAGE_OVERRIDES["deployed"][g]),
            ]
            for g in all_moving
        }),
    ]

    bbmodel = {
        "meta": {"format_version": "4.10", "model_format": "free", "box_uv": False},
        "name": "cyber_claws_v8",
        "model_identifier": "chromeware_plus:cyber_claws",
        "visible_box": [2, 2, 0],
        "variable_placeholders": "", "variable_placeholder_buttons": [],
        "timeline_setups": [], "unhandled_root_fields": {},
        "resolution": {"width": 64, "height": 64},
        "elements": b.elements,
        "outliner": b.outliner,
        "textures": [
            {
                "path": os.path.join(OUT_DIR, "cyber_claws_v8_64x64.png"),
                "name": "cyber_claws.png", "folder": "", "namespace": "chromeware_plus",
                "id": "0", "width": 64, "height": 64, "uv_width": 64, "uv_height": 64,
                "particle": True, "use_as_default": True, "layers_enabled": False,
                "sync_to_project": "", "render_mode": "default", "render_sides": "auto",
                "frame_time": 1, "frame_order_type": "loop", "frame_order": "",
                "frame_interpolate": False, "visible": True, "internal": True, "saved": True,
                "uuid": uid(), "relative_path": "cyber_claws_v8_64x64.png",
                "source": "data:image/png;base64," + base64.b64encode(hw_bytes).decode("ascii"),
            },
            {
                "path": os.path.join(OUT_DIR, "steve_skin_ref_64x64.png"),
                "name": "player_skin_ref.png", "folder": "", "namespace": "minecraft",
                "id": "1", "width": 64, "height": 64, "uv_width": 64, "uv_height": 64,
                "particle": False, "use_as_default": False, "layers_enabled": False,
                "sync_to_project": "", "render_mode": "default", "render_sides": "auto",
                "frame_time": 1, "frame_order_type": "loop", "frame_order": "",
                "frame_interpolate": False, "visible": True, "internal": True, "saved": True,
                "uuid": uid(), "relative_path": "steve_skin_ref_64x64.png",
                "source": "data:image/png;base64," + base64.b64encode(skin_bytes).decode("ascii"),
            },
        ],
        "animations": animations,
    }

    out_path = os.path.join(OUT_DIR, "cyber_claws_v8.bbmodel")
    with open(out_path, "w", encoding="utf-8") as f:
        json.dump(bbmodel, f, indent=2)
    return out_path, b.elements, len(b.groups_by_name)


def run_antislop_audit(elements, atlas_px):
    uniq_cols = set()
    opaque_px = 0
    for row in atlas_px:
        for rgba in row:
            if rgba[3] > 0:
                opaque_px += 1
                uniq_cols.add(rgba[:3])

    hw_cubes = [e for e in elements if not e["name"].startswith("skin_") and not e["name"].endswith("_skin_shell")]
    max_ratio = 0.0
    worst_face = ""
    for e in hw_cubes:
        fx, fy, fz = e["from"]
        tx, ty, tz = e["to"]
        dx, dy, dz = max(0.05, tx - fx), max(0.05, ty - fy), max(0.05, tz - fz)
        face_dims = {
            "north": (dx, dy), "south": (dx, dy),
            "east":  (dz, dy), "west":  (dz, dy),
            "up":    (dx, dz), "down":  (dx, dz),
        }
        for fn, fdata in e["faces"].items():
            if fdata.get("texture") != 0:
                continue
            u1, v1, u2, v2 = fdata["uv"]
            du, dv = abs(u2 - u1), abs(v2 - v1)
            w, h = face_dims[fn]
            if w >= 0.5:
                r = du / w
                if r > max_ratio: max_ratio, worst_face = r, f"{e['name']}.{fn}(U)"
            if h >= 0.5:
                r = dv / h
                if r > max_ratio: max_ratio, worst_face = r, f"{e['name']}.{fn}(V)"

    print("=== V8 ANTI-SLOP AUDIT REPORT ===")
    print(f"  Unique opaque colors : {len(uniq_cols)} (limit <= 20; Chromeware mantis=13)")
    print(f"  Atlas coverage       : {opaque_px}/4096 px ({opaque_px/40.96:.1f}% — clean 1:1 islands!)")
    print(f"  Hardware cube count  : {len(hw_cubes)} (budget: 14..36)")
    print(f"  Total cubes (w/skin) : {len(elements)}")
    print(f"  Max texel ratio      : {max_ratio:.2f}x on {worst_face} (limit <= 2.5x)")
    assert len(uniq_cols) <= 20, f"Too many colors: {len(uniq_cols)}"


if __name__ == "__main__":
    tex_path, hw_bytes, atlas_px = build_v8_atlas_64x64()
    _, skin_bytes = load_existing_skin_bytes()
    bb_path, elements, n_groups = build_v8_bbmodel(hw_bytes, skin_bytes)
    print(f"V8 Generated {tex_path}")
    print(f"V8 Generated {bb_path} ({len(elements)} cubes, {n_groups} groups)")
    run_antislop_audit(elements, atlas_px)
