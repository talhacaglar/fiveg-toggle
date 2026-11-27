# 5G Modu (`fiveg-toggle`)

[English](#english) · [Türkçe](#türkçe)

Rootless, 1-tap **5G + 4.5G / 5G SA / Auto (2G–5G)** cellular mode switcher for Android using [Shizuku](https://shizuku.rikka.app/). Built as a ~57 KB zero-Gradle native APK with an app UI, a **Quick Settings Tile**, and a **Home Screen Widget**.

Tested on **Honor 400 (`DNY-NX9`) running MagicOS 10 / Android 16 (API 36)**, where Honor locks the hidden `*#*#4636#*#*` (`RadioInfo`) screen behind `HW_SIGNATURE_OR_SYSTEM`.

---

## English

### Why this exists

Many Android OEMs (including Honor MagicOS) lock the built-in `RadioInfo` network switcher so users cannot prevent their phone from dropping to 2G/3G when indoors or on weaker LTE/5G edges.

Normal Android apps cannot modify cellular network preferences because `MODIFY_PHONE_STATE` is a privileged permission. However, ADB `shell` (UID 2000) has `MODIFY_PHONE_STATE` and can run:

```bash
cmd phone set-allowed-network-types-for-users -s <slot> <bitmask>
```

**5G Modu** binds a lightweight Shizuku `UserService` (`INetworkModeService`) running as UID 2000 so you can switch modes with one tap—no root, no PC required after starting Shizuku.

### Why `5G + 4.5G (NR|LTE)` is the default (instead of pure `NR Only`)

- Most commercial 5G towers today run **5G NSA (EN-DC)**, which requires an **LTE (4.5G) anchor channel**.
- Forcing pure **`NR Only`** (`10000000000000000000`) on an NSA-only tower drops the phone completely to `OUT_OF_SERVICE`, and voice calls fail if VoNR is disabled by the carrier.
- **`5G + 4.5G (NR|LTE)`** (`11000001000000000000`) keeps 5G NSA + 4.5G + VoLTE working while completely blocking 2G/3G fallback.
- Pure **`5G SA Only (NR Only)`** is also included as an explicit optional target mode for areas with 5G Standalone coverage.
- Turning it **OFF** restores the full **`Auto (2G / 3G / 4.5G / 5G)`** bitmask (`11001101001110000111`).

### Features

- **Quick Settings Tile (`5G Modu`)** — pull down the notification shade and toggle with one tap.
- **Home Screen Widget (`5G Modu`)** — 1×1 rounded pill widget for direct toggling without opening the app.
- **Clean dark UI** — shows live active radio state (`5G NSA`, `4.5G LTE`, `5G SA`, etc.), raw modem allowed types, and auto-detected active SIM slot.
- **Dynamic SIM slot detection** — reads active data/voice `simSlotIndex` via `dumpsys isub` with automatic slot fallback (works on SIM 1 or SIM 2).
- **Tiny footprint** — ~57 KB signed APK, pure Android Framework Views + Shizuku 13.1.5, zero AndroidX/Compose bloat.

### Requirements & Installation

1. Install and start **[Shizuku](https://shizuku.rikka.app/)** (via Wireless Debugging or ADB).
2. Download `5G-Modu.apk` from [Releases](../../releases) and install it.
3. Open **5G Modu** and tap **Shizuku İzni Ver** → **Allow all the time**.
4. Add the **5G Modu** tile to Quick Settings or place the widget on your home screen.

> After a phone reboot, start Shizuku once via Wireless Debugging; everything keeps working without a computer until the next reboot.

### Build from source

Requires JDK 11+ and Android SDK (`platforms/android-35` + `build-tools/35.0.0`, no Gradle needed):

```bash
export ANDROID_HOME=/path/to/android-sdk
./build.sh
adb install -r build/5G-Modu.apk
```

---

## Türkçe

### Neden yapıldı?

Honor (MagicOS) dahil birçok üretici, gizli `*#*#4636#*#*` (`RadioInfo`) şebeke seçim ekranını sistem imzasıyla (`HW_SIGNATURE_OR_SYSTEM`) kilitliyor. Telefon kapalı alanda veya sınırda sık sık 3G/2G'ye düşüyor ve kullanıcı bunu engelleyemiyor.

Normal Android uygulamaları `MODIFY_PHONE_STATE` ayrıcalıklı iznine sahip olmadığı için şebeke modunu değiştiremez. Ancak ADB `shell` (UID 2000) bu izne sahiptir ve şu komutu doğrudan çalıştırabilir:

```bash
cmd phone set-allowed-network-types-for-users -s <slot> <bitmask>
```

**5G Modu**, [Shizuku](https://shizuku.rikka.app/) `UserService` üzerinden aynı `shell` yetkisiyle çalışır; **root gerekmeden** tek dokunuşla şebeke modunu değiştirir.

### Neden varsayılan mod `5G + 4.5G` (saf `Yalnızca 5G` değil)?

- Türkiye'deki (ve dünyadaki birçok) 5G baz istasyonu şu an **5G NSA (EN-DC)** yayınlıyor; bu mimari çalışmak için **4.5G (LTE) çapa kanalına** mecbur.
- NSA yayını olan bölgede saf **`Yalnızca 5G (NR Only)`** (`10000000000000000000`) açıldığında telefon şebekeye hiç bağlanamaz (`OUT_OF_SERVICE`), ayrıca VoNR kapalıysa sesli aramalar çalışmaz.
- **`5G + 4.5G (NR|LTE)`** (`11000001000000000000`) 2G/3G'ye düşmeyi tamamen keserken 5G NSA + 4.5G + VoLTE'yi sorunsuz çalıştırır.
- Saf **5G SA** kapsaması olan yerler için uygulama içinde isteğe bağlı **`Yalnızca 5G (SA Only)`** seçeneği de mevcuttur.
- Kapatıldığında telefon orijinal **`2G / 3G / 4.5G / 5G Otomatik`** bitmask değerine (`11001101001110000111`) döner.

### Özellikler

- **Hızlı Ayarlar Kutucuğu (`5G Modu`)** — bildirim panelinden tek dokunuşla aç/kapa.
- **Ana Ekran Widget'ı (`5G Modu`)** — uygulamayı açmadan ana ekrandan tek dokunuşla geçiş.
- **Canlı modem durumu** — aktif radyo tipini (`5G NSA`, `4.5G`, `5G SA`), ham modem bitmask çıktısını ve aktif SIM yuvasını otomatik algılayıp gösterir.
- **Minimal boyut** — ~57 KB imzalı APK, Gradle ve ağır bağımlılıklar olmadan saf Android SDK + Shizuku 13.1.5.

### Kurulum

1. Telefona **[Shizuku](https://shizuku.rikka.app/)** kurup Kablosuz Hata Ayıklama ile başlat.
2. [Releases](../../releases) sayfasından `5G-Modu.apk` dosyasını indirip kur.
3. **5G Modu** uygulamasını aç ve **Shizuku İzni Ver** → **Her zaman izin ver** de.
4. İstersen bildirim paneline **5G Modu** kutucuğunu veya ana ekrana **5G Modu** widget'ını ekle.

> Telefonu yeniden başlattığında Shizuku'yu Kablosuz Hata Ayıklama üzerinden bir kez açman yeterlidir; sonrasında bilgisayar gerekmeden çalışır.

### Kaynaktan derleme

JDK 11+ ve Android SDK (`aapt2`, `aidl`, `d8`, `zipalign`, `apksigner`) yeterlidir:

```bash
export ANDROID_HOME=/path/to/android-sdk
./build.sh
adb install -r build/5G-Modu.apk
```

## License

[MIT](LICENSE)
