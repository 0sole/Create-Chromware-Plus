# 06 — Geliştirme Yol Haritası (Roadmap)

Proje, karmaşıklığı kontrol altında tutmak ve her aşamada oynanabilir/test edilebilir bir sürüm elde etmek için **fazlara** bölünmüştür.

---

## Faz 0 — Tasarım & Temel Kurulum *(Mevcut Aşama)*
- [x] Vizyon, Humanity, İmplantlar, Olaylar ve Uyumluluk `.md` dokümanlarının oluşturulması
- [ ] `Create: Chromeware 1.5.1` (1.21.1 NeoForge) JAR/API yapısının ve kesin `modid` değerinin incelenmesi
- [ ] NeoForge `1.21.1` MDK + Gradle projesinin ve temel paket yapısının kurulması
- [ ] Özel implant listesinin, build detaylarının ve ilk 10 "Kıvılcım" olayının netleştirilmesi

---

## Faz 1 — Çekirdek Sistemler & Denge Temeli (MVP)
- [ ] **Doğuştan Kapasite Sistemi:** Oyuncuya özel ağırlıklı Humanity kapasitesi, NBT/Attachment kaydı, config ve admin komutları
- [ ] **Base Mod Denge Revizyonu:** `Create: Chromeware 1.5.1` mevcut implantlarının maliyet ve Humanity dengelerinin güncellenmesi
- [ ] **Create Üretim Tarifleri:** Yeni ve revize edilmiş implant parçaları için `Create` uyumlu tarifler
- [ ] **İlk Özel İmplantlar:** **Akıllı Bağlantı (Smart Link)** + temel build çekirdek implantları
- [ ] **Silah Uyumluluk Katmanı (`IGunCompatAdapter`):** `TaCZ` ve `Point Blank` için temel Smart Link entegrasyonu

---

## Faz 2 — Halüsinasyon & "Kıvılcım" Olay Motoru
- [ ] **Hibrit Olay Motoru:** Sunucu bağlam tarayıcısı + istemci algı sahneleyici + kategori cooldown / gerilim bütçesi
- [ ] **Algısal Olaylar:** HUD bozulmaları, sahte sesler, sahte varlıklar, dost/düşman karışıklığı
- [ ] **İmza "Kıvılcım" Senaryoları:**
  - Arkadaşın evcil hayvana/oyuncuya silah doğrultması + otomatik refleks implant (Sandevistan) tetiklemesi
  - Kendi kendine çalışan implantlar
  - Dengeli/abartısız istemsiz silah çekme, nişan alma ve nadir tetik çekme
- [ ] **MP Ses Entegrasyonu:** `Simple Voice Chat` üzerinden kriz anı ses bozulmaları (kesilme, boğuklaşma, parazit)
- [ ] **Tuzaklı Quickhack'ler (v1):** Görünürde faydalı ama gecikmeli bedelli ilk Quickhack seti

---

## Faz 3 — Derinleştirme: Arka Plan Gizli İnsanlık Sistemi
- [ ] **Gizli Zihin / Yıpranma Değeri (`HiddenPsyche`):** İlk aşamada sadece veri katmanı hazır bırakılan sistemin tam aktivasyonu
- [ ] **Olay Örgüsü Takibi:** Oyuncunun kararları (halüsinasyonda ateş edip etmeme, tuzaklı Quickhack kullanımı, aşırı yüklenme) üzerinden gizli değerin dinamik değişimi
- [ ] **Uzun Vadeli Sonuçlar:** Gizli değere bağlı özel nadir olaylar ve geç fark edilen siberpsikoz kırılmaları

---

## Faz 4 — Cila, Optimizasyon & Yayın Hazırlığı
- [ ] Tekli ve çok oyunculu (20+ oyuncu simülasyonu) performans profilleme (Spark / TPS / ağ trafiği)
- [ ] Erişilebilirlik ayarları (fotosensitivite, ekran sarsıntısı yumuşatma)
- [ ] Dil dosyaları (`tr_tr`, `en_us`) ve oyun içi rehber/dokümantasyon
- [ ] Beta testi ve sürüm paketleme

---

## Faz 5+ — Fikir Parkı / Dünya & Ekonomi Genişletmesi *(Sonraya Ayrıldı)*
- [ ] Özel köyler, yapılar, para sistemi, iş verenler (Fixers) ve özel görevler *(Detaylar: `docs/07_WORLD_ECONOMY_AND_FIXERS_BACKLOG.md`)*
