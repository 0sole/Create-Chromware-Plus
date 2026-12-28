# Create: Chromeware Plus — Blender 3.6 LTS Full Arsenal Animasyon Stüdyosu

Bu klasör, **Siber Pençe (Cyber Claws)**, **Gorilla Arms** ve **Mantis Blades** animasyonlarını doğrudan **Blender 3.6 LTS** (veya 4.x/5.x) içinde **tam teşekküllü `Animation` sekmesi + çift ekran (1P | 3P) + fiziksel 3D mekanizma kemikleri + akıcı 60 FPS Bezier eğrileri** ile yapıp tek tıkla moda (`player_animations/*.json`) aktarman için hazırlandı.

> **Not:** `.blend` dosyaları orijinal modun modellerini içerdiği için depoda yoktur, yalnızca geliştiricide durur. `build_blend.py` bunları kurulu Chromeware jar'ından yeniden oluşturur. Mantis dışa aktarımı yalnızca bizim açılma eğrimizi (`mantis_open`) yazar.

---

## 3 Ayrı Hazır Stüdyo & Başlatıcılar

| İmplant | Hazır `.blend` Dosyası | Hızlı Başlatıcı | Fiziksel Mekanizma Kemiği |
|---|---|---|---|
| **Siber Pençe (Cyber Claws)** | `cyber_claws_studio.blend` | [open_claws.bat](open_claws.bat) | Kırmızı Ok `Claw_Slide_L/R` (3 pençeyi canlı içeri çeker / çıkarır) |
| **Gorilla Arms** | `gorilla_arms_studio.blend` | [open_gorilla.bat](open_gorilla.bat) | Kırmızı Ok `Fist_Clench_L/R` (Açık el ↔ Sıkılı savaş yumruğu) |
| **Mantis Blades** | `mantis_blades_studio.blend` | [open_mantis.bat](open_mantis.bat) | Kırmızı Ok `Mantis_Deploy_L/R` (21 kemikli ön kol + bıçak açılımı) |

> **Not:** Microsoft Store Blender 3.6 LTS (`blender-launcher.exe`) ve standart kurulumlar otomatik algılanır. `.bat` dosyası açıldığında senin kaydettiğin `.blend` düzenlemelerini korur ve `Animation` sekmesini otomatik olarak tam düzene geçirir.

---

## Tam Teşekküllü `Animation` Sekmesi Düzeni

Açıldığında Blender otomatik olarak **`Animation`** sekmesine geçer:
- **Üst-Sol (1. Şahıs Kamera):** Birebir Minecraft `70°` dikey FOV (`MC_FirstPerson_Cam`) + Material Texture'lar + Tam ölçekli rig kemikleri + **`Chromeware` N-Paneli**.
- **Üst-Sağ (3. Şahıs Canlı Karakter):** Omuzdan kilitli gerçek zamanlı Steve (`X = +4.0m`), ters dönme sıfır (`pole_angle = -90°`), Material Texture'lar + rig görünür.
- **Alt-Sol (Dope Sheet):** Tüm kemik keyframe zamanlamaları.
- **Alt-Sağ (Graph Editor):** Seçili kemiğin Auto-Clamped Bezier hız eğrileri.

---

## Pro Rig Kemikleri Nasıl Kullanılır?

1. **IK El Modu (`FK 0 ↔ IK 1 = 1.0`, Varsayılan — En Rahat):**
   - Sol 1. şahıs ekranda bilekteki turuncu/mavi **`IK_Hand_L`** / **`IK_Hand_R`** kafesini seç.
   - **`G`** ile eli ekranın istediğin yerine taşı, **`R`** ile bilek merkezinden döndür.
   - Dirsek (**`Pole_Elbow_L/R`** mavi elması yönünde) ve sağdaki 3. şahıs karakter kolu otomatik takip eder.
2. **FK + Otomatik Bükülme Modu (`FK 0 ↔ IK 1 = 0.0`):**
   - Yeşil üst kol halkasını (**`FK_Upper_L/R`**) **`R`** ile çevirdiğinde altındaki ön kol (**`FK_Forearm`**) ve el (**`FK_Hand`**), **`Üst→Alt Bükülme (FK)`** sürgüsü oranında **kendiliğinden bükülür**.
3. **Fiziksel Kırmızı Ok Mekanizma Kemiği (`Claw_Slide` / `Fist_Clench` / `Mantis_Deploy`):**
   - Bileğin hemen üst-dışındaki **kırmızı 3D oku** seçip **`G`** ile kol boyunca ileri/geri kaydır ve **`I`** ile keyframe koy (veya N-Panel'deki **`İçeri Çek (0%)`** / **`Tam Aç (100%)`** butonlarına bas).
   - **Siber Pençe** ve **Gorilla Arms** saf native C Driver ile çalışır (Auto-Run kapalı olsa bile 60 FPS canlı tepki verir!).
   - **`Otomatik Keyframe Kaydı (Auto-Key)`** kutusunu N-Panel'den açarsan her harekette kendisi keyframe bırakır.

---

## Önerilen Kare Sayıları (60 FPS)

- **Hızlı vuruş / kesme (`claws_slash`, `claws_rend`):** `24–36` kare (`0.4–0.6 sn`)
- **Çıkarma / çekme (`claws_deploy`, `claws_retract`):** `36–50` kare (`0.6–0.83 sn`)
- **Akıcı döngü (`claws_idle`, `claws_charge`):** `90–120` kare (`1.5–2.0 sn`, Kare 1 = Son Kare `Guard Pozu`)
- **İnceleme animasyonu (`claws_inspect`, `gorilla_inspect`, `mantis_inspect`):** `180–240` kare (`3.0–4.0 sn`)

---

## Tek Tıkla Oyuna Aktar & Canlı Test Et (`F3 + T`)

1. Başlangıç ve bitiş karesine N-Panel'den **`Guard Pozu`** koy.
2. Az sayıda (5–8) net ana poz koyup **`Eğrileri Yumuşat (Auto Bezier)`** butonuna bas.
3. `Klip Adı`nı yaz → **`Tek Tıkla Mod JSON'a Aktar`** butonuna bas (`F3+T Canlı Yenile` açık kalsın).
4. Açık Minecraft penceresinde **`F3 + T`** yap — yeni animasyon saniyeler içinde yüklenir!
