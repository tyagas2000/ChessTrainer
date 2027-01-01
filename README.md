# ChessTrainer — Offline Android Chess Training & Analysis

[![Android CI](https://github.com/tyagas2000/ChessTrainer/actions/workflows/ci.yml/badge.svg)](https://github.com/tyagas2000/ChessTrainer/actions/workflows/ci.yml)

**ChessTrainer** is a fully offline **Kotlin + Jetpack Compose (Material 3)** Android app combining multi-engine UCI play, Chess.com-style Game Review, live variation analysis, spaced-repetition training, and a local puzzle and opening database.

- **Download APK:** [GitHub Releases](https://github.com/tyagas2000/ChessTrainer/releases)
- **Companion Engine:** [tyagas 8.0](https://github.com/tyagas2000/tyagas) (pure Rust `KB8 + OB8 512x2` NNUE chess engine, ARM64 NEON SIMD)
- **App License:** [MIT](LICENSE)
- **Bundled Engines & Datasets:** [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) (GPLv3 engines executed as separate UCI processes; CC0 Lichess data)
- **Privacy Policy:** [PRIVACY.md](PRIVACY.md) (fully offline, zero data collection)

---

## Screenshots

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/play.jpg" width="200" alt="Play" /><br /><sub><b>Play</b></sub></td>
    <td align="center"><img src="docs/screenshots/puzzles.jpg" width="200" alt="Puzzles &amp; Training" /><br /><sub><b>Puzzles &amp; Training</b></sub></td>
    <td align="center"><img src="docs/screenshots/analysis.jpg" width="200" alt="Game Review" /><br /><sub><b>Game Review</b></sub></td>
    <td align="center"><img src="docs/screenshots/stats.jpg" width="200" alt="Stats" /><br /><sub><b>Stats</b></sub></td>
  </tr>
</table>

---

## Download & Installation

Download the latest signed `arm64-v8a` release APK (Android 8.0+ / API 26+) from [GitHub Releases](https://github.com/tyagas2000/ChessTrainer/releases).

### Install & Auto-Update via Obtainium

[![Get it on Obtainium](https://img.shields.io/badge/Get_it_on-Obtainium-834BFF?style=for-the-badge&logo=android&logoColor=white)](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/tyagas2000/ChessTrainer)

- **One-click:** [Add ChessTrainer to Obtainium](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/tyagas2000/ChessTrainer)
- **Manual:** Open [Obtainium](https://github.com/ImranR98/Obtainium) → **Add App** → paste `https://github.com/tyagas2000/ChessTrainer` → **Add**

---

## Key Features

1. **Offline-First Architecture & Localization**
   - Two separate Room databases:
     - Read-only bundled `chess_data.db` (Lichess puzzles and ECO openings indexed by normalized 4-field EPD matching `python-chess`).
     - Persistent user progress database (`user_progress.db`, schema v6 with clean migrations `1→6`) preserving ratings, saved games, game reviews, spaced-repetition decks, repertoire lines, endgame completions, and personal bests across content updates.
   - Zero network access required for play, puzzles, analysis, or training.
   - **English & Turkish Localization:** Full Android Per-App Language support (`values/strings.xml` default English + `values-tr/strings.xml` Turkish) with an in-app language switcher (*System Default*, *English*, *Turkish*) in the **Engines** tab.
   - **OLED True Black (`#000000`)** and **Dark (Charcoal)** themes with 4 board themes (*Chess.com Green*, *Classic Wood*, *Tournament Blue*, *OLED Minimal*), synthesized PCM sound effects (`AudioTrack`), haptic feedback, and a Compact / Full-Width board toggle.

2. **Multi-Engine UCI Layer**
   - Bundled ARM64 (`arm64-v8a`, 16 KB page-size aligned):
     - **[tyagas 8.0](https://github.com/tyagas2000/tyagas) (`libtyagas.so`)** — Custom Rust `KB8 + OB8 512x2` NNUE engine with ARM64 NEON SIMD (`UCI_Elo` 1000–3000, `PlayStyle`: *Balanced*, *Aggressive*, *Solid*, *Tactical*).
     - **Stockfish (`libstockfish.so`)** — Official C++ NNUE engine (`UCI_Elo` 1320–3190).
     - **Weiss (`libweiss.so`)** — Lightweight open-source C UCI engine.
   - Extensible engine discovery: auto-detects extra `lib*.so` UCI binaries placed in `nativeLibraryDir`, **OEX** (`intent.chess.provider.ENGINE`) engine packages, and user-added **TCP** UCI engines (e.g. Termux `socat` on `127.0.0.1:<port>`).

3. **5-Tab App Layout**
   - **Play:** Timed games (`Bullet`, `Blitz`, `Rapid`, and custom `min+inc`) with live UCI `wtime/btime/winc/binc` clocks, untimed depth/movetime modes, a dedicated New Game setup sheet, **Engine vs Engine** mode (two independent UCI processes with separate Elo and `PlayStyle` settings, live Evaluation Bar, Pause/Resume/Stop controls, and optional starting FEN), **Board Editor / FEN Builder** shortcut, optional vertical Evaluation Bar, two-step graduated **Coach Hint**, and **Blindfold Mode**.
   - **Train (Horizontal Mode Strip):**
     - **Puzzles:** Offline Lichess puzzles filtered by rating band and tactical theme.
     - **Rush:** Puzzle Rush / Storm (`3 min`, `5 min`, and `Survival`, 3 lives, progressive rating ramp, personal bests, and one-tap transfer of missed puzzles to the review deck).
     - **Openings:** Chessable-style SM-2 Opening Repertoire trainer (9 starter lines plus custom lines via ECO search, PGN/UCI paste, or interactive board recorder).
     - **Endgames:** 14 classic theoretical **Endgame Drills** (*Basic Mates*, *Pawn Endgames*, *Rook Endgames*, *Minor Piece / Queen*) with `Win` / `Hold Draw` evaluation against the selected UCI engine.
     - **Vision:** 30-second **Vision / Coordinate Trainer** on a coordinate-less board with accuracy tracking and personal bests.
     - **Review:** SM-2 **Mistake Review Deck** for puzzle failures and game blunders.
   - **Analysis (Game Review):** `MultiPV=2` analysis, smooth Catmull-Rom Bezier evaluation graph, animated vertical Evaluation Bar, move classification badges (*Book*, *Forced*, *Brilliant*, *Great*, *Best*, *Excellent*, *Good*, *Inaccuracy*, *Mistake*, *Miss*, *Blunder*), Lichess volatility accuracy percentage, live **"What if?"** variation exploration, **External PGN Import** (clipboard paste or `.pgn` file picker via `OpenDocument`, handling comments, nested variations, NAGs, and custom `[FEN]` headers), and **Board Editor / FEN Builder** (piece palette, eraser, castling/side controls, live validation, and direct Play/Analyze launch).
   - **Stats:** Puzzle Elo and totals, average game accuracy trend chart, and weakest tactical themes with one-tap practice links.
   - **Engines:** Language switcher, theme/sound/haptics settings, `Threads`/`Hash` configuration, external TCP engine manager, and one-tap UCI health checks.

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

Follow the `bash` / `fish` NDK commands in [android/app/src/main/jniLibs/arm64-v8a/README.md](android/app/src/main/jniLibs/arm64-v8a/README.md) to build and strip `libtyagas.so`, `libstockfish.so`, and `libweiss.so` with `-Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384` (ensuring `PT_LOAD Align = 0x4000` for Android 15+ 16 KB page-size compatibility).

### 3. Run Unit Tests & Assemble APK

```bash
cd android
JAVA_HOME="$HOME/.local/jdk-17" ANDROID_HOME="$HOME/Android/Sdk" \
./gradlew testDebugUnitTest assembleDebug --no-daemon
```
