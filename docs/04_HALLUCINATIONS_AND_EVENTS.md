# 04 — Halüsinasyonlar ve Dinamik Olay Motoru

## 1. Mimari: Client + Server Hibrit Olay Motoru

Olaylar tek düze efektler değil, **sunucunun bağlamı okuyup başlattığı, istemcinin (client) ise oyuncuya özel olarak sahnelediği** küçük psikolojik senaryolardır.

```
[Sunucu: Bağlam Tarayıcı]
  ├── Oyuncunun Humanity eşiği nedir?
  ├── Yakında başka oyuncu / evcil hayvan / mob var mı?
  ├── Oyuncunun aktif implantları (ör. Sandevistan) ve elindeki silahlar neler?
  └── Uygun senaryoyu seç → Yalnızca hedef oyuncunun istemcisine paket gönder
          │
          ▼
[İstemci: Algı Sahneleyici (Client-Side)]
  ├── Sahte animasyon / sahte pozisyon / sahte hedefleme render'ı
  ├── HUD glitch, renk kayması, sahte uyarılar
  ├── Yerel ses efektleri & Voice Chat bozulması
  └── Gerekirse sunucuya refleks tetikleme (ör. Sandevistan) bildirimi
```

Bu yapı sayesinde:
* Diğer oyuncuların ekranında hiçbir şey değişmez — **sadece etkilenen oyuncu o "gerçekliği" yaşar.**
* Çok oyunculu ortamda *"Az önce köpeğime neden silah çektin?!"* / *"Ne diyorsun, elimde kazma vardı!"* tarzı organik paranoya ve sosyal entrikalar doğar.

---

## 2. İmza Senaryo: "Kıvılcım" (Spark) Örneği

> **Senaryo: İhanet Yanılsaması**
> 1. **Koşul (Server):** Oyuncu kırılgan Humanity eşiğinde. Yakında bir arkadaşı (diğer oyuncu) ve kendi evcil köpeği var. Arkadaşının envanterinde veya elinde silah bulunuyor.
> 2. **Kıvılcım (Client):** Etkilenen oyuncunun ekranında, arkadaşının elinde silah belirdiği ve silahı doğrudan oyuncunun köpeğine doğrultup nişan aldığı render edilir. Kısa, keskin bir ses ipucu çalar.
> 3. **Refleks Tırmanışı (Server/Client):** Eğer oyuncuda **Sandevistan** (veya benzeri refleks implantı) takılıysa, implant "tehdit algılandı" diyerek **otomatik olarak aktifleşir**.
> 4. **Oyuncunun Kararı:** Oyun oyuncuyu zorla ateş ettirmez. Zaman yavaşlamıştır, arkadaşı köpeğine nişan almış gibi görünmektedir. Oyuncu arkadaşına mı saldıracak, araya mı girecek, yoksa bunun bir halüsinasyon olabileceğini mi fark edecek?

---

## 3. Olay Kategorileri

### A. Algı ve Gerçeklik Bükülmeleri (Client-Side)
* **Dost / Düşman Karışıklığı:** Başka bir oyuncunun veya dost mobun kısa süreliğine düşman bir varlık gibi görünmesi, isim etiketinin (nametag) kaybolması veya bozulması, düşmanca animasyon (nişan alma, kılıç çekme) sergilemesi.
* **Sahte Varlıklar:** Görüş alanının kenarında beliren, bakıldığında kaybolan silüetler veya sahte moblar.
* **HUD ve Arayüz Bozulmaları:** Can barının yanlış/titrek görünmesi, sahte mermi sayacı, sahte sistem uyarıları (`[WARNING: HOSTILE TARGET DETECTED]`), ekran kenarlarında kromatik sapma ve sinyal kopmaları.

### B. Oynanışa Hafif Müdahale Eden Tepkiler (Dengeli / Abartısız)
* **Kendi Kendine Çalışan İmplantlar:** Tehdit olmayan bir anda Sandevistan'ın, optik tarayıcının veya diğer aktif implantların beklenmedik şekilde tetiklenmesi.
* **İstemsiz Silah Tepkileri (`TaCZ` / `Point Blank` uyumlu):**
  * Hotbar'daki silahın istemsizce ele alınması.
  * Kısa süreli istemsiz nişan alma (ADS) veya nişangahın yakındaki bir hedefe kayması.
  * *Çok düşük Humanity'de ve çok seyrek olarak:* Tek atışlık istemsiz tetik çekme (oyuncuyu sürekli kilitlemeyecek, uzun cooldown'lu ve kontrollü).

### C. Çok Oyunculu (MP) Sosyal & İşitsel Detaylar
* **Oyun İçi Voice Chat Manipülasyonu (`Simple Voice Chat` vb.):**
  * Düşük Humanity krizlerinde arkadaşların seslerinin anlık kesilmesi, su altındaymış gibi boğuklaşması, radyo parazitine dönüşmesi veya gecikmeli/yankılı gelmesi.
  * *(Güvenlik Notu: Discord istemcisine dışarıdan müdahale edilmez; tüm ses efektleri yalnızca oyun içi voice chat mod API'leri üzerinden %100 güvenli biçimde uygulanır.)*
* **Dışarıdan Fark Edilebilir Belirtiler (İleri Seviye):**
  * Bir oyuncu ağır siberpsikoz krizine girdiğinde, yakındaki diğer oyuncular bunu ince ipuçlarıyla sezebilir (karakterin hafif titremesi, gözlerde anlık kıvılcım/parlama partikülü, kısa mekanik arıza sesi).

---

## 4. Olay Yönetimi ve Anti-Tekrar Kuralları

* **Kategori Soğuması (Per-Category Cooldown):** Aynı tür olay arka arkaya tetiklenmez.
* **Genel Gerilim Bütçesi (Tension Budget):** Oyuncuyu sürekli efekt bombardımanına tutmak yerine, gerilimi yükseltip indiren bir dalga modeli kullanılır.
* **Erişilebilirlik & Konfor Ayarları (Client Config):** Aşırı yanıp sönen efektler (fotosensitivite) veya yoğun ekran sallanması için istemci tarafında yumuşatma seçenekleri sunulur.
