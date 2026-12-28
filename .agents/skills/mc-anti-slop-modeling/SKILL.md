---
name: mc-anti-slop-modeling
description: >-
  Strict Anti-AI-Slop discipline for Minecraft 3D Blockbench modeling, UV unwrapping,
  and pixel-art texturing (especially Create & Create: Chromeware addons). Activate
  ALWAYS before designing, generating, painting, or revising any Minecraft 3D model,
  entity texture, or item sprite to prevent procedural gradients, mixel noise,
  greeble-soup clutter, and off-palette plastic sci-fi aesthetics.
---

# Anti-AI-Slop Minecraft Modeling & Pixel-Art Skill

AI-generated Minecraft models almost always fail for the exact same 7 reasons: procedural RGB gradients, fake checkerboard/stripe noise, mixels (wrong texel density), cluttered micro-greebles crammed into tiny limbs, sterile cold sci-fi colors instead of the base mod's warm/muted palette, exaggerated flapping hinges, and skipping reference inspection.

**Follow every rule below strictly. Never integrate a new model into `src/` or build a JAR until the user has inspected the preview renders and approved the silhouette, mechanism, and palette.**

---

## 1. The 7 Hard Bans (Zero Exceptions)

1. **NO Procedural RGB Gradients (`lerp` ramps):**
   - Never smoothly interpolate colors across a face or blade.
   - Lock every entity texture to a **quantized palette of 10–20 discrete hex colors** sampled directly from the target mod's real `.png` textures (for Create: Chromeware 1.5.5, see [chromeware-155-verified-palettes.md](./references/chromeware-155-verified-palettes.md) — `mantis_blades_bio.png` uses **only 13 colors**!).
2. **NO Procedural Noise, Checkerboards, or Math Patterns:**
   - Strictly forbidden: `(x + y) % 2` grates, `% 4` stripes, `math.hypot` circular dials, sine-wave weaves, or random pixel dither.
   - Paint **explicit, small hand-authored pixel grids** (clean flat base tones, deliberate 1px edge highlights, crisp 1px recessed shadow borders, and rare intentional 1px rivets/pins).
3. **STRICT 1:1 Minecraft Texel Density (Zero Mixels!):**
   - **Rule:** `1 texture pixel ≈ 1 Blockbench unit (1/16 block)` (acceptable tolerance `0.8×–1.8×`).
   - NEVER map a `16×16` or `32×32` patch onto a `0.5px` or `3px` cube face!
   - A `4×6` cube face gets a `4×6` pixel UV island on the `64×64` atlas. Leave unused atlas space transparent — exactly like `mantis_blades_bio.png` and `projectile_launch_system_bio.png` (which leave 70–85% of the 64×64 sheet blank!).
4. **NO Greeble Soup (Restrained, Readable Silhouette First):**
   - Do NOT cram 60–90 microscopic decorative cubes (sub-`0.2px` bolts, fake scissor linkages, decorative pipes, multi-layer clock dials, diagonal cables) into a 4px limb.
   - **Cube Budget:** Target **14–36 purposeful cubes** per arm implant (excluding vanilla/skin reference shells). Keep interiors **clean, quiet, and readable** — dark recessed channel + minimal structural guide, NOT a noisy diorama.
   - If a detail disappears or turns into mud from 4 blocks away in-game, **delete it**.
5. **Exact Base-Mod Palette & Color Temperature:**
   - Never invent generic cold blue-white chrome (`#DCE4EE`) or oversaturated orange/gold accents.
   - Always inspect the real base mod JAR's `.png` textures first. Create: Chromeware 1.5.5 blades are **warm bone/olive steel**, chassis interiors are **quiet matte charcoal**, and brass is a **tiny ≤5% accent** (a couple of 1–2px pins, never big yellow blocks).
6. **Tight Minecraft-Native Mechanical Motion:**
   - Avoid giant flapping barn-door panels sticking out `100°+` into mid-air on skinny sticks.
   - Prefer **compact, crisp Minecraft-scale motions**: parallel **Z-stepped slides** (step slightly out, slide parallel sideways), clean linear rails, and flush telescoping blades that keep the chunky Minecraft arm identity intact.
7. **Reference-First & User-Diagram Fidelity:**
   - Before writing coordinates, ALWAYS extract & visually inspect at least 2 real `.png` textures and `.json` models from the base mod JAR.
   - When the user provides a sketch or diagram, trace its **exact layout, proportions, door motion, and root-to-tip span** verbatim — never override their clean diagram with extra unrequested "cool details."

---

## 2. Mandatory Modeling Workflow

1. **Extract & Inspect References:**
   - Open real base-mod textures (`.inspect/chromeware-1.5.5.jar`) with `read_file` to verify exact color counts, UV island sizes, and quiet shading style.
2. **Block Out Pure Silhouette (Cube Budget Check):**
   - Define every functional part using clean Minecraft-aligned dimensions (`0.25–0.5px` multiples where possible).
   - Verify closed (`0%`) silhouette is 100% flush with the vanilla player arm (respecting skin + sealed `+0.25px` outer sleeve).
   - Verify open (`100%`) silhouette reads unmistakably in pure flat shading BEFORE painting textures.
3. **Author True 1:1 Pixel-Art Atlas (`64×64`):**
   - Allocate exact pixel-sized UV islands per cube (`ceil(w) × ceil(h)` pixels, 1px padding between islands).
   - Paint each island from an explicit small ASCII/palette pixel map using ONLY verified discrete palette hex codes (no `lerp`, no math patterns).
4. **Run the Automated Anti-Slop Audit (Before Rendering):**
   - Print and verify all 4 metrics in your build script:
     - `unique_opaque_colors <= 20` (ideal: `10–16`)
     - `max_texel_ratio <= 2.0` (`uv_span_px / cube_face_bb_px` for every hardware quad)
     - `hardware_cube_count` concise and justified (target `14–36`, zero decorative micro-clutter)
     - `zero_z_fighting` (no coplanar overlapping faces between moving/static parts)
5. **Render & Review BEFORE Integrating Into Mod:**
   - Render side-by-side with real base-mod models (Mantis Blades, Gorilla Arms) on a realistic dual-layer skin (skin + outer sleeve), plus closed/opening/open stages, multi-angle check, exploded parts, and the `64×64` texture sheet at `1:1` crisp zoom.
   - Inspect every render yourself with `read_file`. Fix any remaining slop immediately.
   - Present the renders to the user and **wait for explicit approval** before modifying `src/` or compiling a JAR.
