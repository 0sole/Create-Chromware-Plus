# 02 — Humanity, Doğuştan Kapasite ve Sinirsel Profil Hesaplama Yapısı

Oyuncu bir dünyaya/sunucuya ilk kez katıldığında, sunucu tarafında tek seferlik bir **Sinirsel Profil (Neural Profile)** hesaplanır ve oyuncunun kalıcı verisine (`NeoForge AttachmentType` + `Codec`) kaydedilir.

Bu profil üç temel bileşenden oluşur:
1. **Maksimum Humanity Kapasitesi (`maxHumanity`)** — Oyuncunun ne kadar krom taşıyabileceği.
2. **İnsanlık Yıpranma Direnci (`humanityResistance`)** — İnsanlığın ne kadar *zor* veya *kolay* düşeceği.
3. **Gizli İnsanlık Profili (`hiddenPsycheMax` & `hiddenPsycheResistance`)** — Oyuncunun göremediği arka plan zihin dayanıklılığı *(Faz 3'te tam olay örgüsüne bağlanacak, ancak Faz 1'den itibaren her oyuncu için hesaplanıp saklanacak)*.

> **Not:** Aşağıdaki tüm ağırlık (weight), aralık (min/max) ve katsayılar varsayılan denge değerleridir; tamamı `chromeware_plus-server.toml` dosyasından düzenlenebilir olacaktır.

---

## 1. Maksimum Humanity Kapasitesi (Ağırlıklı Nadirlik Sınıfları)

Her sınıfın sabit bir ağırlığı (olasılığı) ve kendi içinde küçük bir rastgele aralığı vardır. Böylece aynı sınıftaki iki oyuncunun bile birebir aynı değeri alması engellenir.

| Sınıf (`CapacityTier`) | Ağırlık (Şans) | Kapasite Aralığı *(Chromeware 1.5.1 taban=38 ölçeği)* | Özet Hissiyat |
|------------------------|----------------|-------------------------------------------------------|---------------|
| `FRAGILE` *(Hassas)* | `10` (`%10.0`) | `28 – 34` | Çok dikkatli build gerektirir; her implant kritik karar. |
| `STANDARD` *(Yaygın)* | `55` (`%55.0`) | `36 – 44` | Çoğu oyuncunun standardı (varsayılan 38 civarı); dengeli risk-ödül. |
| `RESILIENT` *(Nadir)* | `23` (`%23.0`) | `48 – 60` | 1–2 ekstra ağır implantı rahatça taşıyabilir. |
| `SUPERIOR` *(Epik)* | `10` (`%10.0`) | `66 – 82` | İleri seviye karma buildler kurabilir. |
| `ANOMALY` *(Özel Sınıf)* | `2` (`%2.0`)* | `95 – 120` | Sunucuda efsaneleşen çok nadir birey. *(Config'de `%1` yapılabilir.)* |

*Toplam ağırlık = `100` (dinamik olarak tüm ağırlıkların toplamına bölünür, config'de değiştirildiğinde sistem otomatik normalize eder).*

---

## 2. İnsanlığın Ne Kadar Zor Gideceği (`humanityDrainMultiplier`)

Sadece kapasitenin büyük olması yetmez; **insanlığın ne hızla/zorlukla tükendiği** ayrı bir katsayıyla belirlenir.
* **`drainMultiplier < 1.0`** → İnsanlık daha **zor** gider (daha dirençli).
* **`drainMultiplier = 1.0`** → Normal tüketim/yıpranma.
* **`drainMultiplier > 1.0`** → İnsanlık daha **kolay** gider (daha hassas).

### Ağırlıklı Direnç Sınıfları (`ResistanceTier`)

| Direnç Sınıfı | Ağırlık (Şans) | `drainMultiplier` Aralığı | Anlamı |
|---------------|----------------|---------------------------|--------|
| `UNSTABLE` *(Kırılgan)* | `15` (`%15`) | `1.12 – 1.25` | İnsanlık %12–%25 daha hızlı düşer. |
| `NORMAL` *(Standart)* | `55` (`%55`) | `0.95 – 1.05` | Standart yıpranma hızı. |
| `TEMPERED` *(Dayanıklı)* | `22` (`%22`) | `0.82 – 0.94` | İnsanlık %6–%18 daha zor düşer. |
| `IRON_WILLED` *(Çelik İrade)* | `7` (`%7`) | `0.70 – 0.81` | İnsanlık %19–%30 daha zor düşer. |
| `UNYIELDING` *(Sarsılmaz)* | `1` (`%1`) | `0.58 – 0.68` | Çok nadir; insanlık olağanüstü zor tükenir. |

### Kullanım Formülü
Bir implant takıldığında veya psikolojik yıpranma gerçekleştiğinde:
```text
etkinHumanityKaybi = tabanKayip * drainMultiplier
```
*(İmplant takma maliyetinde tam sayıya yuvarlanır; süreli yıpranmalarda float hassasiyetinde biriktirilir.)*

---

## 3. Gizli İnsanlık Değeri (`HiddenPsyche`) Oran ve Şans Yapısı

Gizli insanlık değeri oyuncunun arayüzünde **asla görünmez**. Görünen kapasiteden **kısmen bağımsız** çekilir — bu sayede:
* Görünen kapasitesi `STANDARD (200)` olan bir oyuncu, gizli değerde çok güçlü çıkıp ağır olaylara uzun süre direnebilir.
* Görünen kapasitesi `SUPERIOR (320)` olan bir oyuncu, gizli değerde kırılgan çıkıp *"Daha Humanity'm yarıda bile değil, neden bu kadar tuhaf şeyler oluyor?"* şaşkınlığını yaşayabilir.

### Gizli Profil Sınıfları (`HiddenPsycheTier`)

| Gizli Sınıf | Ağırlık (Şans) | Gizli Kapasite (`hiddenMax`) | Olay Yıpranma Katsayısı (`hiddenDrainMult`) |
|-------------|----------------|------------------------------|---------------------------------------------|
| `FRACTURED_MIND` | `15` (`%15`) | `75 – 95` | `1.15 – 1.30` *(Olaylardan hızlı etkilenir)* |
| `BALANCED_MIND` | `55` (`%55`) | `100 – 125` | `0.95 – 1.05` *(Dengeli)* |
| `STEADY_MIND` | `22` (`%22`) | `130 – 160` | `0.80 – 0.94` *(Olaylara karşı dirençli)* |
| `ABERRANT_CALM` | `7` (`%7`) | `170 – 210` | `0.65 – 0.79` *(Soğukkanlı, geç kırılır)* |
| `VOID_ANCHOR` | `1` (`%1`) | `230 – 280` | `0.50 – 0.64` *(Efsanevi zihin direnci)* |

---

## 4. Denge Koruması ("Kötü Zar" & "Aşırı Şans" Kuralları)

Üç farklı zar atıldığında bir oyuncunun şanssızlıktan oynanamaz bir karakterle başlamasını engellemek için **hafif bir korelasyon / güvenlik ağı** uygulanır:

1. **Çifte Ceza Koruması (Bad-Luck Protection):**
   * Eğer oyuncu `CapacityTier = FRAGILE` çektiyse, `ResistanceTier` zarında `UNSTABLE` gelme ağırlığı yarıya indirilir (veya en az `NORMAL` garantilenebilir — config seçeneği).
2. **Anomali Bedeli (High-Tier Risk):**
   * `CapacityTier = ANOMALY` çeken oyuncu devasa kapasiteye sahiptir; ancak Humanity oranı `%25`'in altına düştüğünde tetiklenen olayların şiddeti normal bir oyuncuya göre daha yüksektir (*"Ne kadar yükseğe çıkarsan, düşüş o kadar sert olur"*).
3. **Kısmi Gizli Bağlantı (Soft Coupling):**
   * Gizli sınıf (`HiddenPsycheTier`), görünen kapasiteden %85 bağımsız çekilir; yalnızca %15 oranında görünen sınıfın yönüne hafif ağırlık kayması (bias) uygulanır.

---

## 5. Çift Katmanlı Eşik Sistemi

### Katman A — Görünen Humanity Eşikleri *(Faz 1 — Aktif)*
```text
humanityOrani = mevcutHumanity / maxHumanity
```

| Kalan Oran | Durum | Etkiler |
|------------|-------|---------|
| `%75 – %100` | **Stabil** | Olay yok / sistem erken çıkış (`O(1)`). |
| `%50 – %74` | **Gergin (Strained)** | Hafif HUD titremeleri, seyrek işitsel yanılsamalar. |
| `%25 – %49` | **Kırılgan (Fractured)** | Algı bükülmeleri, sahte varlıklar, "Kıvılcım" olayları, nadir istemsiz silah/implant tepkileri. |
| `%1 – %24` | **Eşikte (Critical)** | Sık halüsinasyonlar, dost/düşman karışıklığı, Voice Chat bozulmaları, kendi kendine çalışan implantlar. |
| `%0` | **Siberpsikoz** | Ağır kriz durumu; en üst seviye client + server olayları, dışarıdan fark edilen belirtiler. |

### Katman B — Arka Plan Gizli Zihin Değeri *(Faz 3 — Aktif Edilecek)*
* Faz 1'de `hiddenPsycheCurrent`, `hiddenPsycheMax` ve `hiddenDrainMult` değerleri oyuncu profilinde **hesaplanıp saklanır**, fakat olay motoruna bağlanmaz.
* Faz 3'te kararlar (halüsinasyonda dostu vurmak vs. sakin kalmak, tuzaklı Quickhack kullanımı, uzun süre düşük Humanity'de yaşamak) bu gizli değeri dinamik olarak değiştirip olay eşiklerini gizlice kaydıracaktır.

---

## 6. Teknik Veri Modeli ve Algoritma Taslağı (NeoForge 1.21.1)

Kodlamaya geçtiğimizde bu yapı doğrudan aşağıdaki veri modeliyle (`AttachmentType<NeuralProfileData>`) uygulanacaktır:

```java
public record NeuralProfileData(
    CapacityTier capacityTier,
    int maxHumanity,
    ResistanceTier resistanceTier,
    float humanityDrainMultiplier,
    HiddenPsycheTier hiddenPsycheTier,
    float hiddenPsycheMax,
    float hiddenPsycheCurrent,
    float hiddenPsycheDrainMultiplier,
    boolean initialized
) {}
```

### Başlangıç Zar Algoritması (Server-Side, `PlayerLoggedInEvent`)
```text
1. Oyuncuda `NeuralProfileData.initialized == true` ise hiçbir şey yapma.
2. Sunucu RNG (`RandomSource`) ile:
   a. `capacityTier = weightedRoll(config.capacityWeights)`
   b. `maxHumanity = randomInt(capacityTier.min, capacityTier.max)`
   c. `resistanceWeights = applyBadLuckProtection(config.resistanceWeights, capacityTier)`
   d. `resistanceTier = weightedRoll(resistanceWeights)`
   e. `drainMult = randomFloat(resistanceTier.min, resistanceTier.max)`
   f. `hiddenWeights = applySoftCoupling(config.hiddenWeights, capacityTier, 0.15f)`
   g. `hiddenTier = weightedRoll(hiddenWeights)`
   h. `hiddenMax = randomFloat(hiddenTier.minMax, hiddenTier.maxMax)`
   i. `hiddenDrainMult = randomFloat(hiddenTier.minDrain, hiddenTier.maxDrain)`
3. `NeuralProfileData` oluştur (`hiddenPsycheCurrent = hiddenMax`, `initialized = true`).
4. Oyuncu `Attachment` verisine yaz ve **yalnızca görünen alanları** (`capacityTier`, `maxHumanity`, `resistanceTier`, `drainMult`) oyuncunun istemcisine senkronize et.
   (ÖNEMLİ: `hiddenPsyche*` alanları HİÇBİR ZAMAN istemciye/client'a gönderilmez — hile/mod ile okunmasını önlemek için sadece sunucuda kalır!)
```

### Admin & Test Komutları (Planlanan)
* `/cwplus profile info <oyuncu>` — Oyuncunun profilini (admin için gizli değerler dahil) gösterir.
* `/cwplus profile reroll <oyuncu>` — Oyuncunun sinirsel profilini yeniden zar atarak hesaplar.
* `/cwplus profile set <oyuncu> <maxHumanity> <drainMultiplier>` — Test/RP amaçlı manuel değer atar.
