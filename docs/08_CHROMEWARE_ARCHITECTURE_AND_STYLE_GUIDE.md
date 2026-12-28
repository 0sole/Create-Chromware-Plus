# 08 — Create: Chromeware Mimarisi, Stil Rehberi ve Çökme Dersleri

Bu doküman, temel mod olan **`Create: Chromeware`** üzerinde yapılan derin bytecode ve asset incelemesinin kalıcı özetidir. Gelecek sohbetlerde ve geliştirmelerde, `Create: Chromeware Plus` eklemelerinin ana modun yanında **sırıtmaması** ve **çökmemesi** için mimari stil rehberi olarak kullanılır.

---

## 1. Create: Chromeware 1.5.5 Nasıl İnşa Edilmiş?

Create: Chromeware 1.5.5, son derece cilalı bir NeoForge 1.21.1 + Create + PlayerAnimationLib modudur. Başlıca dahili sistemleri:

| Sistem | Paket / Sınıflar | Ne İşe Yarar? |
|--------|------------------|---------------|
| **Kol İmplantları (Arm Hardware)** | `ArmImplant`, `ArmImplants`, `ArmControls`, `ArmHardware`, `GorillaCombat`, `MantisImplant`, `MonowireImplant`, `ProjectileLauncher` | R tuşuyla aç/kapa, sol/sağ kol tuşuyla saldırı/şarj, `ArmHardware.meleeOut` ile vanilla kazma/vurmayı engelleme, silah çekince otomatik kapatma (`gunDrawn`). |
| **Slot İmplantları** | `Implant` (enum), `ImplantCategory` (9 kategori), `InventoryImplants`, `CyberwareSlots`, `CyberwareStats`, `CyberwareCapacity` | Hands, Face, Skeleton, Circulatory, Frontal Cortex, Nervous, Integumentary, Legs, Operating System. |
| **Cerrahi & Kurulum** | `Surgery`, `Sockets`, `Installing`, `SurgeryChairBlock`, `CyberwareScreen`, `PreviewDeploy` | Cerrahi koltukta Mechanical Arm ile kurulum, ekran önizlemesi (`CyberwarePlayerPreview` + `PreviewDeploy`). |
| **Uzuv & Gövde Render** | `LimbRenderContext`, `ClippedLimbRenderer`, `CyberLimbRenderer`, `ArmFirstPerson`, `PlayerRendererMixin`, `LivingEntityRendererMixin` | Kopan uzuvlar, Chrome kol/bacak çerçeveleri (`CYBER_ARM`), `ArmImplant.replacesLimb()` ile vanilla kolun temiz gizlenmesi, Faceplate/Engram uyumu. |
| **3D Model & Animasyon** | `GorillaGeometry` (format 2), `CyberwareRig` (kemik hiyerarşili rig), `HardwareItems` (`neoforge:separate_transforms`), `PlayerAnimationLibNeo` (`player_animations/*.json`) | 1. şahıs ve 3. şahıs tam animasyonlu kol silahları + elde/yerde 3D item görünümü + GUI'de 16×16 ikon. |
| **Renk Özelleştirme** | `ImplantTint`, `ImplantColors`, `models/cyberware/colors/*.json` | Oyuncunun her implant parçasını Ripperdoc/Cyberware ekranından boyayabilmesi. |
| **İnsanlık & Psikoz** | `Humanity`, `HumanityRules`, `Hallucinations`, `PsychosisClient` (GLSL post-process shader!), `Shadows`, `PsychoEyes`, `Acquaintances` | Ana modda **zaten** GLSL shader tabanlı psikoz bozulması ve silah tutan sahte oyuncu hayaletleri (`Hallucinations$Ghost`) mevcut! |
| **Silah Uyumluluğu** | `com.chromeware.compat.guns.GunCyberware` + 53 adet compat mixin (`Tacz*`, `PointBlank*`, `Scorched*`, `Superb*`) | TaCZ ve Point Blank için tepme, yayılma, sprint, ateş hızı, mermi izi kancaları zaten ana modda var. |
| **Netrunning & Çipler** | `Quickhack`, `QuickhackItem`, `DeckState`, `BreachScreen`, `SkillShardItem`, `NeckPorts`, `DataShardItem` | Cyberdeck + RAM + Tier'lı Quickhack sistemi ve boyun portu çipleri. |
| **Tooltip & Kreatif Sekme** | `ImplantTooltips`, `ImplantCreativeSections`, `ChromewareTabs` (`IMPLANTS`, `NETRUNNING`), `ImplantSettings` (`config/chromeware-*.json`) | Config'ten dinamik okunan `{+$val%}` / `{!$bad}` / `{~$neutral}` token formatlı tooltipler. |
| **Tarifler (226+ Tarif)** | `data/chromeware/recipe/` | Büyük implantlar `create:mechanical_crafting` (5×5 / 5×4), küçükler `minecraft:crafting_shaped`, sıvılar `create:mixing` / `create:filling`. |

---

## 2. Pençe İmplantı Çökme Nedeni & Kalıcı Çözümü (24.12.2026)

- **Hata:** `java.lang.IllegalStateException: Not building!` (`BufferBuilder.ensureBuilding` ← `CyberClawsMesh.emit` ← `CyberClawsClientRenderer.renderFullArm` ← `CyberwareScreen$CyberwarePlayerPreview.render`).
- **Sebep:** `CyberClawsClientRenderer` aynı anda iki ayrı `RenderType` için `buffers.getBuffer(...)` çağırıp iki `VertexConsumer`'ı elinde tutuyordu (`skinVc` ve `hwVc`). Minecraft 1.21.1'de `MultiBufferSource.BufferSource` (özellikle `InventoryScreen.renderEntityInInventory` ve `ImmediatelyFast` altında) ikinci `getBuffer()` çağrısında ilk `BufferBuilder`'ı kapatır/flush eder; ilk `skin` quad'ı yazılırken anında çöker.
- **Kalıcı Mimari Düzeltme:**
  1. `CyberClawsMesh.emitPass(...)` + `CyberClawsClientRenderer`: Katı 2-geçişli (Pass 1: sadece `skin`, Pass 2: sadece `hardware`) `entityCutoutNoCull` render + `LivingEntityRenderer.getOverlayCoords` + `CyberwareRig.Fit` + `try/finally pose.popPose()`.
  2. `ArmFirstPersonMixin`: `PlayerHandClawsMixin` (renderHand `@HEAD` iptali) yerine doğrudan `ArmFirstPerson#hardware` `@TAIL` noktasına bağlandı.
  3. `ArmHardwareMixin`: `ArmHardware#meleeOut` pençeler açıkken `true` döner → vanilla blok kırma/çift vuruş engellenir.
