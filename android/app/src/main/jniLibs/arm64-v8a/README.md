# ARM64 (`arm64-v8a`) UCI Motor İkili Dosyaları (16 KB Hizalı)

Bu klasördeki tüm UCI ikilileri **Android 15+ 16 KB bellek sayfası (`Align = 0x4000`)** uyumlu olarak derlenmelidir:
- `libtyagas.so` — Özel Rust + NEON `KB8 + OB8 512x2` NNUE motoru (`~/Chessbot`, **tyagas 8.0**, GPLv3)
- `libstockfish.so` — Resmi Stockfish C++ NNUE motoru (gömülü ağ ile, `UCI_LimitStrength` / `UCI_Elo` destekli, GPLv3)
- `libweiss.so` — Hafif ve hızlı açık kaynak C UCI motoru (Weiss, GPLv3)

## `libtyagas.so` Derleme (`bash`)

```bash
set -e
export NDK_BIN="$HOME/Android/Sdk/ndk/27.2.12479018/toolchains/llvm/prebuilt/linux-x86_64/bin"
export JNI_DIR="$HOME/ChessTrainer/android/app/src/main/jniLibs/arm64-v8a"
rustup target add aarch64-linux-android
CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER="$NDK_BIN/aarch64-linux-android26-clang" \
RUSTFLAGS="-C link-arg=-Wl,-z,max-page-size=16384 -C link-arg=-Wl,-z,common-page-size=16384" \
cargo build --release --manifest-path "$HOME/Chessbot/Cargo.toml" --target aarch64-linux-android
cp "$HOME/Chessbot/target/aarch64-linux-android/release/tyagas" "$JNI_DIR/libtyagas.so"
"$NDK_BIN/llvm-strip" "$JNI_DIR/libtyagas.so"
readelf -lW "$JNI_DIR/libtyagas.so" | grep LOAD
```

## `libtyagas.so` Derleme (`fish`)

```fish
set -x NDK_BIN "$HOME/Android/Sdk/ndk/27.2.12479018/toolchains/llvm/prebuilt/linux-x86_64/bin"
set -x JNI_DIR "$HOME/ChessTrainer/android/app/src/main/jniLibs/arm64-v8a"
rustup target add aarch64-linux-android; and \
env CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER="$NDK_BIN/aarch64-linux-android26-clang" \
    RUSTFLAGS="-C link-arg=-Wl,-z,max-page-size=16384 -C link-arg=-Wl,-z,common-page-size=16384" \
    cargo build --release --manifest-path "$HOME/Chessbot/Cargo.toml" --target aarch64-linux-android; and \
cp "$HOME/Chessbot/target/aarch64-linux-android/release/tyagas" "$JNI_DIR/libtyagas.so"; and \
"$NDK_BIN/llvm-strip" "$JNI_DIR/libtyagas.so"; and \
readelf -lW "$JNI_DIR/libtyagas.so" | grep LOAD
```

## `libstockfish.so` & `libweiss.so` Derleme Özeti
- **Stockfish:** `make -j6 build ARCH=armv8 COMP=ndk COMPCXX="$NDK_BIN/aarch64-linux-android26-clang++" EXTRACXXFLAGS="-fPIE" EXTRALDFLAGS="-pie -Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384"` (`-static-libstdc++` ile yalnızca `libc.so`, `libm.so`, `libdl.so` bağlanır).
- **Weiss:** API 26 uyumu için `transposition.c` içinde `posix_memalign(&ptr, 64, bytes)` kullanılıp `$NDK_BIN/aarch64-linux-android26-clang -std=gnu11 -O3 -DNDEBUG -fPIE -pie -Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384 ... -lm -o libweiss.so` ile derlenir.

Tüm `.so` dosyalarında `PT_LOAD` segmentlerinin `0x4000` (16384 bayt) hizalı olduğu `readelf -lW` / `llvm-readobj --program-headers` ile doğrulanır.
