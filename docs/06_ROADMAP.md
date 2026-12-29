# 06 — Geliştirme Yol Haritası (Roadmap)

Proje fazlara bölünerek ilerlemiştir; çekirdek sistemlerin tamamı uygulanmış, yalnızca görsel/animasyon eksikleri ve son cila/QA adımları kalmıştır.

---

## Faz 0 — Tasarım & Temel Kurulum *(Tamamlandı)*
- [x] Vizyon, Humanity, İmplantlar, Olaylar ve Uyumluluk `.md` dokümanlarının oluşturulması
- [x] `Create: Chromeware 1.5.5` (1.21.1 NeoForge) JAR/API incelemesi ve `chromeware_plus` kurulumu
- [x] NeoForge `1.21.1` Gradle projesi, paket mimarisi ve Stats sekmesi entegrasyonu

---

## Faz 1 — Çekirdek Sistemler, İmplantlar & Create Tarifleri *(Tamamlandı)*
- [x] **Doğuştan Sinirsel Profil:** Ağırlıklı kapasite, direnç ve gizli zihin sınıfları, kalıcı Attachment kaydı, config ve `/cwplus profile` komutları
- [x] **Base Mod Denge Revizyonu:** Kullanım odaklı Humanity ekonomisi, hareket hızına duyarlı Limitbreaker ve aykırı base implant dengelemeleri
- [x] **Siber Pençeler (`cyber_claws`) + Kan Hırsı (`claws_bloodlust`):** Mantis standardında 3D içi oyuk önkol, 3 aşamalı animasyon, saldırı komboları, Yırtıcı Atılım, boyama ve eklenti
- [x] **Akıllı Bağlantı (`smart_link`):** Saf bakış kilidi + Kiroshi hedef işareti + yavaşlatılmış görünür uçuş + falsolu kavisli iz + vanilla/TaCZ/Scorched/Superb desteği + `-%20` hasar dengesi + yeni 16×16 kırmızı cürüf lensli Create tarzı ikon
- [x] **Akıllı Bağlantı hedef karesi:** Dönen kare, sıradaki merminin gideceği hedefi gösterir. İnsanlık %60'ın altındayken ve siberpsikozda hedef ara ara 2-3 saniyeliğine yakındaki yanlış kişilere kayar; İnsanlık düştükçe daha sık (yaklaşık 90 saniyede birden 20 saniyede bire). Delilikte sürekli sıçrar (`driftBelowHumanity`, `driftLongestPause`, `driftShortestPause`, `driftSeconds`, `driftMaxChance`, istemcide `smartLinkMarker`).
- [x] **Yerel İsim & Açıklama Uyumu (`ImplantTooltipsMixin`):** Tüm eşyalar (`Siber Pençeler`, `Kan Hırsı`, `Akıllı Bağlantı`) base Chromeware 1.5.5 `ImplantTooltips` düzeni, 42 karakter satır kaydırma ve canlı stat satırlarıyla birebir uyumlu hale getirildi
- [x] **Kol İnceleme (varsayılan `J`):** Gorilla Arms, Mantis Blades & Cyber Claws (iç bileme taşı bileme döngüsü + `claws_morph` bıçak çek-fırlat) animasyon, ses ve kıvılcım efektleri
- [x] **Create Üretim Tarifleri:** `cyber_claws` (3×6 Mekanik Zanaatkar, 2'li çıkış), `claws_bloodlust` (2 döngülü Sıralı Montaj) ve `smart_link` (3×3 Çalışma Masası)
- [x] **Overclock Shard Temizliği:** Tasarım diliyle uyumsuz basit buff eşyası projeden tamamen kaldırıldı

---

## Faz 2 & 3 — Halüsinasyonlar, Gizli Akıl Sağlığı & Bağımsız "Delilik" *(Tamamlandı)*
- [x] **13 Yerel Spark Halüsinasyon Olayı:** Hibrit Sunucu-İstemci motoru + başkalarının görebildiği dış belirtiler (`PsychoEyes`, glitch sesi, kıvılcımlar) + `/cwplus spark` komutları
- [x] **Gecikmeli Gizli Akıl Sağlığı & İlaç Bağımlılığı:** Sunucuya özel travma havuzu, dalga yerleşimi, İmmünosüpresan bağımlılığı ve krom sökerek iyileşme yolu
- [x] **Gizli Akıl Sağlığı ↔ Halüsinasyon Bağlantısı:** Şiddet / İzolasyon / Krom travma ağırlıklarıyla dinamik olay şekillendirme, dinamik gerilim dalgası, 3 olaylık anti-tekrar, ilaç rahatlaması ve Anomali riski
- [x] **Bağımsız "Delilik" (Madness) Mekaniği:** `%60` altı İnsanlıkta öldürme başına `%0.5`'ten yükselen tetikleme, `8 sn` + öldürme başına `+4 sn`, altın-sarı Fury atmosferi + arka plan kahkaha `.ogg` sesleri, sıfır halüsinasyon & tam kontrol, hız/saldırı hızı/hasar/cooldown/insanlık tüketim bonusları, çöküş bedeli, `/cwplus madness` komutları ve **`Yüksekten Uçan Sert Düşer` (`fly_high_fall_hard`)** bağlantısı
- [x] **Delilik yazıları:** Delilik boyunca ekranı dolduran çarpık yazılar ve hafif kamera sarsıntısı (istemcide `madnessWords`, `madnessWordsDensity`, `madnessShake`).
- [x] **35 Cyberpunk / Edgerunners Başarımı + TR/EN Dil Desteği**

---

## Faz 4 — Sonraki Aktif Düzenlemeler & Cila *(Öncelik Sırasıyla: Önce Animasyonlar!)*
- [x] `smart_link` 16×16 Create tarzı ikon yeniden çizimi *(D silüeti + kırmızı cürüf lensi)*
- [x] **Cyber Claws v8 Görsel & Animasyon Temeli:**
  - [x] Siber Pençeler V8 anti-slop model/texture revizyonu (100% sağlam yumruk, `24°` menteşeli kapaklar, `+17°` dışa açılı 3 kemik-çelik pençe, 12 yerel Chromeware rengi, 3 aşamalı `opening_t=0.35` morph)
  - [x] Siber Pençeler kol inceleme animasyonu (`claws_inspect` + `claws_inspect_right`, 2.80s 50Hz iç bileme taşı döngüsü, senkron bileme taşı/piston sesleri ve kol yuvası kıvılcımları)
- [ ] **[Öncelik 1 — Animasyon] Siber Pençeler 3. Şahıs (`BodyMotion`) & V8 Animasyon Ayarı:**
  - [x] Mantis/Gorilla `pose_*` tam vücut 3. şahıs kemiklerinin `cyber_claws.json`'a uyarlanması (kanca `GorillaAnimationMixin` içinde)
  - [ ] V8 modeline göre 1. şahıs pençe kliplerinin ince ayarı
- [ ] **[Öncelik 1 — Animasyon] Gorilla Arms Düz Vuruş Rework'ü:** `gorilla_jab`, `gorilla_hook`, `gorilla_uppercut` (+ `_rear`, opsiyonel `gorilla_yield`) yenilemesi + opsiyonel `gorilla_inspect` / `mantis_inspect_*` 3. şahıs kol hareketi
- [ ] **[Öncelik 1 — Animasyon] Nano Kablo (Monowire) İnceleme Animasyonu:** Kullanıcı el/kol animasyonunu hazırlayacak + prosedürel kablo (`MonowireClient` / `MonowireCableRenderer`) inceleme sırasında parlayan **Kalp (`♡`)** şeklini alacak
- [x] **[Öncelik 2 — Mekanik] Ana Mod Sandevistan Blink Düzeltmesi:** Blink augmenti aktifken hafif hareket hızı bonusu + zıplamadan blok çıkma (`STEP_HEIGHT`, normal Sandevistan gibi)
- [x] **[Öncelik 2 — Cila] Başarım Metinleri & UI Temizliği:** Tüm 35 başarımdaki yazım hatalarının giderilmesi, daha doğal Türkçe/İngilizce yeniden yazımı ve ekrandan taşan satırların düzeltilmesi
- [x] **[Öncelik 2 — Mekanik] Siber Pençeler İçin 2 Yeni Augment:**
  - [x] Maksimum 2 augment yuvası sınırı (`AugmentItemMixin`)
  - [x] `CyberwareStatsMixin` kapasite hesabının tüm augmentleri sayması
  - [x] `Kan Hırsı` yanına 2 yeni augment (toplam 3 seçenekten 2'si takılabilir):
    - **`Zırh Yırtıcı` (`Armor Ripper`):** Ağır zırh hasar cezasını azaltır + ardışık vuruşlarla hedef zırhını geçici olarak çatlatır
    - **`Biyo-Sifon` (`Bio-Siphon`):** Kanayan hedeflere vurunca az miktarda can çeker + pençeyle öldürmede küçük can/emilim kazandırır
- [ ] **[Öncelik 3 — QA] Son Testler & Cila:**
  - [x] İstemci erişilebilirlik ayarları (`chromeware_plus-client.toml`: fotosensitivite, kamera/el sarsıntısı, Delilik tonu & kahkaha sesi, kararma opaklığı, Kiroshi kilit vurgusu)
  - [ ] Tekli & çok oyunculu + `Sodium` / `Iris` / `ImmediatelyFast` uyumluluk ve performans testi

---

## Faz 5+ — Sonraki Güncellemeler *(v1.1+)*
- [ ] **Yeni İmplant — `Dodge Module` (Kaçınma Modülü):** Gelen okları ve saldırı hasarını otomatik savuşturma; her dodge açlık barından **4 birim (2 tam açlık ikonu)** tüketir *(Önerilen yuva: `Sinir Sistemi / NERVOUS_SYSTEM`)*
- [ ] `Simple Voice Chat` ses bozulmaları *(sonraki güncellemelere ertelendi)*
- [ ] Ek yeni implantlar + PLS inceleme animasyonu
- [ ] Dünya, ekonomi, Ripperdoc yapıları, Fixer NPC'leri ve görevler *(Detaylar: `docs/07_WORLD_ECONOMY_AND_FIXERS_BACKLOG.md`)*
- ~~Base Chromeware implantlarının Create tarif revizyonu~~ *(İptal — base mod tariflerine dokunulmayacak)*
