# Create: Chromeware Plus — Agent Notes & Project Rules

This file is automatically loaded in every session working on **Create: Chromeware Plus**. Read it carefully before modifying code, models, textures, or mixins.

## 1. Project Identity & Environment
- **Mod ID:** `chromeware_plus` (`com.chromewareplus`)
- **Target:** Minecraft `1.21.1` · NeoForge `21.1.268` · Java `21` · Gradle (`.\gradlew.bat build --no-daemon`)
- **Required Base Mods:**
  - `chromeware` (**Create: Chromeware 1.5.1** — reference JAR at `.inspect/chromeware-1.5.1.jar`, gitignored)
  - `create` (`6.0.10+`)
  - `player_animation_library` (bundled inside Create: Chromeware 1.5.1)
- **Optional Soft-Compat Targets:** `tacz`, `pointblank`, `voicechat` (Simple Voice Chat). Never hard-import optional mod classes in core code.
- **Dev Tools Available:** `javap` / `jar` (JDK on PATH) for inspecting `.inspect/chromeware-1.5.1.jar`. Note: `python` is NOT installed on PATH on this machine — use PowerShell (`System.IO.Compression.ZipFile`, `System.Drawing`) or Java for inspection/asset scripts.

## 2. Core Quality Mandate ("Sırıtmama Kuralı" — Native Feel)
The user's #1 complaint is that custom additions feel **bolted-on and visually/mechanically out of place** next to Create: Chromeware 1.5.1. Every new or revised feature MUST match Create: Chromeware's exact standards:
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

## 4. Verified Create: Chromeware 1.5.1 Hook Map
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
  - `PlayerData` (`CAPACITY_LIMIT`, `CAPACITY_CUSTOM_LIMIT`)
  - `ChromewareTabs` (`IMPLANTS`, `NETRUNNING`) & `ImplantCreativeSections` (`category` -> `"arms"`, `"hands"`, `"shards"`, etc.)
- **Humanity, Psychosis & Guns:**
  - `Humanity` (`strain`, `lose`, `state`, `armHit`, `psychotic`), `HumanityRules`
  - `com.chromeware.client.humanity.Hallucinations` & `PsychosisClient` (native shader-driven psychosis & fake armed player ghosts!)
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
  - `mc-chromeware-modeling-art` (`.agents/skills/mc-chromeware-modeling-art/SKILL.md`) — 3D cyberware arm modeling (Format-2 & `CyberwareRig` / Blockbench), UV mapping, 64×64 entity & 16×16 item pixel art, `ImplantTint`, and `PlayerAnimationLib`.

## 6. Current State & Next Priorities
- **Completed (Gold Standard):**
  - Innate Neural Profile (`CapacityTier`, `ResistanceTier`, `HiddenPsycheTier`, config, commands, advancements, `HumanityDrainMixin`).
  - **Cyber Claws v6 (Mantis-Grade 3.1px Hollow Forearm + Native `MantisForearmCutout` + 3-Stage Articulated Morph + Bloodlust Augment):** Blockbench-authored (`tools/blockbench/cyber_claws_concept.bbmodel`, 76 cubes) Mantis-Blades-grade hollow mechanical forearm matching Create: Chromeware 1.5.1 byte-for-byte: `LimbRenderContextMixin` enables Create: Chromeware's native `MantisForearmCutout` (`leftMantis`/`rightMantis`) so the player's **real vanilla upper arm & upper sleeve (`Y = -2..+4px`)** render natively with zero seams (while clipping chestplate sleeves to `UPPER_ARM_ARMOR` and bypassing cleanly on Hide Hardware, dismemberment, or Chrome Arm). Lower forearm (`Y = 4..8px`) carves a **3.1px deep hollow mechanical cavity** framed by `0.35px` skin walls and **exact all-3-axis sealed `+0.25px` sleeve UVs** (verified against `mantis_right_sleeve.json`), housing floating 3D twin steel rails, Create copper hydraulic cylinder + brass collar + chrome rod, diagonally braided dark myofiber tendon cable, and scissor lift links; twin **L-wrapped armored center-split skin+sleeve doors** swing `112°` wide open on **mathematically aligned 2-stage telescoping hydraulic struts** plugged into inner brass clamps (zero poke-through), followed by an **open-frame sliding steel carriage + 3-layer rotary Create brass wrist hub + 3 sculpted 2-tone beveled curved Mantis-style claws** (`dark spine` + `honed chrome edge`) over a 100% clean bare-skin fist. **3-stage piecewise morphing** (`retracted 0% -> opening 40% -> deployed 100%` in `CyberClawsMesh.emitArticulated`), `right/left/slim_right/slim_left`, 64×64 Create atlas, **stacks to 2**, **native `ImplantTint`/`ImplantColors`/`ImplantDisplay`/`CustomizePage`** (`blades`/`chassis`/`cables`/`brass`/`copper` + Hide + Glint), full-size hardware-only 3D drop (`TARGET_SIZE = 1.04F`), user's custom 50Hz `PlayerAnimationLib` clips untouched (`assets/chromeware_plus/player_animations/cyber_claws.json`), Hold-to-Charge Predatory Lunge-Rend, and native Augment **`Bloodlust Actuator`** (`chromeware_plus:claws_bloodlust`, `+4` capacity).
  - **Smart Link v2 (Curving Homing Projectiles + Damage Trade-Off):** Real mid-air spherical-lerp trajectory steering for vanilla arrows/bolts/tridents AND modded gun bullets (TaCZ, Point Blank, Scorched, Superb via `GunCyberware.current()`) with subtle cyan micro-tracers + `-20%` ranged/firearm damage trade-off (`[smart_link]` config).
  - **Interactive 3D Keyframe Animation Studio:** `tools/claw_animator.html` (offline Blender-style studio with `Karşı Kol: Yield`, `Bağımsız L/R` independent left/right arm authoring, `Ayna`, dual trails, draggable 50Hz Dope Sheet, and 1-click `cyber_claws.json` export).
  - **13 Curated Native Cyberpsychosis & Spark Events (No Voice Chat):** Zero chat whispers, zero creeper hisses, zero untextured black boxes, zero 2D HUD brackets/scanlines, zero vanilla gimmick sounds (pruned `sensory_vacuum`, `optic_blackout_tear`, `chrono_stutter` per user playtest feedback). Remaining 13 native events: `BETRAYAL_SPARK`, `CHROME_REFLEX`, `DECEPTIVE_HUD`, `MICRO_BLACKOUT`, `PHANTOM_ECHO`, `UNCANNY_STARE` (64-block near & far body+head lock + `PsychoEyes` that **holds until you actually spot a staring mob**!), `PERIPHERAL_SHADOW` (`Hallucinations.illusion` + `Acquaintances.look` full-chrome 3D doppelganger + constant glitching `PsychoEyes`), `OPTIC_FALSE_HOSTILES`, `MOTOR_TREMOR_LOCK` (real 1st-person shaking hand via `RenderHandEvent` + escalating 2-frame nerve jolts + `ELECTRIC_SPARK` + client hand swing), `PHANTOM_WOUND`, `HOTBAR_HIJACK`, `BLIND_SPOT_BREACH`, and `PHANTOM_HOLOCALL` (extended ~8–9.5s native Holocall that rings persistently, **auto-answers itself** into `CONNECTED` with corrupted `... // 0x00 // ...` line, then cuts to static!), plus `/cwplus spark list`, `/cwplus spark trigger <player> <event>`, `/cwplus test spawn_psycho`, `/cwplus test make_psycho`, and external symptoms (`PsychoEyesSymptomMixin` + `HumanitySounds.GLITCH` + micro-sparks visible to other players).
  - **Usage-Driven Humanity + Limitbreaker + Base Chromeware 1.5.1 Balance:** `HumanityRulesMixin` (`0.50x` passive install penalty within capacity, `1.35x` active usage burn), `OverdriveMixin` (movement-speed-scaled Limitbreaker heating `0.35x` still → `1.85x` high speed + damped smooth burn damage), and `ImplantSettingsMixin` (balanced `Zetatech Berserk`, `Chrome Compressor`, `Kerenzikov+Defenzikov`, `Quantum Tuner+Axolotl`, `Chitin/Rara Avis/Epimorphic/Second Heart`, `COX-2`, `Isometric Stabilizer`).
  - **Delayed Hidden Sanity & Medication Dependency (`HiddenSanityManager` + `HiddenTraumaData`):** Server-only delayed trauma pool (`latentTrauma`) accumulating slowly from darkness, hostile crowds (4+), aggressor-aware slaughter chains (undead & self-defense light; player-initiated & rapid chains heavy), and chrome usage (`HumanityDrainMixin`). Settles in delayed waves into `hiddenPsycheCurrent`; collapse (`<=15%`) triggers immunosuppressant dependency (`doseTicks` check) & hidden `"Is There Still Hope?"` advancement — reversible by stripping chrome and staying in well-lit, calm areas.
  - **35 Cyberpunk / Edgerunners Advancements (`NeuralProfileAdvancements` + `CyberpunkAdvancementEvents` + `SecondHeartMixin`) & EN/TR Only Lang:** Original 19 + 16 new (`point_of_no_return`, `i_can_do_it`, `night_city_no_mistakes`, `back_shoot`, `rudimentary_implant`, `flesh_and_bone`, `one_more_dose`, `borrowed_time`, `ill_take_you_there`, `tears_in_rain`, `never_fade_away`, `stay_at_your_house`, `one_last_sunrise`, `still_human`, `first_quiet_night`, `you_go_without_me`).
- **Pending Fixes / Notes (User-Requested — Keep Tracked for Upcoming Pass):**
  - **`fly_high_fall_hard` ("Yüksekten Uçan Sert Düşer"):** **Delilik (Madness)** will be its OWN custom mechanic completely **independent** of Create: Chromeware's Cyberpsychosis (`Humanity.psychotic`). Rewire `fly_high_fall_hard` off `tickPsychosisTracker` and onto our custom Madness mechanic once designed & implemented!
- **Remaining Priorities (Step-by-Step Plan):**
  1. **Create Crafting Recipes (Next Pass — User-Marked "sonraki iş"):** Add balanced Create (`create:mechanical_crafting`, `create:mixing`, `create:filling`) recipes for Cyber Claws, Smart Link, and Overclock Shard (`data/chromeware_plus/recipe/`), plus repaint remaining 16×16 icons (`smart_link.png`, `overclock_shard.png`).
  2. **Overclock Shard Rework:** Convert into a genuine Chromeware Quickhack or Neck-Port Shard with hidden psyche erosion instead of a vanilla potion item.
  3. **Custom Madness Mechanic ("Delilik"):** Design & implement independent Madness mechanic + rewire `fly_high_fall_hard` onto it.
  4. **Dynamic Hallucination Tie-In to Hidden Sanity + SP/MP & Sodium/ImmediatelyFast QA.**

## 7. User Idea Backlog (Notes Only — Do Not Implement Until Asked)
- **Deployed Arm Implant Inspect Animations ("Kol implantları açıkken inceleme"):** Dedicated inspect key/action while arm cyberware is deployed — e.g. Mantis Blades scraping/rubbing the two blades together with sparks & metallic sound, Cyber Claws flexing/clicking/inspecting blades, Gorilla Arms knuckle-cracking/hydraulic flex, etc.
