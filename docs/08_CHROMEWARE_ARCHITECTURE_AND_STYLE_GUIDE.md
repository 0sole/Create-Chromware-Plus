# 08 — Create: Chromeware Mimarisi, Stil Rehberi ve Tarihsel Mod Denetimi

> [!NOTE]
> **Güncel Durum Notu (28.12.2026):** Bu doküman ilk olarak `Create: Chromeware 1.5.1` analizi sırasında oluşturulmuş tarihsel mimari ve stil referansıdır. Proje artık **`Create: Chromeware 1.5.5`** (`chromeware-1.5.5.jar`) hedefine geçmiştir ve aşağıdaki Bölüm 2'de listelenen sorunların tamamı (V8 64×64 anti-slop model, 4 varyant + sleeve, 3D elde görünüm, PlayerAnimationLib animasyonları, `ImplantTint`, Create tarifleri, `overclock_shard` temizliği, Smart Link v3, yerel tooltip'ler, Madness & Spark entegrasyonu) giderilmiştir. Canlı durum ve güncel iş listesi için kök dizindeki **`CLAUDE.md`**, **`AGENTS.md`** ve **`docs/06_ROADMAP.md`** dosyalarına bakın.

Bu doküman, temel mod olan **`Create: Chromeware`** üzerinde yapılan derin bytecode ve asset incelemesinin kalıcı özetidir. Gelecek sohbetlerde ve geliştirmelerde, `Create: Chromeware Plus` eklemelerinin ana modun yanında **sırıtmaması** ve **çökmemesi** için mimari stil rehberi olarak kullanılır.

---

## 1. Create: Chromeware 1.5.1 Nasıl İnşa Edilmiş?

Create: Chromeware 1.5.1, 2.784 dosya içeren son derece cilalı bir NeoForge 1.21.1 + Create + PlayerAnimationLib modudur. Başlıca dahili sistemleri:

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

## 2. "Benim Eklediğim Şeyler Neden Çok Sırıtıyor?" — Detaylı Teşhis

Mevcut `Create: Chromeware Plus` kodu `chromeware-1.5.1.jar` ile satır satır ve piksel piksel karşılaştırıldığında **7 somut uyumsuzluk** tespit edildi:

### A. 3D Pençe Modeli & Doku Çözünürlüğü Uyumsuzluğu (En Büyük Görsel Sorun)
1. **Texel Yoğunluğu (Çözünürlük) Çatışması:**
   - Ana modun entity dokuları **`64×64`** (eski sürümlerde `32×32`) ve Create tarzı yumuşak el boyaması piksel sanatıdır (`entity_gorilla_arms_fist.png`, `entity_mantis_blades_bio.png`).
   - Mevcut `cyber_claws.png`, `DesignClaws.java` tarafından prosedürel üretilmiş **`128×128`** bir 4×4 karo atlastır; sert 1 piksellik çerçeveler, `(x+y)%4` diyagonal karbon ızgarası ve yapay şerit gradyanlar içerir. Minecraft'ın 16px/blok dünyasında aşırı gürültülü ve "kodla çizilmiş" görünür.
2. **Geometri ve Oran Sorunları:**
   - Pençe uçları `0.003` blok kalınlığında aşırı ince iğne prizmalar — Minecraft/Create'in tok, okunaklı blok-eğimli mekanik diliyle (Gorilla Arms / Mantis Blades) çatışıyor.
   - `cyber_claws_mesh.json` sadece `right` ve `left` varyantlarına sahip; **`slim_right` / `slim_left` (Alex kolları)** ve **`sleeve` (oyuncu skin'inin ceket/gömlek dış katmanı)** tamamen eksik! Pençe takınca oyuncunun kolundaki ceket/kol detayı yok oluyor.
   - `DesignClaws.java` içinde `mirrorToLeft` sağ kol UV'lerini (`[40..56, 16..32]`) sol kola kopyalıyor; sol kol kendi skin UV'sini (`[32..48, 48..64]`) okumuyor.
3. **Elde / Yerde 3D Item Modeli Yok:**
   - `gorilla_arms.json` ve `mantis_blades.json`, `neoforge:separate_transforms` kullanarak GUI'de `16×16` ikon, elde/yerde/çerçevede ise gerçek 3D mekanik model gösterir.
   - `cyber_claws.json` şu an düz `minecraft:item/handheld` (kılıç gibi tutulan 2D piksel kağıdı).
4. **Animasyon Yok (PlayerAnimationLib Kullanılmamış):**
   - Ana moddaki her kol silahı (`gorilla_arms.json`, `mantis_blades.json`, `monowire.json`), `PlayerAnimationLib` ile R'ye basınca pürüzsüz açılış, 1. şahıs/3. şahıs duruş ve sağ-sol saldırı animasyonu oynatır.
   - Pençelerde animasyon yok; R'ye basınca 1 karede ışınlanır gibi şekil değiştiriyor ve 1. şahısta sabit `14° / -8°` eğim veriliyor.
5. **Chrome Arm (`CYBER_ARM`) ve `ImplantTint` Desteği Yok:**
   - Oyuncuda Chrome Kol takılıysa bile pençe etten kol çiziyor; renk özelleştirme (`colors/cyber_claws.json`) desteklenmiyor.

### B. 16×16 Item İkonları Stili
- Ana modun ikonları (`gorilla_arms.png`, `mantis_blades.png`, `handle_wrap.png`, `shock_absorber.png`, `data_shard.png`, `combat_shard.png`):
  - **Renkli koyu dış hatlar** kullanır (bakırda koyu kahve, çelikte koyu petrol/arduvaz, shard'da koyu bordo — neredeyse asla saf siyah `#000000` değil).
  - Siluetler dinamik 45° diyagonal açılıdır ve Create'in sol-üst ışık yönünü izler.
- Mevcut `smart_link.png`, `overclock_shard.png` ve `cyber_claws.png` ağır siyaha yakın dış hatlı ve simetrik/kutu formunda olduğundan envanterde hemen sırıtıyor.

### C. Oynanış & Sistem Entegrasyonu Eksikleri
1. **Sıfır Crafting Tarifi:** `data/chromeware_plus/recipe/` klasörü yok — tüm yeni eşyalar sadece Creative'den alınabiliyor. Ana modun mevcut tariflerinin/dengesinin revizyonu (Vizyon Prensip 1) henüz hiç yapılmadı.
2. **Overclock Shard Ana Modla Çelişiyor:** Ana modda tam teşekküllü `Cyberdeck + Quickhack` ve `NeckPorts + SkillShardItem` sistemleri varken, sağ tıklayınca vanilla `Speed II / Haste II / Strength I / Night Vision` iksir efekti verip chate `[OVERCLOCK]` yazan bir eşya klasik "amatör mod eşyası" hissi veriyor.
3. **Smart Link Çok Yüzeysel:** Şu an sadece `LivingIncomingDamageEvent`'te `%22 / %15` düz hasar artışı yapıyor; ana modun zaten var olan `GunCyberware` (TaCZ/Point Blank tepme/yayılma) ve `KiroshiHighlights` sistemlerine bağlı değil, düşük Humanity'de yanlış hedef/tetik tepkisi vermiyor.
4. **Spark HUD & Chat Uyarıları Ana Modun Psikoz Sistemiyle Çatışıyor:** `SparkHudOverlay.java` ekrana düz `graphics.fill` kırmızı/gri şeritler ve `[KIROSHI ALERT]` metin kutusu çiziyor, chate `[THREAT] ...` spamlıyor. Oysa Create: Chromeware'in kendi `PsychosisClient` GLSL shader'ı ve `Hallucinations` sahte silahlı oyuncu render'ı zaten var! Spark motoru düz banner çizmek yerine Chromeware'in kendi psikoz/halüsinasyon/Sandevistan sistemlerini tetikleyip genişletmeli.
5. **Eski/Kullanılmayan Dil Anahtarları:** `lang/*.json` dosyalarında eski sürümden kalan `line1/line2/line3/install_hint/strain` gibi ölü anahtarlar bulunuyor.

---

## 3. Pençe İmplantı Çökme Nedeni & Kalıcı Çözümü (24.12.2026)

- **Hata:** `java.lang.IllegalStateException: Not building!` (`BufferBuilder.ensureBuilding` ← `CyberClawsMesh.emit` ← `CyberClawsClientRenderer.renderFullArm` ← `CyberwareScreen$CyberwarePlayerPreview.render`).
- **Sebep:** `CyberClawsClientRenderer` aynı anda iki ayrı `RenderType` için `buffers.getBuffer(...)` çağırıp iki `VertexConsumer`'ı elinde tutuyordu (`skinVc` ve `hwVc`). Minecraft 1.21.1'de `MultiBufferSource.BufferSource` (özellikle `InventoryScreen.renderEntityInInventory` ve `ImmediatelyFast` altında) ikinci `getBuffer()` çağrısında ilk `BufferBuilder`'ı kapatır/flush eder; ilk `skin` quad'ı yazılırken anında çöker.
- **Kalıcı Mimari Düzeltme:**
  1. `CyberClawsMesh.emitPass(...)` + `CyberClawsClientRenderer`: Katı 2-geçişli (Pass 1: sadece `skin`, Pass 2: sadece `hardware`) `entityCutoutNoCull` render + `LivingEntityRenderer.getOverlayCoords` + `CyberwareRig.Fit` + `try/finally pose.popPose()`.
  2. `ArmImplantMixin`: `ArmImplant#replacesLimb` pençeler için `true` döner → `LimbRenderContext` vanilla kolu/ceketi her yerde (1. şahıs, 3. şahıs, CyberwareScreen, Faceplate, Engram, kopan uzuvlar) güvenli biçimde gizler. Kırılgan `RenderPlayerEvent.Pre/Post` kaldırıldı.
  3. `ArmFirstPersonMixin`: `PlayerHandClawsMixin` (renderHand `@HEAD` iptali) yerine doğrudan `ArmFirstPerson#hardware` `@TAIL` noktasına bağlandı.
  4. `ArmHardwareMixin`: `ArmHardware#meleeOut` pençeler açıkken `true` döner → vanilla blok kırma/çift vuruş engellenir.

---

## 4. Sonraki Adımlar (Öncelikli Kalite İyileştirme Planı)

1. **Pençeler Görsel & Animasyon Yenilemesi (v2):**
   - Blockbench ile Create/Gorilla Arms oranlarında **4 varyantlı + `sleeve` katmanlı** model ve **`64×64`** el boyaması Create paletli doku hazırlanması.
   - `PlayerAnimationLib` ile deploy / idle / left-right slash animasyonları + `neoforge:separate_transforms` 3D item modeli + `ImplantTint` renk haritası.
2. **İkon & Tarif Paketi:**
   - 16×16 ikonların Create: Chromeware paleti ve açılı siluet diliyle yeniden çizilmesi.
   - `data/chromeware_plus/recipe/` altında `create:mechanical_crafting` & `minecraft:crafting_shaped` tarifleri + base Chromeware denge revizyonu.
3. **Smart Link & Overclock & Spark Yeniden Entegrasyonu:**
   - `SmartLink` → `GunCyberware` + `KiroshiHighlights` + düşük Humanity yanlış alarm/misfire.
   - `Overclock` → Vanilla iksir eşyası yerine gerçek Quickhack / Neck-Port Shard mekaniği.
   - `SparkEventManager` → Düz 2D banner + chat spam yerine Chromeware'in `PsychosisClient` + `Hallucinations` + otomatik `Sandevistan` tetikleme entegrasyonu.
