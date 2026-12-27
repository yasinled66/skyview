# SkyView — Skywell ET5 için araç ekranı launcher'ı

Kaynak sürümü: **0.9.53** (sürüm kodu 63). Değişiklikler: [CHANGELOG.md](CHANGELOG.md), derleme ve imza: [DERLEME.md](DERLEME.md).
Yeni özelliklerin çoğu yalnızca Android 9 emülatöründe denendi; gerçek araçta denenmeyenler CHANGELOG'da yazar.

Sıfırdan yazılmış, size ait bir Android launcher. Başka bir uygulamanın (SkyOS, VeltrixOS vb.)
kodu, görseli, 3D modeli veya metni kullanılmadı.

## Ekran düzeni
- **Üst çubuk:** tarih, saat ve hava durumu; Sürüş, Navigasyon ve Multimedya modları; Telefon, Android Auto, Mirror,
  yüzen çubuk, Bluetooth, Wi-Fi, GPS ve Gündüz/Gece simgeleri; bağlantı durumu.
  - **Android Auto** ve **Mirror** düğmeleri, ilk basışta hangi uygulamayı açacaklarını sorar (ör. Headunit
    Reloaded, AutoKit, Carlinkit). Değiştirmek için düğmeye uzun basın.
- **Sol panel:** hız, vites, araç görseli (kendi fotoğrafınızı da seçebilirsiniz), batarya, menzil ve yolculuk bilgisi.
  Hız ve yolculuk GPS'ten hesaplanır. Araç verisi okunamıyorsa "—" görünür; doğrulanmamış değer etiketlenir.
- **Orta:** harita. Multimedya modunda harita solda kalır, medya paneli sağda açılır. Uygulamalar ve Araç ekranları da
  bu alanda açılır; Radyo ve Ayarlar sol tarafta açılır.
- **Sağ menü:** Harita, Radyo, Medya, YT Music, Yandex, serbest düğme (Ekle), Araç, Uygulama, Ayarlar, Sesli komut.
- **Kısayollar:** Bagaj, Klima, Koltuk Isıtma, Koltuk Soğutma, Koltuk Ayarı, Sirkülasyon, Rejen, 220 V.
- **Alt klima şeridi:** aç/kapat, sıcaklık, fan, ön ve arka buğu çözücü. Düğmeler araca komut göndermeyi ya da aracın
  kendi ekranını açmayı dener; sonucu aracın göstergesinden kontrol edin.
- **İnternet radyosu:** Favoriler, Popüler, Haber, Pop ve isimle arama. İstasyonlar radio-browser.info'dan
  gelir; bazı istasyonlar çalışmayabilir. Başka ekrana geçince de çalmaya devam eder.

## Diğer özellikler
- **Medya:** YouTube ve YT Music için arama ve listeler (YouTube'un herkese açık arama sayfasından okunur); ayrıca Spotify veya hangi uygulama çalıyorsa onu gösterir ve önceki/oynat/sonraki ile kontrol eder
- **Uygulamalar:** yüklü tüm uygulamalar, arama kutusuyla
- **Araç:** araç verileri, klima, modlar (Uyku, Parti, Kamp) ve aracın sistemini tarayan teşhis ekranı
- Dar ekranda sol panel gizlenir, hız haritanın üstünde görünür
- **Hız göstergesi:** sol panelde (dar ekranda haritanın üstünde). Anlık hızı GPS'ten okur, yolun hız sınırını
  OpenStreetMap'ten alır (en fazla 15 saniyede ve 150 metrede bir sorar). Sınır 5 km/sa'ten fazla aşılınca
  kırmızıya döner ve bir kez bip çalar.
  OSM verisi gönüllülerce girilir: bazı yollarda sınır yoktur (tabela "?" gösterir) ya da güncel olmayabilir.
  Asıl kaynak her zaman yoldaki tabeladır.
- **Sesli komut:** sağdaki mikrofon düğmesi. İlk basışta Türkçe ses modeli (~37 MB) bir kez
  indirilir, sonra internetsiz çalışır. Komutlar:
  - "sonraki" / "önceki" / "müziği durdur" / "devam et"
  - "YouTube Music aç" / "Spotify aç"
  - "haritayı aç" / "ana sayfa" / "uygulamalar" / "araç"
  - "saat kaç" / "hızım kaç" / "şarjım kaç" / "menzil ne"
  - "eve git" / "işe git" / "Kadıköy'e git"
  - "klimayı aç" / "klimayı kapat" / "sıcaklığı artır" / "fanı azalt"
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
1. **Sol panel → "Müzik göstergesi için izin ver":** listede SkyView'ı açın. Müzik kontrolü bunun için gerekli.
2. **Harita:** konum iznini verin.
3. Ana ekran olarak seçmek için Ev tuşuna basın, SkyView'ı seçip **Her zaman** deyin.

## YouTube Music notu
YouTube Music'in herkese açık bir çalma API'si yok. SkyView listeleri YouTube'un herkese açık arama sayfasından okur,
çalmayı web oynatıcısıyla ya da kurulu uygulamayla yapar ve Android'in standart medya sistemi üzerinden kontrol eder.
Test emülatöründe YouTube "oturum açın" diyerek çalmayı engelledi; listeden çalma araçta doğrulanmadı.
Araçta Google Play yoksa YouTube Music çalışmayabilir (Google hesabı/servisleri gerekir).

## Araç kontrolü (bagaj, klima vb.)
- Bagaj komutu ve koltuk ayarı ekranı yalnızca hız 0 ve vites **P** iken çalışacak şekilde yazıldı.
- Klima, koltuk ısıtma/soğutma, rejen ve 220 V için bu koşul yoktur.
- Kapı kilidi ve cam komutu yoktur.
- Komutun araçta gerçekten uygulandığı uygulamadan doğrulanamaz; aracın göstergesine bakın.
- Araç verisi ve uygulamaları içeride açma için araçta onaylanmış ADB bağlantısı gerekebilir.

## Bilgisayarda deneme (emülatör)

Araca gitmeden önce uygulama bilgisayardaki Android emülatöründe denenebilir.

1. Test APK'sını derleyin: `gradle assembleDebug -Pemulator`. Bu sürüm bilgisayar işlemcisinin kodunu da içerir. Bilgisayardaki Avast HTTPS taraması yüzünden emülatörün Avast'ın sertifikasına güvenmesi gerekir; bu ayar yalnızca test sürümüne girer, araç APK'sına girmez.
2. Emülatör: `skyview_test` (1920×1080, yatay). Başlatma: `emulator -avd skyview_test`.
3. Sahte GPS ile sürüş denemesi için konum `adb shell cmd location providers set-test-provider-location gps --location ENLEM,BOYLAM` komutuyla verilir.
4. Ekran görüntüleri yerelde `ekran-goruntuleri/` klasöründe durur; git'e girmez.

Araca kurulacak APK: `SkyView-0.9.53-a9.apk` (`-Ptarget28` ile, `-Pemulator` olmadan derlenir).
