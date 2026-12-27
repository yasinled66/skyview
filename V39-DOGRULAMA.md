# V39 geliştirme paketi • Doğrulama

Temel kaynak GitHub v0.9.39, commit `50d4d05906ce53e92e4b5ebe0619a36662160bef`. Bu çalışmanın değişiklikleri yalnız yerel ZIP’te bulunur.

| Kontrol | Sonuç |
|---|---|
| Kotlin ve Java | Android 9 hedefli debug sınıfları derlendi |
| Üretilen yapılandırma | com.arabaos.launcher · 0.9.39-a9 · kod 49 · minSdk 28 · targetSdk 28 |
| Yandex seçimi ve iki pencere kontrolü | 12 test geçti |
| Mevcut ayarlar | 10 test geçti |
| Mevcut telemetri | 8 test geçti |
| Toplam | 30 geçti, 0 hata, 0 atlandı |
| Bağlantı, PhoneLink, güncelleme kodu, izinler ve imza tanımı | V39 ile aynı |
| Kaynak yaması | 11 dosya. Gradle başlatıcısı ve belgeler yamaya dahil değil |

Kullanılan Gradle görevi `testDebugUnitTest -Ptarget28`. İlk test turunda örnek pencere dizgilerinde değişkenler yanlış kaçırılmıştı. Test örnekleri düzeltildikten sonra tüm testler yeniden çalıştırıldı. Son turun XML sonuçları git geçmişindedir (`v0.9.53` etiketi, `testler/`). Gradle 8.11.1 başlatıcı dosyaları eklendi. Dağıtımın SHA-256 doğrulaması ayarlandı.

Pencere testleri örnek Android kayıtları üzerinde çalışır. Bu sürümün yeni kodu gerçek Skywell tabletinde ve Android emülatöründe kurulu Yandex ile YouTube Music birlikte açılarak denenmedi. Soğuk açılış süresi, sesli yönlendirme ile müzik sesinin dengesi, oturum açma, fiziksel araç eşleştirmesi ve canlı trafik doğrulanmadı. Bazı mevcut harita API’leri için derleyici kullanımdan kaldırma uyarıları verdi.

Bu teslim kaynak çalışmasıdır. Yeni APK imzalanmadı. GitHub yayını, etiket veya OTA değişikliği yapılmadı.
