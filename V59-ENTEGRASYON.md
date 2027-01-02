# V59 entegrasyon adayı
Taban: v0.9.58. Paket com.arabaos.launcher; minSdk/target28 ve imzalama ayarları değişmedi. VersionCode 69. Yayın yapılmaz.

1. Araç–telefon: alan bazlı güncellik ve doğrulanmış kısmi telemetri; mobil 1.5.1 aday PR #1 ile uyumlu. Mobil eski yayınlarda kısmi veri etiketi bulunmayabilir.
2. Car HAL: 20 saniyelik kesin süre; negatif yaş reddi; vites 10 saniyelik süre; tahmini menzil varış hesabına katılmaz.
3. BMS: iki farklı doğrulanmış min/max kaynağı anlık gösterilir. 96 ayrı hücre için doğrulanmış üretici alanları yok; servis CSV ayrı. T-Box/uyku doğrulanmış sayılmaz, komut yok.
4. Yandex: eşzamanlı başlatma önlenir; hata kaydına anahtar/istisna metni yazılmaz. YT Music tarayıcı açma hatası artık başarı sayılmaz. Google hesabında oynatma ancak gerçek cihazda doğrulanabilir.
5. Donanım: park kontrolünde güncel doğrulanmış vites ve güvenilir hız kullanılır; doğrudan koltuk komutunda arada yeniden kontrol. Yeni üretici komutları eklenmedi.

## Gerçek araç kabul testi (park hâlinde, yetkili kullanıcı)
- Göstergeyle SOC, gerçek menzil, km, PRND karşılaştır; kaynak ve tarih/yaşı kaydet. Kısmi aktarımda hız/şarj durumu uydurulmamalı.
- BMS: üretici/servis belgeleri veya salt okunur güvenli teşhisle 96 hücre ve birimler doğrulanmalı. Kimlikler eşleşene kadar canlı hücre ızgarası etkin değil.
- Tablet interneti, aynı ağ, Bluetooth ve varsa yetkili bulut bağlantısı ayrı doğrulanmalı; uyku durumu gerçek test olmadan bilinmiyor.
- Yandex anahtarı yalnızca yerel güvenli depoda; konum, trafik, rota; YouTube Music gerçek oturum ve oynatma.
- Klima/koltuk/bagaj komutu ve fiziksel sonuç ayrı kontrol edilmeli. Araç hareketliyken test yok; deneysel kontroller etkinleştirilmez.
- Test sürümü: GitHub Actions > SkyView APK > dal work/v59-integration > surum 0.9.59 > yayinla kapalı.

## 2 Ocak – video incelemesi
- Dokuz video incelendi; çoğu Skylink tanıtım/kullanım rehberi. Bir kısa gerçek ekran kaydında vites, dönüş sinyali, far, lastik basıncı, menzil ve SOC görsel olarak mevcut; ham mülkiyet kimlikleri/birimleri görünmüyor.
- 96 alanlı özgün panel, doğrulanmış CSV kaynak haritası ve manuel salt okunur ölçüm. Kaynaklar araçtan doğrulanmadıkça alanlar boştur; servis CSV ayrı kalır. Harita formatı `cell;propertyId;areaId;unit` (V veya mV), hücreler 1–96; kaynak kimlikleri paylaşılmadan canlı ölçüm mümkün değil.
- Şarj grafiği yalnızca gerçekten okunan SOC ve kW noktaları, bu ve önceki oturum (uygulama çalışırken). Şarj kesme, T-Box kurulumu, uyandırma, gerilim eşiği, gösterge yazma veya üçüncü taraf giriş sırrı eklenmedi.
- Müzik servisi yalnızca kullanıcı tarafından seçilen kurulu uygulama üzerinden açılır; hesaplar kendi uygulamasında. QR oturum desteği eklenmedi, gerçek uygulama hizmetleri cihazda denenmeli.
