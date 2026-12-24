# 01 — Vizyon ve Tasarım Prensipleri

## 1. Mod Kimliği

| Alan | Değer |
|------|-------|
| **Görünen Ad** | Create: Chromeware Plus |
| **Mod ID** | `<ana_mod_id>_plus` *(Create: Chromeware 1.5.1'in kesin `modid` değeri doğrulandığında sabitlenecek; geçici: `chromeware_plus`)* |
| **Hedef Platform** | Minecraft `1.21.1` — `NeoForge` |
| **Zorunlu Bağımlılıklar** | `Create`, `Create: Chromeware 1.5.1` |
| **Opsiyonel Entegrasyonlar** | `TaCZ`, `Point Blank`, `Simple Voice Chat` *(ve ileride `Plasmo Voice`)* |

---

## 2. Temel Tasarım Prensipleri

### Prensip 1: "Gerçekten Buna Değer mi?"
Çoğu içerik modu oyuncuya doğrusal bir güç artışı sunar: yeni eşya yap → daha güçlü ol.
`Create: Chromeware Plus`'ta her implant **anlamlı bir takas (trade-off)** getirir:
* Daha yüksek güç = Daha yüksek üretim maliyeti + Daha sert Humanity baskısı + Daha öngörülemez psikolojik riskler.
* Base mod (`Create: Chromeware 1.5.1`) içindeki mevcut implantların maliyet ve denge değerleri de bu felsefeye göre revize edilir; hiçbir implant "bedava yükseltme" hissi vermez.

### Prensip 2: "Kıvılcım" (Spark) Felsefesi
Oyuncunun kontrolünü uzun süre zorla elinden almak sinir bozucudur; bunun yerine **oyuncunun gerçeklik algısına küçük ama inandırıcı bir kıvılcım atmak** çok daha etkilidir:
* Oyun oyuncuya ne yapacağını zorla dikte etmez, **yanlış veya çarpıtılmış bir bağlam** sunar.
* Refleks implantları (ör. Sandevistan) bu yanlış bağlama tepki vererek gerilimi tırmandırabilir; ancak son karar (ateş etmek, saldırmak, kaçmak, sorgulamak) oyuncuya bırakılır.
* Kısa ve seyrek istemsiz fiziksel tepkiler (silahı eline alma, kısa nişan alma, nadiren tetik çekme) sadece ileri safhalarda ve **abartılmadan** devreye girer.

### Prensip 3: Tahmin Edilemezlik ve Taze Kalma
Halüsinasyon ve olaylar sabit bir zamanlayıcıya veya tekrar eden ucuz korku efektlerine (jumpscare) dayanmaz:
* **Bağlama duyarlı tetikleyiciler:** Çevredeki dost oyuncular, evcil hayvanlar, taşınan silahlar, aktif implantlar ve ışık/çevre koşullarına göre dinamik olaylar seçilir.
* **Soğuma (Cooldown) ve Sürpriz:** Oyuncu "5 dakikada bir aynı efekt geliyor" hissiyatına kapılmaz. Bazen uzun süre hiçbir şey olmaz, bazen en kritik anda beklenmedik bir algı kırılması yaşanır.

### Prensip 4: İki Yüzlü Araçlar (Gizli Bedel)
Bazı yeni mekanikler (özellikle belirli **Quickhack**'ler ve yüksek seviye implantlar) ilk kullanıldığında oyuncuya büyük avantaj sağlıyor gibi görünür. Ancak gerçek bedeli ya çok geç fark edilir ya da oyuncuyu yavaş yavaş geri dönülmez bir eşiğe sürükler.

### Prensip 5: Tekli ve Çok Oyunculu Eşitliği + Optimizasyon
* Tekli oyuncuda (SP) moblar, köylüler, evcil hayvanlar ve çevre üzerinden çalışan olaylar; çok oyunculuda (MP) diğer oyuncuların pozisyonu, silahı, sesi ve etkileşimleriyle bambaşka bir sosyal gerilime dönüşür.
* Tüm görsel/işitsel algı oyunları mümkün olduğunca **Client-Side** çalıştırılır; sunucu yalnızca olay tetikleme, doğrulama ve gerekli durum senkronizasyonunu üstlenir.

---

## 3. Kapsam Sınırları (Ne Yapacağız / Ne Yapmayacağız?)

### Yapılacaklar
* Base modun mevcut implant maliyet/denge ayarlarını uyumlu şekilde yeniden düzenlemek.
* Silah modları (`TaCZ`, `Point Blank`) ve `Create` ile derinlemesine bütünleşen yeni implantlar ve buildler eklemek.
* Doğuştan Humanity kapasitesi ve dinamik halüsinasyon/olay motorunu kurmak.
* Oyun içi sesli sohbet modlarıyla güvenli, atmosferik ses manipülasyonu yapmak.

### Yapılmayacaklar
* **Harici uygulama müdahalesi yok:** Discord istemcisini dışarıdan susturma/deafen etme gibi OS/harici API müdahaleleri güvenlik, gizlilik ve platform (Modrinth/CurseForge) politikaları nedeniyle kapsam dışıdır. Bunun yerine oyun içi voice chat API'leri kullanılır.
* **İlk aşamada aşırı kapsam şişmesi yok:** Arka planda çalışan **Gizli İnsanlık/Zihin Değeri** sistemi çok kapsamlı olduğundan Faz 1'de aktif oynanışa alınmaz; veri katmanı ve olay kancaları (hooks) şimdiden hazır bırakılır, tam implementasyon ileri faza ertelenir.
