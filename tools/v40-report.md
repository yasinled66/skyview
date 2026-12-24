# SkyView V40 araç uygulaması

[Kaynak](https://github.com/yasinled66/skyview/commit/de4f2096a6ece54a6703d8449f0267441027b961) · [GitHub Actions derleme ve test kaydı](https://github.com/yasinled66/skyview/actions/runs/51517736062)

| Denetim | Sonuç |
| --- | --- |
| Dosya | SkyView-0.9.40-a9.apk |
| Paket | com.arabaos.launcher |
| Sürüm | 0.9.40-a9 (50) |
| minSdk / targetSdk | 28 / 28 |
| İşlemci | arm64-v8a ve armeabi-v7a |
| İmza | APK Signature Scheme v2, tek imzacı, V39 ile aynı sertifika |
| Sertifika SHA-256 | bb1e975d71d15e790f62e696f2e4ca74b4cc79b4bcd3dd6e931133551efba355 |
| APK SHA-256 | f8b6da2d9bc8c5c5906b511c22097451496c3d7618f65698b4b5cf12bead740e |
| zipalign | 4 bayt hizalama kontrolü geçti |
| Birim testleri | 15 bölünmüş ekran, 10 ayar, 8 telemetri. 33 geçti. |
| Android 9 otomasyon testleri | Müzik açılış mantığı ve anahtar aktarımı dahil 6 test geçti. |

## Emülatör

Aynı kaynağın x86_64 desteği eklenmiş imzalı sürümü Android 9 emülatöründe V36 üzerine kuruldu. MainActivity 2180 ms içinde açıldı ve test sonunda ön plandaydı. Uygulamaya ait çökme kaydı görülmedi. GPS testi için sanal konum kullanıldı. Android 9 pencere kaydı iki sistem uygulamasıyla alındı.

## Kapsam sınırı

Dağıtılan ARM APK'sının paket bilgileri, imzası ve dosya özeti doğrulandı. V39 üzerine doğrudan kurulum, fiziksel Skywell, gerçek Yandex ve YouTube Music oturumları, trafik ve ses geçişi araçta denenmedi. Yandex ve YouTube Music ayrıca kurulmalıdır. Güncelleme elle yapılır.
