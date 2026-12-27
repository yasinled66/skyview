# V39 araç ekranı ile SkyView Mobile bağlantısı

**Uyumluluk hedefi** • Araç 0.9.39 Android 9, telefon 1.5.1 (18), mevcut protokol 4. 1.5.2’deki düğme rehberi bağlantı için gerekli değildir. Bu pakette araç ve telefonun ortak bağlantı kodu değişmedi.

## 1. Park hâlinde kurulum

1. Tablette SkyView içindeki **Telefon (SkyView Mobile)** kartını açın. **Telefonla paylaş** anahtarını etkinleştirin. İki cihazı aynı Wi-Fi ağına bağlayın veya Android’in Bluetooth eşleştirmesini tamamlayın. Wi-Fi erişim noktasında bağlı cihazların birbirini görebilmesi gerekir.
2. Mevcut eşleşme çalışıyorsa koruyun. Yeni telefon için **Telefon ekle (QR + kod)** seçin. Telefonda **Ayarlar → Eşleştir (QR + kod)** ile QR kodunu okutun ve tabletteki altı haneli kodu girin. Teklif beş dakika geçerlidir. Beş yanlış denemede yenisi gerekir. QR görselini, kodu ve servis anahtarlarını paylaşmayın.
3. Telefonda **Bağlantı tanılama** ekranından kanal ve son paket zamanını kontrol edin. Yerel Wi-Fi bağlantısında otomatik adres işe yaramazsa tabletin gösterdiği yerel IP adresini telefona girin. Modemde internete port açmayın.
4. Tablet ve telefonun tarihini, saatini ve konum iznini kontrol edin. Eski veya doğrulanmamış ölçümler canlı gösterilmemelidir. Tablet internete bağlı olsa bile araç uykudayken cevap vermeyebilir.

## 2. Yandex ve YouTube Music

- Harici Yandex uygulaması için MapKit anahtarı gerekmez. Tablette Yandex Navigasyon veya Yandex Haritalar ile YouTube Music’in resmi uygulamalarını ayrı ayrı açın. Oturum gerekiyorsa yalnızca uygulamanın kendi giriş ekranını kullanın. Google Play Hizmetleri ve YouTube Music hesabı bazı tabletlerde kısıtlayıcı olabilir.
- **Ayarlar → Rota sağlayıcısı** bölümünden tercih ettiğiniz Yandex uygulamasını seçin. **Yan yana** ve **Yandex + Müzik** bu tercihi izler. Seçilen Yandex yoksa kurulu diğer Yandex denenir. Uygulamalar ekranındaki isimli düğme doğrudan o Yandex sürümünü ister.
- Telefonda **Rota → Ara** alanında Pendik gibi bir hedef bulun. **Araca gönder** seçeneğine dokunun. Araçta **Telefondan rota geldi → Yandex’te aç** ile onaylayın. Teslim bildirimi navigasyonun başladığını kanıtlamaz. Yandex’in rota önizlemesini ve trafik ayarını ayrıca kontrol edin.
- YouTube Music’i açmak kendiliğinden oturum açma veya çalma komutu vermez. Yan yana görünüm Android ve uygulamaların çoklu pencere desteğine bağlıdır. Destek yoksa Yandex’i tek başına kullanın. Erişilebilirlik yardımcısı geniş ekran erişimi isteyebilir. Yalnızca güveniyorsanız ve araç park hâlindeyse etkinleştirin.
- SkyView içi Yandex haritası ayrı bir özelliktir. Telefonun **Ayarlar → Servis anahtarları** bölümünde MapKit Mobile SDK anahtarı kaydedilip **Anahtarları araca aktar** seçilebilir. Aktarım yalnız eşleşmiş yerel Wi-Fi veya Bluetooth üzerinden çalışır. 1.5.1 kayıtlı servis anahtarlarını tek istekte yollar. V39 yalnız Yandex alanını işler. Gereksiz sırları aktarmamak için diğer servis anahtarlarını kaydetmeden bu işlemi yapın. Tabletin kaydetme yanıtı Yandex lisansı veya internet erişiminin doğrulandığı anlamına gelmez. Anahtar değiştiğinde uygulamayı yeniden başlatın.
- Harici Yandex’in rota bilgileri SkyView’a geri okunmaz. Telefonun kalan km ve dakika kartı yalnız SkyView’un kendi yönlendirmesi açıksa dolabilir. SkyView içi trafiksiz rota ile harici Yandex rotasını karıştırmayın.

## 3. Düğme ve veri eşlemesi

| Telefon alanı | Araç paketinde beklenen veri | Eksikse davranış |
|---|---|---|
| Bağlantı | Kanal, alım zamanı, telemetriGuncel, veriDurumu | Bağlantı ile geçerli araç ölçümü ayrı değerlendirilir |
| SOC, menzil | sarj, menzil, menzilTahmini | Eksikte çizgi, geçerli eski kayıtta Son bilinen, tahminde ≈ |
| Araç resmi, vites | Resim telefonda saklanır. Vites için vites gerekir | Otomatik P atanmaz |
| Hız, sayaç | hiz, gpsHiz, km | Varsa hız kaynağı GPS olarak ayrılır |
| Şarj, güç | kablo, sarjDurumu, guc | Kablo bağlı bilgisi tek başına şarj gücü değildir |
| Süre, toplam, ortalama | ozet.sarjlar, sureSn, kWh, suruyor | Devam eden kayıt yoksa anlık değer üretilmez. Ortalama için en az bir dakika gerekir |
| Limit | V39’da gönderilmiyor | Telefonun düşük batarya uyarısı şarj sınırı değildir |
| Klima | klima.acik, sicaklik, oto, ac, onBuz, arkaBuz, icSicaklik, disSicaklik | Okunabilen alanlar gösterilir. Sıcaklık düğmeleri pasiftir |
| Fan | klima.fan | Kademe 0 ile eksik veri ayrıdır |
| Far, Kilit, Bagaj | V39’da doğrulanmış durum yok | Kapalı varsayılmaz. Araç kumandası yok |
| İç hava ve koltuklar | V39’da gönderilmiyor | Kumandalar pasif |
| BMS, sıcaklık, hücre farkı | V39 batarya sıcaklığı ve hücre gerilimlerini göndermiyor | Kabin sıcaklığıyla doldurulmaz |
| HV, AUX 12 V, 12 V SOC | V39’da doğrulanmış kaynak yok | Sabit örnek değer gösterilmez |
| Sürüş, konum, rota | enlem, boylam, gecmis, varsa rota | GPS izni veya güncel kayıt yoksa eski konum canlı sayılmaz |
| Tüketim grafiği | ozet.gunler, kullanılan yüzde, km | Yaklaşık hesap 86 kWh kapasite varsayar. En az 10 km gerekir |
| Şarj grafiği | Alınan sarj örnekleri | İki geçerli örnekten önce çizgi oluşmaz |
| YT Music ve Yandex | Tabletteki kurulu uygulamaların Android simge etkinlikleri | Telemetri paketinden oturum veya çalma verisi gelmez |

## 4. Bağlantı akışı ve sınırlar

- Telefon yerel Wi-Fi TCP 47800, Bluetooth RFCOMM ve yapılandırılmışsa Firebase sırasını dener. İlk eşleştirme yereldir. Bulut zorunlu değildir. Yapılandırma değiştiğinde internet bağlantısını kullanacak telefonların yeniden eşleştirilmesi gerekebilir.
- Yerelde `canli` yaklaşık her saniye, `gecmis` yaklaşık her dakika istenir. Bulut bağlantısında kontrol aralığı yaklaşık beş saniyedir. Android pil yönetimi arka plan kontrolünü geciktirebilir.
- `hedef` araçta bir onay penceresi oluşturur. `anahtarlar` yalnız eşleşmiş yerel oturumda ve bu özelliği bildiren araçta kullanılmalıdır. `rota` yalnız mevcut SkyView rehberliğini okur. Fiziksel kumanda eklenmedi.
- Kaynak dosyaları araçta `car/PhoneLink.kt`, `ui/PhoneLinkCard.kt`, `car/Telemetry.kt` ve `com/yasin/skywell/Host.java` ile `Proto.java` içindedir. Telefondaki karşılıklar `Conn.java`, `Data.java`, `Readings.java` ve `Premium.java` dosyalarıdır.

## 5. Araç başında kabul kontrolü

| Deneme | Beklenen sonuç |
|---|---|
| Wi-Fi açık, paylaşım açık | Kanal ve yeni paket zamanı görünür. Fiziksel araçtaki SOC ile karşılaştırılır |
| Wi-Fi kesilir | İzin ve eşleşme varsa Bluetooth denenir. Kesinti uyku veya kilitli durumuna çevrilmez |
| Her iki yerel kanal kapatılır | Yapılandırılmışsa bulut devreye girer. Servis anahtarı aktarımı kapalı kalır |
| Paket 30 saniyeden fazla eskir | Anlık vites ve güç kaybolur. Doğrulanmış eski kayıt yeni gibi sunulmaz |
| İki Yandex de kurulu | Tercih değiştirildiğinde iki ana kısayol aynı Yandex uygulamasını açar |
| YT Music yok veya devre dışı | Tarayıcı veya WebView açılmaz. Kurulum ya da uygulama ayarı yönlendirmesi görünür |
| Yan yana düğmesine hızla iki kez basılır | İki eşzamanlı başlatma yapılmaz |
| Yan yana açılırken ayrı Yandex düğmesine basılır | Gecikmiş müzik başlatma adımı iptal edilir. Önceden Android’e iletilmiş bir istek geri alınamaz |
| Bölünmüş ekran desteklenmez | Başarılı bildirimi verilmez. Yandex ve müzik tek tek kullanılabilir |
| Telefondan hedef gönderilir | Araçta kabul veya ret sunulur. Ret yönlendirmeyi başlatmaz |

Bu tablo gerçek araçta uygulanacak test planıdır. Donanım sonucu olarak değerlendirilmemelidir.
