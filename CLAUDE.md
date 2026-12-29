# CLAUDE.md — Create: Chromeware Plus Handoff & Engineering Guide

This file is the single source of truth for every AI agent working on **Create: Chromeware Plus** (`chromeware_plus`). Read this completely before making changes. Additional deep design/architecture docs live in `docs/` and workspace skills live in `.agents/skills/`.

---

## 1. User Preferences & Communication
- **Language:** Always communicate with the user in concise, natural **Turkish (`tr_tr`)** unless asked otherwise.
- **Core Quality Rule ("Sırıtmama Kuralı" — Native Feel):** The user's #1 priority is that every model, texture, icon, tooltip, sound, animation, and mechanic feels **100% native to `Create: Chromeware 1.5.5`** — never bolted-on, never "AI-slop", never parallel hacks.
- **Never Overwrite User-Authored Animations/Models Blindly:** Inspect existing clips in `player_animations/*.json` and `.blend` files in `animations/` & `tools/blender/` first. When adding new clips, preserve existing user-authored clips untouched.
- **Nothing of Create: Chromeware in the Repo:** It is closed source (All Rights Reserved). Never commit its code, clips, meshes, textures, colour tables or renders of its models. `.blend` files, `tools/claw_animator.html`, the two lineup renders, `chromeware-api-map.md`, `chromeware-155-verified-palettes.md` and `indirilen-skiller/` are local only (gitignored). `client/BaseMotions` reads base motions from the installed mod.
- **Scope Discipline:** Do **NOT** modify base `Create: Chromeware` crafting recipes (explicitly cancelled by user). Do **NOT** implement `v1.1+` deferred backlog features until asked.
- **Workspace Skills (Read When Relevant):**
  - `.agents/skills/mc-neoforge-chromeware-dev/SKILL.md` — NeoForge 1.21.1 + Chromeware 1.5.5 hooks, mixins, recipes, crash debugging.
  - `.agents/skills/mc-anti-slop-modeling/SKILL.md` + `references/chromeware-155-verified-palettes.md` (local only) — **Mandatory** before designing/editing any 3D model, texture, or 16×16 item icon (10–20 discrete verified palette colors, zero procedural gradients/noise, 1:1 texel density).
  - `.agents/skills/mc-chromeware-modeling-art/SKILL.md` — Format-2 arm meshes, Blockbench/CyberwareRig, UV maps, `ImplantTint`.
  - `.agents/skills/mc-chromeware-animation/SKILL.md` — `player_animations` clips, `pose_*` `BodyMotion` bones, `claws_morph`, inspect timing.

### Native Feel Standards
- **Use Chromeware's pipelines, never parallel hacks:**
  - Render 1st-person arm hardware via `ArmFirstPerson#hardware` (`@At("TAIL")`), never by cancelling `PlayerRenderer#renderHand`.
  - Suppress vanilla left-click while arm melee is deployed via `ArmHardware#meleeOut`.
  - Hook `Hallucinations`, `PsychosisClient`, `Humanity`, `GunCyberware`, `KiroshiHighlights` and `Sandevistan` instead of 2D `graphics.fill` boxes or `[TAG]` chat spam.
  - Use Netrunning (`Quickhack` / `Cyberdeck`) or Neck Port (`SkillShardItem`) systems instead of right-click potion-buff items.
- **Match Chromeware's art and texel density:**
  - Entity textures are 64×64 (or 32×32) hand-made pixel art, never 128×128 procedural patterns.
  - Arm meshes support 4 variants (`right`, `left`, `slim_right`, `slim_left`) and 3 materials (`skin`, `sleeve`, `hardware`), with the left arm's own skin UVs.
  - Arm items use `neoforge:separate_transforms` (16×16 icon in `gui`, 3D model elsewhere).
  - 16×16 icons use hue-shifted dark outlines, never pure `#000000`, and angled silhouettes.
- **Every gameplay item needs a Create-style recipe.** Never leave an item Creative-only.

---

## 2. Project Identity & Local Environment
- **Mod ID / Package:** `chromeware_plus` / `com.chromewareplus`
- **Target Stack:** Minecraft `1.21.1` · NeoForge `21.1.268` · Java `21` · Gradle (`.\gradlew.bat build --no-daemon`)
- **Required Base Mods:**
  - `chromeware` (**Create: Chromeware 1.5.5** — local reference JAR at `.inspect/chromeware-1.5.5.jar`, gitignored; inspect with `javap` / `jar`!)
  - `create` (`6.0.10+`)
  - `player_animation_library` (bundled inside Create: Chromeware 1.5.5; also cached under `%USERPROFILE%\.gradle\caches\modules-2\files-2.1\maven.modrinth\player-animation-library\`)
- **Optional Soft-Compat Targets:** `tacz`, `pointblank`, `scorched`, `superb` (handled safely through Chromeware's `GunCyberware` + reflection in `GunCompatBridge.java`; never hard-import optional mod classes). `voicechat` (Simple Voice Chat) is deferred to `v1.1+`.
- **OS & CLI Environment:**
  - Windows + PowerShell.
  - `java` / `javac` / `javap` / `jar` (JDK 21) and `ffmpeg` are on `PATH`.
  - **`python` is NOT on `PATH`** on this machine (use Java 21 single-file source scripts `java Script.java`, PowerShell inline commands, or Blender's bundled Python when working with `.blend` files).
  - PowerShell `.ps1` script execution is disabled by system policy — run inline PowerShell or `java Foo.java` instead.
- **GitHub Remote:** `origin` → `https://github.com/0sole/Create-Chromware-Plus.git` (branch `main`).

---

## 3. Critical Technical & Crash-Prevention Rules (MC 1.21.1 + Chromeware 1.5.5)
1. **All Mixins Targeting `com.chromeware.*` MUST Set `remap = false`.**
2. **NEVER Hold Two `VertexConsumer`s from `MultiBufferSource.getBuffer(...)` Simultaneously!**
   - In MC 1.21.1 (`BufferSource`, `InventoryScreen.renderEntityInInventory`, `ImmediatelyFast`), requesting a second `RenderType` flushes and closes the first `BufferBuilder`, crashing with `IllegalStateException: Not building!`.
   - Always emit ALL `skin`/`sleeve` quads on `skinVc` first, THEN acquire `hwVc` (`ImplantTint.hardware(...)`) and emit ALL hardware quads.
   - Use `RenderType.entityCutoutNoCull(...)`, `LivingEntityRenderer.getOverlayCoords(entity, 0.0F)`, `CyberwareRig.Fit.of(entity, armSide, armPart)`, and `try / finally { pose.popPose(); }`.
3. **Arm Retract Trap (`ArmImplants.retractAll`):**
   - `ArmControls.toggle` calls `ArmImplants.retractAll(entity)`, which does **NOT** delegate to `ArmImplants.retract(entity, arm)`. Always hook BOTH `retract` and `retractAll`.
4. **Non-Limb-Replacing Arm Hardware (`CyberClawsImplant.hasHardware`):**
   - `ArmImplants.active` only returns `true` for `replacesLimb() == true` (Gorilla Arms). Overlay/cutout arm hardware (Mantis Blades, Cyber Claws) must check `ArmHardware.fitted(entity, arm, item)` and `!ImplantDisplay.hidden(entity, "cyber_claws")`.
   - Query `entity` directly in `shown(...)` (never unwrap `AfterimagePlayerEntity` early) so `FaceplateClient` / `EngramLook` disguises and `AfterimagePlayerEntity` work natively.
   - Key `MORPH_STATE` by `System.identityHashCode(entity)` (not `entity.getId()`) so afterimages/UI dummies reusing entity IDs never collide.
5. **PlayerAnimationLib Custom Bone Fade Trap (`claws_morph`):**
   - Reading an optional custom bone like `claws_morph` with `get3DTransform(...)` blends from `0.0` during `AbstractFadeModifier` fade-in if the previous clip (`claws_guard`) didn't animate `claws_morph`. Use `get3DTransformRaw(...)` for `claws_morph`, and `get3DTransform(...)` for camera/arm bones (`claws_camera`, `gorilla_camera`).
6. **Known NeoForge 1.21.1 / Chromeware 1.5.5 API Notes:**
   - `HumanityPackets.send(...)` is package-private; send `HumanityPackets.Episode` directly via `PacketDistributor.sendToPlayer(...)`.
   - `AttributeInstance.addOrReplaceTransientModifier` does NOT exist in NeoForge 21.1.268; use `inst.removeModifier(id); inst.addTransientModifier(...)`.
   - Never use `RenderPlayerEvent.Pre/Post` to hide arms; hook `LimbRenderContext` (`LimbRenderContextMixin`) & `ArmFirstPerson` (`ArmFirstPersonMixin`).

---

## 4. Verified Create: Chromeware 1.5.5 Hook Map
All verified via `javap -cp .inspect/chromeware-1.5.5.jar`:
- **Arms & Surgery:** `ArmImplants` (`canPlace`, `retract`, `retractAll`, `has`, `active`, `hand`), `ArmImplant` (`replacesLimb`), `ArmControls` (`deployable`, `anyDeployed`, `deployedOn`, `toggle`, `act`, `charge`, `release`, `cancel`), `ArmHardware` (`meleeOut`, `fitted`, `free`, `installHeld`, `aimed`, `strikeDamage`, `critical`, `withWeapon`, `afterHit`, `defended`), `ArmInput`, `ArmRecharge`, `ArmRechargeHud`, `Surgery`, `Installing`, `GorillaBleeding`.
- **Slot Implants & Augments:** `InventoryImplants`, `ImplantCategory` (`CIRCULATORY`, `FRONTAL_CORTEX`, `SKELETON`, `NERVOUS_SYSTEM`, `INTEGUMENTARY_SYSTEM`, `LEGS`, `HANDS`, `FACE`, `OPERATING_SYSTEM`), `AugmentItem` (`installed`, `slots`, `modifierSlots`, `fits`, `targets`), `AugmentsPage`.
- **Stats, Capacity, Tooltips & Tabs:** `CyberwareStats`, `com.chromeware.stats.Strike`, `StatSheet`, `PlayerData`, `ImplantTooltips` (`implant`, `describe`, `augment`), `ChromewareTabs`, `ImplantCreativeSections`, `ImplantColors`, `ImplantTint`, `ImplantDisplay`, `CustomizePage`.
- **Humanity, Psychosis, Cooldowns, Sandevistan & Guns:** `Humanity` (`strain`, `lose`, `state`, `armHit`, `psychotic`, `psychosis`, `episode`, `malfunction`), `HumanityRules`, `Cyberpsycho`, `Overdrive`, `ImplantSettings`, `QuantumTuner`, `ImplantCooldowns`, `ImplantEffects`, `SecondHeart`, `Sandevistan` (`SPEED_BONUS`, `STEP_BONUS`), `Blink` (`active`, `speed`), `Hallucinations`, `PsychosisClient` (`$PsychosisBerserk`), `Shadows`, `PsychoEyes`, `KiroshiHighlights`, `GunCyberware`.
- **Client Rendering & Animations:** `ArmFirstPerson`, `LimbRenderContext`, `CyberwareRig`, `BodyMotion` (`BONES`, `posed`, `pose`), `GorillaAnimation`, `MantisAnimation`, `MonowireAnimation`, `MonowireClient` (`snapshot`, `currentWires`), `MonowireCableRenderer` (`curve`, `color`), `MonowireFirstPerson` (`cameraArm`, `prepareCameraModel`), `PaceClient`.

---

## 5. Complete Codebase Map (`com.chromewareplus`)
All **47 mixins** are registered in `src/main/resources/chromeware_plus.mixins.json` (22 common, 25 client).

### Completed Features (Gold Standard — Builds Cleanly via `.\gradlew.bat build --no-daemon`)
1. **Innate Neural Profile (`profile/`):**
   - `CapacityTier`, `ResistanceTier`, `HiddenPsycheTier`, `NeuralProfileData`, `NeuralProfileCalculator`, `NeuralProfileAttachments`, `NeuralProfileEvents`.
   - Commands in `command/ProfileCommands.java` (`/cwplus profile info|reroll`, `/cwplus spark list|trigger`, `/cwplus madness start|stop|status`, `/cwplus test spawn_psycho|make_psycho`).
2. **Usage-Driven Humanity + Base Mod Balance + Limitbreaker:**
   - `HumanityRulesMixin`, `HumanityDrainMixin`, `OverdriveMixin` (velocity-scaled Limitbreaker heat & controlled Humanity burn), `ImplantSettingsMixin` (optional config-gated balance tuning for outlier base Chromeware implants).
3. **Independent "Delilik" (Madness / Edgerunner Fury) Mechanic (`madness/`, `sound/`, `client/Madness*`):**
   - Completely separate from 0%-Humanity Cyberpsychosis. Eligible `< 60%` Humanity; living kills roll scaling chance from `0.5%` upward (`[madness]` in `ChromewarePlusConfig`).
   - Base `8s` duration + `+4s` per kill (default cap `45s`).
   - Active effects: golden-amber Fury atmosphere (`MadnessHudOverlay`), words flooding the screen plus a light camera shake (`MadnessWordsOverlay` draws, `MadnessWords` picks; texts are numbered `madness.chromeware_plus.*` lang keys, so just add the next number in both languages; record it with `runClient -PnoLocalTestMods -Pshots`, frames land in `run-shots/`), 8 custom Vorbis `.ogg` distant manic laughter & adrenaline cues (`ModSounds` + `assets/chromeware_plus/sounds/madness/*.ogg`), **0 hallucinations** (`HallucinationsMadnessMixin`, `PsychosisClientMadnessMixin`, `ShadowsMadnessMixin` + Spark suppression), **0 loss of control** (`CyberpsychoMadnessMixin`, `PsychosisBerserkMadnessMixin`), `+20%` speed, `+25%` attack speed (`ImplantEffectsMadnessMixin`), `+25%` melee/arm/ranged/firearm damage (`StrikeMixin`, `StatSheetMixin`, `CombatEvents`), `-55%` implant Humanity burn (`HumanityDrainMixin`), `-35%` cooldowns (`QuantumTunerMadnessMixin` + `ImplantCooldowns.reduce`), MP golden eye/spark symptoms (`PsychoEyesSymptomMixin`).
   - Surviving to expiration unlocks `fly_high_fall_hard` ("Yüksekten Uçan Sert Düşer") + triggers brief comedown crash & delayed hidden trauma rebound.
4. **13 Curated Native Spark Hallucinations + Hidden Sanity ↔ Hallucination Tie-In (`spark/`, `profile/HiddenSanityManager`, `HiddenTraumaData`, `client/Spark*`):**
   - Server-only delayed trauma pool tracks 3 trauma-flavor weights (**Violence**, **Isolation**, **Chrome Overuse**) that organically weight which of the 13 native Spark events occur.
   - Dynamic tension-wave pacing (`52s` → `20s`), early cracks when hidden sanity fractures despite high visible Humanity, Immunosuppressant calm relief (`0.32x`), high-psyche shielding, `ANOMALY` low-humanity risk, 3-event anti-repeat, MP external symptoms (`PsychoEyesSymptomMixin`, sparks, glitch audio).
5. **Cyber Claws v8 (Anti-Slop) + Bloodlust Actuator (`cyberware/CyberClaws*`, `item/CyberClawsItem`, `client/CyberClaws*`):**
   - Blockbench V8 model (`tools/blockbench/cyber_claws_v8.bbmodel`, V7 backup `cyber_claws_v7.bbmodel`, `models/cyberware/cyber_claws_mesh.json`, 64×64 `textures/entity/cyber_claws.png`, 12 verified Create: Chromeware 1.5.5 colors, 4 arm variants `right/left/slim_right/slim_left`, 3-stage articulated morph `opening_t=0.35`, 4-zone native `ImplantTint` in `assets/chromeware/models/cyberware/colors/cyber_claws.json`).
   - Combat: stacks to 2, dual-arm deploy via `R`, tap 3-hit rapid slash combo, hold-to-charge **Predatory Lunge-Rend** continuous swept dash hitbox, sword enchantments supported.
   - **`Bloodlust` (`chromeware_plus:claws_bloodlust`, `+4` capacity):** guaranteed bleed on normal slashes + lunge kill resets cooldown to `0`.
   - **`Armor Ripper` (`claws_armor_ripper`, `+4`):** halves the armor damage penalty; each hit cracks 8% of the target's armor, up to 40%, for 5s (`combat/ArmorShred`). **`Bio-Siphon` (`claws_bio_siphon`, `+5`):** heals on hits against bleeding enemies and on claw kills. Max 2 of the 3 augments fit.
6. **Smart Link v3 (`item/SmartLinkItem`, `combat/CombatEvents`, `client/SmartLinkClientHandler`):**
   - Hands slot implant (`-20%` ranged/firearm damage trade-off, `[smart_link]` config).
   - Pure occluded look-at gaze lock (`findLookedAtTarget`) + `1.2s` gaze memory while the target stays in sight (`combat/TargetSight`; hidden targets need the scanner) + native `KiroshiHighlights` target highlight.
   - One effective target per player (`combat/SmartLinkTarget`), chosen on the server and synced: marker, outline and shots all use it. Below 60% Humanity (`driftBelowHumanity`) it slips to bystanders for 2-3 s now and then, about every 90 s just below 60% and every 20 s at 0 or in Cyberpsychosis, counting only time with a lock. In Madness it hops all the time. Never to players or tamed animals; Immunosuppressants stop it. `client/SmartLinkMarker` draws the rotating frame as a GUI layer.
   - Scanner lock: while `ImplantEffects.scanning` is on, targets the optic outlines through walls (`combat/ScannerSight`, mirrors `KiroshiHighlights`) can be locked too; shots leave cover on a `combat/CoverRoute` path.
   - Visible slowed cruising flight (`0.45x` with arrow base-damage compensation & temporary `noGravity`), alternating `24°` + upward "falso" curved arcs with continuous 3-step cyan+gold glowing trajectory ribbons for vanilla arrows/bolts/tridents AND modded gun bullets (TaCZ, Scorched, Superb). Slowed bullets age by distance (`combat/SlowedShot`), or their short lifetime ends them mid-air. Clients never simulate them, because a gun mod's own gravity would drag the tracer off the path; they replay the server's positions (`ShotPlayback`). Point Blank cannot be guided: its guns are hitscan and its rockets fly their own trajectory.
   - Hand-crafted 16×16 Create-style icon (`textures/item/smart_link.png`, 16 verified colors, brass clasp + crimson cinder-flour lens).
7. **Native Names, Tooltips & Create Crafting Recipes:**
   - `ImplantTooltipsMixin` + `ChromewareStyleTooltips` match Chromeware 1.5.5's exact index-1 placement, 42-char span-preserving wrap, and live `Damage`/`Attack Speed`/`Cyberware Capacity`/`Augments` sections.
   - Item names: `Cyber Claws` / `Siber Pençeler`, `Bloodlust` / `Kan Hırsı`, `Smart Link` / `Akıllı Bağlantı` (`overclock_shard` was completely removed).
   - Recipes in `data/chromeware_plus/recipe/`: `cyber_claws.json` (3×6 `create:mechanical_crafting`, `count: 2`, grindstone sharpening concept), `claws_bloodlust.json` (2-loop `create:sequenced_assembly`), `smart_link.json` (3×3 `minecraft:crafting_shaped`).
8. **Arm Inspect (`J` key by default) (`cyberware/ArmInspectManager`, `client/ArmInspectClient`, `GorillaAnimationMixin`, `MantisAnimationMixin`, `CyberClawsAnimation`):**
   - Live for **Gorilla Arms** (`1.733s`, 3 knuckle slams), **Mantis Blades** (`5.317s`, 28-bone fold/unfold), and **Cyber Claws** (`2.88s` `claws_inspect` + `claws_inspect_right`, `claws_morph` slides the blades in and out once, synced grindstone/piston audio & per-arm bay sparks, instant combat interrupt).
9. **Client Accessibility Config (`chromeware_plus-client.toml`):**
   - `reduceFlashes`, `cameraShakeIntensity`, `madnessTintIntensity`, `madnessLaughVolume`, `madnessWords`, `madnessWordsDensity`, `madnessShake`, `sparkShaderIntensity`, `blackoutMaxOpacity`, `showSmartLinkLockHighlight`.
10. **Game Tests:** `gametest/PlusGameTests.java`, run with `.\gradlew.bat runGameTestServer -PnoLocalTestMods`. Not packed into the jar; add a test when you fix a Humanity, Madness or capacity bug.
11. **Spark Config (`[spark]` in `chromeware_plus-server.toml`):** `enableSparks`, `frequencyMultiplier`, and one switch per event under `[spark.events]`.
12. **35 Cyberpunk / Edgerunners Advancements (`NeuralProfileAdvancements`, `CyberpunkAdvancementEvents`, `SecondHeartMixin`, `MadnessManager`) + EN/TR Localization.**

---

## 6. Complete Animation Pipeline & Current Audit (HIGHEST PRIORITY!)
The user explicitly set **Animations as #1 Priority** (most visible in-game) before mechanics!

### Existing Animation Files in This Mod (`src/main/resources/assets/chromeware_plus/player_animations/`)
| File | Clips | Mixin / Controller | 1st-Person State | 3rd-Person State & Known Gaps |
|---|---|---|---|---|
| `gorilla_arms.json` | **38 clips** (ALL base Chromeware Gorilla clips: `deploy`, `retract`, `guard`, `jab`, `hook`, `uppercut`, `yield`, `charge`, `charged`, `smash`, `barrage_*`, `block*`, `grab`, `grip`, `throw` + `_rear`) | `GorillaAnimationMixin.redirectGorillaClips` redirects all 38 base lookups to `chromeware_plus:*` | Fully custom (`gorilla_camera`) | The base `pose_*` `BodyMotion` bones are not in the file; `client/BaseMotions` adds them from the installed Chromeware at load time. `jab`/`hook`/`uppercut` are the user's one M1 punch (`gorilla_arms_normal_punch_R_L_v2.blend`, strike 0.18 s, then our return to guard), `yield` is the other hand in the same file. |
| `arm_inspect.json` | `gorilla_inspect`, `gorilla_inspect_right` (`1.733s`), `mantis_inspect_left`, `mantis_inspect_right` (`5.317s`, 28 bones) | `GorillaAnimationMixin`, `MantisAnimationMixin`, `ArmFirstPersonMixin` | Custom & polished | The arms move in 3rd person too: `left_arm`/`right_arm` carry our own motion and the camera bone cancels it out, because 1st person is arm × camera. Change both together. (Mantis's blade bones DO animate: the file holds only our open/close curve `mantis_open`, `BaseMotions` turns it into blade motion). |
| `cyber_claws.json` | **22 clips:** `guard`, `deploy`, `retract`, `slash_1/2/3`, `charge`, `charge_hold` (loops while the charge is held), `heavy`, `yield` (+ `_rear`) + `claws_inspect` / `claws_inspect_right` (`2.88s`, `claws_morph`) | `CyberClawsAnimation`, `ArmFirstPersonMixin` | Custom (`claws_camera` + `claws_morph`); the user's own motions from `animations/cyber_claws_*.blend`. All three slashes are one punch; `yield` is the other hand in the same file. We added the ways back to rest. `retract` is still the older motion, joined to the new rest pose | The `pose_*` (`BodyMotion`) bones of all 22 clips live in `assets/chromeware_plus/body_motions/cyber_claws.json`, because the Blender exporter rewrites whole clips; `BaseMotions.addClawsBody` merges them at load time and stretches them to a new clip length. They are fed in by `GorillaAnimationMixin` (`playing` → `CyberClawsAnimation.playing`). Tune the values after an in-game look. |
| *(Monowire)* `arm_inspect.json` | `monowire_inspect`: **waiting for the user's pose** (bones `right_arm`, `wire_view`, `left_arm`, `offhand_view`, `monowire_gate`, as the Blender exporter writes them). `BaseMotions.addMonowirePair` derives `monowire_inspect_alone` for two Monowire arms | `MonowireAnimationMixin`, `MonowireClientMixin` | Code ready: `client/MonowireHeart` bends the wire into a heart, same formula as the exporter's "Kalp (♡)" preview | Without the clip the inspect key does nothing for Monowire. Tune the heart timing (parts of the clip) and `MONOWIRE_COOLDOWN_TICKS` once the clip is there |

### User's Authoring Tools
- `animations/` — User's working Blender files, local only (`gorilla_arms_idle.blend`, `gorilla_arms_R_use.blend`, `gorilla_arms_normal_punch_R_L_1.blend`, `gorilla_arms_inspect.blend`, `mantis_blades_inspect_1.blend`).
- `tools/blender/` — Studio rigs; the `.blend` files are local only (`gorilla_arms_studio.blend`, `mantis_blades_studio.blend`, `cyber_claws_studio.blend`, `monowire_studio.blend`, `chromeware_animator_addon.py`, `open_*.bat`).
- `tools/claw_animator.html` (local only) — Offline interactive 3D keyframe studio for Cyber Claws.

---

## 7. Exact Remaining Work — In User's Priority Order

### Priority 1: Animations (Start Here!)
1. **Cyber Claws 3rd-Person `BodyMotion` + Animation Tuning:**
   - **Done:** `pose_*` body motion on all 20 `cyber_claws.json` clips; the hook is `GorillaAnimationMixin#playing` → `CyberClawsAnimation.playing`.
   - Tune 1st-person Cyber Claws clips alongside user feedback on the new V8 model.
2. **Gorilla Arms Normal Punch Rework:**
   - **Done:** the user's punch on both arms, and 3rd-person arm motion for the Gorilla and Mantis inspects. Tune after the user's in-game look.
3. **Monowire (Nano Kablo) Inspect Animation — Glowing Heart (`♡`):**
   - **Code done** (see the table above). Missing: the user's `monowire_inspect` clip from the Blender studio, then timing and sound.

### Priority 2: Mechanics, Balance & Polish
4. **Sandevistan Blink Fix (Base Mod Compat):**
   - **Done:** `cyberware/BlinkBoost` gives +20% speed and a one-block step-up while `Blink.active(player)`.
5. **Advancement Text & UI Audit (All 35 Advancements):**
   - **Done:** all 35 rewritten in both languages. References and feeling come before literal translation; keep titles under about 28 characters, because the advancement screen cuts longer ones.
6. **2 New Cyber Claws Augments (User-Selected #1 & #4):** The 2-slot cap already exists in `AugmentItemMixin`, so players will choose 2 out of 3.
   - **Done:** `Armor Ripper` and `Bio-Siphon`, with config, tooltips, recipes and game tests. `CyberClawsImplant.totalCapacityCost` counts every fitted augment.
7. **Final QA & Playtest:**
   - Full SP/MP + `Sodium` / `Iris` / `ImmediatelyFast` verification pass.

### Deferred (Future Updates `v1.1+` — Do NOT Implement Until Asked)
- **New Implant — `Dodge Module`:** Auto-dodges incoming arrows/attacks at the cost of **4 food points (2 full hunger shanks)** per dodge. Recommended Chromeware slot: **`NERVOUS_SYSTEM`** (matches Cyberpunk Kerenzikov/Reflexes & doesn't conflict with `LEGS`).
- `Simple Voice Chat` audio distortion.
- PLS inspect animation & additional future implants.
- World, Economy, Ripperdoc structures, Fixer NPCs & gigs (`docs/07_WORLD_ECONOMY_AND_FIXERS_BACKLOG.md`).
- **Explicitly Cancelled:** Modifying base Create: Chromeware crafting recipes.
