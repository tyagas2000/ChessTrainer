# Privacy Policy — ChessTrainer

**Last updated:** January 1, 2027

**ChessTrainer** is designed as a fully offline, privacy-first chess training and analysis application.

## 1. Data Collection and Sharing

ChessTrainer does **not** collect, transmit, sell, or share any personal data. Specifically, the app does **not** use or include:

- User accounts or sign-in systems
- Analytics or usage telemetry SDKs
- Crash reporting services
- Advertising SDKs or Advertising IDs
- Location tracking or device fingerprinting
- Third-party cloud storage or remote backend servers

## 2. Local On-Device Storage

All user data generated inside ChessTrainer is stored exclusively on your device using Android's local Room SQLite database:

- Saved games and Game Review analyses
- Puzzle history, rating, streak, and Puzzle Rush personal bests
- Opening repertoire lines and spaced-repetition review deck cards
- Endgame drill progress and Vision trainer records
- App preferences (theme, board theme, language, sound, haptics, engine settings)

Uninstalling the app or clearing its app storage removes this local data from your device. Android's standard OS backup behavior applies according to your device settings (`android:allowBackup="true"`).

## 3. Network Permission & Optional TCP UCI Engines

ChessTrainer declares the `android.permission.INTERNET` permission **solely** for an optional power-user feature in the **Engines** tab: connecting to a user-configured **TCP UCI chess engine** (for example, a local engine exposed on `127.0.0.1:<port>` via Termux `socat`).

- The app never initiates any network connection on its own.
- No telemetry, game data, or user information is ever sent to the developer or any external server.
- Connections occur strictly to the host and port explicitly entered by the user.

## 4. Bundled Data & Engines

All bundled chess engines (`tyagas`, `Stockfish`, `Weiss`) and the puzzle/opening database (`chess_data.db`) run locally on your device without network access. See [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) for license details.

## 5. Children's Privacy

Because ChessTrainer does not collect any personal information from anyone, it is safe for users of all ages, including children.

## 6. Contact

If you have questions or concerns about this Privacy Policy, please open an issue at:

- <https://github.com/tyagas2000/ChessTrainer/issues>

---

## Türkçe Özet (Turkish Summary)

**Son güncelleme:** 1 Ocak 2027

- **ChessTrainer** tamamen çevrimdışı (offline-first) çalışır.
- Hiçbir kişisel veri, analitik, telemetri, çökme raporu, reklam kimliği veya konum bilgisi **toplanmaz ve paylaşılmaz**.
- Oyun geçmişi, bulmaca reytingi/ilerlemesi, tekrar destesi, açılış repertuvarı ve uygulama ayarları **yalnızca cihazınızın yerel depolamasında** tutulur.
- `INTERNET` izni yalnızca kullanıcının isteğe bağlı olarak **Motorlar** sekmesinde kendi girdiği özel/yerel TCP UCI motor adresine (ör. `127.0.0.1:<port>`) bağlanmak için kullanılır; uygulama kendiliğinden hiçbir dış sunucuya bağlanmaz.
- İletişim için: <https://github.com/tyagas2000/ChessTrainer/issues>
