# 02 — Humanity, Doğuştan Kapasite ve Sinirsel Profil Hesaplama Yapısı

Oyuncu bir dünyaya/sunucuya ilk kez katıldığında, sunucu tarafında tek seferlik bir **Sinirsel Profil (Neural Profile)** hesaplanır ve oyuncunun kalıcı verisine (`NeoForge AttachmentType` + `Codec`) kaydedilir.

Bu profil üç temel bileşenden oluşur:
1. **Maksimum Humanity Kapasitesi (`maxHumanity`)** — Oyuncunun ne kadar krom taşıyabileceği.
2. **İnsanlık Yıpranma Direnci (`humanityResistance`)** — İnsanlığın ne kadar *zor* veya *kolay* düşeceği.
3. **Gizli İnsanlık Profili (`hiddenPsycheMax` & `hiddenPsycheResistance`)** — Oyuncunun göremediği arka plan zihin dayanıklılığı *(aktif: gecikmeli travma motoru, ilaç bağımlılığı, dinamik halüsinasyon şekillendirme ve Delilik sinerjisiyle tam bağlıdır)*.

> **Not:** Aşağıdaki tüm ağırlık (weight), aralık (min/max) ve katsayılar varsayılan denge değerleridir; tamamı `chromeware_plus-server.toml` dosyasından düzenlenebilir.

---

## 1. Maksimum Humanity Kapasitesi (Ağırlıklı Nadirlik Sınıfları)

Her sınıfın sabit bir ağırlığı (olasılığı) ve kendi içinde küçük bir rastgele aralığı vardır. Böylece aynı sınıftaki iki oyuncunun bile birebir aynı değeri alması engellenir.

| Sınıf (`CapacityTier`) | Ağırlık (Şans) | Kapasite Aralığı *(Chromeware 1.5.5 taban=38 ölçeği)* | Özet Hissiyat |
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
* Görünen kapasitesi `STANDARD (36–44)` olan bir oyuncu, gizli değerde çok güçlü çıkıp ağır olaylara uzun süre direnebilir.
* Görünen kapasitesi `SUPERIOR (66–82)` olan bir oyuncu, gizli değerde kırılgan çıkıp *"Daha Humanity'm yarıda bile değil, neden bu kadar tuhaf şeyler oluyor?"* şaşkınlığını yaşayabilir.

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
| `%1 – %24` | **Eşikte (Critical)** | Sık halüsinasyonlar, dost/düşman karışıklığı, kendi kendine çalışan implantlar. |
| `%0` | **Siberpsikoz** | Ağır kriz durumu; en üst seviye client + server olayları, dışarıdan fark edilen belirtiler. |

### Katman B — Arka Plan Gizli Zihin & Travma Motoru *(Aktif)*
* `hiddenPsycheCurrent`, `hiddenPsycheMax`, `hiddenDrainMult` ve `HiddenTraumaData` (`latentTrauma`, `medicationDependent`, `violenceWeight`, `isolationWeight`, `chromeWeight`) **yalnızca sunucuda** saklanır, istemciye asla sızdırılmaz.
* Karanlıkta kalmak, kalabalık düşman grupları (`4+`), kışkırtılmamış öldürme zincirleri ve yoğun aktif krom kullanımı gecikmeli `latentTrauma` havuzunda birikir; eşik aşıldığında dalgalar halinde `hiddenPsycheCurrent` değerini aşındırır.
* `hiddenPsycheRatio <= %15` kırılma noktasında **İmmünosüpresan Bağımlılığı** başlar (*"Hâlâ Bir Umut Var mı?"* gizli başarımı). Kromu söküp aydınlık ve sakin ortamlarda vakit geçirerek tam iyileşme mümkündür.
* Biriken travmanın kaynağı (`VIOLENCE` / `ISOLATION` / `CHROME`), tetiklenen Spark halüsinasyonlarının türünü, sıklığını ve şiddetini dinamik olarak şekillendirir; aktif İmmünosüpresanlar ise halüsinasyon sıklığını `%68` azaltıp sert motor/ihanet krizlerini bastırır.

---

## 6. Bağımsız "Delilik" (Madness / Edgerunner Fury) Mekaniği *(Aktif)*

Create: Chromeware'in `%0` İnsanlık Siberpsikozundan tamamen **bağımsız** çalışan adrenalin/öfke taşması mekaniğidir:

* **Tetiklenme Koşulu:** Oyuncunun İnsanlığı **`%60`'ın altına** düştüğünde herhangi bir canlıyı öldürmek düşük bir ihtimalle Delilik başlatabilir.
* **Dinamik Olasılık Eğrisi:** `%60` sınırında **`%0.5`** (`baseChance`) ile başlar, İnsanlık `%0`'a yaklaştıkça **`%8.0`**'e (`maxChance`) kadar yükselir; kırılmış Gizli Akıl Sağlığı (`+%3`'e kadar) ve hızlı öldürme serileri (`+%2`'ye kadar) şansı hafifçe destekler.
* **Süre ve Uzatma:** Başlangıç **`8 saniye`** sürer. Delilik aktifken öldürülen her canlı süreyi **`+4 saniye`** uzatır (varsayılan üst tavan `45 sn`, config'ten `0` ile sınırsız yapılabilir).
* **Görsel & İşitsel Atmosfer:** Ekran yumuşak altın-sarı Fury atmosferiyle çevrelenir (öldürmelerde parlama nabzı + son 2 saniyede uyarı titreşimi), arka planda uzaktan yankılanan çılgınca kahkahalar (`chromeware_plus:madness_laugh`) çalar; ekranda dağınık, eğik harfli kelimeler belirip kaybolur (`client/MadnessWordsOverlay`, metinler `madness.chromeware_plus.*` dil anahtarlarında; takılı kromun önceki sahibinin sözleri de karışır) ve kamera hafifçe sallanır, son 3 saniyede yalnızca "BEN KİMİM?" kalır; çok oyunculuda diğer oyuncular altın kıvılcımlar ve hızlı göz glitch'i görür.
* **Artılar (`+`):**
  * **Sıfır Halüsinasyon:** Hem Spark olayları hem de Chromeware'in yerel `Hallucinations`, `PsychosisClient` ve `Shadows` efektleri tamamen bastırılır.
  * **Tam Kontrol:** Karakter kontrolünü asla kaybetmez (`Cyberpsycho` ve `PsychosisBerserk` kilitlenir).
  * **Hız & Savaş Patlaması:** `+%20` hareket hızı, `+%25` saldırı hızı (yakın dövüş + tüm kol implantları), `+%25` tüm silah/kol/menzilli hasar (Stats sekmesinde görünür).
  * **Verimlilik:** `-%55` implant İnsanlık tüketimi, `-%35` tüm implant bekleme süreleri (`QuantumTuner.cooldowns` + başlangıçta `%15` ve her öldürmede `%5` anlık cooldown kısaltması).
* **Bitiş Bedeli ("Yüksekten Uçan Sert Düşer"):**
  * Süre hayattayken tamamlandığında **`Yüksekten Uçan Sert Düşer` (`fly_high_fall_hard`)** başarımı verilir (Delilik sırasında ölmek sayılmaz).
  * Ardından kısa bir sinirsel çöküş (`3.5 sn` Yavaşlık I + `4 sn` Zayıflık I), geçici İnsanlık gerilimi ve öldürme sayısına bağlı gecikmeli Gizli Travma faturası işler (`30 sn` tekrar tetiklenmeme soğuması başlar).

---

## 7. Teknik Veri Modeli & Admin Komutları (NeoForge 1.21.1)

* `/cwplus profile info [oyuncu]` — Profil özeti (OP için gizli akıl sağlığı, `V/I/C` travma ağırlıkları, ilaç bağımlılığı ve Delilik ihtimali dahil).
* `/cwplus profile reroll <oyuncu>` — Sinirsel profili yeniden zar atarak hesaplar.
* `/cwplus profile simulate <adet>` — Nadirlik dağılımını simüle eder.
* `/cwplus spark list` / `/cwplus spark trigger <oyuncu> <olay|random>` — 13 Spark olayını listeler ve test eder.
* `/cwplus madness start <oyuncu> [saniye]` / `stop <oyuncu>` / `status [oyuncu]` — Delilik durumunu test eder veya anlık tetikleme oranını gösterir.
* `/cwplus test spawn_psycho` / `make_psycho` — Siberpsikoz test mob'u oluşturur.
