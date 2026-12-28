# Player Skin UV & Reference File Guide

Colors live in [chromeware-155-verified-palettes.md](../../mc-anti-slop-modeling/references/chromeware-155-verified-palettes.md) (local only, not in the repo).

---

## 1. Minecraft 64×64 Player Skin Arm UV Regions

Divide pixel coordinates by `64.0` to get normalized `[0..1]` UV coordinates.

### Right Arm (Wide = 4×12×4 px)
| Layer | Base Pixel Box `(u, v)` | Top | Bottom | Right (Outer) | Front | Left (Inner) | Back |
|-------|-------------------------|-----|--------|---------------|-------|--------------|------|
| **Skin** | `(40, 16)` | `44..48, 16..20` | `48..52, 16..20` | `40..44, 20..32` | `44..48, 20..32` | `48..52, 20..32` | `52..56, 20..32` |
| **Sleeve** | `(40, 32)` | `44..48, 32..36` | `48..52, 32..36` | `40..44, 36..48` | `44..48, 36..48` | `48..52, 36..48` | `52..56, 36..48` |

### Left Arm (Wide = 4×12×4 px)
| Layer | Base Pixel Box `(u, v)` | Top | Bottom | Right (Inner) | Front | Left (Outer) | Back |
|-------|-------------------------|-----|--------|---------------|-------|--------------|------|
| **Skin** | `(32, 48)` | `36..40, 48..52` | `40..44, 48..52` | `32..36, 52..64` | `36..40, 52..64` | `40..44, 52..64` | `44..48, 52..64` |
| **Sleeve** | `(48, 48)` | `52..56, 48..52` | `56..60, 48..52` | `48..52, 52..64` | `52..56, 52..64` | `56..60, 52..64` | `60..64, 52..64` |

### Slim (Alex = 3×12×4 px) Adjustments
- **Right Arm Skin** `(40, 16)`: Top `44..47`, Bottom `47..50`, Outer `40..44`, Front `44..47`, Inner `47..51`, Back `51..54` (same V rows `16..20` / `20..32`).
- **Right Arm Sleeve** `(40, 32)`: same U columns, V rows `32..36` / `36..48`.
- **Left Arm Skin** `(32, 48)`: Top `36..39`, Bottom `39..42`, Inner `32..36`, Front `36..39`, Outer `39..43`, Back `43..46` (V rows `48..52` / `52..64`).
- **Left Arm Sleeve** `(48, 48)`: Top `52..55`, Bottom `55..58`, Inner `48..52`, Front `52..55`, Outer `55..59`, Back `59..62` (V rows `48..52` / `52..64`).

### Sleeve Geometry Inflation
- Vanilla `rightSleeve` / `leftSleeve` cubes are inflated by **`+0.25` px (`+0.015625` blocks)** on every axis outside the skin box (`[-0.140625..+0.140625]` wide) so they float cleanly over the skin with zero Z-fighting.

---

## 2. Reference Files Inside `.inspect/chromeware-1.5.5.jar`

Always inspect these real examples before designing a new asset:
- **Format-2 Arm Mesh:** `assets/chromeware/models/cyberware/gorilla_arms_fist_mesh.json`
- **Bone-Rigged Arm Weapon:** `assets/chromeware/models/cyberware/mantis_right_rig.json` + `mantis_right_skin.json` + `mantis_right_sleeve.json`
- **ImplantTint Color Map:** `assets/chromeware/models/cyberware/colors/gorilla_arms.json` & `mantis_blades.json`
- **3D Separate-Transforms Item Model:** `assets/chromeware/models/item/gorilla_arms.json` & `mantis_blades.json`
- **64×64 Entity Textures:** `assets/chromeware/textures/entity/gorilla_arms_fist.png`, `mantis_blades_bio.png`
- **16×16 Item Icons:** `assets/chromeware/textures/item/gorilla_arms.png`, `mantis_blades.png`, `handle_wrap.png`, `shock_absorber.png`, `data_shard.png`, `combat_shard.png`
- **PlayerAnimationLib Clips:** `assets/chromeware/player_animations/gorilla_arms.json`, `mantis_blades.json`
