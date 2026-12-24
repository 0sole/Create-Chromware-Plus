# 03 — İmplantlar, Buildler ve Quickhack Tasarımı

## 1. Base Mod (Create: Chromeware 1.5.1) Denge & Maliyet Revizyonu

Ana moddaki mevcut implantlar olduğu gibi bırakılmayacak; `Create` üretim zinciri ve "gerçekten buna değer mi?" felsefesiyle uyumlu hale getirilecek:
* **Üretim Maliyetleri:** Üst seviye implantlar basit crafting yerine `Create` mekanikleriyle (`Sequenced Assembly`, `Mechanical Crafter`, `Spout`, `Deployer` vb.) çok aşamalı ve kaynak isteyen tariflere bağlanacak.
* **Humanity & Slot Maliyeti:** Güçlü implantların Humanity bedeli yeniden kalibre edilecek; tek bir aşırı güçlü implant takmak, oyuncuyu başka kritik implantlardan vazgeçmeye zorlayacak.
* **Konfigüre Edilebilirlik:** Tüm denge değişiklikleri datapack / config dostu tasarlanarak modpaketi yapımcılarının da ince ayar yapabilmesi sağlanacak.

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

## 3. Özel İmplant Tasarım Taslakları

### A. Akıllı Bağlantı (Smart Link — El/Bilek İmplantı)
* **İşlev:** Oyuncunun elindeki `TaCZ` veya `Point Blank` silahıyla doğrudan sinirsel bağlantı kurar.
* **Faydalar:**
  * Silah HUD entegrasyonu (kalan mermi, ısınma/durum göstergesi).
  * Kontrollü geri tepme (recoil) azaltımı ve hedef takibi desteği.
  * Diğer optik implantlarla sinerji (ör. düşman işaretleme).
* **Risk / Bedel:**
  * Düşük Humanity'de silahla kurulan çift yönlü bağ, beynin yanlış sinyallerini doğrudan silaha aktarabilir (istemsiz silahı eline alma, kısa nişan alma, çok düşük seviyede nadiren istemsiz tetik çekme).
  * Silah modları yüklü değilse vanilla yay/arbalet için temel bir yedek davranış veya pasif durum sunar.

### B. Siber Pençeler (Cyber Claws — Kol/El İmplantı)
* **Konsept:** Yakın dövüşte hız ve ham kesicilik üzerine kurulu, zırh delme konusunda bilerek zayıf bırakılmış agresif saldırı implantı.
* **Model & Animasyon:** Ana modun (`Create: Chromeware 1.5.1`) kol/silah implantı model ve animasyonlarından ilham alınacak veya uyumlu şekilde uyarlanacak.
* **Savaş Profili ("Buna Değer mi?" Dengesi):**
  * **Güçlü Yönü:** Çok yüksek **saldırı hızı** ve yüksek **ham hasar** — hafif/zırhsız hedefleri (oyuncular, mob sürüleri) saniyeler içinde eritir.
  * **Zayıf Yönü:** **Zırh delmesi (armor penetration) düşük** — ağır zırhlı tank oyunculara veya yüksek zırhlı boss'lara karşı hasarı ciddi oranda kesilir.
  * **Build Sinerjisi:** *Refleks / Hız (Sandevistan)* buildiyle birleştiğinde ölümcül bir suikastçıya dönüşür; ancak ağır tanklara karşı ikincil bir silah (`TaCZ`/`Point Blank` veya zırh kırıcı ekipman) gerektirir.
  * **Psikolojik Risk:** Yakın mesafe kan/çatışma odaklı yapısı nedeniyle düşük Humanity'de agresif halüsinasyonları (dostu tehdit görme, pençelerin istemsiz açılması) tetiklemeye yatkındır.

*(Diğer mevcut ve yeni implantlara eklenecek ek özellikler sonraki tasarım turlarında bu bölüme eklenecektir.)*

---

## 4. Quickhack Sistemi ("İş İşten Geçtiğinde Fark Edilenler")

Quickhack'ler, sadece standart büyü/yetenek gibi çalışmaz; **psikolojik gerilimin bir parçasıdır**:
* **Görünürde Çok Güçlü:** Bazı Quickhack'ler (ör. *"Sinir Aşırı Hızlandırma"*, *"Gölge Protokolü"*, *"Acil Stabilizasyon"*) kullanıldığında oyuncuya anında büyük bir kolaylık veya geçici rahatlama sağlar.
* **Gizli / Gecikmeli Bedel:**
  * Kısa vadede semptomları bastırıp oyuncuya "sorun çözüldü" hissi verirken, arka planda Humanity direncini veya (Faz 3'te) gizli zihin değerini sessizce aşındırır.
  * Belirli bir kullanım eşiği aşıldığında, daha önce bastırılan tüm yan etkiler çok daha karmaşık halüsinasyonlar ve beklenmedik sistem arızaları olarak geri döner.
  * Oyuncu, bu aracın kendisine yardım değil zarar verdiğini ancak **iş işten geçmeye başladığında** fark eder.
