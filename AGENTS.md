# Create: Chromeware Plus — Agent Notes & Project Rules

This file is automatically loaded in every session working on **Create: Chromeware Plus**. Read it carefully before modifying code, models, textures, or mixins.

## 1. Project Identity & Environment
- **Mod ID:** `chromeware_plus` (`com.chromewareplus`)
- **Target:** Minecraft `1.21.1` · NeoForge `21.1.268` · Java `21` · Gradle (`.\gradlew.bat build --no-daemon`)
- **Required Base Mods:**
  - `chromeware` (**Create: Chromeware 1.5.5** — reference JAR at `.inspect/chromeware-1.5.5.jar`, gitignored)
  - `create` (`6.0.10+`)
  - `player_animation_library` (bundled inside Create: Chromeware 1.5.5)
- **Optional Soft-Compat Targets:** `tacz`, `pointblank`, `voicechat` (Simple Voice Chat). Never hard-import optional mod classes in core code.
- **Dev Tools Available:** `javap` / `jar` (JDK on PATH) for inspecting `.inspect/chromeware-1.5.5.jar`. Note: `python` is NOT installed on PATH on this machine — use PowerShell (`System.IO.Compression.ZipFile`, `System.Drawing`) or Java for inspection/asset scripts.

## 2. Core Quality Mandate ("Sırıtmama Kuralı" — Native Feel)
The user's #1 complaint is that custom additions feel **bolted-on and visually/mechanically out of place** next to Create: Chromeware 1.5.5. Every new or revised feature MUST match Create: Chromeware's exact standards:
1. **Use Chromeware's Native Pipelines, Never Parallel Hacks:**
   - Hide replaced arms via `ArmImplant#replacesLimb` (`LimbRenderContext`), NEVER via `RenderPlayerEvent.Pre/Post` toggling `model.rightArm.visible`.
   - Render 1st-person arm hardware via `ArmFirstPerson#hardware` (`@At("TAIL")`), NEVER by cancelling `PlayerRenderer#renderHand` at `@At("HEAD")`.
   - Suppress vanilla left-click mining/attacking when arm melee is deployed via `ArmHardware#meleeOut`.
   - Hook Chromeware's native `Hallucinations`, `PsychosisClient`, `Humanity`, `GunCyberware`, `KiroshiHighlights`, and `Sandevistan` instead of crude 2D `graphics.fill` boxes or `[TAG]` chat spam.
   - Use Chromeware's Netrunning (`Quickhack` / `Cyberdeck`) or Neck Port (`SkillShardItem`) systems instead of right-click vanilla potion-buff items.
2. **Match Create: Chromeware's Art & Texel Density:**
   - Entity textures MUST be **64×64** (or 32×32) hand-crafted/Create-shaded pixel art — NEVER 128×128 procedural Java2D stripes/checkerboards.
   - Arm replacement meshes MUST support **4 variants** (`right`, `left`, `slim_right`, `slim_left`) and **3 materials** (`skin`, `sleeve`, `hardware`), with proper left-arm vs right-arm skin/sleeve UVs.
   - Arm hardware items should use `neoforge:separate_transforms` (16×16 pixel art in `gui`, 3D model in hand/ground/fixed) like `gorilla_arms.json` and `mantis_blades.json`.
   - 16×16 item icons must use Create-style hue-shifted dark outlines (never pure `#000000`) and dynamic angled silhouettes.
3. **Every Gameplay Item Needs Create Progression:**
   - Create: Chromeware uses `create:mechanical_crafting`, `create:mixing`, `create:filling`, and `minecraft:crafting_shaped`. Never leave items Creative-only without recipes.

## 3. Critical Rendering & Crash Prevention Rules (MC 1.21.1)
- **NEVER hold two `VertexConsumer`s from `MultiBufferSource.getBuffer(...)` at the same time!**
  - In MC 1.21.1 (`BufferSource`, `InventoryScreen.renderEntityInInventory`, `ImmediatelyFast`), non-fixed `RenderType`s share one fallback `BufferBuilder`. Requesting a second `RenderType` flushes & closes the first `BufferBuilder`, causing `IllegalStateException: Not building!`.
  - **Rule:** Acquire `skinVc`, emit ALL skin quads, THEN acquire `hwVc`, emit ALL hardware quads (strictly sequential passes).
- Use `RenderType.entityCutoutNoCull(...)` for player skin & cyberware hardware (matching `GorillaArmRenderer`), NOT `entityTranslucent(...)`.
- Always pass `LivingEntityRenderer.getOverlayCoords(entity, 0.0F)` so hurt flash works.
- Always align arm geometry with `CyberwareRig.Fit.of(entity, armSide, armPart)` and guard `pose.pushPose()` / `pose.popPose()` with `try / finally`.
- Always check `ArmImplants.active(entity, armSide)` and `!ImplantDisplay.hidden(entity, ...)` before rendering.

## 4. Verified Create: Chromeware 1.5.5 Hook Map
All mixins targeting `com.chromeware.*` MUST set `remap = false`.
- **Arm Implant Core:**
  - `ArmImplants` (`canPlace`, `retract`, **`retractAll`** — critical! `ArmControls.toggle` calls `retractAll`, which does NOT call `retract(entity, arm)`!, `has`, `active`, `hand`)
  - `ArmImplant` (`replacesLimb` — returns `true` for full-arm replacement so `LimbRenderContext` hides vanilla arm/sleeve)
  - `ArmControls` (`deployable`, `anyDeployed`, `deployedOn`, `toggle` after `GorillaCombat.deploy`, `act`, `charge`, `release`, `cancel`)
  - `ArmInput` (client: `chargeable`, `charged` — drives native tap-vs-hold input machine!)
  - `ArmRecharge` (`remaining`) & `ArmRechargeHud` (`chargeTicks`) — drives Chromeware's native dual-arm crosshair cooldown & charge bars!
  - `ArmHardware` (`meleeOut`, `installHeld`, `aimed`, `strikeDamage`, `critical`, `withWeapon`, `afterHit`, `defended`) + `GorillaBleeding.apply(target, attacker)`
  - `Surgery` (`armHardware`, `installable`, `belongs`) & `Installing` (`supported`, `installHeld`)
- **Slot Implant Core (Hands, Face, Skeleton, etc.):**
  - `InventoryImplants` (`supported`, `category` returning `ImplantCategory.*.index`, `get`)
- **Stats, Capacity & Tabs:**
  - `CyberwareStats` (`get(ItemStack)` -> `new Stats(capacity, cyberpunkArmor)`)
  - `com.chromeware.stats.Strike` (package-private record: `of(ServerPlayer)`, `enchanted(ServerPlayer, ItemStack, float)`) & `StatSheet` (`of(ServerPlayer)`, `Stat.RANGED_DAMAGE`)
  - `PlayerData` (`CAPACITY_LIMIT`, `CAPACITY_CUSTOM_LIMIT`)
  - `ChromewareTabs` (`IMPLANTS`, `NETRUNNING`) & `ImplantCreativeSections` (`category` -> `"arms"`, `"hands"`, `"shards"`, etc.)
- **Humanity, Psychosis, Cooldowns & Guns:**
  - `Humanity` (`strain`, `lose`, `state`, `armHit`, `psychotic`, `psychosis`, `episode`, `malfunction`), `HumanityRules`, `Cyberpsycho` (`tick`, `end`)
  - `QuantumTuner` (`cooldowns`, `duration`), `ImplantCooldowns` (`reduce`), `ImplantEffects` (`meleeInterval`, `rangedDamage`)
  - `com.chromeware.client.humanity.Hallucinations`, `PsychosisClient` (`receive`, `fog`, `render`, `$PsychosisBerserk`), and `Shadows` (native shader-driven psychosis & fake armed player ghosts!)
  - `com.chromeware.compat.guns.GunCyberware` (native TaCZ / Point Blank / Scorched / Superb gun detection & recoil hooks!)
- **Client Rendering & Animations:**
  - `ArmFirstPerson` (`hardware`, `applies`, `ownsArm`, `pose`)
  - `GorillaArmRenderer` / `GorillaGeometry` (format-2 arm mesh reference)
  - `MantisRenderer` / `CyberwareRig` (bone-rig + `PlayerAnimationLib` reference)
  - `ImplantTint` (per-piece color customization via `models/cyberware/colors/*.json`)

## 5. Deep References & Workspace Skills
- **Full Base-Mod Teardown & Audit:** `docs/08_CHROMEWARE_ARCHITECTURE_AND_STYLE_GUIDE.md`
- **Design Vision Docs:** `docs/01_VISION_AND_DESIGN_PILLARS.md` through `docs/07_WORLD_ECONOMY_AND_FIXERS_BACKLOG.md`
- **Workspace Skills (activate when relevant):**
  - `mc-neoforge-chromeware-dev` (`.agents/skills/mc-neoforge-chromeware-dev/SKILL.md`) — NeoForge 1.21.1 + Create: Chromeware addon architecture, mixins, recipes, and crash debugging.
  - `mc-anti-slop-modeling` (`.agents/skills/mc-anti-slop-modeling/SKILL.md`) — **Mandatory Anti-AI-Slop rules** for Minecraft 3D modeling & pixel art (10–20 discrete verified colors, zero procedural gradients/noise/checkerboards, 1:1 texel density, clean low-poly cube budget, reference-first & preview-before-integrate).
  - `mc-chromeware-modeling-art` (`.agents/skills/mc-chromeware-modeling-art/SKILL.md`) — 3D cyberware arm modeling (Format-2 & `CyberwareRig` / Blockbench), UV mapping, 64×64 entity & 16×16 item pixel art, `ImplantTint`, and `PlayerAnimationLib`.

## 6. Current State & Next Priorities
- **Completed (Gold Standard):**
  - **Chromeware 1.5.5 Compatibility & Native Stats/Tooltips Integration:** `StrikeMixin`, `StatSheetMixin`, `QuantumTunerMadnessMixin`, `ImplantEffectsMadnessMixin`, `ImplantTooltipsMixin` (native index-1 tooltip placement above enchantments, 42-char wrapped paragraphs, live `Damage`/`Attack Speed`/`Cyberware Capacity`/`Augments` sections matching Mantis Blades & Handle Wrap; crisp item names `Cyber Claws`/`Siber Pençeler`, `Bloodlust`/`Kan Hırsı`, `Smart Link`/`Akıllı Bağlantı`), full native tab/augment/customization integration.
  - **Innate Neural Profile:** `CapacityTier`, `ResistanceTier`, `HiddenPsycheTier`, config, commands, advancements, `HumanityDrainMixin`.
  - **Cyber Claws v8 (Anti-Slop) + Bloodlust Actuator Augment:** Blockbench-authored Mantis-grade forearm bay (`tools/blockbench/cyber_claws_v8.bbmodel`, V7 backup preserved at `cyber_claws_v7.bbmodel`, `MantisForearmCutout`, 100% solid bare fist, wrist-bounded `24°` tilted doors with central support hinges, `+17°` outward-angled full-root bone-olive steel claws, 12 exact Create: Chromeware 1.5.5 colors at 1:1 texel density, 27 hardware cubes, 3-stage morph `opening_t=0.35`, `right/left/slim_right/slim_left`, stacks to 2, native 4-zone `ImplantTint`/`CustomizePage`, 50Hz `PlayerAnimationLib` clips, Hold-to-Charge Predatory Lunge-Rend) + **`Bloodlust Actuator`** (`chromeware_plus:claws_bloodlust`, `+4` capacity).
  - **Smart Link v3 (Gaze-Locked Slow-Motion Curving Shots + Native Icon + Damage Trade-Off):** Pure look-at gaze lock (`findLookedAtTarget`, 1.2s gaze memory for cover trick-shots, native `KiroshiHighlights` lock indicator via `SmartLinkClientHandler`), visible slowed cruising flight (`0.45x`, arrow base-damage compensated so zero unintended damage loss), alternating `24°` + upward "falso" curved arcs with continuous 3-step cyan+gold glowing trajectory ribbons for vanilla arrows/bolts/tridents AND modded gun bullets (TaCZ, Point Blank, Scorched, Superb via `GunCyberware.current()`), `-20%` ranged/firearm damage trade-off (`[smart_link]` config), and hand-crafted 16×16 Create: Chromeware sibling icon (16 verified colors, brass clasp + crimson cinder-flour lens).
  - **Create Crafting Recipes & Item Cleanup:** Added balanced Create recipes for `cyber_claws` (3×6 `create:mechanical_crafting`, `count: 2`, grindstone sharpening lore), `claws_bloodlust` (2-loop `create:sequenced_assembly` on `iron_sword` using `redstone` + `create:pulse_repeater` + `create:precision_mechanism`), and `smart_link` (3×3 `minecraft:crafting_shaped` using `comparator`, `zinc_nugget`, `electron_tube`, `content_observer`, `cinder_flour`). Removed `overclock_shard` completely.
  - **Arm Inspect (`H`):** Gorilla Arms, Mantis Blades, & Cyber Claws deployed inspect animations (`claws_inspect` + `claws_inspect_right` 2.80s 50Hz `claws_morph` internal grindstone sharpening & predatory flex), synced sounds, and arm-bay electric sparks (`ArmInspectManager`, `ArmInspectClient`, `CyberClawsAnimation`, `GorillaAnimationMixin`, `MantisAnimationMixin`).
  - **Interactive 3D Keyframe Animation Studio:** `tools/claw_animator.html` (offline Blender-style studio with `Karşı Kol: Yield`, `Bağımsız L/R`, `Ayna`, dual trails, draggable 50Hz Dope Sheet, and 1-click `cyber_claws.json` export).
  - **Independent "Delilik" (Madness / Edgerunner Fury) Mechanic:** Completely separate from Chromeware's 0%-Humanity Cyberpsychosis (`MadnessManager`, `MadnessState`, `MadnessEventPayload`, `MadnessClientHandler`, `MadnessHudOverlay`, `ModSounds` + 8 custom Vorbis `.ogg` distant manic laughter & adrenaline cues). Eligible below `60%` Humanity; living kills roll scaling chance from `0.5%` (default) upward as Humanity falls (+ subtle Hidden Sanity & rapid-kill momentum). Base `8s` duration, `+4s` per kill (default cap `45s`). While active: golden-amber Fury screen atmosphere + distant manic background laughter, **0 hallucinations** (suppresses both Spark & Chromeware `Hallucinations`/`PsychosisClient`/`Shadows`), **0 loss of control** (`CyberpsychoMadnessMixin`, `PsychosisBerserkMadnessMixin`), `+20%` speed, `+25%` attack speed (melee + arm implants), `+25%` melee/arm/ranged/firearm damage, `-55%` implant Humanity burn, `-35%` implant cooldowns (`QuantumTunerMadnessMixin` + instant `ImplantCooldowns.reduce` shave), and MP golden eye/spark symptoms. Surviving to expiration grants **`fly_high_fall_hard` ("Yüksekten Uçan Sert Düşer")** and triggers a brief comedown crash + delayed hidden trauma rebound. Full `[madness]` config + `/cwplus madness start|stop|status`.
  - **13 Curated Native Spark Hallucinations + Dynamic Hidden Sanity ↔ Hallucination Shaping:** Server-only delayed trauma pool (`HiddenSanityManager` + `HiddenTraumaData`) tracks 3 trauma-flavor weights (**Violence**, **Isolation/Darkness**, **Chrome Overuse**) that organically bias which of the 13 native Spark events surface. Features dynamic tension-wave pacing (`52s` healthy → `20s` collapsed), early cognitive cracks when Hidden Sanity fractures despite high visible Humanity, Immunosuppressant calm relief (`0.32x` chance & dampened motor/betrayal events), high-psyche shielding, `ANOMALY` high-tier risk (`< 25%` Humanity), and 3-event anti-repeat history.
  - **Usage-Driven Humanity + Limitbreaker + Base Chromeware 1.5.5 Balance:** `HumanityRulesMixin`, `OverdriveMixin`, `ImplantSettingsMixin`.
  - **Client Accessibility Config (`chromeware_plus-client.toml`):** `reduceFlashes` (photosensitivity safe mode), `cameraShakeIntensity`, `madnessTintIntensity`, `madnessLaughVolume`, `sparkShaderIntensity`, `blackoutMaxOpacity`, and `showSmartLinkLockHighlight`.
  - **35 Cyberpunk / Edgerunners Advancements (`NeuralProfileAdvancements` + `CyberpunkAdvancementEvents` + `SecondHeartMixin` + `MadnessManager`) & EN/TR Lang.**
- **Remaining Priorities (Current Active List — ANIMATIONS FIRST!):**
  1. **[P1 — Animation] Cyber Claws 3rd-Person `BodyMotion` & Tuning:** Hook `CyberClawsAnimation` into Chromeware's `BodyMotion` (`pose_*` full-body 3rd-person combat bones adapted from Mantis/Gorilla) + tune Cyber Claws V8 1st-person animations.
  2. **[P1 — Animation] Gorilla Arms Normal Punch Rework:** Overhaul `gorilla_jab`, `gorilla_hook`, `gorilla_uppercut` (+ `_rear`, optionally `gorilla_yield`) in `gorilla_arms.json` (plus optional 3rd-person arm motion on `gorilla_inspect` & `mantis_inspect_*`).
  3. **[P1 — Animation] Monowire (Nano Kablo) `H` Inspect Animation (Heart `♡`):** User authors arm/hand pose (`right_arm`, `left_arm`, `wire_view`, `offhand_view`, `monowire_gate`) + code (`MonowireAnimationMixin` + `MonowireClientMixin` + `KIND_MONOWIRE`) shapes procedural `MonowireClient`/`MonowireCableRenderer` wire curve into a glowing **Heart (`♡`)** during inspect.
  4. **[P2 — Mechanic] Sandevistan Blink Fix (Base Mod Compat):** While Create: Chromeware's `Sandevistan` Blink augment is active, grant mild movement speed boost + `STEP_HEIGHT` auto-step (1-block step-up without jumping, matching standard Sandevistan).
  5. **[P2 — Polish] Advancement Text & UI Audit:** Rewrite all 35 advancements (EN/TR) to fix typos, sound natural, and prevent text overflow.
  6. **[P2 — Mechanic] Cyber Claws Max-2 Augment Cap & 2 New Augments:** Cap Cyber Claws at **max 2 augment slots** (`AugmentItem.slots`) and add **2 new augments** alongside `Bloodlust`:
     - **`Armor Ripper` / `Zırh Yırtıcı`:** Reduces heavy-armor penalty + consecutive claw hits temporarily crack/shred target armor.
     - **`Bio-Siphon` / `Biyo-Sifon`:** Slight lifesteal on bleeding targets + small heal / brief absorption on claw kills.
  7. **[P3 — QA] Final QA & Playtest:** Full SP/MP & Sodium/Iris/ImmediatelyFast playtest pass.
- **Deferred (Future Updates / v1.1+):**
  - **New Implant — `Dodge Module`:** Auto-dodges incoming arrows/attacks at the cost of **4 food points (2 full hunger shanks)** per dodge (recommended slot: `NERVOUS_SYSTEM`).
  - Simple Voice Chat audio distortion.
  - PLS inspect animation & additional future implants.
  - World, Economy, Ripperdoc structures, Fixer NPCs & gigs (`docs/07_WORLD_ECONOMY_AND_FIXERS_BACKLOG.md`).
  - *(Explicitly Cancelled / Out of Scope: Base Create: Chromeware recipe modifications — never alter base Chromeware recipes.)*

## 7. User Idea Backlog (Notes Only — Do Not Implement Until Asked)
- **Additional Arm Inspect Animations:** Gorilla Arms, Mantis Blades, & Cyber Claws are live; Monowire (`♡` procedural cable heart + user arm anim) is on the active list, PLS optional in v1.1+.
- **Dodge Module (v1.1+):** Auto-dodge arrows/incoming hits, costs 4 hunger units (2 full shanks) per dodge; target slot TBD (`NERVOUS_SYSTEM` recommended).
