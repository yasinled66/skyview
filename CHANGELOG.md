# 0.9.59

- Telefonla paylaşım: doğrulanmış üretici alanları ayrı gönderilir; test ve eski veri gizlenir.
- Menzil tahminiyse varış şarjı gösterilmez. Canlı ve servis hücre ölçümleri ayrı kalır.
- BMS 96 hücre görünümü: doğrulanmış sensör eşleştirmesiyle parkta salt okunur ölçüm; boş alanlar gizlenmez.
- Şarj gücü eğrisi ve kurulu müzik servisi seçimi; otomatik şarj kontrolü yok.
- T-Box teşhisi: bağlantı sınırları görünür.
- Müzik tarayıcısı açılamazsa oturum açılmış gibi işaretlenmez.
- Bagaj/koltuk komutu öncesi park ve kaynak denetimi; doğrulanmamış yeni komut yok.
- Android 9; gerçek araçta denenmedi.

# 0.9.58

- "İndir ve güncelle" düğmesi, sürüm notu uzun olsa da ekranda kalır.
- Güncelleme indirmesi kopunca ya da sayfa değişince kaldığı yerden sürer. Yer yoksa kaç MB gerektiği yazılır.
- Klavye ya da kumanda bağlanınca, bölünmüş ekranda ve ekran ayarı değişince SkyView baştan açılmaz.
- Android 9'da daha az kasma: harita saniyede en çok 30 kare çizer, araç dururken yeniden çizilmez; araç verisi yokken ekran boşuna yenilenmez.
- Beklenmeyen kapanmalar Ayarlar → Hata raporu'nda nedeniyle görünür.
- Gerçek araçta denenmedi.

# 0.9.57

- Yeni görünüm: koyu grafit ve amber renkler, yol tabelası gibi okunan yazı tipi, daha büyük hız ve düğmeler. Gündüz teması da yenilendi.
- Bütün ekranlar alttaki sabit çubukta: Sürüş, Yandex, Müzik, Klima, Araç, Uygulama, Ayarlar, Sesli. Sıcaklık her ekranda solda.
- Aracın arkasındaki gökyüzü saate göre değişir: sabah, gündüz, akşam, gece.
- Vites P'deyken araç büyür; bagaj, koltuk ve klima öne çıkar. D'ye alınca harita genişler. Ayarlar → Görünüm'den kapatılabilir.
- Yeni klima ekranı: büyük sıcaklık, fan, buğu ve iki koltuk tek sayfada.
- SkyView rotası açıkken varışta kalacak şarj tahmini. Batarya ve menzil canlı okunmuyorsa gösterilmez.
- Hava 3° ve altındayken üst çubukta buz uyarısı.
- Üst bilgi çubuğu Sade görünümde de var: SkyView ve kullanıcı adı, saat, tarih, sıcaklık, konum; geniş ekranda bağlantı durumu.
- Araç → Bakım: bakım, lastik, muayene, sigorta ve kasko için km ya da tarih hatırlatması. Yaklaşınca park ekranında görünür.
- Araç → Enerji: araç park hâlindeyken eksilen batarya yüzdesi.
- Şarj duraklı rota: menzil içindeki istasyonlar rotanın üstünden seçilir. Yandex'e de durakla birlikte gönderilir. İstasyonlar OpenStreetMap'ten gelir; dolu ya da kapalı olduğu bilinmez.
- Android 9 için hafif çizim: sürüş ekranında sürekli animasyon ve bulanıklık yok.
- Gerçek araçta denenmedi.

# 0.9.56

- Yatay Sade görünümde harita sağda, araç ve kısayollar solda. Medya, araç ayrıntıları ve ayarlar haritayı kapatmadan açılır.
- Geniş ekranlarda araç görselinin yanında batarya, klima ve müzik kartları. Harita düğmesi sürüş düzenine döner.
- Vites göstergesi araç görselinin üstünde. Müzik kartından kaynak seçimi, klima durumu okunuyorsa açma ve kapatma.
- Batarya sayfasında 7 günlük ve 8 haftalık hücre farkı grafikleri. BMS sürümü ve 96 hücre için ayrı servis dosyası görünümü. Canlı sensör eşleştirmesi gerekir.
- Android 9 için daha az arka plan sorgusu. Açılış videosu Görünüm ayarlarından kapatılabilir.

# 0.9.55

- Geniş ekranda sade sürüş görünümü. Klima, koltuk ve müzik solda, harita sağda. Ek kısayollar Kontroller ve Diğer altında.
- Ayarlar içinde arama. Önceki düzene Ayarlar → Görünüm → Klasik yolundan dönebilirsiniz.
- Araç → Batarya bölümünde doğrulanmış anlık ölçümler ve tek sayfalık PDF kaydı. Yalnızca veri varsa kaydedilir.

# 0.9.54

- YT Music: oturum açtığınız tarayıcı varsa, YT Music'e dokununca kendi listelerinizle SkyView'un içinde kendiliğinden açılır. YouTube içerideki oynatıcıda oturum isterse aynı şarkı orada çalar.
- Oturum açılmış tarayıcı yoksa uyarının altında seçenekler çıkar: Opera, Firefox ya da YouTube Music uygulaması.
- Yandex: rota, uygulamanın ilk görüntüsü gelince gönderilir; içeride açılamazsa rota kaybolmaz, tam ekranda açılır. Alanın üstünde "Nereye?" düğmesi var.
- Yandex Navigasyon dışarıdan günde yalnızca 5 rota kabul eder. SkyView gönderdiklerini sayar; dolunca söyler ve kuruluysa Yandex Haritalar'ı kullanır.
- Klima: komuttan sonra aracın verisi yeniden okunur ve gerçekten ne değiştiği yazılır. İstenen durum zaten varsa düğmeye basılmaz.
- Klima: "Aracın klima ekranı" düğmesi, aracın kendi klima uygulamasını SkyView'un içinde açar.
- T-Box teşhisi: tabletin ağ yolları ve kurulu üretici bağlantı uygulaması görünür. Yalnızca okuma; araç uyandırılmaz, komut gönderilmez.
- Gerçek araçta denenmedi.

# 0.9.53

- Multimedya: harita solda kalır, medya paneli sağda açılır. Üstte YouTube, YT Music ve diğer kaynak sekmeleri.
- YT Music ve YouTube sekmelerinde SkyView'un kendi listeleri: arama, hazır başlıklar, kapak resimli sonuçlar.
- Altta küçük oynatıcı; dokununca "Şimdi çalıyor" ekranı (süre çubuğu, karıştır, tekrar, kaydet, video).
- "Kaydettiklerim" ve "Son dinlenenler" yalnızca cihazda durur; Google hesabınızdaki listeler değildir.
- Listeler YouTube'un herkese açık arama sayfasından okunur. Gerçek araçta denenmedi.

# 0.9.52

- Araç > Klima > Modlar: Uyku (ekran kararır, müzik durur), Parti (renkli ekran, müzik) ve Kamp (saat, batarya, müzik, klima). Araç hareket edince kapanır.
- Modlar araca kendiliğinden komut göndermez ve aracı uyanık tutmaz. Köpek modu yok.
- Gerçek araçta denenmedi.

# 0.9.51

- Multimedya: telefondan Bluetooth ile çalan şarkı için "Burada devam et" düğmesi. Aynı şarkıyı YouTube Music'te arar; aynı kayıtsa kaldığı yerden sürer (garanti değil).
- Alt klima şeridinde aç/kapat düğmesi büyütüldü.
- Gerçek araçta denenmedi.

# 0.9.50

- Ayarlar > Genel > Saat ve tarih: saat dilimi (Türkiye ya da UTC farkı) ve elle tarih/saat. ADB gerekir.
- Ayarlar > Genel > Sistem çubukları: alt çubuğu da gizleme (kapalı gelir).
- Ayarlar > Bağlantılar > Hotspot: aracın hotspot ekranını açar ve yolcular için QR gösterir.
- Üstteki Wi-Fi simgesi araç hareket ederken aracın kendi Wi-Fi ekranını açar.
- Gerçek araçta denenmedi.

# 0.9.49

- Ayarlar > Bağlantılar: Wi-Fi (tara, parola ile bağlan, unut), Bluetooth (ara, eşleştir, unut), ses seviyeleri, sistem bilgisi.
- Üst çubuktaki Wi-Fi simgesi artık bu sayfayı açar.
- Gerçek araçta denenmedi.

# 0.9.30 - 2026-12-21

- Premium ekran ve T-Box baglanti teshisi entegrasyonu, Android 9 hedefi (API 28).
- Genel kaynak paketinde kisisel acilis fotografi yerine SkyView logosu ve standart emulator sertifika ayarlari kullanilir.
- Fiziksel ET5 testi ve yayin APK dogrulamasi bekliyor.

## 0.9.45 (build 55) – vites, bagaj, koltuk ve içeride açılan uygulamalar
- Vites, batarya, menzil ve kilometre: araç kendini "Toy Vehicle" diye tanıtsa da üreticinin kendi verisi (0x11400460, 0x1160031B, 0x11600333, km sayacı) gerçek sayılır ve gösterilir. Standart sabit değerler TEST olarak kalır. Vites ADB üzerinden yaklaşık 1,5 saniyede bir okunur.
- Batarya (CAR_CHARGE) ve sürüş verisi (CAR_DRIVING_ASSISTANCE) izinleri eklendi; yalnızca okunur.
- Bagaj: "Toy Vehicle" adı yüzünden hep engelleniyordu. Artık üreticinin vites verisi P ve hız 0 ise çalışır; çalışmazsa nedeni yazar.
- Koltuk ayarı: aracın kendi koltuk ekranı SkyView'un içinde açılır, düğmeleri parmakla basılı tutulur. P'den çıkınca kapanır. SkyView koltuğa komut göndermez.
- "Yardımcı başlamadı": yardımcı arka plana atılmıyor, ADB bağlantısı açık tutuluyor; 45 saniye beklenir ve aşaması yazılır. Yine olmazsa ikinci yöntem denenir.
- Yandex haritası: araç ekranına uygun çizim yöntemi (TextureView). Harita gelmez ya da siyah kalırsa SkyView haritasına geçilir, nedeni ve "Yeniden dene" görünür.
- YouTube Music oturumu: "Oturum aç", gerçek tarayıcıda (yoksa Mozilla'nın sunucusundan kurulan Firefox) açılır. Şifre SkyView'a girilmez.
- Görünüm: renkli vites şeridi, renkli simge rozetleri, ölçekli batarya halkası.
- Gerçek araçta denenmedi.

## 0.9.44 (build 54) – vites göstergesi ve gömme denemesi
- P-R-N-D göstergesi üreticinin vites verisini (0x11400460) okur. Standart vites verisi bu araçta hep P kalıyordu. Yalnızca okuma yapılır.
- Yandex ve müzik uygulaması, araç "ikinci ekran" özelliğini bildirmese de bir kez içeride açılmayı dener. Olmazsa nedeni ve aracın yanıtı ekranda yazar.
- Araç, sürücüyü başka bir Android kullanıcısıyla çalıştırıyorsa gömme yardımcısı artık doğru kullanıcıya bağlanır.
- YouTube Music sayfası eski web oynatıcısında boş kalırsa YouTube'un sade sayfası açılır; nedeni yazar. Multimedya alanında başka bir müzik uygulaması da seçilebilir.
- Araç normal yetkiyle izin vermezse ve sistemde hazır "su" varsa, yalnızca uygulamayı içeride açma komutu onunla bir kez daha denenir.
- Ayarlar → Genel → "Sürüşte ekran kilidi": kapatılırsa video, liste, arama ve ayarlar hareket hâlinde de açık kalır. Bagaj ve koltuk komutlarının park koşulu değişmez.
- Bütün düğmeler ve yazılar %15 büyük; medya paneli, açılır menüler ve yüzen çubuk da. Ayarlar → "Ekran boyutu" ile değişir (%50–%130).
- Bagaj aç/kapat, ekran değiştirmeden aracın ayar uygulamasına gider; uygulama kapalıysa önce başlatılır. Yalnızca hız 0 ve vites P iken.
- Koltuk ısıtma ve soğutma, ekran açmadan aracın koltuk uygulamasına gider. Koltuk hareketi için aracın kendi ekranı açılır.
- "Bagaj ve koltuk: doğrudan komut" ayarı kapatılırsa eski yol (aracın kendi ekranı) kullanılır.
- Gerçek araçta denenmedi.

## 0.9.43 (build 53) – gerçek uygulamalar SkyView'un içinde
- "Yandex" düğmesi, araç yazılımı izin veriyorsa kurulu gerçek Yandex uygulamasını harita alanının içinde açar; dokunuşlar uygulamaya gider. İzin vermiyorsa 0.9.42'deki gibi Yandex haritası açılır.
- YouTube Music uygulaması kuruluysa Multimedya alanında aynı yolla açılabilir.
- Araçta onaylanmış ADB bağlantısı gerekir. Yardımcı yalnızca SkyView'u dinler ve SkyView kapanınca kapanır.
- Yan yana (bölünmüş ekran) düğmeleri kaldırıldı.
- Saat düzeltme artık açık gelir ve 10 saniyede bir kendisi denetler; GPS yoksa (ör. garajda) internet saatini (SNTP) kullanır. Ayardan kapatılabilir.
- Yalnızca Android 9. Gerçek araçta denenmedi.

## 0.9.42 (build 52) – YouTube Music ve Yandex SkyView'un içinde
- "YT Music" düğmesi YouTube Music'i Multimedya alanında, SkyView'un içinde açar. Harita ekranına geçince müzik sürer; medya panelinden oynatma, duraklatma ve parça geçişi yapılır.
- Oturum açmadan dinlenir. Kendi listeleri için ayrı uygulama "Uygulamayı aç" ile açılır.
- YouTube Music kaynaklarda ve panelde öndedir; Spotify en sondadır.
- "Yandex" düğmesi, MapKit anahtarı kayıtlıysa SkyView'un harita alanındaki Yandex haritasını açar. Ayrı uygulama Navigasyon ekranındaki "Yandex uygulaması" düğmesindedir.
- Müzik açılmıyorsa nedeni ekranda yazar: araç tarihi, WebView, uygulama ve Google Play Hizmetleri.
- Sürüşte şarkı listesi kapanır, müzik sürer. Gerçek araçta denenmedi.

## 0.9.41 (build 51) – araç saatini GPS ile düzeltme
- Araç tarihi 2022'ye döndüğünde uyarıda "Saati hep GPS ile düzelt" düğmesi çıkar. Bir kez açılır; sonra tarih her geri gittiğinde GPS saatiyle düzeltilir. Telefon kartından kapatılabilir.
- Varsayılan kapalıdır. Araçta onaylanmış ADB bağlantısı ve GPS gerekir; doğru saate dokunulmaz.
- Yeni uygulama izni yok. Gerçek araçta denenmedi.

## 0.9.40 (build 50) – Yandex ve YouTube Music yan yana geçiş düzeltmeleri
- "Yan yana" ve "Yandex + Müzik" düğmeleri Ayarlar'daki rota sağlayıcısını izler; seçilen Yandex yoksa kurulu olan diğeri açılır.
- YouTube Music kurulu değilse tarayıcı ya da web oynatıcı açılmaz, kurulum önerilir.
- Düğmeye art arda basmak tek işlem sayılır; ayrı bir uygulama açılırsa bekleyen adımlar iptal edilir.
- Başarı, iki uygulama da gerçekten ekrandaysa kabul edilir.
- Uygulama güncellemesinden sonra eskiyen simge kaydı yenilenir.
- Android 9'un gerçek pencere kaydı doğru okunur; ADB yoluyla açılan yan yana ekran artık yanlışlıkla "doğrulanamadı" demez.
- Ana ekran açılmadan çalışan telefon hizmetine Yandex anahtarı geldiğinde uygulamanın kapanması düzeltildi (0.9.38'den beri).
- Bağlantı protokolü, izinler, imza ve araç komutları değişmedi. Gerçek araçta denenmedi.

## 0.9.39 (build 49) – Yandex + YouTube Music yan yana
- Yan menüde "Yan yana" düğmesi (Yandex kuruluyken): ekranı ikiye bölüp Yandex ile YouTube Music'i açar.
- Erişilebilirlik yardımcısı kapalıysa önce aracın ADB bağlantısıyla dener (yalnızca uygulama açar); olmazsa yardımcının ayar ekranını açar.
- Gerçek araçta denenmedi.

## 0.9.38 (build 48) – üç ekran modu, dört tema, yeni medya paneli ve ayarlar
0.9.37 kaynağı (commit 7bec87c) üzerine Claude tarafından geliştirildi; 0.9.35–0.9.37 değişiklikleri (doğrudan kısayollar, açılış filmi ve sesli karşılama, ince araç paneli, Yandex rota, uygulama kurulumu, vites korumaları) korunur. GitHub'da yayınlanmadı. Gerçek araçta denenmedi.
- Uygulama sekmesinde "Program kur (APK dosyası)": adı, paketi ve istenen izinleri gösterip onay ister; kurulumu Android yapar. İlk seferde "Bu kaynaktan izin ver" gerekir.
- Yan menüde atanabilir serbest düğme (Ekle); basılı tutulan uygulama listenin başına sabitlenir.
- "Yandex Navigasyon + YouTube Music": ikisini yan yana açar. SkyView erişilebilirlik yardımcısı açık ve cihaz bölünmüş ekranı destekliyor olmalıdır; değilse navigasyon önde açılır ve nedeni yazılır.
- Üç ekran modu (üst çubuktan): Sürüş (araç %42, harita %58), Navigasyon (geniş harita, dar araç sütunu, tam ekran düğmesi, yüzen medya paneli), Multimedya (büyük kapak ve düğmeler, kaynaklar, istasyonlar). Son mod hatırlanır; başlangıç ekranı seçilebilir.
- Dört tema: Premium, Sport, Comfort, Light. Otomatik gece/gündüz ya da elle seçim; seçim saklanır. Uyarı ve tehlike renkleri tema vurgusundan ayrıdır.
- Medya paneli: 72, 80 ya da 90 dp yüksek, en çok 640 dp geniş, düğmeler en az 48 dp. Navigasyon modunda sürüklenir, küçülür, yeri saklanır. Parça bilgisi yalnızca Android müzik oturumundan okunur; desteklenmeyen düğme kapalı görünür.
- Bluetooth: "açık" ile "telefon bağlı" ayrı gösterilir. Eşleşmiş telefon artık bağlı sayılmaz.
- FM radyo: doğrudan ayar yapılmaz (sistem izni ister). Aracın radyo uygulaması açılır; frekans ve ad yalnızca o uygulama yayınlıyorsa görünür. İnternet radyosunda son istasyon hatırlanır.
- Ayarlar yedi bölüme ayrıldı. Sesli yönlendirme açma/kapama, ayar yedekleme/geri yükleme, cihazda kalan hata kaydı ve yalnızca okuyan güncelleme denetimi eklendi.
- Sürüş kilidi: hız 5 km/sa üstündeyken ayarlar ve yazı alanları kapanır; durduktan 3 saniye sonra açılır.
- Performans: harita önbelleği 80 MB ile sınırlı, kapak resimleri önbellekte, ekran kapalıyken GPS ve araç okuması azalır, şarj olmazken batarya halkası sürekli çizilmez.
- Yeni araç komutu yok. Telefon uygulaması değişmedi.

## 0.9.34 (build 44) – uygulama içi haritalar, medya ve gösterge düzeltmesi
- Ana araç panelinde ET5 görseli varsayılan; kullanıcı kendi fotoğrafını seçmeye devam edebilir.
- Google Haritalar ve Yandex Haritalar rota sayfaları SkyView içinde açılır. Google Maps URL kullanımı için API anahtarı gerekmez.
- Yandex MapKit anahtarı Android Keystore ile şifrelenir; başlatma hatası sessizce başka haritaya geçmek yerine ekranda açıklanır.
- YouTube Music kısayolu SkyView içindeki resmi web oynatıcısını açar; Android medya denetimleri korunur.
- PRND ekranı güncel gerçek vitesi önce, seçilen vitesi yedek olarak gösterir. Vites değiştirme komutu eklenmedi.
- Android 9 ve imza aynı kalır; açılış kararlılığı ayrıca Android 9 emülatöründe doğrulanacak.

## 0.9.33 (build 43) – küçültülmüş araç paketi
- R8 ile kullanılmayan uygulama kodu ve kaynaklar ayıklanır; araç özellikleri ve harita/ses kitaplıkları korunur.
- ARM64 ve ARMv7 desteği korunur; Android 9 araç paketi.
- Küçültülmüş sürüm emülatörde açılıp ana ekran ve harita uyumluluk kartı kontrol edildi.

## 0.9.32 (build 42) – premium panel düzeni ve harita uyumluluk açıklaması
- Araç ve batarya göstergeleri daha belirgin; veri doğrulama durumu daha kolay fark edilir.
- Harita motoru açılamayan cihazlarda boş ekran yerine OpenGL gereksinimini ve alternatif sağlayıcı ayarını açıklayan bir kart gösterilir.
- Araçtan okunan veriler ve kontrol izinleri değiştirilmedi; harita desteklenmiyorsa sahte yol veya konum çizilmez.
# SkyView – Değişiklikler

## 0.9.30 (build 40) – veri durumu etiketleri, sensör teşhisi, geniş araç paneli
ChatGPT'nin entegrasyon metni Claude tarafından uygulandı. GitHub'da yayınlanmadı.
- Veri durumu: her araç değeri CANLI, DOĞRULANMADI, TEST, GÜNCEL DEĞİL, BEKLENİYOR, İZİN YOK, DESTEKLENMİYOR ya da VERİ YOK olarak etiketlenir. Eski ya da okunamayan değer "—" görünür.
- Toy Vehicle: araç markası (INFO_MAKE) "Toy Vehicle" gelirse bütün değerler TEST olarak işaretlenir. Bu veri telefona gönderilmez, şarj ve enerji geçmişine yazılmaz, sesli yanıtta gerçek değer gibi okunmaz, bagaj ve koltuk için "araç park halinde" kanıtı sayılmaz.
- CANLI yalnızca siz onaylayınca: Araç > Telemetri'de değerleri aracın göstergesiyle karşılaştırıp "Göstergeyle karşılaştırdım, aynı" demeniz gerekir. Onaya kadar değerlerin yanında (?) görünür. Marka okunamıyorsa CANLI yazmaz.
- PRND: gösterge artık seçilen vitesi (0x11400400) esas alır; gerçek vites (0x11400401) yalnızca teşhistir. Vites okunamıyorsa "—" görünür, P varsayılmaz. Daha önce kaynak seçtiyseniz seçiminiz korunur.
- Sensör teşhisi (Araç > Telemetri): 13 sensör için özellik numarası, ham değer, birim, dönüştürülmüş değer, son okuma, durum, kaynak ve hata. Yalnızca okur.
- Harita ekranı: harita ekranın %58'i. Sol panelde büyük hız (64 sp), büyük PRND, araç ve batarya yan yana, menzil, toplam km, şarj gücü ve veri durumu.
- Medya çubuğu 72 dp yüksek, en çok 640 dp geniş. Önceki/çal/sonraki hep görünür; Radyo, Bluetooth, USB, Spotify, YT Music, Yandex düğmeleri duruyor. Kısayollar yanında tek sıra.
- Üst çubukta Wi-Fi, internet, Bluetooth, araç verisi ve T-Box durumu. T-Box "DOĞRULANMADI" yazar.
- Gündüz temasında seçili Araç sekmesinin yazısı okunur oldu.
- Yeni izin ve yeni araç komutu yok. Telefon uygulaması değişmedi.
- Ayrıntı ve testler: RAPOR-0.9.30.md.

## 0.9.29 (build 39) – yeni tasarım, bağlantı teşhisi ve veri düzeltmeleri
Codex ile yapıldı; Claude inceledi, iki sorunu düzeltti. GitHub'da yayınlanmadı.
- Tasarım: lacivert/turkuaz tema, sade sol menü ("Ana Ekran" → "Harita", "Sistemler" → "Araç"). Sürüş paneli daha derli toplu: batarya halkası ve menzil yazısı küçüldü, medya kartı daraldı (%47 → %36).
- Telefon ekranında T-Box ve bağlantı teşhisi: tabletin etkin ağı ve Android'in internet doğrulaması ayrı gösterilir. Araç uyandırılmaz.
- Menzil: değerin hangi kaynaktan geldiği Menzil teşhisi'nde yazar. getEvRangeMeter artık yalnızca metre sayılır.
- Vites: 10 sn'den eski değer kullanılmaz (önce 30 sn). Araç hareket ederken P gösterilmez.
- Abonelikten gelen değerler 2 sn'den eskiyse yeniden okunur. Menzil ya da vites araç kütüphanesinden okunamazsa ADB ile tamamlanır.
- Bagaj ve koltuk ayarı yalnızca güncel hız 0 ve vites P okunuyorsa çalışır. Vites "?" ise çalışmaz.
- Yandex: sesli başlatınca haritada SkyView rotası çizilir. Yandex anahtarı girilmiş ve harita seçilmemişse Yandex açılır.
- İncelemede düzeltilenler: ADB okuması ayrı işte çalışır, onay beklerken hız ve batarya donmaz; onaysız ADB 5 dakikada bir denenir. Bagaj/koltuk için veri yaşı sınırı 3 sn yerine 10 sn (ADB 6 sn'de bir okunur).
- Test: Android 9 emülatörü. Araçta denenmedi. Ayrıntı: RAPOR-0.9.29.md.

## 0.9.28 (build 38) – telefonla ortak çalışma (ChatGPT paketi) ve yeni telefon alanları
- ChatGPT'nin ortak geliştirme paketinden:
  - Telefona giden veri 30 sn'den eskiyse ya da okunamıyorsa canlı diye gönderilmez. Yeni "telemetriGuncel" alanı bunu bildirir.
  - Yeni "iletisim" alanı: protokol, tboxDogrulandi=false, uykuDurumu=UNKNOWN.
  - Telefon kartında T-Box notu: doğrulanmadı, uzaktan uyandırma ve komut yok.
  - Paketteki "SkyView Mobil" adı ve T-Box firmware sürüm metni alınmadı. Ad "SkyView Mobile" olarak kaldı.
- SkyView Mobile 1.4 için yeni alanlar:
  - icSicaklik, disSicaklik
  - klima (açık, oto, A/C, ön/arka buz çözme, sıcaklık, fan): yalnızca klima sağlayıcısından okunanlar
  - rota: SkyView'un sesli yönlendirmesi açıksa (ad, hedef, kalan km/dk, başlangıç); telefondan "rota" isteğiyle de alınabilir
  - Yolculuk noktalarında batarya %: yalnızca güncel okunmuşsa
- Koltuk durumu, iç hava, uyku, T-Box, hücre gerilimi/sıcaklığı ve izolasyon gönderilmiyor (araçta doğrulanmış kaynak yok).
- Test: derleme ve Android 9 emülatörü. Araçta denenmedi. Ayrıntı: RAPOR-0.9.28.md.

## 0.9.27 (build 37) – PRND düzeltmesi, medya kartı, harita 3B/otomatik yakınlaştırma, koyu tema
- PRND: iki vites kaynağı (0x11400401, 0x11400400) ayrı ayrı her 2 sn'de bir okunur. Okunamaz ya da tutarsızsa "P" yerine "?" gösterilir. Sistemler > Telemetri'de ham değerler, hangi kaynağın kullanılacağı ve araçta P/R/N/D eşleştirmesi var.
- Medya: ekranın yaklaşık %44'ü genişliğinde, 1,5 kat yüksek kart. Kapak, şarkı, sanatçı, ilerleme çubuğu, önceki/oynat/sonraki ve kaynaklar (BT, USB, Radyo, Spotify, YT Music, Yandex). Yanında iki sıra kısayol.
- Harita: varsayılan 3B (55°), 2B/3B düğmesi, hıza göre yakınlaştırma. Yandex'te benzinlik, otopark ve 3B binalar (destekleniyorsa). Yandex rotasında "Başla (sesli)" ile Türkçe sesli yönlendirme.
- Gece/gündüz teması güneşe göre otomatik (Ayarlar'dan kapatılabilir).
- Ana ekran: koyu antrasit tema, ince sol menü, büyük batarya ve menzil. Aracın kendi saati görünüyorsa ikinci saat gizli.
- Test: Android 9 emülatörü. Araçta denenmedi. Ayrıntı RAPOR-0.9.27.md.

## 0.9.26 (build 36) – Sistemler menüsü, Yandex rota ve trafik, Hey SkyView, güvenli komut yolları
- Ad: program her yerde SkyView, seslenme her zaman "Hey SkyView". Kullanıcı adı (Ayça, Yasin, istenen) sol üstte SkyView yazısının yanında. Sürücü profilleri (ad, ekran, harita, ses, kısayollar).
- Sistemler menüsü (eski "Araç"): Telemetri, Enerji, Klima, Araç, Telefon, Teşhis.
  - Telemetri: batarya, araç menzili, anlık güç, şarj durumu, vites (ham değerle), hız, km, dış sıcaklık; kaynak ve son güncelleme; 20 sn'den eski veri "ESKİ VERİ". Voltaj, akım, 12V, sıcaklık, hücre, izolasyon: araç ekranındaki değerle eşleştirilen özellik seçilirse gösterilir, yoksa "okunamıyor". Arıza kodları desteklenmiyor.
  - Enerji: son 7 gün kullanılan / şarj edilen yüzde ve km, şarj geçmişi.
  - Klima: kabin, dış, ayarlanan sıcaklık, fan, A/C, otomatik, buğu çözme, sirkülasyon (ham), hava akışı animasyonu, koltuk ısıtma/soğutma düğmeleri. Kamp ve köpek modu tasarım aşamasında, kapalı.
  - Telefon: eşleştirme (QR + 6 haneli kod). Telefona 7 günlük tüketim ve son 10 şarj özeti gider.
- Yandex (kullanıcı anahtarıyla): canlı trafik, 3 alternatif rota, trafik gecikmesi, şarj istasyonları, yer arama, haritaya uzun basınca rota, Ev/İş. Sesli dönüş tarifi Yandex'te yok (ayrı lisans).
- Sesli: "Hey SkyView" (çevrimdışı, isteğe bağlı), "şarjım kaç", "menzil", "trafik durumu", "müziği aç"; dinlerken düğmede yazar. Kadın/erkek ses tonu.
- Araç komutları: doğrulanmamış yollar (bagaj için üreticinin özel yayın kanalı, klima veritabanına yazma) varsayılan KAPALI. Komutlar üreticinin kendi ekranı açılıp düğmesine basılarak gider; bulunamazsa "bulunamadı" yazar. Bagaj ve koltuk yalnızca park halinde (hız ≤ 3, vites D/R değil). Son komutlar Teşhis'te.
- Üst çubuk: "ADB bağlı / ADB kapalı / Eski veri". Kablo takılı ile aktif şarj ayrı.
- Medya: haritanın altında birleşik medya şeridi; USB/yerel klasör ve şarkı listesi.
- Android 9: OpenGL ES 3.0 vermeyen cihazda harita motoru başlatılmaz (çökme yerine açıklama).
- Testler: Android 14 ve Android 9 (API 28) emülatöründe; ayrıntı RAPOR-0.9.26.md. Araçta denenmedi.

## 0.9.25 (build 35) – harita takibi, araç simgesi, ayarlar paneli, direksiyon tuşları
- Harita: konumu sürekli takip eder (elle kaydırınca durur, 20 sn sonra ya da "Konumum" ile yeniden takip). Mavi ok yerine küçük beyaz SUV simgesi, sürüş yönüne döner. Görünüm: yön yukarı, kuzey yukarı, 3B (haritadaki pusula düğmesi ya da Ayarlar).
- GPS fix'i gelene kadar ağ/pasif konum kullanılır (yalnızca harita için; hız ve trip'e katılmaz). Konum yoksa "Konum bekleniyor" yazar.
- Harita stili yüklenemezse nedeni ekranda yazılır ve anahtarsız yedek haritaya (CARTO raster) geçilir.
- Navigasyon sağlayıcısı (Ayarlar): SkyAyça haritası, Yandex Navigasyon, Yandex Haritalar, Google Haritalar (yüklüyse). Aranan yere rota seçilen uygulamada açılır.
- SkyAyça ayarları paneli (sol menü > Ayarlar): ekran boyutu (varsayılan %75), harita görünümü, navigasyon sağlayıcısı, Ayça sesi (Türkçe ses seçimi, hız, ton, ses seviyesi, dene), mikrofon testi, Android ayarları.
- Ana ekran: araç görseli büyüdü (şarj halkasının yanında); P R N D küçüldü; sol alttaki büyük klima güç düğmesi kaldırıldı (klima kartının içinde küçük simge).
- 220 V: aracın kendi ana ekranındaki priz düğmesine basılır; düğme yalnızca araçtan "açık" okunursa yeşil olur.
- Menzil: standart menzil (0x11600308) ve üreticinin kalan km özelliği (0x11600333) de doğrudan okunur.
- Medya: "Bluetooth" kaynağı (aracın Bluetooth müzik ekranı açılır, müzik oturumu ona geçince çalma başlar).
- Radyo artık Android müzik oturumu yayınlar: direksiyondaki ileri/geri tuşu istasyon değiştirir, oynat/duraklat çalışır.
- Çalan müzik kartında içeriği olmayan oturumlar (ör. sesli asistan) gösterilmez.
- Telefon ekle: QR ve kod büyük pencerede açılır (panelde yarım kalmıyordu).
- Programın adı her yerde sabit "SkyView" (uygulama adı, ayarlar, güncelleme, erişilebilirlik yardımcısı). Sol üstteki ad kullanıcıya göre: Ayarlar > Sol üstteki ad (ör. SKY Ayça, SKY Yasin).
- Sol paneldeki araç resmi küçüldü (yaklaşık üçte bir); ileride kapı/cam göstergesi için yerinde duruyor.
- Menzil: Menzil teşhisinde göstergeye göre seçilen özellik artık ilk sırada okunur (araç menzili ile tahmini menzil farkı için).
- Vites: iki vites özelliği birlikte okunur; araç hareket ederken takılı kalan "P" gösterilmez. Teşhis ekranında ham vites değeri yazar.
- Medya: "USB / yerel" kaynağı (Android dosya seçicisi; USB bellek de görünür, seçilen dosyalar sırayla çalar, direksiyon ileri/geri çalışır; depolama izni istenmez) ve "Yandex Music" (resmi uygulama açılır).
- Şarj animasyonu: şarj gücü okunabiliyorsa yalnızca ona göre; okunamıyorsa takılı kabloya göre. Yüzde artışından şarj sayılmaz.
- İşlev raporu: RAPOR-0.9.25.md.
- Emülatörde (Android 14): harita takibi, araç simgesi, ayarlar paneli, ses listesi, çökme yok. Araçta denenmedi.

## 0.9.24 (build 34) – radyo listesi sol panelde, çalan müzik kartı
- Sol menüde "Radyo"ya basınca internet radyosu listesi sol panelde açılır; harita (navigasyon) yerinde kalır. Favoriler, Popüler ve arama var; istasyona dokununca çalar, ☆ ile favoriye eklenir, × ile gösterge paneline dönülür (radyo çalmaya devam eder).
- Sol panelde "şu an çalıyor" kartı: radyo ya da Bluetooth müzik/Spotify/YouTube Music çalıyorsa araç görselinin yerinde parça adı, sanatçı, kaynak ve önceki/oynat/sonraki düğmeleri. Bilgi Android'in müzik oturumundan okunur; bildirim erişimi yoksa "Müzik göstergesi için izin ver" bağlantısı çıkar.
- Emülatörde: radyo listesi, çalma ve kart çalışıyor, çökme yok. Bluetooth müzik araçta denenmedi.

## 0.9.23 (build 33) – yeni ana ekran tasarımı, araç komutları açık
- Kullanıcının tasarımına göre yeni ana ekran: koyu lacivert tema (varsayılan gece), üstte SKY Ayça logosu, saat, hava durumu, yazısız simgeler (Telefon, Android Auto, Mirror, Yüzen, Bluetooth, Wi-Fi, GPS, Gece/Gündüz), veri kaynağı noktası ve büyük P R N D.
- Solda menü: Ana Ekran, Radyo, Medya, Araç, Uygulama, Ayarlar, Sesli komut.
- Sol panel: hız ve hız sınırı, araç görseli (dokununca kendi fotoğrafınız), büyük şarj halkası (şarj oluyorsa yeşil, dönen parıltı ve şimşek), menzil, şarj gücü ve tahmini kalan süre (yalnızca okunuyorsa), Trip A/B (↺ ile sıfırlama) ve toplam km.
- Altta hızlı düğmeler: Bagaj (aç/kapat), Klima, Koltuk ısıtma, Koltuk soğutma, Koltuk ayarı, Sirkülasyon, Rejen, 220 V. Kapı kilidi yok.
- En altta klima şeridi: aç/kapat, durum ve iç/dış sıcaklık, sıcaklık −/+, fan −/+, ön/arka cam ısıtma. Değerler aracın klima verisinden; okunamazsa "—".
- Araç komutları kullanıcının onayıyla açıldı (CONTROLS_ENABLED = true): bagaj yalnızca araç dururken; klima, koltuk, rejen ve 220 V aracın kendi yolu/ekranı üzerinden. Cam ve kapı kilidi komutu yok. Root ve izin atlatma yok.
- Gerilim ve akım okunamadığı için gösterilmiyor (uydurma değer yok).
- Emülatörde: ana ekran, menüler ve düğmeler çalışıyor, çökme yok. Araçta denenmedi.

## 0.9.22 (build 32) – menzil, vites, şarj animasyonu, sade üst satır
- Menzil: araç kütüphanesinden okunan menzil (getEvRangeMeter) artık ADB yedeğinde atılmıyor; hız ve kablo bilgisi de korunuyor. Gerçek menzil okunamazsa şarjdan tahmin "≈" ile ve "gerçek menzil okunamadı" notuyla gösterilir.
- Araç ekranında "Menzil teşhisi": göstergedeki km yazılır, aracın özellikleri arasında aynı değer aranır; kullanıcı seçerse menzil o özellikten okunur. Sabit değer yok.
- Vites: önce CURRENT_GEAR (0x11400401), yoksa GEAR_SELECTION okunur; ADB yedeğinde de. 16 ve üstü ileri vites D sayılır, tanınmayan değer günlüğe yazılır.
- Gösterge: küçük yatay P R N D; şarj kutucuğunda yüzde çubuğu, şarj oluyorsa yeşil akan animasyon ve şimşek (yalnızca kablo/şarj gücü/şarj oturumu okunduğunda).
- Üst satır sadeleşti (Bagaj Aç/Kapat, Müzik, Uygulamalar, Ayarlar çıktı). Bagaj sağ sütunda tek düğme (Aç/Kapat menüsü); Ayarlar yalnızca sağ sütunda.
- Araç ekranında "Araç kontrolleri durumu": her kontrolün gerçek durumu (komutlar bu sürümde kapalı, camlar desteklenmiyor).
- Emülatörde: ana ekran ve Araç ekranı açılıyor, çökme yok. Araçta denenmedi.

## 0.9.22 (build 31, yayınlanmadı) – SKYAyça telefon bağlantısı
- Araç ekranında "Telefon (SKYAyça)" kartı: telefonla paylaşımı aç/kapat, Wi-Fi (TCP 47800), Bluetooth ve isteğe bağlı Firebase durumu.
- Telefon ekleme: QR + tek kullanımlık 6 haneli kod (5 dk, 5 deneme). Her telefona ayrı şifreleme anahtarı; eşleşmiş telefon listesi ve "Kaldır".
- Telefona giden veri yalnızca okunan değerler: batarya, menzil, km, hız, vites, şarj kablosu/gücü, konum, saat. Okunamayan alan gönderilmez. Araca komut yok.
- Telefondan gelen rota ekranda sorulur: Haritada göster / Yandex'te aç / Yok say. Kendiliğinden açılmaz.
- Paylaşım ön plan hizmetiyle sürer (bildirim görünür), launcher açılınca kaldığı yerden başlar.
- Tarih ve saat teşhisi: otomatik saat ayarı, saat dilimi, saati değiştirme izni olan uygulamalar, kaydedilen saat atlamaları. Saat değiştirilmez.
- Güncelleyici yalnızca adı "SkyView" ile başlayan APK'yı seçer (telefon APK'sıyla karışmaz).
- Emülatörde: QR + kodla eşleştirme, telefona canlı veri ve konum, telefondan rota onayı denendi. Gerçek araçta denenmedi.

## 0.9.21 (build 30) – şarj geçmişi
- Araç ekranında "Şarj geçmişi" kartı: her şarjın tarihi, başlangıç ve bitiş yüzdesi, süresi ve 86 kWh'e göre yaklaşık enerji. Son 50 kayıt saklanır; "Geçmişi sil" onay ister.
- Yalnızca okunan şarj yüzdesinden çıkarılır (kablo bilgisi okunabiliyorsa o da kullanılır); yüzde okunamazsa kayıt açılmaz. Tarih GPS saatiyle tutulur, süre saat atlamasından etkilenmez.
- Emülatörde: kart görünüyor, çökme yok. Araçta şarj sırasında denenmedi.

## 0.9.20 (build 29) – araç saati yanlışken de güvenli bağlantı
- Sistem saati derleme gününden gerideyse (araç saati 2022'ye dönüyor) sertifikalar GPS saatiyle tam PKIX denetiminden geçer; denetim kapatılmaz, ad denetimi aynen kalır. GPS yoksa derleme tarihi kullanılır.
- Harita karoları da aynı denetimden geçer (MapLibre OkHttp istemcisi).
- Üst çubuk saati/tarihi, sesli "saat kaç" ve varış saati sistem saati yanlışken GPS saatini gösterir; GPS yoksa son bilinen fark kullanılır.
- ADB yedek okuma ve tıklama yardımcısı saat atlamasından etkilenmeyen sayaçla çalışır (Trip/aktif/park süreleri zaten sayaçla).
- Tarih uyarısına "Tarih ayarlarını aç" düğmesi.
- CAR_CHARGE izni yoksa şarj kablosu durumu bir daha sorulmaz (günlük kirliliği).
- Emülatör: saat 2022 iken GitHub güncelleme denetimi başarılı.

## 0.9.19 (build 28) – gerçek araç değerleriyle düzeltme ve güncelleme sistemi
- Şarj: 0x1160031B ham değeri doğrudan yüzde (araç göstergesiyle doğrulandı: 32.0 = %32); yedek CarChargeManager.getChargeActualSoc().
- Menzil: CarInfoManager.getEvRangeMeter(); ham değer SKYA_DIAG'a yazılır, 1000 ve üstü metre, altı km sayılır.
- Toplam km (0x11600204) ana ekranda; hız (0x11600207, m/s → km/sa) varsa GPS yerine aracın hızı.
- CarPropertyManager.registerCallback ile salt okunur abonelik (SOC, km, hız, vites, şarj gücü); reddedilirse nedeni SKYA_DIAG'da.
- Veri yoksa "Veri alınamadı".
- Güncelleme: GitHub Releases API, versionCode karşılaştırması, SHA-256 ve imza doğrulaması, SSL/HTTP/ağ/kurulum hataları ayrı mesajla. Araç ekranında güncelleme kartı (yenilikler, indirme yüzdesi). Android 9 derlemesi -a9 APK'sını indirir.

## 0.9.18 (build 27) – doğrulanmış Android 9 araç API'si
- Araç bağlantısı onServiceConnected gelmeden yönetici istemiyor; servis adları android.car.Car *_SERVICE sabitlerinden alınıyor.
- Şarj: 1) CarChargeManager.getChargeActualSoc() 2) CarPropertyManager 0x1160031B (alan 0) 3) enerji/kapasite (yalnızca %1–99 mantıklıysa).
- Menzil: CarInfoManager.getEvRangeMeter() (metre → km). 0x11600308 artık kullanılmıyor.
- Özellikler getProperty(Class,int,int) / getProperty(int,int) ile okunuyor; status AVAILABLE değilse "veri yok".
- Teşhis: Car servis sabitleri, getChargePortConnected(0), status, SKYA_DIAG günlüğü (logcat -s SKYA_DIAG). 0x1161044B (yan park sensörü, HAL FLOAT_VEC hatası) okunmuyor.
- Araç tarihi 2025 öncesiyse ana ekranda kırmızı uyarı: sertifikalar doğrulanamaz.
- Radyo: sertifika hatasında yeniden denemeyi bırakır; diğer hatalarda 2-4-8-16-30 sn, en çok 8 deneme.
- Android 9 (targetSdk 28) alternatif derleme: SkyView-0.9.18-a9.apk (aynı paket ve imza).

## 0.9.17 (build 26) – araç veri bağlantısı teşhis sürümü
- **Şarj %100 / menzil 0 km hatası:** Standart batarya alanları bu araçta kalan = kapasite döndürüyor (sahte %100). Artık önce üreticinin gerçek yüzde alanı (0x1160031b) okunuyor; standart alan yalnızca %1–99 arası mantıklı sonuç verirse kullanılıyor. 0 km menzil "veri yok" sayılıyor; menzil yoksa şarjdan tahmin ediliyor (≈).
- **Rota alınamadı / güncelleme denetlenemedi (sertifika hatası):** Android 9'un kök sertifika listesi eski. Uygulamaya Android 14 kök listesi ve Let's Encrypt kökleri (ISRG X1/X2, Root YE/YR) eklendi. TLS 1.3 için kullanılan Conscrypt artık güven kararını Android'in ağ ayarına bırakıyor.
- **Canlı teşhis ekranı** (Araç ekranı → Canlı teşhis): sürüm/build, android.car.Car, CarService bağlantısı, CarPropertyManager / CarSensorManager / CarChargeManager / CarInfoManager, izinler ve koruma düzeyleri, desteklenen özellikler, ham değer, tür, birim, zaman damgası, hata sınıfı ve gerçek nedeni. 3 sn'de bir yenilenir. `teshis.txt` ve `teshis.json` dosyalarına yazılır; "Telefona aktar" ile TXT, adresin sonuna `/json` eklenerek JSON alınır.
- **Araç komutları kapalı:** Bagaj, koltuk, klima, rejen ve priz komutları bu sürümde gönderilmez (yalnızca okuma).
- CAR_SPEED / CAR_ENERGY izni artık araç "automotive" bildirmese de isteniyor.
- Ana ekranda sürüm (V0.9.17) ve veri kaynağı (araç kütüphanesi / ADB yedek) görünüyor.

## 0.9.46 (build 56) – vites kopması, sürüşte Yandex, Opera, hız
- Vites: gecikmeli tek bir ADB yanıtı "onay bekleniyor" sayılıp 5 dakika beklenmiyor. Araç verisi tek açık bağlantıdan akar.
- Sürüş ekranında kurulu Yandex uygulaması harita alanında kendiliğinden açılır (Ayarlar → Navigasyon'dan kapatılır). SkyView'da seçilen hedef içerideki Yandex'e gönderilir.
- SkyView'un Yandex haritasında rota bütün olarak gösterilir.
- Sürüş paneli %85 boyutunda ve kaydırmasız.
- Opera (Android 9'da kurulabilen 90.7) uygulama içinden Opera'nın sunucusundan kurulur; oturum açıldıysa YT Music doğrudan onunla açılır.
- "Hızlandır": arka planda boşta bekleyen kullanıcı uygulamaları kapatılır.
- Gerçek araçta denenmedi.

## 0.9.47 (build 57) – şarj gücü ve akıcılık
- Park hâlinde güç, üreticinin batarya gerilimi ve akımından hesaplanır (aracın standart alanı hep 0 döndürüyor). Ham değerler altında yazılır; araçta doğrulanmadı.
- İçerideki Yandex ve müzik %75 çözünürlükte çizilir (Ayarlar → Genel'den kapatılır).
- Araç verisi 1,5 saniye yerine 3 saniyede bir okunur.

## 0.9.48 (build 58) – ADB kalıcı
- Ayarlar → Genel → ADB: "ADB'yi kalıcı yap" düğmesi (onaylı, geri alınabilir). `persist.adb.tcp.port` değerini yazar; araçta doğrulanmadı.
