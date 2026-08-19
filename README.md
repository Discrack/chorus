# Chorus

App discovery musik buat Android. Konsep lengkapnya ada di [music-app-context.md](music-app-context.md).

Fase 1 (yang udah jalan): **Discovery Player** dengan empat menu — Home, Cari,
Library, Profil — plus mode swipe layar penuh yang bisa dibuka dari mana aja.

### Sumber audio

| Sumber | Isi | Panjang |
|---|---|---|
| iTunes Search API | Katalog mainstream (Taylor Swift, Tulus, dll) | **Cuplikan 30 detik** |
| Audius | Katalog independen/underground | **Lagu utuh** |

Lagu dari Audius dikasih label `FULL` di daftar. Batasnya bukan teknis tapi
lisensi: lagu mainstream gak bisa diputer utuh tanpa perjanjian lisensi atau
akun premium punya user sendiri. Audius legal diputer penuh karena artisnya
sendiri yang publikasiin ke platform terbuka.

### Kontrol di mode swipe

| Gerakan | Efek |
|---|---|
| Geser atas / bawah | Lagu berikutnya / sebelumnya |
| Geser kiri / kanan | Balik ke mode list |
| Tap cover | Play / pause |
| Geser slider | Pindah posisi audio |
| Tombol ➕ | Tambah ke playlist |
| Tombol lirik | Lirik ber-timestamp yang jalan ngikutin lagu |
| Tombol ⓘ | Detail lagu: asal artis, popularitas, bio, tag genre |

Warna teks di mode swipe ngikutin cover: cover terang → teks gelap, cover
gelap → teks terang. Dihitung dari rata-rata warna gambarnya di
[ArtworkTone.kt](app/src/main/java/com/chorus/app/util/ArtworkTone.kt).

Gak ada tombol "love". Sinyal suka cuma satu: masukin lagu ke playlist.

---

## Cara build & install

Colok HP (USB debugging nyala), terus:

```bash
./gradlew installDebug
```

Kalau cuma mau bikin APK-nya tanpa install:

```bash
./gradlew assembleDebug
```

APK-nya keluar di `app/build/outputs/apk/debug/app-debug.apk`.

Liat HP kebaca apa engga:

```bash
"$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe" devices
```

---

## Isi tiap file

```
app/src/main/java/com/chorus/app/
├── MainActivity.kt          Titik masuk; nentuin onboarding / list / swipe
├── ChorusApp.kt             Setup Coil (loader gambar artwork)
│
├── data/
│   ├── model/Track.kt       Bentuk data satu lagu + sumber audionya
│   ├── TasteStore.kt        Selera, riwayat dengar, profil (lokal)
│   ├── PlaylistStore.kt     Playlist bikinan user (lokal, JSON)
│   ├── FeedEngine.kt        ★ Mesin personalisasi
│   └── remote/
│       ├── Http.kt          Satu OkHttpClient dipake bareng semua request
│       ├── ItunesApi.kt     Cuplikan 30 detik + search + lookup massal
│       ├── AudiusApi.kt     ★ Lagu UTUH — gratis dan legal
│       ├── ChartsApi.kt     Chart Apple Music buat tab Trending
│       ├── LastFmApi.kt     Artis/lagu mirip + tag genre + info artis
│       ├── ArtistInfoApi.kt Asal negara & tahun terbentuk (Last.fm + MusicBrainz)
│       └── LyricsApi.kt     Lirik ber-timestamp dari LRCLIB
│
├── player/HookPlayer.kt     ★ Pembungkus ExoPlayer; playlist + auto-buffer
│
├── ui/
│   ├── theme/Theme.kt       Warna
│   ├── components/Common.kt Baris lagu, bar mini, chip, sheet playlist
│   ├── onboarding/          Layar "pilih 3 artis favorit"
│   ├── main/                Home, Cari, Library, Profil + menu bawah
│   └── discover/
│       ├── ChorusViewModel.kt  Otak app
│       └── FeedScreen.kt       Mode swipe layar penuh + lirik + info
│
└── util/
    ├── MusicLinks.kt        Buka lagu di Spotify / YT Music / Apple Music
    └── ArtworkTone.kt       Ngitung terang-gelap cover buat warna teks
```

Dua file bertanda ★ itu inti produknya. Sisanya pipa-pipa penghubung.

---

## Kunci API

`local.properties` (gak ikut ke git) nyimpen:

```
sdk.dir=C:/Users/LOQ/AppData/Local/Android/Sdk
LASTFM_API_KEY=...
```

Kalau clone di komputer lain, bikin file ini manual.

---

## Batasan yang perlu diinget

- **Preview 30 detik dari iTunes itu potongan pilihan Apple**, bukan hook yang kita tentuin.
  Field `Track.hookStartMs` udah disiapin tapi masih 0. Hook beneran butuh audio full
  + timestamp dari kontributor — itu fase berikutnya.
- **Gak semua lagu ada di iTunes.** Rilisan indie/underground sering gak punya preview
  dan otomatis dilewatin sama `FeedEngine`.
- **iTunes API ada batas rate** (kira-kira 20 request/menit). `FeedEngine` cuma
  nge-resolve lagu pas dibutuhin, tapi jangan di-loop brutal.
- **AGP 9 udah punya dukungan Kotlin bawaan.** Jangan nambahin plugin
  `org.jetbrains.kotlin.android` — build bakal gagal. Banyak tutorial di internet
  masih nyuruh nambahin itu karena mereka nulisnya buat AGP 8.

---

## Roadmap

- [x] Fase 1 — Discovery Player (lokal, tanpa backend)
- [ ] Fase 2 — Supabase: profil selera ikut pindah HP, riwayat like/skip, tabel hook-timestamp
- [ ] Fase 3 — Sistem kontributor (tag genre + timestamp hook)
- [ ] Fase 4 — Layer komunitas (feed sosial, upload, portofolio industri musik)
