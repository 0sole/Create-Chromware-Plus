# Create: Chromeware 1.5.1 — Verified Bytecode API Map

All classes below were verified directly via `javap` on `.inspect/chromeware-1.5.1.jar`.

## Core Cyberware Classes (`com.chromeware.cyberware`)

- **`ArmImplant`** *(Java `record(ItemStack item, boolean left)`)*
  - `ItemStack item()`, `Item type()`, `boolean installed()`, `boolean is(Predicate<ItemStack>)`
  - `boolean replacesLimb()` — returns `true` for full-arm replacement (`GORILLA_ARMS`); read by `LimbRenderContext`, `ArmImplants`, `LimbRegrowth`, `Netrunning`.
- **`ArmImplants`**
  - `ArmImplant get(LivingEntity, HumanoidArm)` / `set(LivingEntity, HumanoidArm, ArmImplant)`
  - `boolean has(LivingEntity, Predicate<ItemStack>)` / `has(LivingEntity, HumanoidArm, Predicate<ItemStack>)`
  - `boolean active(LivingEntity, HumanoidArm)` — checks limb intact + not disabled by quickhack.
  - `boolean canPlace(ItemStack, HumanoidArm)`
  - `void retractAll(LivingEntity)` / `retract(LivingEntity, HumanoidArm)`
  - `InteractionHand hand(LivingEntity, HumanoidArm)`
- **`ArmControls`**
  - `boolean deployable(Player)`, `boolean anyDeployed(Player)`, `boolean deployedOn(LivingEntity, HumanoidArm)`
  - `void toggle(Player)` — calls `DisabledNotice.blocked`, `anyDeployed -> retractAll`, `GunCyberware.holdingGun`, then `MantisImplant.toggle`, `ProjectileLauncher.toggle`, `MonowireCombat.toggle`, `GorillaCombat.deploy`.
  - `void act(Player, HumanoidArm)`, `charge(Player, HumanoidArm)`, `chargePair(Player)`, `release(Player, HumanoidArm)`, `cancel(Player, HumanoidArm)`
- **`ArmHardware`**
  - `boolean installHeld(Player, Predicate<ItemStack>, boolean bothArms)`
  - `private static boolean meleeOut(LivingEntity)` — used by `attackVanilla` & `mineVanilla` to cancel vanilla left-click while an arm melee implant is deployed.
  - `float strikeDamage(LivingEntity, float)`, `void afterHit(LivingEntity, Entity, DamageSource, ItemStack...)`
- **`InventoryImplants`**
  - `boolean supported(ItemStack)`
  - `int category(ItemStack)` — returns `ImplantCategory.*.index`
  - `CyberwareSlots get(LivingEntity, int categoryIndex)` -> `.find(ItemLike)` returns `InstalledImplant` (nullable)
- **`ImplantCategory`** *(enum)*
  - `CIRCULATORY`, `FRONTAL_CORTEX`, `SKELETON`, `NERVOUS_SYSTEM`, `INTEGUMENTARY_SYSTEM`, `LEGS`, `HANDS`, `FACE`, `OPERATING_SYSTEM`
  - Fields: `public final int index`, `public final String key`
- **`CyberwareStats`**
  - `Stats get(ItemStack)` -> `new CyberwareStats.Stats(int capacity, int cyberpunkArmor)`
- **`CyberwareCapacity`** & **`PlayerData`**
  - `CyberwareCapacity.DEFAULT_LIMIT` = `38`
  - `PlayerData.CAPACITY_LIMIT`, `PlayerData.CAPACITY_CUSTOM_LIMIT`
- **`ImplantDisplay`**
  - `boolean hidden(LivingEntity, String key)` (note: `LimbRenderContext` checks `"gorilla_arms"` for `replacesLimb` hiding)
- **`Installing`** (`com.chromeware.cyberware.Installing`)
  - `boolean supported(ItemStack)`, `void installHeld(Player)`, `boolean installStack(Player, ItemStack)`

## Surgery (`com.chromeware.surgery`)

- **`Surgery`**
  - `boolean armHardware(ItemStack)`, `boolean installable(ItemStack)`, `boolean belongs(ItemStack, String)`
- **`Sockets`**
  - `Component install(LivingEntity, ItemStack, Surgery.Removal)`, `ItemStack remove(LivingEntity, Surgery.Removal)`

## Humanity, Psychosis & Hallucinations

- **`com.chromeware.humanity.Humanity`**
  - `HumanityState state(Player)` -> `.loss()`
  - `void strain(Player, double)`, `void lose(Player, double)`, `void armHit(Player)`, `boolean psychotic(Player)`
  - `void forcePsychosis(ServerPlayer, int)`
- **`com.chromeware.humanity.HumanityRules`**
  - `double humanity(double loss)`
- **`com.chromeware.client.humanity.Hallucinations`**
  - Renders client-only disguised/ghost players holding guns (`Hallucinations$Ghost`, `AIMING`, `Acquaintances`).
- **`com.chromeware.client.humanity.PsychosisClient`**
  - Manages Chromeware's native GLSL `PostChain` psychosis shader + audio muffling + fog.

## Client Rendering, UI & Compat

- **`com.chromeware.client.cyberware.ArmFirstPerson`**
  - `void hardware(AbstractClientPlayer, ResourceLocation skin, HumanoidArm, ModelPart armPart, ModelPart sleevePart, PoseStack, MultiBufferSource, int packedLight, boolean vanillaHand)`
  - `boolean applies(Entity)`, `boolean ownsArm(AbstractClientPlayer, HumanoidArm)`
- **`com.chromeware.client.cyberware.CyberwareRig$Fit`**
  - `Fit.of(LivingEntity, HumanoidArm, ModelPart)` -> `float center()`, `boolean slim()`
- **`com.chromeware.client.cyberware.ImplantCreativeSections`**
  - `String category(ItemStack)`
  - Valid section order keys: `"frontal_cortex"`, `"operating_system"`, `"arms"`, `"face"`, `"skeleton"`, `"hands"`, `"nervous_system"`, `"circulatory_system"`, `"integumentary_system"`, `"legs"`, `"universal"`, `"combat"`, `"control"`, `"covert"`, `"ultimate"`, `"shards"`, `"engrams"`, `"misc"`.
- **`com.chromeware.ChromewareTabs`**
  - `IMPLANTS`, `NETRUNNING`
- **`com.chromeware.client.cyberware.ImplantTint`**
  - Per-piece recoloring using `assets/<ns>/models/cyberware/colors/<name>.json`.
- **`com.chromeware.compat.guns.GunCyberware`**
  - Native soft-compat gun detection and recoil/spread/sprint hooks for TaCZ, Point Blank, Scorched Guns, and Superb Warfare.
