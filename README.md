# Hazelwick Pantry Rewards (Kotlin, Jetpack Compose)

A native Android stamp-card loyalty app for a small cafe. Customers hold a digital stamp card and a member code. Staff at the till credit stamps and redeem one-time codes. The owner sees the numbers.

Portfolio demo. The brand "Hazelwick Pantry" is fictional, an invented compound ("hazel" + "wick"), and every person in the data is fake (example.com addresses only). It should be searched for trademark conflicts before any public release.

The product rules, brand tokens and API contract come from the shared spec in `D:\portfolio-apps\spec` (SPEC.md, BRAND.md, API.md, seed.json). The same spec drives the Flutter, Next.js and React Native builds.

## Stack

- Kotlin 2.5.0, Jetpack Compose (BOM 2026.02.01), Material 3 themed with the brand tokens
- MVVM: `ViewModel` plus `StateFlow`, Navigation Compose
- Repository interface with two implementations:
  - `LocalRepository` (default): fully offline from `seed.json` in assets, persisted with Jetpack DataStore
  - `RemoteRepository`: Retrofit 3 + kotlinx.serialization against the endpoints in API.md, base URL configurable, off by default
- kotlinx.serialization, kotlinx.coroutines, ZXing core (QR on the code sheet)
- Fonts bundled from Google Fonts' official repository under the SIL Open Font License (see `licenses/`): Fraunces, Nunito Sans, JetBrains Mono
- Android Gradle Plugin 9.5.3, Gradle 9.9.3 (wrapper), JDK 17, compileSdk 36, minSdk 26

## How it works offline

On first launch `seed.json` is loaded, every timestamp is shifted by (now minus the seed anchor, 2026-12-06) so specials stay live, and members flagged `birthdayThisMonth` get their date-of-birth month set to the current month in the shop timezone (America/Chicago). The result is stored in DataStore, and every change (claims, stamps, redemptions) is saved there. "Reset demo data" in the demo settings sheet restores the seed, rebased to now.

The business rules (SPEC section 4) live in one pure Kotlin object, `domain/Rules.kt`, with no Android dependencies: code formats and generation, balance and rewards, special status, birthday treat, duplicate-stamp guard (2 minutes), undo window (10 minutes), owner numbers, time formatting. Error tokens and friendly texts match SPEC 4.8.

## Use server (optional)

The demo settings sheet (Welcome, Sign in, Rewards, Till and Owner screens) has a "Use server" switch and a server address field. It is off by default, and while it is off no network call is ever made. Turning it on signs you out and routes every call through `RemoteRepository` (default address `http://10.0.2.2:3000`, the host machine as seen from the Android emulator; cleartext HTTP is allowed so a local dev server works).

## Build

Command line only, no Android Studio. Requirements: JDK 17 and the Android SDK (platform 36, build-tools 36.0.0).

```
set JAVA_HOME=D:\dev\jdk17
set ANDROID_HOME=D:\dev\android-sdk
set GRADLE_USER_HOME=D:\dev\.gradle
gradlew.bat testDebugUnitTest
gradlew.bat assembleDebug
gradlew.bat lintDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. `local.properties` (ignored by git) should contain `sdk.dir=D\:/dev/android-sdk`, or set `ANDROID_HOME`.

Unit tests cover the business rules (`RulesTest`), the offline repository end to end (`LocalRepositoryTest`) and every ViewModel (`ViewModelTest`).

## Screens (7 MVP)

1. Welcome: wordmark, headline from settings, "Join the club" and "I already have an account"
2. Sign in (demo role picker): customer (expands to the seeded members, Ava Demo first), staff, owner; the session persists across launches
3. Card: greeting, stamp card with drop-in animation and a "Reward ready" state, active specials carousel, last 5 activities, pull to refresh
4. Rewards: stat tiles, "Redeem reward", birthday treat in the birthday month, "Your codes" with the code sheet (large code plus QR), full history
5. Special detail: image tile, status, availability, claim or view code, works as a deep link (`hazelwick://special/spc_001`) even when signed out
6. Till (staff): look up a member by code (spaces optional) or a reward, birthday or special code; credit 1 to 10 stamps, undo the last stamp, duplicate and undo confirmation dialog, mark a code as redeemed
7. Owner Numbers: members, new this week, active in 30 days, stamps today, 7 and 30 days, redeemed counts; other owner tabs are shown disabled as "Skipped in demo"; "Open till" link

Stretch screens (Present, Profile, owner Staff, Specials, Rewards settings, Activity, Customers) are not built.
