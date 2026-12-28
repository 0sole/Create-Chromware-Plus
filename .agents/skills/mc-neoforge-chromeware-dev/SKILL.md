---
name: mc-neoforge-chromeware-dev
description: >-
  Guide for Minecraft 1.21.1 NeoForge mod development and Create: Chromeware 1.5.5
  addon integration. Use whenever adding implants, mixins, arm hardware, quickhacks,
  Create recipes, tooltips, rendering hooks, gun/voice compatibility, or debugging
  crashes and builds in Create: Chromeware Plus.
---

# Minecraft 1.21.1 NeoForge + Create: Chromeware Addon Development

Use this skill for all code, mixin, recipe, and debugging work on **Create: Chromeware Plus** (Minecraft `1.21.1`, NeoForge `21.1.x`, Java `21`, base mod `chromeware` 1.5.5 + `create` 6.0.x).

## 1. Environment & Verification Commands

- **Build & verify compilation + mixin packaging:**
  `.\gradlew.bat build --no-daemon`
- **Fast compile-only check:**
  `.\gradlew.bat compileJava --no-daemon`
- **Inspect Create: Chromeware 1.5.5 internals (NEVER guess method signatures!):**
  Use `javap` against `.inspect\chromeware-1.5.5.jar`:
  ```powershell
  javap -cp .inspect\chromeware-1.5.5.jar -p com.chromeware.cyberware.ArmControls
  javap -cp .inspect\chromeware-1.5.5.jar -p -c com.chromeware.client.cyberware.GorillaArmRenderer
  ```
- **Inspect JAR resources via PowerShell** (Python is NOT installed on PATH here):
  ```powershell
  Add-Type -AssemblyName System.IO.Compression.FileSystem
  $z = [System.IO.Compression.ZipFile]::OpenRead("$PWD\.inspect\chromeware-1.5.5.jar")
  $e = $z.GetEntry("assets/chromeware/lang/en_us.json")
  ```
- For the verified Create: Chromeware 1.5.5 class & method map, read [chromeware-api-map.md](./references/chromeware-api-map.md) (local only, not in the repo; if it is missing, use `javap` on the jar).

## 2. Mixin Rules for Create: Chromeware Addons

1. **Always set `remap = false`** on every `@Mixin` targeting `com.chromeware.*` classes (mod classes are unmapped). Only omit `remap = false` when targeting vanilla `net.minecraft.*` classes.
2. **Register every mixin** in `src/main/resources/chromeware_plus.mixins.json`:
   - Common/server mixins under `"mixins": [...]`
   - Client-only mixins under `"client": [...]` (NEVER put client classes in `"mixins"` — it will crash dedicated servers!)
3. **Never target vanilla classes when Chromeware already owns the pipeline:**
   - Do NOT cancel `PlayerRenderer#renderHand` at `@At("HEAD")`. Inject into `ArmFirstPerson#hardware` (`@At("TAIL")`) instead.
   - Do NOT toggle `PlayerModel#rightArm.visible` in `RenderPlayerEvent.Pre/Post`. Full arm replacements (Gorilla Arms style) return `true` in `ArmImplant#replacesLimb`; overlay/cutout hardware (Cyber Claws, Mantis style) keeps it `false` and hides only what it cuts through `LimbRenderContextMixin`.
4. **Java `record` mixin targets** (like `ArmImplant`): avoid `@Shadow` on final record fields; call the public record accessor on `((ArmImplant)(Object)this).item()`.

## 3. Complete Checklists for Native Addon Features

### A. Adding a New Arm Hardware Implant (like Gorilla Arms / Mantis Blades / Cyber Claws)
Wire ALL 9 hook points so the implant behaves identically to native Chromeware arm hardware:
1. `ModItems`: Register item (`.stacksTo(1)`) and accept into `ChromewareTabs.IMPLANTS`.
2. `ImplantCreativeSectionsMixin`: Return `"arms"` in `category(ItemStack)`.
3. `CyberwareStatsMixin`: Return `new CyberwareStats.Stats(capacityCost, armor)` in `get(ItemStack)`.
4. `SurgeryMixin`: Return `true` in `Surgery#armHardware(ItemStack)`.
5. `InstallingMixin`: Return `true` in `Installing#supported(ItemStack)` and route `Installing#installHeld(Player)` -> `ArmHardware.installHeld(player, predicate, bothArms)`.
6. `ArmImplantsMixin`: Return `true` in `ArmImplants#canPlace(ItemStack, HumanoidArm)` and hook BOTH `ArmImplants#retract(LivingEntity, HumanoidArm)` and `ArmImplants#retractAll(LivingEntity)` (`ArmControls.toggle` calls `retractAll`, which does not delegate to `retract`).
7. `ArmImplantMixin` (ONLY if the implant replaces the arm mesh): Return `true` in `ArmImplant#replacesLimb()`. This mod has no such mixin today, because Cyber Claws do not replace the limb.
8. `ArmControlsMixin` + `ArmHardwareMixin`:
   - `ArmControls#deployable`, `anyDeployed`, `deployedOn`
   - `ArmControls#toggle` injected `@At(value = "INVOKE", target = "Lcom/chromeware/cyberware/GorillaCombat;deploy(Lnet/minecraft/world/entity/LivingEntity;)V", shift = At.Shift.AFTER)` so early returns (retractAll, disabled, holdingGun) are respected!
   - `ArmControls#act` (and `charge`/`release`/`cancel` if chargeable)
   - `ArmHardware#meleeOut` so vanilla block-breaking / attack events are suppressed while deployed.
9. Client Rendering:
   - `ArmFirstPersonMixin` (`ArmFirstPerson#hardware @TAIL`) for 1st-person.
   - `RenderLayer` added via `EntityRenderersEvent.AddLayers` for 3rd-person & `CyberwareScreen` preview.
   - 3D item presentation via `neoforge:separate_transforms` + `RegisterClientExtensionsEvent` (`IClientItemExtensions`).

### B. Adding a New Slot Implant (Hands, Face, Skeleton, Nervous, etc.)
1. `ModItems`: Register item and add to `ChromewareTabs.IMPLANTS`.
2. `ImplantCreativeSectionsMixin`: Return the exact `ImplantCategory.*.key` (e.g., `"hands"`, `"face"`, `"skeleton"`).
3. `InventoryImplantsMixin`: Return `true` in `supported(ItemStack)` and `ImplantCategory.<CAT>.index` in `category(ItemStack)`.
4. `CyberwareStatsMixin`: Return `new CyberwareStats.Stats(capacity, cyberpunkArmor)`.
5. Gameplay hook: Check installed state via `InventoryImplants.get(entity, ImplantCategory.<CAT>.index).find(ModItems.<ITEM>.get()) != null`.
6. Crafting recipe under `src/main/resources/data/chromeware_plus/recipe/`.

## 4. MC 1.21.1 Rendering & Crash-Safety Checklist

Before shipping any custom `VertexConsumer` / `RenderLayer` / `Model` code, verify EVERY item:
- [ ] **Single active `VertexConsumer` per pass:** NEVER hold two consumers from `buffers.getBuffer(...)` simultaneously. In MC 1.21.1 (`BufferSource`, `InventoryScreen.renderEntityInInventory`, `ImmediatelyFast`), requesting a second non-fixed `RenderType` flushes and closes the first `BufferBuilder`, causing `IllegalStateException: Not building!`. Always finish emitting Pass 1 completely before calling `buffers.getBuffer(...)` for Pass 2.
- [ ] Use `RenderType.entityCutoutNoCull(...)` for player skin and opaque cyberware meshes (avoid `entityTranslucent` unless real semi-transparency is needed).
- [ ] Pass `LivingEntityRenderer.getOverlayCoords(entity, 0.0F)` so hurt flash works.
- [ ] Wrap `pose.pushPose()` / `pose.popPose()` in `try { ... } finally { pose.popPose(); }`.
- [ ] Use `CyberwareRig.Fit.of(entity, armSide, armPart)` for arm X-center and `fit.slim()` check.
- [ ] Guard rendering by implant type, plus `!entity.isInvisible() && !entity.isSpectator()`:
  - Limb-replacing hardware: `ArmImplants.active(entity, armSide)`.
  - Overlay/cutout hardware: `ArmHardware.fitted(entity, armSide, item)` and `!ImplantDisplay.hidden(entity, key)`. `active` is always `false` for these, so using it makes them invisible.

## 5. Integrating With Create, Guns, Humanity & Psychosis

- **Create Recipes:** Match Chromeware's crafting progression:
  - Major arm/combat implants -> `create:mechanical_crafting` using `create:iron_sheet`, `create:brass_sheet`, `create:sturdy_sheet`, `create:precision_mechanism`, `create:andesite_alloy`, `create:cogwheel`, `create:shaft`.
  - Minor slot implants -> `minecraft:crafting_shaped` using Create sheets/mechanisms.
  - Consumables/fluids -> `create:mixing` / `create:filling`.
- **Guns (`TaCZ` / `Point Blank`):** Prefer hooking or reading `com.chromeware.compat.guns.GunCyberware` (Chromeware already ships 53 compat mixins for TaCZ, Point Blank, Scorched Guns, and Superb Warfare) instead of fragile `id.getPath().contains("gun")` string heuristics.
- **Hallucinations & Psychosis:** Prefer extending Chromeware's native `PsychosisClient` (GLSL post-process shader) and `Hallucinations` (world-space fake armed players) + `Sandevistan` auto-trigger rather than drawing crude 2D `GuiGraphics.fill` warning bars or printing `[ALERT]` chat messages.
- **Data Attachments & Networking:**
  - Server-only secrets (e.g., `HiddenPsyche` inside `NeuralProfileData`) MUST NEVER attach `.sync(...)`.
  - Visual/HUD states (e.g., `CyberClawsState`) attach `.sync(STREAM_CODEC)` and only update on state change (never every tick).

## 6. Crash Debugging Procedure

1. Read the newest file in `run/crash-reports/` (or `run/logs/latest.log`).
2. Identify the exact failing frame and every mixin listed on the crashing class (`pl:mixin:APP:...`).
3. If the crash involves a `com.chromeware.*` class or vanilla renderer wrapped by Chromeware, disassemble the relevant Chromeware method with `javap -cp .inspect\chromeware-1.5.5.jar -p -c <class>`.
4. Fix the root cause (never swallow exceptions silently), run `.\gradlew.bat build --no-daemon`, and confirm zero compile or mixin errors.
