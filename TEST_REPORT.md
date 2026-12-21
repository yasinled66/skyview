# SkyAyça 0.9.19 – Test raporu

## 0.9.19
| Kontrol | Sonuç |
|---|---|
| İki APK derlemesi (targetSdk 35 ve 28) | Başarılı |
| Emülatör: açılış, Canlı teşhis, çökme yok | Geçti |
| Emülatör: uygulama içinden güncelleme (versionCode 20 → GitHub 0.9.18, code 27): denetim, indirme, imza denetimi, Android kurulum ekranı, kurulum | Geçti |
| Güncelleme sonrası ayarlar/veriler (Trip B, İş 1 favorisi) korundu | Geçti |
| Araçta: %32 / 205 km / 127031 km ile karşılaştırma | Denenmedi |
| Araçta: abonelik (registerCallback) izni | Denenmedi |
| Araçta: 0.9.16 → yeni sürüm uygulama içinden | 0.9.16 kendi sertifika hatası yüzünden yapamaz; bir kez elle kurulum gerekir |

# 0.9.18

0.9.18: iki APK (targetSdk 35 ve 28) derlendi; emülatörde (Android 14, araç değil) açılıyor, Canlı teşhis çalışıyor, çökme yok. Araçta doğrulanmadı: getChargeActualSoc / getEvRangeMeter sonuçları, şarj yüzdesinin araç göstergesiyle uyumu, sertifika düzeltmesi (araç tarihi doğruysa).

## 0.9.17

## Yapılanlar
| Kontrol | Sonuç |
|---|---|
| `assembleRelease` | Başarılı |
| Emülatör (Android 14, araç değil): uygulama açılıyor, çökme yok | Geçti |
| Emülatör: HTTPS bağlantısı (adres araması) Conscrypt + ağ ayarı ile | Geçti (uygulamaya eklenen sertifikalar dikkate alınıyor) |
| Emülatör: Canlı teşhis çalışıyor, `teshis.txt/json` yazılıyor | Geçti (araç olmadığı için tüm satırlar "HAYIR") |
| Emülatör: Bagaj Aç komutu gönderilmiyor | Geçti |

## Denenmedi (gerçek araç gerekiyor)
- Araçta şarj yüzdesinin doğru görünmesi (%30 beklenen).
- Araçta rota ve güncellemenin sertifika hatası vermemesi.
- Canlı teşhisin araçtaki sonuçları (bağlantı, izinler, özellik değerleri).
- Kullanıcının istediği `getChargeActualSoc`, `getSocCrnt`, `getEvRangeMeter` vb. metotların varlığı: teşhis ekranı bunları aracın yöneticilerinde çalışma anında arar ve raporlar.

## Eksik
- `android.car.jar`, `framework.jar`, `car-frameworks-service.jar`, `CarService.apk` bu bilgisayarda bulunamadı; incelenemedi. Metot imzaları bunun yerine araçta çalışma anında okunup rapora yazılıyor.
