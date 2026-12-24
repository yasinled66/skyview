# SkyView V39 • Araç ekranı kaynak paketi

**Temel sürüm** [v0.9.39](https://github.com/yasinled66/skyview/releases/tag/v0.9.39) · [50d4d05](https://github.com/yasinled66/skyview/commit/50d4d05906ce53e92e4b5ebe0619a36662160bef)

Bu ZIP, V39’a uygulanan yerel Yandex ve YouTube Music düzenlemeleriyle Android Studio proje kökünü içerir. Araç paketi `com.arabaos.launcher` ve kaynak sürüm kodu 49 korunmuştur. Kurulum paketi içermez. GitHub’daki hazır V39 APK bu düzenlemeleri içermez. Sonraki dağıtım için daha yüksek sürüm kodu ve aynı imza gerekir.

## Kullanım

1. Android Studio’da `settings.gradle.kts` dosyasının bulunduğu klasörü açın. Derleme araçları JDK 17, Android SDK 35, Build Tools 34.0.0, Gradle 8.11.1, Kotlin 2.1.0 ve AGP 8.7.3.
2. **TELEFON-BAGLANTI-PLANI.md** eşleştirme, telefon düğmeleri, eksik sensörler ve araç başındaki kontrol adımlarını açıklar.
3. **V39-DOGRULAMA.md** bu çalışmanın sınırlarını ve testlerini açıklar. Mevcut README, CHANGELOG, DERLEME ve TEST_REPORT dosyaları temel depodan kalan geçmiş belgelerdir.
4. **degisiklikler/V39.patch** yalnız kaynak ve test değişikliklerini gösterir. Projedeki değişiklikler zaten uygulanmıştır. Yama bir daha uygulanmamalıdır.

## Yandex ve YouTube Music

- Yan yana düğmesi, iki Yandex de kuruluysa seçilmiş rota sağlayıcısını izler. Yandex Navigasyon yoksa kurulu Yandex Haritalar kullanılabilir. Tek bir paket adıyla sınırlı uygulama simgesi çözümlemesi kullanılır.
- Uygulama güncellemesiyle kısayol değiştiğinde eski simge kaydı kontrol edilir. Uygulama bulunamazsa otomatik tarayıcı veya web oynatıcı açılmaz. YouTube Music eksikse mevcut kurulum onayı devreye girer.
- Hızlı yinelenen yan yana istekleri tek işlem olarak ele alınır. Yandex, YouTube Music veya harici rota ayrıca seçildiğinde bekleyen başlatma adımları iptal edilir.
- Yardımcı açıksa ekran yalnız Yandex öne geldiğinde bölünmeye çalışılır. İşlem başarısı için yalnız ekran ayırıcısı yeterli sayılmaz. İki hedef uygulama da doğrulanmalıdır. Pencere bilgisine izin vermeyen tabletlerde sonuç doğrulanamayabilir.
- Mevcut bağlantı protokolü, imza ayarları, uygulama izinleri, OTA ve araç sensörü mantığı değiştirilmedi. Yeni fiziksel araç kumandası eklenmedi.
- Yandex ve YouTube Music uygulamaları ayrı kurulur. Harici uygulamaların ses odağı, rota yönlendirmesi, hesap erişimi ve bölünmüş ekran desteği kendi sürümlerine ve tablet yazılımına bağlıdır.

Kaynak paylaşımı için gizli imza dosyaları, yerel Android ayarları ve derleme klasörleri dışarıda tutulmuştur. Uygulamanın mevcut genel sertifika listesi ve açılış videosu kaynakta korunur. Bu paketle yayınlama komutları çalıştırılmadı.
