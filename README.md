# Create: Chromeware Plus

An unofficial addon for **Create: Chromeware** by breenihilation. It adds new implants, and a price for using them.

Minecraft `1.21.1` · NeoForge `21.1.235` or newer · Create: Chromeware `1.5.5` · version `0.1.0-alpha`

**[Türkçe için tıkla](#türkçe)**

![Cyber Claws at night](branding/curseforge/web/claws_night.jpg)

## Why this mod?

Create: Chromeware is great fun on its own, but after a while it gets easy to fill every slot and become unstoppable. This addon makes you stop for a second before each new implant and ask: can I pay for this?

## New implants

### Cyber Claws

Arm implant. Blades slide out of your forearm. You can wear one on each arm.

- Press `R` to open and close them, like Chromeware's other arm implants.
- Click for fast slashes. They sometimes cause bleeding.
- Hold to charge, release to lunge forward. The lunge always causes bleeding.
- They are weaker against armored enemies.
- They take sword enchantments and can be recoloured in Chromeware's Customize screen.
- Made with Create's Mechanical Crafters. One recipe gives two.

### Augments for the Cyber Claws

Two of the three fit at once. All of them are made with Create's Sequenced Assembly.

- **Bloodlust:** normal slashes always cause bleeding, and killing with a lunge resets its cooldown.
- **Armor Ripper:** armor weakens your claws only half as much, and every hit cracks the target's armor for a few seconds.
- **Bio-Siphon:** you heal when you hit a bleeding enemy and when you kill with the claws.

### Smart Link

Hand implant. Guides your shots to the target.

- Look at a target to lock on. A frame on the screen marks it.
- Your shot slows down and curves to the target in midair.
- With your optics' scanner on, you can also lock targets it outlines behind walls. The shot flies around the cover.
- The price: your ranged weapons deal 20% less damage.
- Made at a crafting table.

It guides arrows, crossbow bolts, tridents, and bullets from Timeless and Classics Zero, Scorched Guns and Superb Warfare. It does **not** guide Vic's Point Blank: its guns hit instantly, so there is no bullet to bend.

![Smart Link curving a shot](branding/curseforge/web/smart_link_curve.gif)

## Humanity

- **Everyone is different.** Each player starts with their own cyberware capacity and their own resistance to losing Humanity.
- **Using chrome costs more than wearing it.** Installing implants costs less Humanity than in the base mod, using them costs more.
- **Madness.** When your Humanity is low, a kill can start a short rush. You are faster and hit harder, and more kills keep it going. Then it ends.
- **Hallucinations.** The lower your Humanity, the less you can trust what you see.

The rest is for you to find out in the game.

![Madness](branding/curseforge/web/madness.jpg)

## Changes to Create: Chromeware

- Some very strong implants are toned down: Zetatech Berserk, Kerenzikov, Defenzikov, Chrome Compressor, Quantum Tuner, Axolotl, Second Heart, Chitin, Rara Avis, Epimorphic Skeleton, COX-2 and Isometric Stabilizer.
- The Sandevistan Limitbreaker heats up with your speed: slowly when you stand still, quickly when you sprint.
- The Gorilla Arms have new animations.

The first two can be turned off in the settings. Chromeware's own recipes are not changed.

## Also

- Press `J` to inspect your Cyber Claws, Gorilla Arms or Mantis Blades. Other players see it too.
- 35 advancements.
- English and Turkish.

## Requirements

| | Version |
|---|---|
| Minecraft | `1.21.1` |
| NeoForge | `21.1.235` or newer |
| Create | `6.0.10` or newer `6.0.x` |
| Create: Chromeware | `1.5.5` or newer `1.5.x` |

Install the addon on the server and on every client. This is an alpha: numbers will change and there will be bugs, so back up your world.

## Settings

Both files are in the `config` folder. Every option has an explanation inside the file. These are the main ones.

**`chromeware_plus-client.toml`: only for you**

| Option | Default | What it does |
|---|---|---|
| `reduceFlashes` | `false` | **Turn this on if you are sensitive to flashing lights.** |
| `cameraShakeIntensity` | `1.0` | Strength of camera shake, `0` is off |
| `madnessTintIntensity` | `1.0` | Strength of the golden screen colour in Madness |
| `madnessLaughVolume` | `1.0` | Volume of the laughs, `0` is silent |
| `madnessWords` | `true` | Words on the screen in Madness |
| `madnessWordsDensity` | `70` | How many words there are, `0` to `100` |
| `madnessShake` | `true` | Light camera shake in Madness |
| `smartLinkMarker` | `true` | The frame around your Smart Link target |
| `showSmartLinkLockHighlight` | `true` | The outline on your Smart Link target |

**`chromeware_plus-server.toml`: for the whole world**

| Section | Option | Default | What it does |
|---|---|---|---|
| `general` | `enableInnateProfile` | `true` | Each player gets their own capacity and resistance |
| `general` | `resetProfileOnDeath` | `false` | Roll them again after death |
| `humanity_balance` | `enableUsageDrivenHumanity` | `true` | Using implants costs more, wearing them costs less |
| `humanity_balance` | `enableBaseChromeBalance` | `true` | Toned down Chromeware implants |
| `limitbreaker` | `enableLimitbreakerRebalance` | `true` | Limitbreaker heats up with speed |
| `madness` | `enableMadness` | `true` | Madness on or off |
| `spark` | `enableSparks` | `true` | This addon's hallucinations on or off |
| `spark` | `frequencyMultiplier` | `1.0` | How often they happen |
| `cyber_claws` | `capacity` | `6` | Capacity used by each claw |
| `cyber_claws` | `damage` | `9.5` | Damage of a slash |
| `smart_link` | `enableSmartLinkHoming` | `true` | Guiding on or off |
| `smart_link` | `capacity` | `10` | Capacity used by Smart Link |
| `smart_link` | `damageMultiplier` | `0.8` | Ranged damage with Smart Link, `0.8` means 20% less |
| `smart_link` | `lockRange` | `48` | Lock distance in blocks |

## Commands

Everyone can use `/cwplus profile info` to see their own capacity and resistance. The others need operator rights and are meant for testing and running a server.

| Command | What it does |
|---|---|
| `/cwplus profile info <player>` | Shows a player's profile |
| `/cwplus profile reroll <player>` | Rolls a new profile |
| `/cwplus madness start <player> [seconds]` | Starts Madness |
| `/cwplus madness stop <player>` | Stops Madness |
| `/cwplus madness status [player]` | Shows whether Madness is active |
| `/cwplus spark list` | Lists the hallucinations |
| `/cwplus spark trigger <player> <event>` | Starts one, `random` picks for you |
| `/cwplus test spawn_psycho` | Spawns a cyberpsycho |
| `/cwplus test make_psycho` | Permanently turns the nearest mob into a cyberpsycho |

## What comes next

- Testing on multiplayer servers and with Sodium, Iris and ImmediatelyFast
- An inspect animation for the Monowire
- Balance and bug fixes from your reports

The design notes in [`docs/`](docs/) are in Turkish and full of spoilers.

## Left out on purpose

Create: Chromeware is closed source and belongs to breenihilation, so nothing of it is shared here:

- The Gorilla Arms body motions and the Mantis Blades motion are read from your installed Chromeware when the game starts.
- Our Blender files, the claw animation tool and some renders contain original models and textures, so they stay with the developer.
- The same goes for our detailed notes and colour tables on how the original mod works inside.

Everything here is the part we made. The addon does not run without Create: Chromeware.

## Credits

- **Create: Chromeware:** breenihilation. This addon does nothing without it.
- **Code:** Written entirely with AI (Gemini Neon 4 and Claude Opus 5.6). Ideas, design decisions and in-game testing by sole.
- **Models:** Half by sole, half by Gemini Neon.
- **Animations:** 80% by sole, the rest by AI.
- **Logo and cover images:** Made with AI, idea by sole.
- **Madness laughs:** Cut and edited from [Evil Laughs Pack](https://opengameart.org/content/evil-laughs-pack) by Eldritch Grim (CC0) and [Evil Laugh](https://opengameart.org/content/evil-laugh) by AntumDeluge (CC0).

Not made or endorsed by the authors of Create or Create: Chromeware, and not affiliated with CD PROJEKT RED.

Our own code is under the [MIT License](LICENSE).

---

# Türkçe

breenihilation'ın **Create: Chromeware** modu için resmî olmayan bir eklenti. Yeni implantlar ve onları kullanmanın bir bedelini ekler.

Minecraft `1.21.1` · NeoForge `21.1.235` veya üstü · Create: Chromeware `1.5.5` · sürüm `0.1.0-alpha`

## Neden böyle bir mod?

Create: Chromeware tek başına çok keyifli bir mod, ama bir süre sonra her slotu doldurup durdurulamaz hale gelmek kolaylaşıyor. Bu eklenti, yeni bir implant takmadan önce iki saniye durup "bunun bedelini kaldırabilir miyim?" diye düşündürmek için var.

## Yeni implantlar

### Siber Pençeler

Kol implantı. Önkolundan bıçaklar çıkar. Her iki koluna da takabilirsin.

- Chromeware'in diğer kol implantları gibi `R` ile açılıp kapanır.
- Tıklayınca hızlı darbeler vurur. Bunlar bazen kanatır.
- Basılı tutunca güç toplar, bırakınca ileri atılır. Atılım her zaman kanatır.
- Zırhlı düşmanlara karşı daha zayıftır.
- Kılıç büyüleri alır, rengi Chromeware'in Customize ekranından değişir.
- Create'in Mekanik Zanaatkarlarıyla yapılır. Bir tariften iki tane çıkar.

### Siber Pençeler eklentileri

Üçünden ikisi aynı anda takılır. Hepsi Create'in Sıralı Montajıyla yapılır.

- **Kan Hırsı:** normal darbeler her zaman kanatır, atılımla öldürmek bekleme süresini sıfırlar.
- **Zırh Yırtıcı:** zırh pençelerini yarı yarıya daha az zayıflatır, her vuruş hedefin zırhını birkaç saniyeliğine çatlatır.
- **Biyo-Sifon:** kanayan bir düşmana vurunca ve pençeyle öldürünce can kazanırsın.

### Akıllı Bağlantı

El implantı. Atışlarını hedefe yönlendirir.

- Kilitlenmek için hedefe bak. Ekrandaki çerçeve onu gösterir.
- Atışın havada yavaşlar ve kavis çizerek hedefe gider.
- Göz tarayıcın açıkken duvar arkasında gösterdiği hedeflere de kilitlenebilirsin. Atış siperin etrafından dolaşır.
- Bedeli: menzilli silahların %20 daha az hasar verir.
- Çalışma masasında yapılır.

Okları, arbalet oklarını, üç dişli mızrakları ve Timeless and Classics Zero, Scorched Guns, Superb Warfare mermilerini yönlendirir. Vic's Point Blank'i **yönlendirmez**: silahları anında vurduğu için bükülecek bir mermi yok.

## İnsanlık

- **Herkes farklıdır.** Her oyuncu kendi krom kapasitesi ve İnsanlık direnciyle başlar.
- **Kromu kullanmak, takmaktan pahalıdır.** İmplant takmak ana moda göre daha az, kullanmak daha çok İnsanlık götürür.
- **Delilik.** İnsanlığın düşükken birini öldürmek kısa bir taşkınlık başlatabilir. Daha hızlısın, daha sert vurursun ve öldürdükçe uzar. Sonra biter.
- **Halüsinasyonlar.** İnsanlığın düştükçe gördüklerine daha az güvenebilirsin.

Gerisini oyunda kendin keşfet.

## Create: Chromeware'de değişenler

- Çok güçlü bazı implantlar zayıflatıldı: Zetatech Berserk, Kerenzikov, Defenzikov, Chrome Compressor, Quantum Tuner, Axolotl, Second Heart, Chitin, Rara Avis, Epimorphic Skeleton, COX-2 ve Isometric Stabilizer.
- Sandevistan Limitbreaker hızına göre ısınır: dururken yavaş, koşarken çabuk.
- Gorilla Kolları'nın animasyonları yeni.

İlk ikisi ayarlardan kapatılabilir. Chromeware'in kendi tarifleri değişmez.

## Ayrıca

- `J` ile Siber Pençeleri, Gorilla Kollarını ve Mantis Bıçaklarını incelersin. Diğer oyuncular da görür.
- 35 başarım.
- Türkçe ve İngilizce.

## Gerekenler

| | Sürüm |
|---|---|
| Minecraft | `1.21.1` |
| NeoForge | `21.1.235` veya üstü |
| Create | `6.0.10` veya üstü `6.0.x` |
| Create: Chromeware | `1.5.5` veya üstü `1.5.x` |

Eklenti hem sunucuya hem her oyuncuya kurulmalı. Bu bir alfa sürümü: sayılar değişecek, hatalar olacak, o yüzden dünyanı yedekle.

## Ayarlar

İki dosya da `config` klasöründe. Her ayarın açıklaması dosyanın içinde, İngilizce. Başlıcaları şunlar.

**`chromeware_plus-client.toml`: yalnızca senin için**

| Ayar | Varsayılan | Ne yapar |
|---|---|---|
| `reduceFlashes` | `false` | **Yanıp sönen ışıklara duyarlıysan bunu aç.** |
| `cameraShakeIntensity` | `1.0` | Kamera sarsıntısının gücü, `0` kapalı |
| `madnessTintIntensity` | `1.0` | Delilik'te ekranın altın renginin gücü |
| `madnessLaughVolume` | `1.0` | Kahkahaların sesi, `0` sessiz |
| `madnessWords` | `true` | Delilik'te ekrandaki yazılar |
| `madnessWordsDensity` | `70` | Yazıların yoğunluğu, `0` ile `100` arası |
| `madnessShake` | `true` | Delilik'te hafif kamera sarsıntısı |
| `smartLinkMarker` | `true` | Akıllı Bağlantı hedefinin çerçevesi |
| `showSmartLinkLockHighlight` | `true` | Akıllı Bağlantı hedefinin parlaması |

**`chromeware_plus-server.toml`: bütün dünya için**

| Bölüm | Ayar | Varsayılan | Ne yapar |
|---|---|---|---|
| `general` | `enableInnateProfile` | `true` | Her oyuncuya kendi kapasitesini ve direncini verir |
| `general` | `resetProfileOnDeath` | `false` | Ölünce bunları yeniden belirler |
| `humanity_balance` | `enableUsageDrivenHumanity` | `true` | Kullanmak daha pahalı, takmak daha ucuz |
| `humanity_balance` | `enableBaseChromeBalance` | `true` | Zayıflatılan Chromeware implantları |
| `limitbreaker` | `enableLimitbreakerRebalance` | `true` | Limitbreaker'ın hıza göre ısınması |
| `madness` | `enableMadness` | `true` | Delilik açık ya da kapalı |
| `spark` | `enableSparks` | `true` | Bu eklentinin halüsinasyonları açık ya da kapalı |
| `spark` | `frequencyMultiplier` | `1.0` | Ne sıklıkta olacakları |
| `cyber_claws` | `capacity` | `6` | Her pençenin kapladığı kapasite |
| `cyber_claws` | `damage` | `9.5` | Bir darbenin hasarı |
| `smart_link` | `enableSmartLinkHoming` | `true` | Yönlendirme açık ya da kapalı |
| `smart_link` | `capacity` | `10` | Akıllı Bağlantı'nın kapladığı kapasite |
| `smart_link` | `damageMultiplier` | `0.8` | Akıllı Bağlantı takılıyken menzilli hasar, `0.8` %20 daha az demek |
| `smart_link` | `lockRange` | `48` | Blok olarak kilit mesafesi |

## Komutlar

`/cwplus profile info` ile herkes kendi kapasitesini ve direncini görebilir. Diğerleri operatör yetkisi ister, test ve sunucu yönetimi içindir.

| Komut | Ne yapar |
|---|---|
| `/cwplus profile info <oyuncu>` | Oyuncunun profilini gösterir |
| `/cwplus profile reroll <oyuncu>` | Yeni bir profil belirler |
| `/cwplus madness start <oyuncu> [saniye]` | Delilik başlatır |
| `/cwplus madness stop <oyuncu>` | Delilik'i bitirir |
| `/cwplus madness status [oyuncu]` | Delilik sürüyor mu, gösterir |
| `/cwplus spark list` | Halüsinasyonları listeler |
| `/cwplus spark trigger <oyuncu> <olay>` | Birini başlatır, `random` rastgele seçer |
| `/cwplus test spawn_psycho` | Bir sibersayko çağırır |
| `/cwplus test make_psycho` | En yakın yaratığı kalıcı olarak sibersaykoya çevirir |

## Sırada ne var?

- Çok oyunculu sunucularda ve Sodium, Iris, ImmediatelyFast ile test
- Nano Kablo için inceleme animasyonu
- Bildirimlerinize göre denge ve hata düzeltmeleri

[`docs/`](docs/) klasöründeki tasarım notları bol bol sürprizbozan içerir.

## Depoda bilerek olmayanlar

Create: Chromeware kapalı kaynaklıdır ve hakları breenihilation'a aittir. Bu yüzden ona ait hiçbir şeyi burada paylaşmıyoruz:

- Gorilla Kolları'nın gövde hareketleri ve Mantis Bıçakları'nın hareketi, oyun açılırken senin kurulu Chromeware'inden okunur.
- Blender dosyalarımız, pençe animasyon aracı ve bazı görseller orijinal model ve dokular içerdiği için yalnızca geliştiricide durur.
- Orijinal modun iç yapısını anlatan ayrıntılı notlarımız ve renk tablolarımız da öyle.

Buradaki her şey bizim yaptığımız kısımdır. Eklenti, Create: Chromeware kurulu olmadan çalışmaz.

## Emeği geçenler

- **Create: Chromeware:** breenihilation. Bu eklenti onsuz hiçbir işe yaramaz.
- **Kod:** Tamamı yapay zekâ ile yazıldı (Gemini Neon 4 ve Claude Opus 5.6). Fikirler, tasarım kararları ve oyun içi testler sole'a ait.
- **Modeller:** Yarısı sole, yarısı Gemini Neon.
- **Animasyonlar:** %80'i sole, kalanı yapay zekâ.
- **Logo ve kapak görselleri:** Yapay zekâ ile yapıldı, fikir sole'a ait.
- **Delilik kahkahaları:** Eldritch Grim'in [Evil Laughs Pack](https://opengameart.org/content/evil-laughs-pack) (CC0) ve AntumDeluge'un [Evil Laugh](https://opengameart.org/content/evil-laugh) (CC0) kayıtlarından kesilip düzenlendi.

Create'in ya da Create: Chromeware'in yapımcıları tarafından yapılmadı veya onaylanmadı, CD PROJEKT RED ile bağlantısı yoktur.

Kendi yazdığımız kod [MIT lisansı](LICENSE) altındadır.
