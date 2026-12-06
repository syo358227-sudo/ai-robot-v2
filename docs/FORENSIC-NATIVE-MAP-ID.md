# Peta pemulihan native dari DEX

Analisis awal terhadap `classes.dex` pada APK sumber menemukan bahwa bytecode native untuk sejumlah komponen masih ada. Jadi, native code tidak hilang seluruhnya; yang belum tersedia adalah source Java/Kotlin yang dapat langsung dipelihara dan proyek build Android asli.

## Kelas aplikasi yang teridentifikasi

- `floating.one.ziro.tiktok.MainActivity`
- `floating.one.ziro.tiktok.MainActivity$NativeBridge`
- `floating.one.ziro.tiktok.AndroidBridge`
- `floating.one.ziro.tiktok.BubbleManager`
- `floating.one.ziro.tiktok.FeatureOverlayManager`
- `floating.one.ziro.tiktok.KeyboardOverlayManager`
- `floating.one.ziro.tiktok.LightToolsAccessibilityService`
- `floating.one.ziro.tiktok.BubbleReviveReceiver`

## Bukti simbol/metode yang terlihat di DEX

- `setupAndroidBridge`
- `triggerOverlayBubble`
- `showBubble`, `hideBubble`
- `updateBubbleConfig`, `setEnabledFeatures`
- `isAccessibilityEnabled`, `openAccessibilitySettings`
- `getPendingAction`, `minimizeApp`
- `buildKeyboardOverlay`
- Pesan log: `Keyboard panel shown (custom keyboard, bukan IME system)`

## Arti untuk pemulihan

1. Keyboard asli yang tampak dari jejak DEX adalah **panel keyboard custom/overlay**, bukan Android Input Method Editor (IME) sistem. Pengujian harus mencakup tampilan panel, fokus input, penekanan tombol, pengiriman event, dan penutupan panel.
2. Floating Bubble dan Accessibility memiliki kelas aplikasi khusus. Implementasi perlu dipetakan dari bytecode ke API JavaScript sebelum dipindahkan ke proyek Cordova.
3. Nama kelas dan string saja tidak cukup untuk merekonstruksi perilaku secara akurat. Jangan membuat stub kosong yang selalu mengembalikan sukses, karena itu akan membuat UI seolah berfungsi padahal native service tidak bekerja.
4. `classes.dex` juga mengandung dependensi AndroidX/Cordova. Proses dekompilasi harus memisahkan kelas aplikasi `floating.one.ziro.tiktok` dari dependensi pihak ketiga.

## Langkah teknis lanjutan

- Jalankan JADX pada APK/DEX untuk mengekspor source hasil dekompilasi.
- Tinjau `MainActivity`, `MainActivity$NativeBridge`, `AndroidBridge`, `BubbleManager`, `KeyboardOverlayManager`, `FeatureOverlayManager`, dan `LightToolsAccessibilityService`.
- Cocokkan semua nama method dengan `www/js/lighttools-bridge.js`, `www/plugins/lighttools-accessibility/www/lighttools.js`, dan pemanggil dari `www/js/bubble.js`.
- Pindahkan implementasi yang sudah diverifikasi ke plugin Cordova Android yang memiliki `plugin.xml`, kelas Java, deklarasi service/receiver, dan permission yang sesuai.
- Uji pada perangkat Android sebelum mengklaim fitur pulih.

Catatan: dokumen ini merupakan inventaris bukti dari string/simbol DEX, bukan hasil dekompilasi source lengkap.
