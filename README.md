# Create: Chromeware Plus

**Create: Chromeware** için geliştirilmiş bir eklenti modu.  
Minecraft `1.21.1` · NeoForge `21.1.268` · Temel Mod: `Create: Chromeware 1.5.5`

---

## Nasıl yapıldı

- **Kod:** Tamamı yapay zekâ ile yazıldı (Gemini Neon 4 ve Claude Opus 5.6). Fikirler, tasarım kararları ve oyun içi testler sole'a ait.
- **Modeller:** Yarısı sole, yarısı Gemini Neon.
- **Animasyonlar:** %80'i sole, kalanı yapay zekâ.
- **Logo ve kapak görselleri:** Yapay zekâ ile yapıldı, fikir sole'a ait.
- **Delilik kahkahaları:** Eldritch Grim'in [Evil Laughs Pack](https://opengameart.org/content/evil-laughs-pack) (CC0) ve AntumDeluge'un [Evil Laugh](https://opengameart.org/content/evil-laugh) (CC0) kayıtlarından kesilip düzenlendi.

---

## Depoda bilerek olmayanlar

Create: Chromeware kapalı kaynaklıdır ve hakları breenihilation'a aittir. Bu yüzden ona ait hiçbir şeyi burada paylaşmıyoruz:
- Gorilla kollarının gövde hareketleri ve Mantis bıçaklarının hareketi: oyun açılırken senin kurulu Chromeware'inden okunur.
- Çalıştığımız Blender dosyaları, pençe animasyon aracı ve bazı görseller: içlerinde orijinal model ve dokular olduğu için yalnızca geliştiricide durur.
- Orijinal modun iç yapısını ayrıntılı anlatan notlarımız ve renk tablolarımız.

Buradaki her şey bizim yazdığımız kısımdır. Mod, Create: Chromeware kurulu olmadan çalışmaz.

---

## Neden Böyle Bir Mod?

`Create: Chromeware` zaten tek başına çok keyifli bir mod, ama bir süre oynadıktan sonra neredeyse her slota implant doldurup durdurulamaz bir makineye dönüşmek biraz fazla kolaylaşıyor. **Create: Chromeware Plus** oyunu sırf zor olsun diye cezalandırmak yerine, krom takmayı yeniden gerilimli, derin ve anlamlı hale getirmeyi amaçlıyor.

Yeni bir implantı takmadan önce iki saniye durup *"bunu gerçekten takmalı mıyım, bedelini kaldırabilir miyim?"* diye düşünüyorsan mod görevini yapıyor demektir.

---

## Oyuna Neler Ekliyor?

### Doğuştan Gelen Sinirsel Profil
Dünyaya ilk girdiğinde her oyuncuya şansa bağlı olarak kendi **krom kapasitesi**, **insanlık direnci** ve **gizli zihin dayanıklılığı** profili atanıyor. Bazı oyuncular kromu daha zor taşırken, çok nadir de olsa herkesin üstünde yük kaldırabilen *Anomali* profiller çıkabiliyor. Kimse tamamen aynı başlangıçla oyuna girmiyor, ama kimse de sınırsız değil.

### Takması Kolay, Kullanması Tehlikeli
- **Kullanıma dayalı İnsanlık kaybı:** Kapasitenin içinde kaldığın sürece implant takmak ilk başta masum görünüyor. Asıl bedel, o kromları savaşın ortasında aktif olarak zorlamaya başladığında ortaya çıkıyor.
- **Ana mod denge düzenlemeleri:** Aşırı güçlü kalan bazı implant ve kombolar (`Zetatech Berserk`, `Kerenzikov + Defenzikov`, `Chrome Compressor`, `Quantum Tuner`, `Axolotl`, `Second Heart`, `Chitin`, `Rara Avis`, `Epimorphic Skeleton`, `COX-2`, `Isometric Stabilizer`) daha dengeli değerlere çekildi. Sunucu yöneticileri isterse config üzerinden bunları kapatabilir veya kendi değerlerini koruyabilir.
- **Hareket hızına duyarlı Limitbreaker:** `Sandevistan Limitbreaker` artık sabit bir süreyle değil, hareket hızına göre ısınıyor. Dururken veya yürürken daha yavaş, depar atıp uçarken çok daha hızlı ısınıyor. Aşırı ısınma hasarı da birkaç saniyede tek atmak yerine, insanlığını yakarak risk almana izin veren daha kontrollü bir yapıya geçti.

### Arka Planda İşleyen Gizli Akıl Sağlığı & Halüsinasyon Şekillendirme
Karanlıkta uzun süre kalmak (**İzolasyon**), kışkırtılmadan katliama girmek (**Şiddet**) ve sürekli krom basmak (**Krom Aşırı Kullanımı**) anında seni cezalandırmıyor — başta hiçbir şey olmamış gibi devam ediyorsun. Ancak biriken stres zamanla dalgalar halinde çöküyor ve yaşadığın halüsinasyonların türünü doğrudan şekillendiriyor.

Kırılma eşiğine indiğinde artık `Immunosuppressant` olmadan ayakta kalmakta zorlanıyorsun. Yine de çıkışsız değil: kromlarını söküp aydınlık ve sakin ortamlarda vakit geçirirsen zihnin yavaş yavaş toparlanabiliyor.

### Bağımsız "Delilik" (Madness / Edgerunner Fury) Mekaniği
Siberpsikozdan tamamen ayrı çalışan, yüksek riskli bir adrenalin taşkını:
- İnsanlığın `%60`'ın altındayken her canlı öldürdüğünde düşük ama İnsanlık düştükçe yükselen bir ihtimalle (`%0.5` taban) tetiklenebilir.
- **8 saniye** sürer ve bu sürede öldürdüğün her canlı başına **+4 saniye** uzar (varsayılan tavan `45 sn`).
- Ekran altın-sarı bir atmosfere bürünür, uzaktan boğuk kahkahalar duyulur, dört bir yandan çarpık harfli yazılar belirip kaybolur; bu süre boyunca **sıfır halüsinasyon** ve **sıfır kontrol kaybı** ile hareket hızı (`+%20`), saldırı hızı (`+%25`), yakın/menzilli/ateşli silah hasarı (`+%25`), implant bekleme süresi azalması (`-%35`) ve İnsanlık tüketimi düşüşü (`-%55`) kazanırsın.
- Delilik bittiğinde kısa bir çöküş bedeli ve gecikmeli travma yankısı gelir; sağ çıkarsan **`Yüksekten Uçan Sert Düşer`** başarımı açılır.

### Siberpsikoz & 13 Farklı "Kıvılcım" Olayı
Sohbet ekranını dolduran sahte mesajlar ya da ucuz jumpscare'ler yok. İnsanlığın düştükçe algın ince ince seninle oynamaya başlıyor:
- Etraftaki mob'lar sen onlara dönüp bakana kadar kafasını kilitleyip sana dik dik bakabiliyor.
- Göz ucuyla tam kromlu kendi gölgeni görüp arkanı döndüğünde boşlukla karşılaşabiliyorsun.
- Yanındaki bir dostun ya da evcil hayvanın, bir anlığına elinde silahla üstüne yürüyormuş gibi görünebiliyor — tetiğe basıp basmamak tamamen sana kalıyor.
- Elin titremeye başlıyor, silah slotun kayıyor ya da kendi kendine açılıp bozuk sinyal veren hayalet bir Holocall çalıyor.
- Çok oyunculuda yanındaki diğer oyuncular da gözlerindeki arızayı ve kollarından sıçrayan kıvılcımları dışarıdan fark edebiliyor.

### Yeni İmplantlar, Eklentiler & Create Tarifleri
Hepsi doğrudan `Create: Chromeware 1.5.5`'in kendi menülerine, kol sistemine, tooltip/stat ekranlarına, renk özelleştirmesine ve Create üretim zincirine entegre:

- **Siber Pençeler (`cyber_claws`):** `R` tuşuyla açılıp kapanan, 3 aşamalı menteşeli önkol yuvasına ve dahili bileme taşı tasarımına sahip, çift kola takılabilen yakın dövüş kol implantı. Tıklayınca hızlı 3'lü pençe kombosu, basılı tutunca **Yırtıcı Atılım** ile ileri fırlayıp düşmanları yarar. `Customize` ekranından 4 bölge ayrı boyanabilir. *(Create 3×6 Mekanik Zanaatkar ile 2 adet üretilir.)*
- **Kan Hırsı (`claws_bloodlust`):** Siber Pençeler eklentisi. Normal kesmelerde garanti kanama uygular, Yırtıcı Atılım ile hedef indirince bekleme süresini anında sıfırlar. *(Create 2 döngülü Sıralı Montaj ile üretilir.)*
- **Zırh Yırtıcı (`claws_armor_ripper`):** Siber Pençeler eklentisi. Zırha karşı hasar cezasını yarıya indirir ve her vuruşta hedefin zırhını geçici olarak çatlatır.
- **Biyo-Sifon (`claws_bio_siphon`):** Siber Pençeler eklentisi. Kanayan düşmanlara vurunca ve pençeyle düşman öldürünce can kazandırır.
- **Akıllı Bağlantı (`smart_link`):** El slotuna takılır. Saf bakış kilidi (1.2 sn hedef hafızası + Kiroshi hedef vurgusu) ile okları, arbalet oklarını, üç dişli mızrakları ve desteklenen silah modlarındaki (`TaCZ`, `Scorched`, `Superb`) mermileri görünür şekilde yavaşlatılmış, parlayan **falsolu kavisli** izlerle hedefe yönlendirir. Göz tarayıcısı açıkken optiğin duvar arkasında gösterdiği hedeflere de kilitlenir ve atış siperin etrafından dolaşır; kapalıyken yalnızca doğrudan görülen hedefler geçerlidir. Karşılığında menzilli hasarından `-%20` feragat edersin. *(3×3 Çalışma Masası tarifi.)*

### Kol İmplantlarını İnceleme (`J` Tuşu)
`Gorilla Arms`, `Mantis Blades` veya `Siber Pençeler` açıkken **`J`** tuşuna basarak özel inceleme animasyonlarını oynatabilirsin (Siber Pençeler dahili bileme taşında 2 kademeli bileme ve kıvılcımlı fırlama yapar). Metal sesleri ve kıvılcım efektleriyle hem 1. şahısta hem çok oyunculuda senkronize çalışır.

### 35 Adet Cyberpunk & Edgerunners Başarımı
Oynayış tarzına, aldığın risklere, dostlarınla aynı anda krom taktırmana, Delilik ve siberpsikoz krizlerinden sağ çıkmana ya da kromlarını bırakıp sakin bir gece geçirmene tepki veren (bazıları gizli) 35 özel başarım.

---

## Gereksinimler ve Uyumluluk

| Gereksinim | Sürüm |
|---|---|
| **Minecraft** | `1.21.1` |
| **NeoForge** | `21.1.268` |
| **Create** | `6.0.10+` |
| **Create: Chromeware** | `1.5.5` (`Player Animation Library` dahildir) |

- **Opsiyonel Silah Modu Desteği:** `Timeless & Classics Zero (TaCZ)`, `Vic's Point Blank`, `Scorched`, `Superb` (kuruluysa Smart Link ve silah etkileşimleri otomatik devreye girer).
- **Dil Desteği:** Türkçe (`tr_tr`) ve İngilizce (`en_us`).

---

## Ayarlar ve Komutlar

- **Sunucu Ayarları (`chromeware_plus-server.toml`):** Tüm denge çarpanları, gizli akıl sağlığı hızı, Delilik ihtimal/süre/bonusları, Smart Link güdüm ve hasar dengesi, Kıvılcım sıklığı ayarlanabilir veya tek tek kapatılabilir.
- **İstemci Erişilebilirlik Ayarları (`chromeware_plus-client.toml`):** Fotosensitivite güvenli modu (`reduceFlashes`), kamera/el sarsıntı şiddeti, Delilik tonu & kahkaha ses seviyesi, Spark shader yoğunluğu, kararma maksimum opaklığı ve Kiroshi kilit vurgusu.

Test ve sunucu yönetimi komutları:
- `/cwplus profile info [oyuncu]` / `/cwplus profile reroll <oyuncu>` *(OP)*
- `/cwplus madness start|stop|status [oyuncu]` *(OP)*
- `/cwplus spark list` / `/cwplus spark trigger <oyuncu> <olay|random>` *(OP)*
- `/cwplus test spawn_psycho` / `/cwplus test make_psycho` *(OP)*

---

## Geliştirme Durumu (`0.1.0-alpha`)

Çekirdek sistemlerin, tariflerin, Delilik mekaniğinin, Gizli Akıl Sağlığı ↔ Spark bağlantısının, Smart Link v3'ün ve Cyber Claws V8 + kol incelemenin tamamı eklendi. Sıradaki aktif hedefler:

- **Animasyon Önceliği:** Siber Pençeler 3. şahıs tam vücut (`BodyMotion`) & V8 animasyon ince ayarı, Gorilla Arms düz vuruş rework'ü, Nano Kablo (Monowire) inceleme & parlayan **Kalp (`♡`)** kablo animasyonu
- **Mekanik & Cila:** Sandevistan Blink hız + zıplamadan blok çıkma düzeltmesi, 35 başarım metin/UI temizliği, Siber Pençeler için 2 yeni augment (`Zırh Yırtıcı` & `Biyo-Sifon`), son SP/MP + `Sodium` / `Iris` / `ImmediatelyFast` QA testi

Tüm tasarım notları, mimari dokümanlar ve yol haritası `docs/` klasöründe, AI geliştirme rehberi ise [CLAUDE.md](CLAUDE.md) dosyasında yer alıyor.

---

<details>
<summary><strong>English Summary</strong></summary>

**Create: Chromeware Plus** is a `Minecraft 1.21.1` (`NeoForge 21.1.268`) addon for **Create: Chromeware 1.5.5** that shifts cyberware from effortless power stacking into a tense risk-reward experience.

## How it was made

- **Code:** Written entirely with AI (Gemini Neon 4 and Claude Opus 5.6). Ideas, design decisions and in-game testing by sole.
- **Models:** Half by sole, half by Gemini Neon.
- **Animations:** 80% by sole, the rest by AI.
- **Logo and cover images:** Made with AI, idea by sole.
- **Madness laughs:** Cut and edited from [Evil Laughs Pack](https://opengameart.org/content/evil-laughs-pack) by Eldritch Grim (CC0) and [Evil Laugh](https://opengameart.org/content/evil-laugh) by AntumDeluge (CC0).

## Left out on purpose

Create: Chromeware is closed source and belongs to breenihilation, so nothing of it is shared here:
- Gorilla Arms body motions and the Mantis blade motion are read from your installed Chromeware when the game starts.
- Our Blender files, the claw animation tool and some renders contain original models and textures, so they stay with the developer.
- Our detailed notes and colour tables on how the original mod works inside.

Everything here is the part we made. The mod does not run without Create: Chromeware.

## What it adds

- **Innate Neural Profiles:** Every player rolls a capacity, humanity resistance, and hidden psyche tier — from fragile to rare Anomalies.
- **Usage-Driven Humanity & Balance:** Installing chrome looks manageable at first, while actively pushing implants in combat burns humanity much faster. Includes optional config-gated balance tuning for outlier base Chromeware implants and speed-scaled `Sandevistan Limitbreaker` heating.
- **Delayed Hidden Sanity & Trauma-Shaped Hallucinations:** Violence, darkness/isolation, and chrome overuse build unseen trauma that settles in waves and organically shapes which of the 13 native **Spark** perceptual events surface, with immunosuppressant calm relief and chrome-stripping recovery.
- **Standalone Madness (Edgerunner Fury) Mechanic:** Separate from 0%-Humanity Cyberpsychosis — kills below 60% Humanity can ignite a timed golden-amber combat frenzy (`8s` base, `+4s` per kill) with distant manic laughter, crooked words flooding the screen, zero hallucinations, full control, combat/speed/cooldown/strain buffs, a post-fury comedown, and the *Fly High, Fall Hard* advancement.
- **New Cyberware, Create Recipes & Native Tooltips:** Dual-arm **Cyber Claws v8** (3-stage articulated forearm bay, 3-hit combos, Predatory Lunge-Rend, 4-zone `Customize` tinting, Create mechanical crafting), **Bloodlust**, **Armor Ripper** and **Bio-Siphon** augments (Create sequenced assembly), gaze-locked curving-shot **Smart Link v3** (vanilla + `TaCZ` / `Point Blank` / `Scorched` / `Superb`, `-20%` ranged damage trade-off, red cinder-flour lens icon), **J-key arm inspect animations** for Gorilla Arms / Mantis Blades / Cyber Claws, **client accessibility config**, and **35 Cyberpunk advancements** in English and Turkish.

Active next steps: Cyber Claws 3rd-person `BodyMotion` & animation tuning, Gorilla Arms normal punch rework, Monowire heart-cable inspect, Sandevistan Blink auto-step/speed fix, advancement text polish, new Cyber Claws augments `Armor Ripper` & `Bio-Siphon` augments, and final SP/MP QA.

</details>
