# SkyView — Skywell ET5 için araç ekranı launcher'ı (v0.3)

Sıfırdan yazılmış, size ait bir Android launcher. Başka bir uygulamanın (SkyOS, VeltrixOS vb.)
kodu, görseli, 3D modeli veya metni kullanılmadı.

## Ekran düzeni (v0.3)
- **Üst çubuk:** ana ekran, uygulamalar, saat ve tarih, hızlı düğmeler. Düğmeler: Bagaj Aç/Kapat, Radyo,
  Android Auto, Mirror, Telefon, Müzik, Bluetooth, Wi-Fi, GPS, Gündüz/Gece, Ayarlar, 220 V.
  - **Android Auto** ve **Mirror** düğmeleri, ilk basışta hangi uygulamayı açacaklarını sorar (ör. Headunit
    Reloaded, AutoKit, Carlinkit). Değiştirmek için düğmeye uzun basın.
- **Sol panel:** hava durumu ve bulunulan yer, büyük hız, yol sınırı tabelası, araç fotoğrafı (kendi
  fotoğrafınızı seçmek için dokunun), Trip A (güncel), Trip B (biriken), aktif ve park süresi.
  Bunlar GPS'ten hesaplanır.
  Şarj, tüketim ve menzil araç verisi gerektirdiği için "—" görünür.
- **Orta:** harita (gündüz ve gece görünümü, varış noktası arama). Radyo, Müzik, Uygulamalar ve Araç ekranları da
  bu alanda açılır.
- **Sağ düğmeler:** Araç, Uygulamalar, Müzik, Ayarlar, Sesli komut.
- **Alt çubuk:** Klima, Fan, Cam, Sürücü ve Yolcu koltuğu, Rejen. Araç bağlantısı olmadığı için düğmeler
  "bağlı değil" yazar. Basınca komutun gönderilmediğini söyler; sahte değer göstermez.
- **İnternet radyosu:** Favoriler, Popüler, Haber, Pop ve isimle arama. İstasyonlar radio-browser.info'dan
  gelir; bazı istasyonlar çalışmayabilir. Başka ekrana geçince de çalmaya devam eder.

## Diğer özellikler
- **Müzik:** YouTube Music, Spotify veya hangi uygulama çalıyorsa onu gösterir ve önceki/oynat/sonraki ile kontrol eder
- **Uygulamalar:** yüklü tüm uygulamalar, arama kutusuyla
- **Araç:** aracın sistemini tarayan teşhis ekranı (komut göndermez)
- Dar ekranda sol panel gizlenir, hız haritanın üstünde görünür
- **Hız göstergesi:** sol panelde (dar ekranda haritanın üstünde). Anlık hızı GPS'ten okur, yolun hız sınırını
  OpenStreetMap'ten alır (en fazla 15 saniyede ve 150 metrede bir sorar). Sınır 5 km/sa'ten fazla aşılınca
  kırmızıya döner ve bir kez bip çalar.
  OSM verisi gönüllülerce girilir: bazı yollarda sınır yoktur (tabela "?" gösterir) ya da güncel olmayabilir.
  Asıl kaynak her zaman yoldaki tabeladır.
- **Sesli komut:** sağdaki mikrofon düğmesi. "radyo" komutu da eklendi. İlk basışta Türkçe ses modeli (~37 MB) bir kez
  indirilir, sonra internetsiz çalışır. Komutlar:
  - "sonraki" / "önceki" / "müziği durdur" / "devam et"
  - "YouTube Music aç" / "Spotify aç"
  - "haritayı aç" / "ana sayfa" / "uygulamalar" / "araç"
  - "saat kaç" / "hızım kaç"
  Cevaplar ekranda yazılır, araçta Türkçe ses paketi varsa sesli de okunur.

## Derleme (bilgisayarda)
1. Android Studio'yu açın. İlk açılışta "SDK kur" sihirbazı çıkarsa varsayılanlarla bitirin.
2. **File → Open** ile bu `arabaos` klasörünü seçin.
3. Alttaki Gradle senkronizasyonu bitene kadar bekleyin (ilk sefer 5–15 dk sürebilir, internet gerekir).
   "Gradle wrapper" ile ilgili bir soru gelirse **OK / Use Gradle wrapper** deyin.
4. **Build → Build App Bundle(s) / APK(s) → Build APK(s)**.
5. APK şurada oluşur: `app/build/outputs/apk/debug/app-debug.apk`

Hata çıkarsa alttaki **Build** penceresindeki kırmızı satırı kopyalayıp bana gönderin.

**Komut satırından derleme (bu bilgisayarda kurulu):** Java 17, Gradle ve SDK
`%LOCALAPPDATA%\Android\` altında duruyor. Avast HTTPS trafiğini kendi sertifikasıyla incelediği için
Java'ya Windows sertifika deposunu kullanması söylenir:
```
set JAVA_HOME=%LOCALAPPDATA%\Android\tools\jdk-17.0.21.1+2
set JAVA_TOOL_OPTIONS=-Djavax.net.ssl.trustStoreType=Windows-ROOT
%LOCALAPPDATA%\Android\tools\gradle-8.11.1\bin\gradle.bat --no-daemon assembleDebug
```

## Arabaya yükleme
- Aracın sistemi bilinmeyen kaynaktan APK kurmaya izin veriyorsa: APK'yı USB belleğe atıp dosya yöneticisinden açın.
- İzin vermiyorsa geliştirici modu + ADB gerekir. Bu, aracın yazılımına göre değişir, birlikte bakarız.

## İlk açılışta
1. **Müzik ekranı → İzin ver:** listede SkyView'ı açın. Müzik kontrolü bunun için gerekli.
2. **Harita:** konum iznini verin.
3. Ana ekran olarak seçmek için Ev tuşuna basın, SkyView'ı seçip **Her zaman** deyin.

## YouTube Music notu
YouTube Music'in herkese açık bir çalma API'si yok. Bu yüzden SkyView, YouTube Music'i açar ve
Android'in standart medya sistemi üzerinden kontrol eder. Bu yöntem resmi ve sorunsuzdur.
Araçta Google Play yoksa YouTube Music çalışmayabilir (Google hesabı/servisleri gerekir).

## Araç kontrolü (bagaj, klima vb.) yol haritası
1. **Araç → Araç sistemini tara**, sonucu kopyalayıp gönderin.
2. Araç **Android Automotive** ise standart `android.car` API'si denenir. Ancak klima veya kapı gibi
   kontroller genelde sadece üreticinin imzaladığı uygulamalara açıktır.
3. Kapalıysa yasal yollar şunlardır:
   - Üreticinin resmi telefon uygulaması veya bulut servisi (bazı markalar bagaj ve klimayı uzaktan açtırır)
   - Üreticinin geliştirici veya partner programı
   - OBD-II/CAN adaptörü ile kendi aracınızda okuma (yazma güvenlik riski taşır)
4. Güvenlik kuralı: araç komutları sadece **P (park)** konumunda çalışacak şekilde yazılacak.

## Bilgisayarda deneme (emülatör)

Araca gitmeden önce uygulama bilgisayardaki Android emülatöründe denenebilir.

1. Test APK'sını derleyin: `gradle assembleDebug -Pemulator`. Bu sürüm bilgisayar işlemcisinin kodunu da içerir. Bilgisayardaki Avast HTTPS taraması yüzünden emülatörün Avast'ın sertifikasına güvenmesi gerekir; bu ayar yalnızca test sürümüne girer, araç APK'sına girmez.
2. Emülatör: `skyview_test` (1920×1080, yatay). Başlatma: `emulator -avd skyview_test`.
3. Sahte GPS ile sürüş denemesi için konum `adb shell cmd location providers set-test-provider-location gps --location ENLEM,BOYLAM` komutuyla verilir.
4. Ekran görüntüleri `ekran-goruntuleri/` klasöründe.

Araca kurulacak APK: `SkyView-0.3.0.apk` (`-Pemulator` olmadan derlenir).
