---
name: mc-chromeware-animation
description: >-
  Rules for arm implant animations in Create: Chromeware Plus. Use before adding or
  changing player_animations/*.json clips, PlayerAnimationLib controllers, BodyMotion
  third-person poses, or arm inspect animations.
---

# Create: Chromeware Plus Animation Rules

Animations are the user's top priority. For models and textures use `mc-chromeware-modeling-art` and `mc-anti-slop-modeling`.

## 1. Protect the user's work

- Never overwrite a clip the user authored. Compare the clip names in the JSON before and after an edit; every clip you did not mean to change must stay identical.
- Working files, local only because they contain base models: `animations/*.blend` (user), `tools/blender/*.blend` (studio rigs), `tools/claw_animator.html` (Cyber Claws keyframes).
- Edit with a script that loads and rewrites only the target clips. The files are large.

## 2. Where clips live

| File | Controller |
|---|---|
| `gorilla_arms.json` | `GorillaAnimationMixin` redirects every base Gorilla clip to `chromeware_plus:*` |
| `arm_inspect.json` | `GorillaAnimationMixin`, `MantisAnimationMixin`, `ArmFirstPersonMixin` |
| `cyber_claws.json` | `CyberClawsAnimation`, `ArmFirstPersonMixin` |

Path: `src/main/resources/assets/chromeware_plus/player_animations/`. Combat clips come in pairs: `<clip>` and `<clip>_rear`.

## 3. Bones

- First person: `left_arm` plus a camera bone (`claws_camera` or `gorilla_camera`). The right arm uses `MirrorModifier`.
- Third-person body (`BodyMotion`): `pose_arm`, `pose_chest`, `pose_hips`, `pose_stance`, `pose_near_foot`, `pose_far_foot`, `pose_kick`, `pose_rest`. Strike clips also use `pose_lead` and `pose_other`.
- A clip without `pose_*` bones leaves the torso, hips and legs stiff in third person. Keep the `pose_*` bones of the Cyber Claws clips in step with their `left_arm` motion.
- `gorilla_arms.json` must not contain `pose_*` bones and the Mantis inspects must not contain blade bones: they are Create: Chromeware's. `client/BaseMotions` adds them from the installed mod; our Mantis clips only hold the open/close curve `mantis_open` (positionY 0..16).
- Write our own `pose_*` motion for new clips; never copy keyframes from a base clip. Do not invent new bone names.

## 4. Known traps

- `claws_morph` is optional. Read it with `get3DTransformRaw(...)`; `get3DTransform(...)` blends from `0.0` during a fade when the previous clip did not animate it. Use `get3DTransform(...)` for camera and arm bones.
- Key per-entity render state by `System.identityHashCode(entity)`, not `entity.getId()`; afterimages and UI dummies reuse ids.
- Clip length, tick constants in the controller, inspect cooldown in `ArmInspectManager` and the sound/spark ticks in `ArmInspectClient` must agree. Change them together (20 ticks = 1 s).
- Sandevistan slows time: advance clips the way `CyberClawsAnimation` does through `PaceClient`.

## 5. Check before calling it done

- [ ] Untouched clips are byte-for-byte equal in content.
- [ ] Left and right arm, front and `_rear` variants.
- [ ] First person, third person (F5) and the Cyberware screen preview.
- [ ] Wide and slim skins.
- [ ] Interrupting the clip with an attack, retract or inspect does not snap or freeze.

The last four need the game. Say so plainly when they have not been checked there.
