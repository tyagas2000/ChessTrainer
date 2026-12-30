# ChessTrainer — Offline Android Chess Training & Analysis

**ChessTrainer** is a fully offline **Kotlin + Jetpack Compose (Material 3)** Android app combining multi-engine UCI play, Chess.com-style Game Review, live variation analysis, spaced-repetition training, and a complete local puzzle/opening database.

- **App License:** [MIT](LICENSE)
- **Bundled Engines & Datasets:** [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) (GPLv3 engines executed as separate UCI processes; CC0 Lichess data)

---

## Key Features

1. **Offline-First Architecture**
   - Two separate Room databases:
     - Read-only bundled `chess_data.db` (Lichess puzzles + ECO openings indexed by normalized 4-field EPD matching `python-chess`).
     - Persistent user progress database (`user_progress.db`, schema v6 with clean migrations `1→6`) preserving ratings, saved games, analyses, SM-2 decks, repertoire lines, endgame completions, and personal records across content updates.
   - Zero network required for play, puzzles, analysis, or training.
   - OLED True Black (`#000000`) and Charcoal themes with 4 board themes (*Chess.com Yeşil*, *Klasik Ahşap*, *Turnuva Mavi*, *OLED Minimal*), synthesized PCM sound effects (`AudioTrack`), haptics, and Compact / Full-Width board toggle.

2. **Multi-Engine UCI Layer**
   - Bundled ARM64 (`arm64-v8a`, 16 KB page-size aligned):
     - **tyagas 6.0 (`libtyagas.so`)** — Custom Rust + NEON NNUE engine (`UCI_Elo` 1000–3000, `PlayStyle`: *Balanced*, *Aggressive*, *Solid*, *Tactical*).
     - **Stockfish (`libstockfish.so`)** — Official C++ NNUE engine (`UCI_Elo` 1320–3190).
     - **Weiss (`libweiss.so`)** — Lightweight open-source C engine.
   - Extensible discovery: auto-detects extra `lib*.so` UCI binaries in `nativeLibraryDir`, **OEX** (`intent.chess.provider.ENGINE`) engine packages, and user-added **TCP** UCI engines (e.g. Termux `socat` on `127.0.0.1:<port>`).

3. **5-Tab App Layout**
   - **Oyna:** Timed games (`Bullet`, `Blitz`, `Rapid`, Custom `min+inc`) with live UCI `wtime/btime/winc/binc` clocks, untimed depth/movetime modes, `NewGameSheet`, optional vertical `EvalBar`, graduated **Koç İpucu**, and **Körleme (Blindfold)** mode.
   - **Antrenman (Hub Strip):**
     - *Bulmaca:* Offline Lichess puzzles filtered by rating band & tactical theme.
     - *Rush:* Puzzle Rush / Storm (`3 dk`, `5 dk`, `Hayatta Kalma`, 3 lives, progressive rating ramp, personal bests, one-tap add misses to review deck).
     - *Açılış:* Chessable-style SM-2 Opening Repertoire trainer (9 starter lines + ECO search / PGN / board recorder).
     - *Oyunsonu:* 14 classic theoretical endgame drills (*Temel Matlar*, *Piyon*, *Kale*, *Hafif Taş / Vezir*) with `WIN`/`DRAW` evaluation against the UCI engine.
     - *Görüş:* 30-second coordinate vision drill on a coordinate-less board with accuracy tracking & personal best.
     - *Tekrar:* SM-2 spaced-repetition deck for puzzle failures and game mistakes.
   - **Analiz (Game Review):** `MultiPV=2` analysis, smooth Catmull-Rom Bezier eval graph, vertical `EvalBar`, `BOOK`/`BRILLIANT`/`GREAT`/`BEST`/`EXCELLENT`/`GOOD`/`INACCURACY`/`MISTAKE`/`MISS`/`BLUNDER`/`FORCED` badges, Lichess volatility accuracy %, and live **"What if?"** variation exploration.
   - **İstatistik:** Puzzle Elo & totals, average game accuracy trend chart, and weakest tactical themes with one-tap practice links.
   - **Motorlar:** Engine registry, `Threads`/`Hash` config, TCP engine manager, theme/sound/haptics settings, and one-tap UCI health checks.

---

## Building From Source

Large binaries (`*.so`, `*.db`, `*.apk`) are intentionally excluded from Git. Generate them locally before building:

### 1. Generate `chess_data.db` (`data_builder/`)

```bash
cd data_builder
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
python build_chess_db.py
mkdir -p ../android/app/src/main/assets/databases
cp chess_data.db ../android/app/src/main/assets/databases/chess_data.db
```

### 2. Compile 16 KB-Aligned ARM64 Engines (`jniLibs/arm64-v8a/`)

Follow the exact `bash` / `fish` NDK commands in [android/app/src/main/jniLibs/arm64-v8a/README.md](android/app/src/main/jniLibs/arm64-v8a/README.md) to build and strip `libtyagas.so`, `libstockfish.so`, and `libweiss.so` with `-Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384`.

### 3. Run Unit Tests & Assemble APK

```bash
cd android
JAVA_HOME="$HOME/.local/jdk-17" ANDROID_HOME="$HOME/Android/Sdk" \
./gradlew testDebugUnitTest assembleDebug --no-daemon
```
