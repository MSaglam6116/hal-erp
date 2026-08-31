# HAL ERP Pilot Onboarding

HAL ERP geçmiş belgeleri yeniden üretmez. Operatörün seçtiği geçiş tarihinde doğrulanmış cari ve stok durumu açılış hareketleriyle kaydedilir; HAL ERP bu tarihten sonraki işlemlerin otoritesidir.

## Operatör provisioning

İlk organizasyon normal kullanıcı arayüzünden oluşturulmaz. Bakım penceresinde backend bir kez aşağıdaki açık ayarlarla çalıştırılır. `HALERP_PROVISIONING_ENABLED` sonraki normal başlatmadan önce tekrar `false` yapılır. Parola için varsayılan yoktur ve değer loglanmaz.

Zorunlu ayarlar:

- `HALERP_PROVISIONING_ENABLED=true`
- `HALERP_PROVISIONING_ORGANIZATION_NAME`, `HALERP_PROVISIONING_ORGANIZATION_CODE`
- `HALERP_PROVISIONING_COMPANY_NAME`
- `HALERP_PROVISIONING_BRANCH_NAME`, `HALERP_PROVISIONING_BRANCH_CODE`, `HALERP_PROVISIONING_BRANCH_CITY`
- `HALERP_PROVISIONING_ADMIN_USERNAME`, `HALERP_PROVISIONING_ADMIN_PASSWORD`
- `HALERP_PROVISIONING_ADMIN_FIRST_NAME`, `HALERP_PROVISIONING_ADMIN_LAST_NAME`

Şirket/şube iletişim ve vergi ayarları aynı `HALERP_PROVISIONING_*` önekli isteğe bağlı değişkenlerle verilebilir. İşlem organizasyon, şirket, şube, ORG_ADMIN ve ilk şube erişimini tek transaction içinde oluşturur. Tam aynı kimlikle tekrar çalıştırma no-op'tur; kısmi veya çelişkili mevcut yapı startup'ı durdurur. Bu yol HTTP üzerinden sunulmaz.

## ORG_ADMIN aktarım akışı

Masaüstünde **Pilot Aktarımı** sayfasını açın. Sıra: müşteri, üretici, ürün, müşteri açılış bakiyesi, üretici açılış bakiyesi, açılış stoku. Treasury açılış bakiyesi mevcut Kasa ve Hesaplar akışından girilir.

Her dosya `yükle → parse → normalize → doğrula → önizle → karar → onay → aktar` yaşam döngüsünden geçer. Yükleme iş verisini değiştirmez. Eşleşmeler kullanıcı kararı olmadan birleştirilmez. Tamamlanan batch ve hareketler değiştirilmez.

## CSV sözleşmesi

- UTF-8, noktalı virgül (`;`) ayırıcı ve ilk satırda İngilizce teknik başlıklar.
- En fazla 2 MB ve 10.000 veri satırı. Sunucu sayfalaması en fazla 100, aktarım chunk boyutu 100'dür.
- Ondalık ayırıcı olarak virgül veya nokta kullanılabilir; ikisini aynı değerde kullanmak yasaktır. Binlik ayırıcı yoktur.
- Tarih dosyada değil, açılış batch'i oluşturulurken ISO `YYYY-MM-DD` olarak seçilir.
- Birimler: `KG`, `PIECE`, `CRATE`, `BOX`, `BAG`. Tipler: `INDIVIDUAL`, `COMPANY`.
- Ürün dosyasında `category`, `variety` ve `grade` isteğe bağlıdır. Bu sütunları içermeyen P3.2 ürün şablonları geçerli kalır.
- Tanınmayan/tekrarlı başlık, bozuk tırnak, geçersiz UTF-8 ve formül önekli metin reddedilir. Orijinal dosya diskte tutulmaz; yalnız normalize edilmiş, sınırlı staging verisi saklanır.

Şablonlar `docs/onboarding/templates` altındadır ve aynı şablonlar Onboarding ekranından indirilebilir. Örnekler gerçek kişi veya müşteri verisi değildir.

## Eşleştirme ve idempotency

Ürün kodu organizasyon içinde doğal anahtardır. Müşteri/üretici yalnız geçerli, tam TCKN veya VKN ile otomatik aday bulur. Ad tek başına birleştirme yapmaz; yalnız karar gerektiren bir aday üretir. Başka organizasyon verisi hiçbir sorguya dahil edilmez.

`batch_id + row_number`, finansal `IMPORT_ROW + row_id` ve açılış stok `import_row_id` benzersizlikleri tekrar denemeyi güvenli kılar. Aynı batch iki kez aynı anda onaylanamaz. Başarılı chunk'lar korunur; başarısız batch, işlenmemiş satırlardan devam eder.

## Açılış semantiği ve düzeltme

Müşteri pozitif tutarı alacak, negatif tutarı müşteri kredisi; üretici pozitif tutarı borç, negatif tutarı avans olarak ifade eder. Her ikisi ayrı `FinancialMovement` tipidir; Sale, Goods Receipt veya Treasury hareketi üretilmez. Hareketler update/delete edilmez. Hatalı açılış kontrollü ters hareket ve doğru yeni açılış hareketiyle düzeltilmelidir.

Açılış stoku ayrı `OPENING_INVENTORY` kayıt, lot ve hareketi üretir. `unit_cost` boşsa maliyet bilinmiyor kabul edilir; sıfır yapılmaz ve kârlılık eksik/null kalır. Belgeli maliyet girilmişse FIFO satışı bu maliyeti kullanır. Transferler source-lot zinciriyle maliyet bilgisini taşır. Hatalı açılış lotu tüketilmediyse kontrollü telafi/ters hareket uygulanır; kayıt fiziksel silinmez.

## Mutabakat ve aktivasyon

Ekrandaki mutabakat müşteri/üretici/ürün sonuçlarını, imzalı cari açılış toplamlarını ve birbirine eklenmeden birim bazında bilinen/bilinmeyen maliyetli stok miktarlarını gösterir. Treasury bakiyesi mevcut hesap ekranından ayrıca doğrulanır. Tüm toplamlar müşteri tarafından imzalanıp audit kayıtları kontrol edildikten sonra operasyon başlatılır.

## Bilinen release engeli

P3.1 Windows NSIS kabul testi bu iş istasyonundaki PowerShell Group Policy nedeniyle çalıştırılamamıştır. P3.2 bu engeli çözmeye çalışmaz; installer testi release ortamında açık bir kapı maddesi olarak kalır.
