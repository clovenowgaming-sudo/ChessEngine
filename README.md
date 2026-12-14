# Chess Engine (Android)

Chess engine catur Android **from scratch** (tanpa library catur eksternal): logika aturan lengkap
(castling, en passant, promosi, check/checkmate/stalemate, draw repetisi/50-langkah/material tidak
cukup) + AI bot (Negamax + Alpha-Beta pruning + quiescence search) dengan 4 level kesulitan
(Mudah/Sedang/Sulit/Expert) + UI papan interaktif tap-to-move.

Engine sudah divalidasi dengan perft (20 / 400 / 8902 / 197281 di depth 1–4, sesuai nilai standar
catur dunia) dan diuji untuk fool's mate, en passant, promosi, serta stalemate.

## Struktur project

```
ChessEngine/
├── app/
│   └── src/main/
│       ├── java/com/vinz/chessengine/
│       │   ├── engine/      → Piece, Move, Board, Zobrist (logika catur murni)
│       │   ├── ai/          → ChessAI (negamax+alpha-beta), Evaluator (evaluasi posisi)
│       │   ├── ui/          → ChessBoardView (custom view papan interaktif)
│       │   ├── activity/    → GameActivity, SettingsActivity
│       │   └── MainActivity.java
│       ├── res/             → layout, values (strings/colors/themes), drawable, ikon
│       └── AndroidManifest.xml
├── build.gradle, settings.gradle, gradle.properties
├── .github/workflows/build.yml   → workflow GitHub Actions (auto build APK debug)
└── .gitignore
```

## Cara build APK via GitHub Actions

Project ini **belum di-push** ke GitHub (saya tidak punya akses token GitHub Anda di sandbox ini),
jadi silakan push sendiri dengan langkah berikut:

```bash
cd ChessEngine
git init
git add .
git commit -m "Initial commit: Chess Engine Android app"
git branch -M main
git remote add origin https://github.com/<username>/<nama-repo>.git
git push -u origin main
```

Setelah push ke branch `main`, workflow di `.github/workflows/build.yml` otomatis jalan:
1. Buka tab **Actions** di repo GitHub Anda.
2. Tunggu job **"Build Chess Engine APK"** selesai (±3-5 menit).
3. Di halaman run yang sukses, scroll ke bagian **Artifacts**, unduh `chess-engine-debug-apk.zip`.
4. Ekstrak, dapatkan `app-debug.apk`, install di HP Android (aktifkan "Install dari sumber tidak
   dikenal" jika diminta).

Jika pakai GitHub CLI (`gh`) dan sudah login (`gh auth login`), langkah push bisa diganti:

```bash
gh repo create <nama-repo> --public --source=. --remote=origin --push
```

## Catatan teknis

- **minSdk 23** (Android 6.0+), **targetSdk 34**.
- Build variant yang dibuat workflow: **debug** (`assembleDebug`) — sudah bisa langsung diinstall,
  tidak perlu signing key tambahan. Untuk build **release** (signed), tambahkan keystore & ubah step
  workflow menjadi `gradle assembleRelease` plus konfigurasi signing di `app/build.gradle`.
- Mode "2 Pemain" = hotseat lokal (bergantian di 1 device), belum ada mode online.
- Game vs Bot otomatis tersimpan (SharedPreferences, daftar langkah UCI) setiap langkah, bisa
  dilanjutkan lewat tombol "Lanjutkan Game" di menu utama.
