---
name: mc-chromeware-modeling-art
description: >-
  Guide for designing, modeling, texturing, and animating Minecraft 1.21.1 items,
  3D cyberware arm meshes, Blockbench/CyberwareRig models, and Create-style pixel
  art for Create: Chromeware Plus. Use whenever creating or fixing 3D implant models,
  textures, item icons, UV maps, slim/wide arm variants, ImplantTint color maps, or
  PlayerAnimationLib animations.
---

# Minecraft & Create: Chromeware 3D Modeling, Texturing & Art Direction

Use this skill whenever creating, fixing, or critiquing **3D cyberware models**, **entity/item textures**, **UV maps**, **Blockbench exports**, or **PlayerAnimationLib animations** so they look 100% native to Minecraft, Create, and Create: Chromeware 1.5.5.

For exact player-skin UV tables (Steve/Alex, left/right, skin/sleeve), read [chromeware-palette-and-uvs.md](./references/chromeware-palette-and-uvs.md). For colors, use only [chromeware-155-verified-palettes.md](../mc-anti-slop-modeling/references/chromeware-155-verified-palettes.md) (local only; if it is missing, sample the installed mod).

## 1. The 5 Golden Rules (Why Addon Models Stick Out & How to Prevent It)

1. **Match Minecraft / Create Texel Density (CRITICAL):**
   - **Entity textures:** Use **`64×64`** (matching `entity_gorilla_arms_fist.png`, `entity_mantis_blades_bio.png`) or **`32×32`** — NEVER `128×128`!
   - **Item icons:** Always **`16×16`** (`textures/item/*.png`).
   - **Pixel density rule:** Aim for `1 texture pixel ≈ 1/16 to 1/32 block`. High-res 128×128 tiles mapped onto tiny sub-boxes create visual noise ("mixels") that immediately clashes with Minecraft.
2. **NO Procedural Java2D Noise/Stripes/Checkerboards:**
   - Never paint entity textures with `for` loops drawing `1px` borders, `(x+y)%4` carbon checkerboards, or mechanical banded stripes.
   - Use **flat, discrete palette tones** (3–5 per material) with deliberate 1px edge highlights and hand-placed rivets/seams, never blended gradients (see `mc-anti-slop-modeling`).
3. **Chunky, Readable Minecraft-Scale Proportions:**
   - Avoid razor-thin micro-voxels (`< 0.015` blocks wide). Even sharp blades (like Chromeware's Mantis Blades) read cleanly at Minecraft distance using bold silhouettes (`0.025–0.05` thickness) with bright edge highlights rather than sub-pixel needles.
4. **Always Support All 4 Player Arm Variants + Outer Sleeve Layer:**
   - Wide right (`right`, 4px = `[-0.125..0.125]`), Wide left (`left`), Slim right (`slim_right`, 3px = `[-0.09375..0.09375]`), Slim left (`slim_left`).
   - Always include `"sleeve"` quads (player skin's second outer layer) over carved `"skin"` arm sections so player jackets/sleeves are NEVER deleted when installing arm cyberware!
   - **Left-arm UV trap:** NEVER mirror right-arm UVs onto the left arm! Right arm skin lives at `[40..56, 16..32]`, while Left arm skin lives at `[32..48, 48..64]` (see reference sheet).
5. **Colored Dark Outlines & Angled Silhouettes for 16×16 Item Icons:**
   - Never use flat `#000000` outlines around bright brass/copper/steel. Use dark hue-shifted outlines (deep umber for copper/leather, dark slate for steel, deep crimson for red shards), sampled from the real item icons.
   - Pose weapons, claws, and shards at a **45° diagonal** (matching `item_gorilla_arms.png`, `item_mantis_blades.png`, `combat_shard.png`), with top-left key lighting.

## 2. Choosing the Right 3D Model Architecture

Create: Chromeware 1.5.5 uses TWO distinct 3D arm architectures. Choose based on whether parts animate independently:

### Option A: Format-2 Multi-Piece Arm Mesh (`GorillaGeometry` Style)
- **Best for:** Solid sculpted arm replacements with minimal moving joints (e.g., Gorilla Arms).
- **Schema (`models/cyberware/<name>_mesh.json`):**
  ```json
  {
    "format": 2,
    "variants": {
      "right":      { "upper": [...], "forearm": [...], "hand": [...] },
      "left":       { "upper": [...], "forearm": [...], "hand": [...] },
      "slim_right": { "upper": [...], "forearm": [...], "hand": [...] },
      "slim_left":  { "upper": [...], "forearm": [...], "hand": [...] }
    }
  }
  ```
- Each quad: `{"piece": "<semantic_name>", "material": "skin"|"sleeve"|"hardware", "normal": [nx,ny,nz], "vertices": [[x,y,z,u,v], ...]}` (4 vertices, outward CCW winding).
- Coordinate space (arm local space after `armPart.translateAndRotate` + `pose.translate(fit.center(), 0, 0)`):
  - `X`: `-0.125..+0.125` wide (`-0.09375..+0.09375` slim). On right arm, `-X` = outer/backhand, `+X` = inner/palm.
  - `Y`: `-0.125` (shoulder top) down to `+0.625` (fingertips = 12px = `0.75` blocks).
  - `Z`: `-0.125` (front) to `+0.125` (back).

### Option B: Hierarchical Bone Rig (`CyberwareRig` Style — RECOMMENDED for Deployable Weapons!)
- **Best for:** Deployable/articulated arm weapons like **Mantis Blades** and **Cyber Claws** (where claws unfold smoothly instead of snapping in 1 frame!).
- **How Chromeware does it:**
  - Separate bone-driven hardware rig (`<name>_right_rig.json` / `<name>_left_rig.json`) + carved skin/sleeve cutouts (`<name>_right_skin.json`, `<name>_right_skin_slim.json`, `<name>_right_sleeve.json`, `<name>_right_sleeve_slim.json`).
  - Driven by **PlayerAnimationLib** keyframe animations (`assets/<modid>/player_animations/<name>.json`) authored directly in **Blockbench**!

## 3. Recommended Blockbench Workflow (No More Blind Coordinate Math!)

Instead of hand-coding 3D coordinates in Java:
1. **Install/Open Blockbench** (free, industry-standard Minecraft modeling tool).
2. **Import a Player Arm Reference Cube:**
   - Wide arm: `4 × 12 × 4` units (1 Blockbench unit = `1/16` block = `0.0625`). Pivot at `(0, 10, 0)` in BB (which maps to `Y = -0.125..+0.625` in MC arm space).
   - Slim arm: `3 × 12 × 4` units.
3. **Model with Cubes + Rotated Pivots Only (Low-Poly Minecraft Style):**
   - Group moving pieces into named bone folders (`forearm_housing`, `claw_index`, `claw_middle`, `claw_ring`, `claw_little`, `claw_thumb`).
   - Keep cube sizes in clean multiples of `0.25` or `0.5` Blockbench pixels (`0.015625`–`0.03125` blocks) so textures stay crisp and never produce mixels.
4. **UV Unwrap & Paint at `64×64`:**
   - Use Blockbench's Box UV or Per-Face UV at `64×64` texture resolution.
   - Sample colors directly from Create: Chromeware's palette (in `mc-anti-slop-modeling/references/chromeware-155-verified-palettes.md`).
5. **Animate with Blockbench + PlayerAnimationLib:**
   - Install the **GeckoLib / PlayerAnimator / PAL** plugin in Blockbench to keyframe `deploy`, `retract`, `idle`, `slash_right`, `slash_left` animations directly on the player rig.
   - Export animation JSON into `src/main/resources/assets/chromeware_plus/player_animations/`.
6. **Convert/Export Mesh:**
   - Export `.bbmodel` (or Bedrock geometry JSON) and convert into Chromeware's `CyberwareRig` or `format: 2` JSON via a deterministic build/helper script, verifying normals, winding, and all 4 variants.

## 4. 3D Held/Ground Item Model (`neoforge:separate_transforms`)

Match `assets/chromeware/models/item/gorilla_arms.json`:
- `"loader": "neoforge:separate_transforms"`
- `"base": { "parent": "minecraft:builtin/entity", "display": { ... } }` -> rendered in 3D via `BlockEntityWithoutLevelRenderer` registered in `RegisterClientExtensionsEvent`.
- `"perspectives": { "gui": { "parent": "minecraft:item/generated", "textures": { "layer0": "chromeware_plus:item/<name>" } } }` -> shows crisp 16×16 pixel art in inventories & hotbar.

## 5. Pre-Ship Visual Quality Checklist

Before considering any model or texture "done":
- [ ] Entity texture is `64×64` (or `32×32`) with no procedural noise/checkerboards.
- [ ] Both **Wide (Steve)** and **Slim (Alex)** skins tested — zero shoulder overhang or gaps.
- [ ] Both **Left Arm** and **Right Arm** tested — skin AND jacket `sleeve` layers align with the player's actual skin.
- [ ] **1st-person**, **3rd-person (F5)**, and **CyberwareScreen preview** all render without Z-fighting or `BufferBuilder` crashes.
- [ ] Red hurt overlay flashes properly when player takes damage.
- [ ] Item icon is `16×16`, readable next to Gorilla Arms / Mantis Blades / Handle Wrap in Chromeware's creative tab.
- [ ] Optional polish: `models/cyberware/colors/<name>.json` created for `ImplantTint` support, and chrome-arm (`CYBER_ARM`) variant planned.
