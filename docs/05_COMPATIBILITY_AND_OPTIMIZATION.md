# 05 — Mod Uyumluluğu ve SP/MP Optimizasyonu

## 1. Mod Uyumluluk Matrisi

Tüm opsiyonel mod entegrasyonları **yumuşak bağımlılık (soft dependency)** olarak tasarlanır. İlgili mod yüklü değilse kendi modülünü güvenle devre dışı bırakır ve asla çökme (`ClassNotFoundException`) yaratmaz.

| Mod | Bağımlılık Tipi | Entegrasyon Kapsamı |
|-----|-----------------|---------------------|
| **Create: Chromeware 1.5.5** | Zorunlu | Humanity API/hook'ları, implant slotları, mevcut implant denge revizyonu, refleks/cooldown/Stats entegrasyonu, Delilik & Spark bastırması. |
| **Create** | Zorunlu | Ana modun üretim diliyle uyumlu tarifler (`Sequenced Assembly`, `Mechanical Crafter`, `Deployer`, `Spout`), mühendislik temalı implant sinerjileri. |
| **TaCZ (Timeless and Classics Zero)** | Opsiyonel | **Smart Link** uyumluluğu, silah tutuş/nişan/geri tepme/şarjör etkileşimi, halüsinasyon sırasında arkadaşın elinde sahte silah nişanı render'ı, istemsiz silah çekme/nişan/tetik. |
| **Point Blank** | Opsiyonel | TaCZ ile ortak bir **Silah Soyutlama Katmanı (`IGunCompatAdapter`)** üzerinden aynı Smart Link ve psikolojik olay desteği. |
| **Simple Voice Chat** | Opsiyonel | Kriz anlarında gelen seslerin boğuklaştırılması (low-pass filter), kesilmesi (packet drop simülasyonu) veya parazitlenmesi. |

### Silah Uyumluluğu Mimarisi (`IGunCompatAdapter`)
`TaCZ` ve `Point Blank` kodları doğrudan ana mantığın içine dağıtılmaz. Bunun yerine tek bir arayüz üzerinden yönetilir:
* `isHoldingGun(Player)`
* `findGunSlotInHotbar(Player)`
* `applySmartLinkModifiers(Player, GunContext)`
* `triggerInvoluntaryAim(Player, TargetPos)` / `triggerInvoluntaryFire(Player)`
* `renderHallucinatedAimPose(RemotePlayer, TargetEntity)` *(Client-side)*

---

## 2. Tekli (SP) ve Çok Oyunculu (MP) Optimizasyon Stratejisi

### Sunucu (Server-Side) Performans Kuralları
1. **Tick Başına Ağır Tarama Yok:** Olay yöneticisi her tick (20 TPS) tüm dünyayı taramaz. Oyuncu başına seyrek aralıklarla (ör. her `40–100` tick'te bir, oyuncular arası kademeli/staggered) hafif kontroller yapar.
2. **Sadece Risk Altındaki Oyuncular İşlenir:** Humanity değeri `%75+` (Stabil) olan oyuncular olay tarayıcısı tarafından anında atlanır (`O(1)` erken çıkış).
3. **Sınırlı Yakınlık Taraması:** "Kıvılcım" senaryoları için çevre araması küçük bir yarıçapla (ör. `16–24` blok) sınırlandırılır ve yalnızca olay şansı tuttuğunda çalıştırılır.

### Ağ (Network) ve Senkronizasyon Kuralları
1. **Minimal Paket Boyutu:** Sunucu istemciye ham veri yığını değil, yalnızca `EventID + TargetEntityID + Duration + Seed` gibi birkaç baytlık küçük `CustomPacketPayload` paketleri gönderir.
2. **İstemciye Özel Gönderim:** Halüsinasyon paketleri `PacketDistributor.sendToPlayer(targetPlayer, payload)` ile **yalnızca ilgili oyuncuya** gider; diğer oyuncular gereksiz ağ trafiği almaz.
3. **Veri Senkronizasyonu:** Kapasite sınıfı ve Humanity değişiklikleri her tick değil, yalnızca değer değiştiğinde (dirty-flag) senkronize edilir.

### İstemci (Client-Side) Performans Kuralları
1. **Saf Client Render:** Sahte varlıklar, sahte nişan pozları ve HUD bozulmaları sunucuda gerçek `Entity` spawn etmez; yalnızca istemci tarafında hafif render katmanları (render hooks / overlay) ile çizilir.
2. **Önbellekli (Cached) Efektler:** Shader, ses ve HUD overlay kaynakları olay anında yeniden yüklenmez, önceden hazırlanmış havuzlardan kullanılır.

---

## 3. Geliştirme & Test Ortamı Mod Seti (`runClient` / `runServer`)

Geliştirme ve test süreçlerinde hem hızlı test yapabilmek hem de gerçek modpaketi performans/render uyumluluğunu (`Sodium` altında özel halüsinasyon render'larının bozulmadığını doğrulamak gibi) görmek için aşağıdaki modlar Gradle'da **yalnızca test çalışma zamanı (`localRuntime`)** olarak eklenecektir *(derlenen mod JAR'ına zorunlu bağımlılık olarak yazılmaz)*:

| Kategori | Modlar (1.21.1 NeoForge) | Test Ortamındaki Amacı |
|----------|--------------------------|------------------------|
| **Zorunlu Temel** | `Create 6.0.10+`, `Create: Chromeware 1.5.5` | Ana mod entegrasyonu, tarifler, implantlar, Delilik ve Humanity testleri. |
| **Opsiyonel Entegrasyon** | `TaCZ`, `Point Blank`, `Simple Voice Chat` | Smart Link, silah halüsinasyonları ve ses bozulması testleri. |
| **Geliştirici Konforu (QoL)** | `JEI` (Just Enough Items), `Mouse Tweaks`, `Jade` | Hızlı tarif/eşya kontrolü, envanter yönetimi ve blok/varlık bilgisi. |
| **Performans & Render Testi** | `Sodium` *(1.21.1 NeoForge)*, `Lithium`, `FerriteCore`, `ImmediatelyFast` | Gerçek oyuncu ortamında FPS/render uyumluluğunu (özellikle Sodium ile sahte varlık/HUD shader uyumluluğunu) doğrulamak. |
| **Profilleme** | `Spark` | Tekli ve çok oyunculu testlerde tick/MSPT ve ağ yükü ölçümü. |
