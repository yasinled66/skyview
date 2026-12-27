# SkyView: Skywell ET5 için araç ekranı

SkyView, Skywell ET5'in araç ekranı için yazılmış bir Android ana ekran uygulamasıdır (launcher).
Bu belge **0.9.53** (sürüm kodu 63) içindir. Sürüm sürüm değişiklikler [CHANGELOG.md](CHANGELOG.md),
test sonuçları [TEST_REPORT.md](TEST_REPORT.md) dosyasındadır.

> **Gerçek araçta denenmedi.** 0.9.53, Android 9 emülatöründe denendi. Aşağıda "araçta denenmedi" yazan
> özelliklerin araçta çalışacağı doğrulanmış değildir. Uygulamayı araç park hâlindeyken kurup deneyin.

## Ekran

- **Üst çubuk:** saat ve tarih, hava durumu, ekran modu seçimi, telefon, Android Auto, Mirror, yüzen çubuk,
  Bluetooth, Wi-Fi, GPS, gece/gündüz. Android Auto ve Mirror düğmelerinin açacağı uygulamayı siz seçersiniz.
- **Sağdaki menü:** Harita, Radyo, Medya, YT Music, Yandex, serbest düğme (Ekle), Araç, Uygulama, Ayarlar, Sesli komut.
- **Alt şerit:** klima aç/kapat, sıcaklık, fan, cam ısıtma. Okunamayan değer "—" görünür.

Üç ekran modu vardır:

| Mod | Ne gösterir |
|---|---|
| Sürüş | Solda araç paneli (hız, vites, batarya, menzil), yanında harita, altta medya paneli |
| Navigasyon | Geniş harita, dar araç sütunu, tam ekran düğmesi, yüzen medya paneli |
| Multimedya | Harita solda kalır, medya paneli sağda açılır |

Dört tema (Premium, Sport, Comfort, Light), otomatik gece/gündüz ve ekran boyutu ayarı (%50–%130) bulunur.

## Özellikler

### Harita ve rota
- SkyView haritası (MapLibre, OpenStreetMap verisi). Anahtar gerektirmez, trafik göstermez.
- Yandex haritası ve canlı trafik. Kendi Yandex MapKit anahtarınızı Ayarlar'dan girmeniz gerekir. Anahtar kodda
  yoktur; cihazda Android Keystore ile şifrelenerek saklanır.
- Kurulu Yandex uygulamasını harita alanının içinde açma. Yalnızca Android 9'da, onaylı ADB bağlantısı varken ve
  araç yazılımı izin verirse çalışır. Araçta denenmedi.
- Hız sınırı OpenStreetMap'ten alınır. Bazı yollarda yoktur ("?" görünür) ya da güncel olmayabilir. Asıl kaynak
  yoldaki tabeladır.

### Müzik ve radyo
- YouTube ve YT Music için SkyView'un kendi listeleri: arama, hazır başlıklar, "Kaydettiklerim", "Son dinlenenler".
  Son ikisi yalnızca cihazda durur; Google hesabınızdaki listeler değildir.
- Listeler YouTube'un herkese açık arama sayfasından okunur. YouTube sayfayı değiştirirse liste gelmeyebilir.
- **Bilinen risk:** test emülatöründe YouTube oturum isteyerek çalmayı engelledi. Listeden şarkı çalmak doğrulanmadı.
- Çalan müziğin denetimi (bildirim erişimi izni gerekir), internet radyosu, Bluetooth ve USB kaynakları.
- "Burada devam et": telefondan çalan şarkıyı YouTube Music'te arar. Kaldığı yerden sürmesi garanti değildir. Araçta denenmedi.

### Araç verisi ve komutları
- Batarya, menzil, vites, hız ve kilometre araç kütüphanesinden (`android.car`) ya da ADB ile okunur. Değerler,
  siz aracın göstergesiyle karşılaştırıp onaylayana kadar "doğrulanmadı" sayılır.
- Bagaj komutu ve koltuk ayarı ekranı yalnızca hız 0 ve vites P okunduğunda çalışır.
- Klima, koltuk ısıtma/soğutma, rejen ve 220 V komutları aracın kendi uygulaması ya da ekranı üzerinden gider.
  Bunların araçta çalıştığı doğrulanmadı.
- Cam ve kapı kilidi komutu yoktur. T-Box bağlantısı doğrulanmamıştır; uygulama aracı uzaktan uyandırmaz.

### Modlar (Araç > Klima)
- Uyku (ekran kararır, müzik durur), Parti (renkli ekran, müzik), Kamp (saat, batarya, müzik, klima).
- Araç hareket edince kapanırlar. Araca kendiliğinden komut göndermez, aracı uyanık tutmazlar. Köpek modu yoktur.
- Araçta denenmedi.

### Bağlantılar ve ayarlar
- Ayarlar > Bağlantılar: Wi-Fi, Bluetooth, ses seviyeleri, hotspot ve yolcular için QR, sistem bilgisi.
- Ayarlar > Genel: saat dilimi, elle tarih/saat, alt çubuğu gizleme, belleği temizleme, ADB'yi kalıcı yapma.
  Saat ayarı ve kalıcı ADB için onaylı ADB bağlantısı gerekir. Kalıcı ADB, aynı Wi-Fi ağındaki birinin araca
  bağlanmayı denemesine kapı açar; bu yüzden onay ister ve geri alınabilir.
- SkyView Mobile telefon uygulamasıyla QR ve kodla eşleştirme.
- Bu bölümdekiler araçta denenmedi.

### Sürüş kilidi
Hız 5 km/sa'i aşınca listeler, yazı alanları ve ayarlar kapanır; araç durduktan 3 saniye sonra açılır. Ayarlar'dan
kapatılabilir. Bagaj komutunun ve koltuk ayarının park koşulu bu ayardan etkilenmez.

### Sesli komut
Türkçe ses modeli (~37 MB) ilk kullanımda indirilir, sonra internetsiz çalışır. "Hey SkyView" ile uyandırma isteğe
bağlıdır. Örnekler: "sonraki", "radyo aç", "eve git", "şarjım kaç", "klimayı aç", "saat kaç".

## Kurulum ve güncelleme

- APK: [Son sürüm](https://github.com/yasinled66/skyview/releases/latest) sayfasındaki `SkyView-0.9.53-a9.apk`
  (Android 9). USB bellekten dosya yöneticisiyle kurulabilir; araç bilinmeyen kaynaktan kuruluma izin vermelidir.
- Uygulama yeni sürümü kendisi denetler. İndirilen dosyanın SHA-256 özetini ve imzasını doğrular, kurulumu Android'in
  kendi ekranında siz onaylarsınız.
- İlk açılışta konum iznini, müzik denetimi için bildirim erişimini verin. Ana ekran yapmak için Ev tuşuna basıp
  SkyView'ı seçin ve **Her zaman** deyin.

## Derleme

JDK 17, Android SDK 35 ve Gradle 8.11.1 gerekir. İmza ve ayrıntılar [DERLEME.md](DERLEME.md) dosyasındadır.

```
./gradlew testDebugUnitTest -Ptarget28     # birim testleri
./gradlew assembleRelease -Ptarget28       # Android 9 APK'sı
./gradlew assembleDebug -Pemulator         # x86_64 emülatör için
```

GitHub'da **Actions > SkyView APK > Run workflow** ile de derlenir. Bu iş testleri çalıştırır ve APK üretir; yalnızca "yayinla" kutusu işaretliyse sürüm yayınlar. Ayrıntı: `DERLEME.md`.

## Kaynaklar

- Başka bir launcher'ın (SkyOS, VeltrixOS vb.) kodu, görseli, 3D modeli veya metni kullanılmadı.
- Araç görselleri yapay zekâ ile üretildi. Açılış filmi ve sesi Skywell'in kendi karşılama filmidir; SkyView'a ait değildir.
- Harita verisi: OpenStreetMap katkıcıları. Radyo listesi: radio-browser.info.
