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
│  │  ├─ JsonParser.kt              value reader for tagged {"t","v"} wrappers
│  │  ├─ SaveGame.kt                span patcher, staged writes, append/create
│  │  ├─ Integrity.kt               CeReas_R1 (C=) / R4 (V:) re-derivation
│  │  ├─ CardAlbum.kt               card album + grant planner
│  │  ├─ SeasonTicket.kt            season discovery + MAX GP
│  │  ├─ Cosmetics.kt / Data.kt     frames, styles, badges, titles, avatars
│  │  ├─ CloneEngine.kt             IGG content clone + opt-in progression
│  │  └─ Catalog.kt                 field catalog
│  ├─ device/
│  │  ├─ RootShell.kt               su execution, binary-safe, timeouts
│  │  └─ GameFiles.kt               pull / push / backup / restore / delete
│  ├─ data/
│  │  ├─ LicenseRepository.kt       same key system as the EXE
│  │  └─ OwnerApi.kt                owner console (issue/list/revoke)
│  └─ ui/                           theme, components, screens, view model
├─ app/src/test/                    JVM engine parity tests (21)
└─ app/src/androidTest/             on-device tests (9)
```

## Build

Requirements: JDK 17+ (tested on 21), Android SDK platform 34 + build-tools 34,
Gradle 8.7.

```bash
cd android
# local.properties -> sdk.dir=<your Android SDK>
gradle assembleDebug          # debug APK (cleartext allowed, for local testing)
gradle assembleRelease        # release APK (HTTPS only, signed)
gradle testDebugUnitTest      # 21 engine tests
gradle connectedDebugAndroidTest   # 9 on-device tests (needs root + the game)
```

Release signing reads `android/keystore.properties` (git-ignored).

## Install

```bash
adb install -r app/build/outputs/apk/release/app-release.apk
adb shell am start -n com.homescapestool.app/.MainActivity
```

The device must be **rooted** (`su` granting uid 0) and Homescapes opened at
least once.

## Features

| Screen | What it does |
|---|---|
| **Login** | `HS-XXXXX-…` keys against the same backend as the PC tool (`/api/license/activate` → opaque token in `x-hs-token` → `/verify`). Auto-resume, sign-out. |
| **Dashboard** | Live account name, level, coins, star balance, match-3 level, lives, integrity state, device/root/game status. |
| **Editor** | Account, profile and booster fields; every value is the real number read from the save; staged edits highlighted. |
| **Tools** | Entry to every feature below. |
| **IGG Account Clone** | Whole-home content transplant from the bundled IGG account (rooms, designs, garden, characters, avatars, costumes, albums). Optional tick also copies level / match-3 level / coins / stars, with the coin clamp and jump warnings. |
| **Cards** | All 150 cards / 15 sets with per-set colours; pick any, 1–4 copies, send to the album. A second mode lists the account's **friends** (read from `UserProfileFriendsStorage`) and delivers cards to them through Playrix's real **SaveBox** flow. |
| **Cosmetics** | 176 avatars, 14 frames, 8 styles, 14 badges, 24 titles — grant + equip from the real catalog, drawn with the shipped game artwork where the pack has it (frames/styles/badges) and branded monogram tiles where it does not. |
| **Season Pass** | Season discovered from `GameModifiers` (never hard-coded); MAX GP writes 10,000 points + the GoldenTicket flag. |
| **Owner Console** | Owner passcode → issue / list / revoke keys through the same endpoint as the desktop Owner tab. |
| **Save** | Reload, backup, restore, apply & push. |
| **Fresh Start** | Copies the three save files into app storage, deletes them, relaunches the game. |
| **Console** | iOS-style terminal with traffic lights, monospace feed, coloured level tags and a blinking cursor. |

### Design

Premium dark studio theme: glass cards with accent gradients, real game art
(crown, coins, stars, booster packs, nav glyphs, cosmetic frames/styles/badges),
two-column stat cards on the dashboard and editor, big **Connect / Save / Push**
action tiles, and the console terminal. All touch targets are Material-3 sized;
the layout is width-capped for tablets and scrolls on phones.

### Push safety (identical to the EXE)

1. `am force-stop com.playrix.homescapes`
2. snapshot the pre-edit file to `SaveGame.db.hcsbak`
3. `cp` the new bytes over the save, `chmod 600` (inode kept → owner preserved)
4. verify the written size equals the payload size
5. relaunch

Every feature goes through ONE pipeline: pull fresh bytes → plan → apply ops →
re-derive R1/R4 → commit → **decode the output again** → push → reload. Edits
are byte splices; the save is never re-serialized.

## Testing performed (28 Nov 2026)

Environment: **MEmu (Android 9, API 28), root granted**, Homescapes installed.

**JVM engine tests — 21/21 pass**
- codec: plain JSON, XOR round-trip through a recovered 731-byte key (240 KB),
  junk refused, Playrix empty values preserved
- save: create-on-write, dotted-literal keys, multiple appends into one array,
  staged-value overlay
- integrity: R1/R4 re-derivation, u32 star math
- cards: bump + append + derived set progress, stock cap, 3 appends in one batch
- season: discovery, MAX GP write, idempotency, RemoteGroup refused
- cosmetics: avatar flags + equip, frame wrapper materialization, style
  `NewItems` mirroring, unknown id refused
- clone: whole-root transplant, progress kept out, opt-in progression with clamp,
  progression root refused, splice into an existing object

**On-device tests — 9/9 pass**
- root probe; live save decode/edit/re-encode/verify
- real `activate` → token → `verify`; unknown key refused
- cards planner on the live album (append lands in memory)
- clone planner against the real save with the bundled 4.5 MB donor
- clone progression clamps on real values
- cosmetics grant/equip on the live profile
- season discovery on the live `GameModifiers`

**Bugs caught by these tests and fixed**
- licence HTTP on the main thread → `NetworkOnMainThreadException`
- `CeReas_R4` written as `V=` instead of `V:` (would have broken star mirrors)
- staged values invisible to reads, so mirrors were derived from stale numbers
- appending three cards to an empty array produced `}{` without a comma
- `create()` split dotted-literal keys (`Currency.XPoints.amount`) into nested
  objects; it now finds the deepest existing parent

**Real writes through the UI, checked afterwards with the desktop engine**

| Action | Result on the device save |
|---|---|
| Cards: send card 5 + card 1, 1 copy | `card_05` appended as row 52 with stock 1; `card_01` stock 2→3; `set_01.lastSeenProgress` re-derived to 9 |
| IGG Account Clone (content only) | RoomDesign 0→145, Avatars 0→404, PhotoAlbums 42→1611, StepsState 0→2603, Characters 285→3110, garden 7→67 — while `name/level/coins` stayed `tesths / 40 / 25300` and the cards album survived |
| Reload after each push | app re-read the device and showed the new values |

| Friends + send | Result |
|---|---|
| Friends read from the live save | 3 friends: `chbv` (level 1), `Huy` (20001), `Zenitsu` (656) |
| Send card 01 to `chbv` via Playrix SaveBox | **"Done — sent 1 of 1"**, logged in the console with the registered sender (`tesths · level 41 · Pj1aSFVLHv`) |
| Failure surface | each failed (card, friend) pair is listed in the panel and the console; 403 cadence is retried, 401 is not |

The clone pushed 434 KB → 627 KB, the game accepted it and relaunched, and the
pre-clone file was kept at `SaveGame.db.hcsbak` (434,738 bytes).

## Known limitations

- **Sending cards to friends is a live Playrix call.** It needs internet, the
  device advertising id (root), and the recipient's city to still exist. The
  app reports every rejection instead of claiming success.
- **In-game visual confirmation is blocked on this MEmu instance** by the
  game's own "Update Required!" gate (server-driven, before the home screen).
  Writes are verified byte-level and by re-reading through the app instead.
- **VPhoneOS has not been tested**: no VPhoneOS device is available here. The
  root path it needs is the one proven on MEmu.
- Items the art pack does not cover (avatars, titles, one frame) use a branded
  monogram tile rather than a fake game icon.
