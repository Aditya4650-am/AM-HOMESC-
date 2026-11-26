# HOMESCAPES TOOL — Android Edition

Native Kotlin / Jetpack Compose port of the Windows save studio. Same licence
keys, same backend, same save engine, same workflow — rebuilt as a real Android
application for **VPhoneOS (rooted)** and **rooted emulators such as MEmu**.

```
android/
├─ app/src/main/java/com/homescapestool/app/
│  ├─ MainActivity.kt               Compose host
│  ├─ engine/                       save engine (port of src/engine/*.ts)
│  │  ├─ ContainerCodec.kt          XOR container + per-install key recovery
│  │  ├─ JsonSpan.kt                byte-level JSON scanner (never re-serializes)
│  │  ├─ SaveGame.kt                span patcher, staged writes, create-on-write
│  │  ├─ Integrity.kt               CeReas_R1 (C=) / R4 (V:) re-derivation
│  │  └─ Catalog.kt                 field catalog
│  ├─ device/
│  │  ├─ RootShell.kt               su execution, binary-safe, timeouts
│  │  └─ GameFiles.kt               pull / push / backup / restore / relaunch
│  ├─ data/LicenseRepository.kt     same key system as the EXE
│  └─ ui/                           theme, components, screens, view model
├─ app/src/test/                    JVM engine parity tests
└─ app/src/androidTest/             on-device tests (real save, real licence)
```

## Build

Requirements: JDK 17+ (tested on 21), Android SDK with platform 34 and
build-tools 34, Gradle 8.7.

```bash
cd android
# local.properties -> sdk.dir=<your Android SDK>
gradle assembleDebug          # debug APK (allows cleartext for local testing)
gradle assembleRelease        # release APK (HTTPS only, signed)
```

Release signing reads `android/keystore.properties` (git-ignored):

```
storeFile=/absolute/path/to/release.jks
storePassword=…
keyAlias=…
keyPassword=…
```

## Install

```bash
adb install -r app/build/outputs/apk/release/app-release.apk
adb shell am start -n com.homescapestool.app/.MainActivity
```

The device must be **rooted** (`su` granting uid 0) and Homescapes opened at
least once so `/data/data/com.playrix.homescapes/SaveGame.db` exists.

## What it does

- **Login** — `HS-XXXXX-…` keys against the same backend the PC tool uses
  (`POST /api/license/activate`, token sent as `x-hs-token`,
  `GET /api/license/verify`). Plan, expiry, device limit and revocation are all
  decided server-side. Auto-resume on launch, sign-out in Settings.
- **Dashboard** — live account name, level, coins, star balance, match-3 level,
  lives, integrity state, device/root/game status.
- **Editor** — account, profile and booster fields; every value is the real
  number read from the save. Staged changes are highlighted.
- **Save** — reload, backup, restore, apply & push.
- **Logs** — every operation, newest first.

### Push safety (identical to the EXE)

1. `am force-stop com.playrix.homescapes`
2. snapshot the pre-edit file to `SaveGame.db.hcsbak`
3. `cp` the new bytes over the save, `chmod 600` (inode kept → owner preserved)
4. verify the written size equals the payload size
5. relaunch

Edits are byte splices — the save is **never re-serialized**. `Properties.level`
(the field the in-game Profile draws) is created on write when absent. Before
touching the device the output container is decoded again and every numeric
edit is re-read; a mismatch aborts the push.

## Testing performed (28 Nov 2026)

Environment: **MEmu instance 0 (Android 9, API 28, x86_64), root granted**,
Homescapes installed, save present.

| Test | Result |
|---|---|
| Build debug + signed release | pass |
| `testDebugUnitTest` — 8 engine cases (plain JSON, create-on-write, two creates per parent, R1/R4 re-derive, u32 star math, 240 KB XOR round-trip through a recovered 731-byte key, junk refused, Playrix empty-value preserved) | 8/8 pass |
| `connectedDebugAndroidTest` — root probe | pass |
| on-device: pull real 728 KB save, decode (per-install key recovered), edit `Properties.coins` + `Properties.level`, re-encode, re-decode, verify values | pass |
| on-device: `activate` → token → `verify` against a real deployment (same server), plan `month`, device registered | pass |
| on-device: unknown key refused by the server | pass |
| UI: login screen, invalid-key error, unreachable-server error | pass |
| UI: auto-resume with a valid session → dashboard | pass |
| UI: load live save through root → name `ZENITSU491`, level 40, coins 127 899, stars 999, match-3 41, lives 5 | pass |
| UI: stage `Properties.coins = 500000` → Apply & Push | pass |
| Independent check of the written device file with the **PC engine** | `coins 500000`, `level 40`, `LID_Lvl 41`, container re-encoded, name intact |
| Release APK launch against the hosted backend | pass — `SERVER ONLINE`, no crash |

Bugs found and fixed **by these tests**:
- licence HTTP ran on the main thread → `NetworkOnMainThreadException`
  (network moved to `Dispatchers.IO`).
- `CeReas_R4` was written as `V=` instead of `V:` (would have broken the star
  mirror); caught by the JVM test.
- staged values were invisible to reads, so mirrors were derived from the old
  numbers; fixed with a staged-value overlay.

## Limitations / not yet done

- **In-game visual confirmation on this MEmu instance is blocked** by the game's
  own "Update Required!" gate (server-driven, appears before the home screen).
  The written save was verified byte-level and through the app instead.
- **VPhoneOS was not tested**: there is no VPhoneOS device available on this PC.
  The root path it needs (`su -c`) is the one tested on MEmu; a real VPhoneOS
  pass still has to be run on your phone.
- Feature set today: account/profile/booster editing, save management.
  Cards, cosmetics, season pass (MAX_GP), IGG clone, fresh start and the owner
  panel are **not ported yet**.
- adb's IME mangles typed characters on this emulator, so the login *typing*
  was verified through the same code path in an instrumented test rather than
  by keyboard input.

## Security notes

- Root is used only to read/write the game's own save file and to stop/start
  the game.
- The licence token is an opaque server-sealed blob; no key, secret or
  credential is stored or hardcoded in the app.
- Release builds do not allow cleartext HTTP; only debug builds do, so they can
  be tested against a local instance of the same backend.
