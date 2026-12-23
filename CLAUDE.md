# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

Kotlin Multiplatform + Compose Multiplatform app targeting Android and iOS. UI is shared: a single `App()` composable in `shared/commonMain` is rendered by both platforms. Package: `com.padma.kmplistdemoapp`.

## Commands

- Build Android debug APK: `./gradlew :androidApp:assembleDebug`
- Android (JVM host) tests for shared code (runs `commonTest` + `androidHostTest`): `./gradlew :shared:testAndroidHostTest`
- iOS simulator tests (runs `commonTest` + `iosTest`, macOS only): `./gradlew :shared:iosSimulatorArm64Test`
- Single test: append `--tests "com.padma.kmplistdemoapp.SharedCommonTest"` (or `...SharedCommonTest.example` for one method) to either test task
- Android instrumented tests (needs a running device or emulator): `./gradlew :shared:connectedAndroidDeviceTest`
- CI: GitHub Actions in `.github/workflows/ci.yml`. The Android job (debug APK + `testAndroidHostTest`, APK uploaded as an artifact) runs on every push and pull request; the iOS job (unsigned simulator build of `iosApp` with `xcodebuild`) runs only on pull requests to `main`. Both use Azul Zulu JDK 21, matching `gradle/gradle-daemon-jvm.properties`.
- iOS app: open `iosApp/iosApp.xcodeproj` in Xcode and run; the Xcode build invokes Gradle to produce the `Shared` framework.

No lint/formatter is configured beyond `kotlin.code.style=official`.

## Architecture

- **`shared/`** — KMP library using the new `com.android.kotlin.multiplatform.library` plugin (AGP 9), so Android config lives inside the `kotlin { android { ... } }` block, not a top-level `android {}` block. Test source sets are `androidHostTest` (JVM unit tests) and `androidDeviceTest` (instrumented), not the legacy `test`/`androidTest`.
  - `commonMain` holds the shared Compose UI (`App.kt`) and business logic. Platform-specific behavior uses `expect`/`actual` (e.g. `getPlatform()` in `Platform.kt` with `Platform.android.kt` / `Platform.ios.kt`).
  - Compose resources live under `shared/src/commonMain/composeResources` and are accessed via the generated `kmplistdemoapp.shared.generated.resources.Res` class.
  - `iosMain/MainViewController.kt` exposes `MainViewController()` wrapping `App()` in a `ComposeUIViewController`.
  - iOS framework is static, named `Shared` (targets `iosArm64`, `iosSimulatorArm64`).
- **`androidApp/`** — thin Android application; `MainActivity` just calls `setContent { App() }`.
- **`iosApp/`** — thin SwiftUI shell; `ContentView.swift` imports `Shared` and hosts `MainViewControllerKt.MainViewController()` via `UIViewControllerRepresentable`.

New features should generally go in `shared/commonMain`; the platform app modules are entry points only.

## Dependencies

All versions are managed in `gradle/libs.versions.toml` (Kotlin 2.5, Compose Multiplatform 1.13, AGP 9.3, compile/target SDK 37, min SDK 24, JVM target 11). Lifecycle ViewModel/runtime-compose are already on the `commonMain` classpath. Gradle configuration cache and build cache are enabled.

## Secrets

- Never commit API keys, tokens, passwords, `local.properties`, `.env` files or signing files (Android keystores `*.jks`/`*.keystore`, Apple `*.p12`/`*.p8` certificates and keys, `*.mobileprovision` profiles). `.gitignore` blocks these patterns; never force-add them.
- CI secrets go in GitHub under **Settings → Secrets and variables → Actions** and are read in workflows as `${{ secrets.NAME }}`. Never print them in logs, even transformed (base64, split). Workflows on pull requests from forks don't receive secrets.
- Local secret values go in `local.properties` (ignored) or environment variables, never in tracked source or Gradle files.
- The repo is public. GitHub secret scanning and push protection are enabled, but check staged files before every commit anyway.

## Needed Later

Keep this list current: whenever you recommend something the user should add or set up later, add it here in the same turn, and remove items once they are done.

- **Run on a physical iPhone:** sign in to Xcode with an Apple ID, choose a team, and set `TEAM_ID` in `iosApp/Configuration/Config.xcconfig` (currently empty; this Mac has no code-signing certificate). Not needed for simulators.
