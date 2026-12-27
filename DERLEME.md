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
- Birim testleri: `gradle testDebugUnitTest -Ptarget28`
- Normal APK: `gradle assembleRelease`
- Android 9 APK: `gradle assembleRelease -Ptarget28`. Sürüm adının sonuna `-a9` eklenir.
- Emülatör için x86_64 eklemek: `-Pemulator`
- Çıktı: `app/build/outputs/apk/release/app-release.apk`
- Yayın: `bash yayinla.sh "notlar"`. Araçların güncelleme gördüğü `skyview.json` dosyasını da bu komut yükler.

## GitHub'da derleme
Workflow dosyası: `.github/workflows/build.yml`.

Adımlar:
1. GitHub'da Actions sekmesine girin.
2. "SkyView APK" işini seçin ve "Run workflow"a basın.
3. "Run workflow" ile onaylayın. Listede "ikisi", "normal" ve "android9" görünür, ancak iş şu an hangisi seçilirse seçilsin yalnızca Android 9 APK'sını (`-Ptarget28`) derler.
4. Derleme bitince APK ve SHA256SUMS dosyası çalıştırma sayfasının "Artifacts" bölümünde olur. Orada 14 gün kalır.

Bu iş:
- Birim testlerini ve Android 9 emülatör denemelerini de çalıştırır.
- Sürüm numarasını `tools/verify-rc.sh`, `tools/smoke-rc.sh` ve `build.yml` içinde sabit bekler; yeni sürümde bunlar da güncellenmelidir.
- Paket adı ya da imza parmak izi farklıysa durur.
- Secrets eksikse imzasız APK üretmez.
- Sürüm yayınlamaz.
