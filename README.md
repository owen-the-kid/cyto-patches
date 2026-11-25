# Cyto patches for Reseam

A [Reseam](https://reseam.app) patch bundle for **Cyto's Puzzle Adventure** (`com.room8.Cyto`, the 1.0 Android 2.3.3 build).
It reproduces, on the original APK, everything done in the hand-rebuilt APKs: modern Android support, HD art, WAV audio,
World 4, the two extra story memories, and removal of the dead ad / Facebook bits.

> **Status:** written against the Reseam docs and checked as far as this environment allowed (see *What was verified*).
> It has **not** been built into a `.reseam` file or run on a device, because the Gradle/Android SDK toolchain was not
> reachable. Expect to fix small things on the first `./gradlew bundle`.

## What you need

- The **original Cyto APK** (`com.room8.Cyto`). A decompiler export is not an APK.
- Your Cyto asset folders, used by the opt-in patches: `hd/`, `wav/` and the pack-4 level folder (`level_4_*.plist`).
  Nothing from the game is stored in this bundle.
- To build: JDK 17, the Android SDK (`ANDROID_HOME`), and the `reseam` CLI matching the plugin version in
  `settings.gradle.kts` (or run `reseam bundle init` and copy `apps/cyto/` into the new project).

## Build

```powershell
.\\reseam.exe bundle keygen --out "$HOME\\.reseam\\bundle-signing.key"  # once
.\\gradlew.bat bundle                                               # -> build/reseam/cyto-patches.reseam
```

If your downloaded file is still named `reseam-windows-x64.exe`, you can keep that name;
the Windows Gradle wrapper detects it automatically.

## Use

```bash
reseam patch Cyto.apk --bundle build/reseam/cyto-patches.reseam --trust <public key> \
  --enable "HD textures"        --option "HD textures.hdFolder=/path/to/hd" \
  --enable "WAV audio"          --option "WAV audio.wavFolder=/path/to/wav" \
  --enable "World 4"            --option "World 4.levelsFolder=/path/to/4" \
  --output cyto-patched.apk
```

Or add the bundle in Reseam Manager and pick the folders on the phone.

## Patches

| Patch | On by default | What it does |
|---|---|---|
| Modern Android support | yes | `targetSdk` 34, removes the Android 4.3 install cap, `exported` flags, immutable `PendingIntent`s, stores `resources.arsc` uncompressed |
| Remove dead ad and analytics SDKs | yes | Chartboost, Flurry and Facebook event logging become no-ops |
| Fix purchase crashes | yes | The game's purchase callbacks never linked to the native library (wrong class name). Fixed, and the dead Play billing setup is disabled. Purchases still do not work |
| Use the whole screen | yes | Sticky immersive mode and drawing into display cutouts |
| Story memories 4 and 5 | yes | Last two story slots become real memories at 240 / 340 fragments; thresholds become 15 / 80 / 140 / 240 / 340 |
| Hide New World and Facebook cards | yes | Removes the Coming Soon card, the Join Cyto on Facebook card and the level-21 Facebook popup |
| HD textures | no | `sd` -> `hd` at 2x scale. Needs the `hd` folder |
| WAV audio | no | `m4a` -> `wav`, stored uncompressed. Needs the `wav` folder |
| World 4 | no | Adds the fourth world to `Levels.plist` and installs your level files. Option: fragments needed (default 140) |

## Native edits

Several patches edit `lib/armeabi-v7a/libCyto.so` by offset. Each edit first checks the bytes it expects and fails the
patch if they differ, so a different build of the library is refused instead of corrupted.

## What was verified

- The patch module type-checks against stand-ins written from the documented API, and all three extensions compile
  against `android.jar` (API 36). The stand-ins are **not** the real API, so this catches Kotlin mistakes but not API mismatches.
- The extension in `com.room8.test.android` compiles to four `public static native` methods whose names and descriptors
  match the symbols `libCyto.so` exports.
- The plist edits and native edits were run on the real game files. The resulting library is byte-identical, and the
  plists are equivalent, to the APK built by hand and tested earlier.

## Known risks

- Reseam API details only seen in the docs, not run: `addMethod` plus `callSuper` for `onWindowFocusChanged`,
  `redirectCalls` onto the private native methods, `pathOption` listing and reading files, and extension classes keeping
  their package names (the JNI fix depends on `com.room8.test.android.PurchaseManager` being unchanged).
- Android 17 behaviour and the 32-bit-only native library are the same limits as the hand-built APKs.

License: AGPL-3.0-or-later (from the template).
