# WhatsApp Hatırlatıcı

Android uygulaması için ilk prototip.

- Mesaj metni ve saat planlama
- Günlük tekrar ve plan silme
- Exact alarm ve telefon yeniden başladıktan sonra planları geri yükleme
- Erişilebilirlik servisiyle açık WhatsApp sohbetine metin yazıp gönderme denemesi
- GitHub Actions üzerinden debug APK derleme

## Sınırlar
Bu prototip yalnızca metin içindir. Fotoğraf gönderimi henüz eklenmedi.
Hedef WhatsApp sohbetinin önceden açık olması gerekir; sohbet/kişi seçimi otomatik yapılmaz.
Android arka plan etkinlik başlatma kuralları nedeniyle alarm anında WhatsApp'ın kendiliğinden açılması her cihazda garanti değildir.
Erişilebilirlik izni kullanıcı tarafından Android ayarlarından açılmalıdır. Ekran kilidi veya PIN aşılmaz; kilitli ekranda otomatik gönderim garanti edilemez.
Normal WhatsApp'ın resmî otomatik mesaj gönderim API'si yoktur. Arayüz otomasyonu WhatsApp/Android güncellemeleriyle değişebilir.
