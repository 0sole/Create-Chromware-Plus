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
  ├── Yerel ses efektleri
  └── Gerekirse sunucuya refleks tetikleme (ör. Sandevistan) bildirimi
```

Bu yapı sayesinde:
* Halüsinasyonun kendisini **yalnızca etkilenen oyuncu görür.** Diğer oyuncular sadece dış belirtileri (göz seğirmesi, kıvılcım, parazit sesi) fark edebilir.
* Çok oyunculu ortamda *"Az önce köpeğime neden silah çektin?!"* / *"Ne diyorsun, elimde kazma vardı!"* tarzı organik paranoya ve sosyal entrikalar doğar.

---

## 2. İmza Senaryo: "Kıvılcım" (Spark) Örneği

> **Senaryo: İhanet Yanılsaması**
> 1. **Koşul (Server):** Oyuncu kırılgan Humanity eşiğinde. Yakında bir arkadaşı (diğer oyuncu) ve kendi evcil köpeği var. Arkadaşının envanterinde veya elinde silah bulunuyor.
> 2. **Kıvılcım (Client):** Etkilenen oyuncunun ekranında, arkadaşının elinde silah belirdiği ve silahı doğrudan oyuncunun köpeğine doğrultup nişan aldığı render edilir. Kısa, keskin bir ses ipucu çalar.
> 3. **Refleks Tırmanışı (Server/Client):** Eğer oyuncuda **Sandevistan** (veya benzeri refleks implantı) takılıysa, implant "tehdit algılandı" diyerek **otomatik olarak aktifleşir**.
> 4. **Oyuncunun Kararı:** Oyun oyuncuyu zorla ateş ettirmez. Zaman yavaşlamıştır, arkadaşı köpeğine nişan almış gibi görünmektedir. Oyuncu arkadaşına mı saldıracak, araya mı girecek, yoksa bunun bir halüsinasyon olabileceğini mi fark edecek?

---

## 3. Uygulanan 13 Yerel Spark Olayı *(Sıfır Chat Spam, Sıfır Sahte 2D Kutu)*

Tüm olaylar doğrudan Create: Chromeware 1.5.5'in yerel sistemlerini (`PsychosisClient`, `Hallucinations`, `Holocall`, `KiroshiHighlights`, `PsychoEyes`, `HumanitySounds`) kullanır:
1. **`BETRAYAL_SPARK`:** Yakındaki dost oyuncu/köylü/evcil hayvan tehdit gibi görünür, silahını doldurur, nişan alır ve zararsız hayali bir ok atar (yalnızca istemcide, `BetrayalScene`); Sandevistan varsa otomatik açılır (*Tetik Disiplini* vs *Mutlu Son Yok* seçimi).
2. **`CHROME_REFLEX`:** Kol implantı, Sandevistan veya hotbar silahı refleksif olarak devreye girer.
3. **`DECEPTIVE_HUD`:** Can barı kısa süreliğine kritik düşük görünür (`SparkDeceptiveHudMixin`).
4. **`MICRO_BLACKOUT`:** Kısa bilinç kopması; gözler açıldığında silah veya kol implantı çekili uyanılır.
5. **`PHANTOM_ECHO`:** Kendi ayak seslerin arkandan gecikmeli yankılanır.
6. **`UNCANNY_STARE`:** 64 blok içindeki canlılar donup `PsychoEyes` ile sana kilitlenir — sen birini fark edip bakana kadar bozulmaz.
7. **`PERIPHERAL_SHADOW`:** Görüş kenarında kromlu 3D ikiz gölge (`Hallucinations.illusion` + `PsychoEyes`).
8. **`OPTIC_FALSE_HOSTILES`:** Barışçıl canlılar Kiroshi optiğinde düşman rengiyle vurgulanır.
9. **`MOTOR_TREMOR_LOCK`:** Birinci şahıs elde gerçek titreme (`RenderHandEvent`) + 2 karelik sinir spazmları + kıvılcım.
10. **`PHANTOM_WOUND`:** Sahte darbe/hasar hissi.
11. **`HOTBAR_HIJACK`:** Silahı kınına koysan da birkaç kez eline geri sıçrar.
12. **`BLIND_SPOT_BREACH`:** Kör noktadan anlık tehdit/ses yanılsaması.
13. **`PHANTOM_HOLOCALL`:** Uzun çalan yerel Holocall kendi kendine açılır, bozuk sinyal (`... // 0x00 // ...`) geçip parazitle kesilir.

---

## 4. Gizli Akıl Sağlığı ↔ Halüsinasyon Bağlantısı ve Delilik Bastırması *(Aktif)*

* **Travma Türüne Göre Şekillenme (`HiddenTraumaData`):**
  * **Şiddet Travması (`violenceWeight`):** `BETRAYAL_SPARK`, `OPTIC_FALSE_HOSTILES`, `CHROME_REFLEX`, `HOTBAR_HIJACK`, `PHANTOM_WOUND` ağırlığını artırır.
  * **İzolasyon / Karanlık Travması (`isolationWeight`):** `UNCANNY_STARE`, `PERIPHERAL_SHADOW`, `PHANTOM_ECHO`, `BLIND_SPOT_BREACH`, `PHANTOM_HOLOCALL` ağırlığını artırır.
  * **Krom Aşırı Kullanımı (`chromeWeight`):** `MOTOR_TREMOR_LOCK`, `CHROME_REFLEX`, `DECEPTIVE_HUD`, `MICRO_BLACKOUT`, `PHANTOM_HOLOCALL` ağırlığını artırır.
* **Erken Çatlaklar & Zihin Kalkanı:** Gizli zihin kırıldığında görünen İnsanlık hâlâ yüksek (`< %86`) olsa bile ilk çatlaklar başlayabilir; sağlıklı/yüksek gizli zihin (`>= %85`) ise halüsinasyon ihtimalini `%35` azaltır.
* **Dinamik Gerilim Dalgası:** Minimum olay aralığı sağlıklı zihinde `52 sn` iken, kırılma ve ilaç bağımlılığında `20 sn`'ye kadar sıkılaşır; aktif İmmünosüpresanlar şansı `0.32x`'e düşürüp ağır motor/ihanet krizlerini bastırır.
* **Anomali Riski:** `CapacityTier.ANOMALY` oyuncuları `%25` İnsanlık altına düştüğünde `+%25` daha sık ve daha uzun halüsinasyon yaşar.
* **3 Olaylık Anti-Tekrar Hafızası:** Son 3 olay ağırlığı sert düşürülerek A-B-A-B döngüsü engellenir.
* **Delilik (Madness) Sırasında Tam Bastırma:** Bağımsız Delilik aktifken hem tüm Spark olayları hem de base Chromeware'in yerel `Hallucinations`, `PsychosisClient`, `Shadows`, `Cyberpsycho` ve `PsychosisBerserk` kontrol kaybı efektleri anında temizlenir ve kilitlenir.
* **Çok Oyunculu Dış Belirtiler:** Düşük İnsanlıkta/Gizli Zihinde `PsychoEyes` + `HumanitySounds.GLITCH` + elektrik kıvılcımları; Delilik sırasında ise hızlı göz glitch'i + altın kıvılcımlar diğer oyuncular tarafından görülür.
* **İstemci Erişilebilirlik Ayarları (`chromeware_plus-client.toml`):** `reduceFlashes` (fotosensitivite modu), `cameraShakeIntensity`, `madnessTintIntensity`, `madnessLaughVolume`, `madnessWords`, `madnessWordsDensity`, `madnessShake`, `sparkShaderIntensity`, `blackoutMaxOpacity` ve `showSmartLinkLockHighlight` üzerinden tüm görsel/sarsıntı/ses efektleri oyuncu tarafında yumuşatılabilir veya kapatılabilir.
* **Sunucu Ayarları (`[spark]`):** `enableSparks` tüm olayları kapatır, `frequencyMultiplier` sıklığı ayarlar, `[spark.events]` altında her olayın kendi anahtarı vardır.
* *(Not: `Simple Voice Chat` ses bozulmaları v1.1+ opsiyonel listesine ayrılmıştır.)*
