# SkyView 0.9.54: test raporu

Sürüm kodu 64, Android 9 (targetSdk 28). Kaynak: `v0.9.54` etiketi, commit `71857fffb4e8c05092b51a59c494a87a426eb206`.

Sonuçlar bu commit için 28 Aralık 2026'da yapılan
[GitHub Actions çalıştırmasından](https://github.com/yasinled66/skyview/actions/runs/52202878577) alınmıştır.

## Geçenler

| Kontrol | Sonuç |
|---|---|
| Birim testleri (`testDebugUnitTest -Ptarget28`; kaynakta 137 test) | Geçti |
| İmzalı Android 9 APK derlemesi, paket adı ve imza sertifikası denetimi | Geçti |
| Emülatör (Android 9): 0.9.36 üzerine güncelleme, açılış, açılış filmi, sahte GPS ile konum, çökme yok | Geçti |
| Emülatör (Android 9): cihaz testleri, 15 test | Geçti |
| Emülatör (Android 9): içeride uygulama açma ve müzik testleri, art arda 4 kez 4 test | Geçti |
| Araç "ikinci ekran" özelliğini vermediğinde nedenin gösterilmesi, 1 test | Geçti |
| Emülatördeki Chrome tam ekrandan SkyView'un içine taşındı, seçilen şarkının sayfası orada açıldı (Google hesabı yok, şarkının sesi doğrulanmadı) | Geçti |
| Firefox ve Opera paketlerinin adres, özet ve yayıncı imzası denetimi | Geçti |

Emülatör araç değildir. Bu testler araç verisini, araç komutlarını ve Skywell yazılımının davranışını doğrulamaz.

## Gerçek araçta denenmeyenler

0.9.54 gerçek araçta hiç denenmedi. Sürüm notlarına göre aşağıdakiler de araçta denenmemiştir:

| Sürüm | Denenmeyen |
|---|---|
| 0.9.54 | Oturumlu tarayıcının YT Music'te içeride açılması (Opera ve Firefox emülatörde de denenmedi), gerçek Yandex'e rota ve "Nereye?", klima sonucunun okunması, aracın klima ekranı, T-Box teşhisi |
| 0.9.53 | Harita yanında medya paneli, YouTube ve YT Music listeleri |
| 0.9.52 | Uyku, Parti ve Kamp modları |
| 0.9.51 | "Burada devam et", büyütülen klima aç/kapat düğmesi |
| 0.9.50 | Saat dilimi ve elle saat, alt çubuğu gizleme, hotspot QR, sürüşte Wi-Fi simgesi |
| 0.9.49 | Bağlantılar sayfası: Wi-Fi, Bluetooth, ses, sistem bilgisi |
| 0.9.48 | ADB'yi kalıcı yapma |
| 0.9.47 | Batarya gerilimi ve akımından hesaplanan park gücü |
| 0.9.46 | Vites kopması düzeltmesi, sürüşte Yandex, Opera kurulumu, "Hızlandır" |
| 0.9.45 | Üreticinin vites verisi, bagaj, koltuk ekranı, YouTube Music oturumu |
| 0.9.38–0.9.44 | Ekran modları ve temalar, saat düzeltme, gerçek uygulamaları içeride açma, doğrudan bagaj ve koltuk komutu |

## Bilinen risk

Test emülatöründe YouTube "oturum açın" diyerek çalmayı engelledi. Listeden seçilen şarkının araçta çalacağı doğrulanmadı.

## Araçtan gelen tek doğrulama

0.9.19 notlarına göre üreticinin batarya yüzdesi (`0x1160031B`) araç göstergesiyle aynı çıktı: 32.0 = %32.
Bu, okunan değerin karşılaştırmasıdır; 0.9.54'ün araçta denendiği anlamına gelmez.

## Eski sürümler

0.9.17–0.9.19 raporları bu dosyanın git geçmişinde, 0.9.39 doğrulaması [V39-DOGRULAMA.md](V39-DOGRULAMA.md) dosyasındadır.
