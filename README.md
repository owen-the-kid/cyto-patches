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

```bash
reseam bundle keygen --out ~/.reseam/bundle-signing.key   # once
./gradlew bundle                                           # -> build/reseam/cyto-patches.reseam
```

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

<!-- patches:start -->

### `com.room8.Cyto`

| Patch | What it does |
|---|---|
| Fix purchase crashes | Stops the game crashing when it shows a purchase prompt, and disables the defunct Google Play billing setup. Purchases still do not work. |
| HD textures | Loads the 2x hd folder instead of sd, at 2x scale. Needs the hd folder from your Cyto assets. |
| Hide New World and Facebook cards | Removes the Coming Soon world card, the Join Cyto on Facebook card, and the Facebook popup after level 21. |
| Modern Android support | Targets Android 14 and newer, lifts the Android 4.3 install cap, and fixes launch and notification crashes on current Android. |
| Remove dead ad and analytics SDKs | Turns off Chartboost, Flurry and Facebook event logging. Their servers no longer exist and they can crash the game between levels. |
| Story memories 4 and 5 | Turns the last two story slots into real memories that unlock at 240 and 340 memory fragments, with the original text. Memories now unlock at 15, 80, 140, 240 and 340. |
| Use the whole screen | Hides the system bars with sticky immersive mode and draws into the notch or camera cutout. |
| WAV audio | Loads the wav folder instead of m4a. Needs the wav folder from your Cyto assets. |
| World 4 | Adds the fourth world, replacing the Coming Soon card, and installs your pack 4 level files. |

<!-- patches:end -->

The list above is generated from the built bundle on every release. These patches are **off by default** because they
need a folder you choose: *HD textures*, *WAV audio* and *World 4*.

## Automation

| Workflow | Runs on | Does |
|---|---|---|
| `ci` | pull requests, pushes to branches other than `main` | builds and signs the bundle with a throwaway key, checks every patch is in it, uploads it as an artifact |
| `release` | push to `main` that changes patch code, **Run workflow** button, or a pushed `v*` tag | builds with your real key, tags the next version, publishes the release and `patches.json`, refreshes the patch list above |

**One-time setup**

1. Create the GitHub repository and push this project to it.
2. Create the signing key and upload it as a secret (needs the `gh` CLI): `scripts/setup-signing.sh`, or on Windows
   `.\scripts\setup-signing.ps1`. Back the key file up.
3. Push to `main`. Version `v1.0.0` is tagged and released automatically; every later push that changes
   `apps/`, `manifest.toml`, `settings.gradle.kts` or `gradle/` releases the next patch version.

Other ways to release: Actions > release > Run workflow and pick patch, minor or major, or push a tag yourself
(`git tag v1.2.0 && git push origin v1.2.0`). Add `[skip release]` to a commit message to push to `main` without
releasing. Dependabot keeps the pinned action versions current; the Reseam plugin version is bumped by hand.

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
