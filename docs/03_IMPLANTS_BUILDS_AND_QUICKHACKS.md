# 03 — İmplantlar, Buildler ve Üretim Tasarımı

## 1. Base Mod (Create: Chromeware 1.5.5) Denge Revizyonu *(Aktif)*

Ana moddaki öne çıkan aykırı implantlar (`ImplantSettingsMixin`, `HumanityRulesMixin`, `OverdriveMixin`) "gerçekten buna değer mi?" felsefesiyle yeniden dengelenmiştir:
* **Kullanım Odaklı İnsanlık Ekonomisi:** Kapasite içi pasif takma kaybı `%50` yumuşatılırken, aktif implant kullanımı `%35` daha fazla İnsanlık yakar — krom takmak kolay, sürekli abanmak tehlikelidir.
* **Limitbreaker (Overdrive) Dengesi:** Hareket hızına bağlı ısınma (`0.35x` dururken → `1.85x` yüksek hızda) ve ani tek-atış yerine kontrollü artan yanma hasarı.
* **Aykırı İmplant Ayarları:** `Zetatech Berserk`, `Chrome Compressor`, `Kerenzikov+Defenzikov`, `Quantum Tuner+Axolotl`, `Chitin/Rara Avis/Epimorphic/Second Heart`, `COX-2`, `Isometric Stabilizer` değerleri dengelendi.
* *(Opsiyonel v1.1+: Base Chromeware implantlarının Create tarif revizyonu ileri sürüme bırakılmıştır.)*

---

## 2. Build Arketipleri (Örnek Yönelimler)

Oyuncunun her şeyi aynı anda takabilmesi yerine belirli **build kimliklerine** yönelmesi hedeflenir:

1. **Akıllı Nişancı (Smart Gunner — TaCZ / Point Blank Odaklı)**
   * *Çekirdek:* **Akıllı Bağlantı (Smart Link)** el/bilek implantı + optik hedefleme çipi.
   * *Güç:* Silah tepme kontrolü, daha hızlı nişan/şarjör, hedef işaretleme, silah-implant veri senkronizasyonu.
   * *Bedel:* Yüksek sinirsel yük; düşük Humanity'de yanlış hedef kilitleme, istemsiz silah çekme/nişan alma riski.
2. **Refleks / Hız Odaklı (Solo / Sandevistan Odaklı)**
   * *Çekirdek:* Sinir hızlandırıcılar, bacak aktüatörleri, refleks tetikleyiciler.
   * *Güç:* Anlık hız patlamaları, yüksek mobilite, refleks avantajı.
   * *Bedel:* Kritik psikolojik olaylarda refleks implantının **otomatik tetiklenmesi** (yanlış alarmda bile enerji/Humanity yakma ve oyuncuyu panik kararına itme).
3. **Ağır Gövde / Tank (Juggernaut)**
   * *Çekirdek:* Deri altı zırh plakaları, takviyeli iskelet, darbe emiciler.
   * *Güç:* Yüksek dayanıklılık ve geri itme direnci.
   * *Bedel:* Yüksek Humanity tüketimi, ağırlık/hareket dengesi, zırh katmanı arttıkça insanlıktan kopma hızı.
4. **Siber-Operatör (Quickhack Odaklı)**
   * *Çekirdek:* Siber-deck / sinirsel arayüz modülleri.
   * *Güç:* Çevreye, düşmanlara ve mekaniklere uzaktan dijital müdahale.
   * *Bedel:* Aşağıda detaylandırılan **"iki yüzlü / geç fark edilen bedel"** mekaniği.
5. **Create Mühendisi (Kinetik Teknisyen)**
   * *Çekirdek:* Mühendislik optikleri, mekanik manipülatörler, kinetik enerji arayüzleri.
   * *Güç:* `Create` makineleri ve atölye süreçleriyle sinerji.
   * *Bedel:* Savaş dışı görünse de yüksek seviye optimizasyon çipleri algı ve odak bozukluklarına kapı aralar.

---

## 3. Uygulanan Özel İmplantlar & Create Tarifleri

### A. Akıllı Bağlantı (`chromeware_plus:smart_link` — El İmplantı, 10 Kapasite)
* **İşlev:** Hem vanilla yay/arbalet/üçlü mızrak oklarını hem de `TaCZ`, `Scorched Guns`, `Superb Warfare` mermilerini havada fiziksel kavisle (`spherical lerp`) oyuncunun baktığı hedefe büker ve camgöbeği-altın iz bırakır. Bakış kilidi yaklaşık 1,2 saniye hafızada kalır; bakılan geçerli bir hedef yoksa mermi yönlendirilmez. Göz tarayıcısı açıkken optiğin duvar arkasında gösterdiği hedeflere de kilitlenir ve atış siperin etrafından dolaşır; kapalıyken yalnızca doğrudan görülen hedefler geçerlidir.
* **Denge Takası:** Tüm menzilli ve ateşli silah hasarını **`-%20`** azaltır (Chromeware Stats sekmesine de yansır).
* **Üretim (`minecraft:crafting_shaped` 3×3):** 2× `minecraft:comparator`, 1× `create:zinc_nugget`, 2× `create:electron_tube`, 1× `create:content_observer`, 3× `create:cinder_flour`.

### B. Siber Pençeler (`chromeware_plus:cyber_claws` — Kol İmplantı, 6 Kapasite, 2'li Stack)
* **İşlev:** Mantis Blades standardında içi oyuk önkol mekanizması + 3 kavisli pençe, 3 aşamalı açılma animasyonu, `ImplantTint` boyama desteği ve Kılıç büyüleri. Kısa basışta ultra hızlı ardışık pençe kombosu (`~2.86/sn`), basılı tutunca ileri atılımlı geniş alan **Yırtıcı Atılım** (`Predatory Lunge-Rend`).
* **Denge Takası:** Ham hasar ve hızı yüksektir ancak ağır zırhlı hedeflere karşı normal vuruşlarda **`-%55`** (`-%25` yüklü) zırh cezası yer.
* **Üretim (`create:mechanical_crafting` 3×6 → `2 adet`):** 9× `create:iron_sheet`, 2× `minecraft:grindstone` *(içerde girip çıkarken bilenme teması)*, 4× `create:brass_sheet`, 2× `create:precision_mechanism`.

### C. Kan Hırsı (`chromeware_plus:claws_bloodlust` — Siber Pençeler Eklentisi, +4 Kapasite)
* **İşlev:** Yüklü Yırtıcı Atılım ile hedef öldürüldüğünde bekleme süresini anında `0s` sıfırlar (zincirleme atılım) ve normal pençe vuruşlarında **`%100`** kanama uygular.
* **Üretim (`create:sequenced_assembly`, 2 döngü):** `minecraft:iron_sword` başlangıç → `minecraft:redstone` → `create:pulse_repeater` → `create:precision_mechanism` (`chromeware:incomplete_augment` ara parça).

### D. Zırh Yırtıcı (`chromeware_plus:claws_armor_ripper` — Siber Pençeler Eklentisi, +4 Kapasite)
* **İşlev:** Pençelerin zırha karşı hasar cezasını yarıya indirir. Her vuruş hedefin zırhını **`%8`** çatlatır (en fazla `%40`); zırh son vuruştan `5 sn` sonra toparlanır.
* **Üretim (`create:sequenced_assembly`, 2 döngü):** `minecraft:iron_axe` başlangıç → `create:sturdy_sheet` → `minecraft:diamond` → `create:precision_mechanism`.

### E. Biyo-Sifon (`chromeware_plus:claws_bio_siphon` — Siber Pençeler Eklentisi, +5 Kapasite)
* **İşlev:** Kanayan düşmana vurunca `0.5` can (saniyede en fazla iki kez), pençeyle düşman öldürünce `2` can kazandırır.
* **Üretim (`create:sequenced_assembly`, 2 döngü):** `minecraft:glass_bottle` başlangıç → `minecraft:glistering_melon_slice` → `create:fluid_pipe` → `create:precision_mechanism`.

---

## 4. Kaldırılan Deneysel İçerikler
* **`overclock_shard` (Sinirsel Aşırı Hızlandırma Çipi):** Basit iksir/buff eşyası tasarım diliyle örtüşmediği için projeden tamamen kaldırılmıştır; psikolojik bedel ve risk/ödül döngüsü bunun yerine **Gizli Akıl Sağlığı**, **13 Yerel Spark Olayı** ve **Bağımsız Delilik (Madness)** mekanikleri üzerinden yürütülür.
