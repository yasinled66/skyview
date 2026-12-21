# SkyView 0.9.29 araç ekranı

Bu çalışma telefon uygulamasını değiştirmez. Araç için arayüz ve bağlantı teşhisi güncellendi. Fiziksel kontrol komutu eklenmedi.

## Özellik karşılaştırması

Kullanıcının sağladığı SkyOS 3.1.85 (395) paketinin izinleri, kitaplık ve kaynak adları incelendi. APK çalıştırılmadı. Bu bilgiler, uygulamanın tüm işlevlerini veya gerçek araçta hangi verileri okuyabildiğini göstermez. Kod, model, JS dosyası veya görsel aktarılmadı.

| Alan | SkyOS'ta görülen işaret | SkyView'daki durum |
| --- | --- | --- |
| Harita | MapLibre, konum izinleri | MapLibre ve isteğe bağlı Yandex. Harita, sürüş panelinin sağında. |
| Araç verisi | CAR_POWERTRAIN izni | VehicleRepo ile araç verileri. Bir iznin bulunması her sensörün okunabileceği anlamına gelmez. |
| Ses ve medya | Media3, Spotify bileşenleri | Radyo, oynatıcı ve medya bildirimleri. Spotify hesabı ve oynatma cihazda denenmeli. |
| Telefon | Arama, rehber ve Bluetooth izinleri | Araç telefon uygulamasına kısayol ve çağrı ekranı mevcut. Rehber eşitlemesi doğrulanmadı. |
| Sesli giriş | Mikrofon izni | Vosk ve sesli komut ekranı mevcut. Mikrofon ve model ayrıca kontrol edilmeli. |
| Kamera, yazı tanıma | Kamera izni ve ML Kit OCR | Bu sürümde eklenmedi. Hangi görüntünün işlendiği paket bilgisinden belirlenemiyor. |
| Cihazda yapay zekâ | TensorFlow Lite ve model dosyası | Model alınmadı. İşlevi doğrulanmadı. |
| Ekran üstü araçlar | Üstte gösterim izni | SkyView yüzen çubuğu ve navigasyon katmanı mevcut. |
| Ağ | Wi-Fi ve ağ izinleri | Tabletin etkin ağı ve internet doğrulaması ayrı gösterilir. |
| T-Box, uyandırma | Yetkili servis bağlantısı doğrulanamadı | Durum bilinmiyor. Araç uyandırılmaz. |

## Park halinde ET5 kontrolü

1. Gündüz ve gece görünümünde hız, menzil, vites ve klima şeridinin okunabildiğini kontrol edin.
2. Telefon bölümündeki bağlantı teşhisini Wi-Fi açıkken ve kapalıyken yenileyin. Canlı teşhis raporundaki ağ bilgilerini karşılaştırın.
3. Gerçek araçta batarya, menzil ve kilometreyi göstergeyle karşılaştırın. Raporda Toy Vehicle görülürse değerleri ET5 ölçümü saymayın.
4. İnternet bağlantısından T-Box erişimi veya uyku durumu çıkarılamaz. Şarj gücü, gerilim ve akım birbirinin yerine kullanılamaz.

## Yayın öncesi inceleme (21 Aralık 2026)

Codex'in yaptığı 0.9.29 değişiklikleri 0.9.28 ile karşılaştırılarak okundu. Yeni izin, yeni araç komutu, anahtar ya da SkyOS'tan kopyalanmış dosya yok. İmza ve paket adı aynı.

Düzeltilen iki sorun:

1. ADB okuması, menzil ya da vites okunamadığında sürüşte de çalışıyordu. ADB onayı beklenirken araç verisi okuması 20 saniyeye kadar duruyordu. Artık ayrı işte çalışıyor. Araç kütüphanesi çalışıyorsa onaysız ADB 5 dakikada bir, kapalı ADB 30 saniyede bir deneniyor.
2. Bagaj ve koltuk için 3 saniyeden taze veri isteniyordu, ADB verisi ise 6 saniyede bir geliyor. Düğmeler park halinde rastgele reddedecekti. Sınır 10 saniye oldu; hız 0, vites P ve GPS hızı 3 km/sa altı koşulları duruyor.

Araçta bilinmesi gerekenler:

- Vites "?" görünüyorsa bagaj ve koltuk ayarı çalışmaz. Önce Araç > Telemetri > Vites (PRND) eşleştirme yapılmalı.
- ADB açık ama onaysızsa araç ekranında USB hata ayıklama izni penceresi çıkabilir.
