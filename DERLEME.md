# SkyView – derleme ve imzalama

| Bileşen | Sürüm |
|---|---|
| JDK | Temurin 17 (bu bilgisayarda 17.0.21.1+2) |
| Android SDK | compileSdk 35, targetSdk 35 (Android 9 sürümü için 28), minSdk 28 |
| Build Tools | AGP varsayılanı 34.0.0 (bilgisayarda 34/35/36 kurulu) |
| Gradle | 8.11.1 |
| Android Gradle Plugin | 8.7.3 |
| Kotlin | 2.1.0 (Compose derleyici eklentisi 2.1.0, Compose BOM 2024.12.01) |
| NDK | Gerekmiyor. Projede C/C++ kodu yok; hazır kütüphaneler için yalnızca arm64-v8a ve armeabi-v7a alınıyor |
| Paket adı | com.arabaos.launcher |

## İmza
- Anahtar dosyası: `signing/skyview.keystore`. Yalnızca bu bilgisayarda durur, git'e girmez (`.gitignore`: `signing/`).
- Bu bilgisayardaki şifreler: `signing/keystore.properties`. Bu dosya da git'e girmez. Artık `app/build.gradle.kts` içinde şifre yok.
- İmza sertifikası SHA-256 parmak izi: `bb1e975d71d15e790f62e696f2e4ca74b4cc79b4bcd3dd6e931133551efba355`
- GitHub Secrets (yasinled66/skyview) içinde şunlar var: `SKYVIEW_KEYSTORE_BASE64`, `SKYVIEW_STORE_PASSWORD`, `SKYVIEW_KEY_ALIAS`, `SKYVIEW_KEY_PASSWORD`.
- Anahtar dosyasının yedeğini USB belleğe alın. Kaybolursa araçtaki uygulama güncellenemez.

## Komutlar
- Normal APK: `gradle assembleRelease`
- Android 9 APK: `gradle assembleRelease -Ptarget28`. Sürüm adının sonuna `-a9` eklenir.
- Emülatör için x86_64 eklemek: `-Pemulator`
- Çıktı: `app/build/outputs/apk/release/app-release.apk`
- Yayın: aşağıdaki GitHub işiyle yapılır. `yayinla.sh` bilgisayardan yayın için eski yoldur; testleri ve denetimleri çalıştırmaz.

## GitHub'da deneme ve yayın
Her sürüm için ayrı yayın dalı açılmaz, iş dosyası değiştirilmez.

**Pull request açılınca** birim testleri kendiliğinden çalışır (`.github/workflows/test.yml`). İmza anahtarı kullanmaz.

**Yeni sürüm çıkarmak için:**
1. `app/build.gradle.kts` içinde sürüm adını ve kodunu artırın.
2. `CHANGELOG.md` en üstüne `# 0.9.54` başlığıyla sürüm notunu yazın. Araçta görünen not budur. En çok 750 karakter: uzun not eski sürümlerde güncelleme düğmesini ekrandan iter.
3. Actions > "SkyView APK" > "Run workflow": kaynağın dalını seçin, sürüm numarasını yazın.
   - "yayınla" kutusu boşsa: derler, bütün testleri çalıştırır, dosyaları hazırlar. Yayınlamaz.
   - "yayınla" kutusu işaretliyse: testler geçince aynı APK'yı önce taslağa koyar, sonra yayınlar.

**Önce araçta denemek için:** Kutuyu boş bırakıp çalıştırın, APK'yı çalışma sayfasının "Artifacts" bölümünden (`SkyView-<sürüm>-apk`) alın. Beğenirseniz işi yeniden başlatın, kutuyu işaretleyin ve ilk çalışmanın numarasını yazın (adresteki `/actions/runs/` sonrasındaki sayı). Yeniden derlemez, denediğiniz APK'yı yayınlar. APK 14 gün saklanır.

İş şu durumlarda durur ve yayınlamaz:
- Yazılan sürüm kaynaktakiyle aynı değilse ya da sürüm notu yoksa.
- Sürüm zaten yayınlanmışsa ya da sürüm kodu yayındakinden büyük değilse.
- Bir test geçmezse.
- Paket adı, imza parmak izi ya da APK özeti (SHA-256) farklıysa.
- İmza bilgileri (Secrets) eksikse.
