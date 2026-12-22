# Learnings

## KMP project structure for an Android developer (2026-12-21)

**Question:** Explain this project's structure to an Android developer who is new to KMP. What are commonMain, androidMain, iosMain and iosApp for? Show me where the Android app and the iOS app each start, and how both reach the shared Compose UI.

### The project in one sentence

Think of `shared/` as an **Android library module that also compiles for iOS**. Both apps are thin wrappers that open the same `App()` composable.

```
KmpListDemoApp/
├── androidApp/            ← a normal Android app module (Gradle)
├── iosApp/                ← a normal Xcode project (not Gradle)
└── shared/                ← the KMP module: UI + logic, built for both platforms
    └── src/
        ├── commonMain/    ← code for both platforms
        ├── androidMain/   ← code that only runs on Android
        ├── iosMain/       ← code that only runs on iOS
        ├── commonTest/  androidHostTest/  androidDeviceTest/  iosTest/
```

### What each folder is for

In KMP, a folder under `src/` is a **source set**: a group of files compiled for certain platforms only.

| Folder | Runs on | What can it use? | In this project |
|---|---|---|---|
| `commonMain` | Android **and** iOS | Only Kotlin and multiplatform libraries (Compose Multiplatform, lifecycle…). **No `android.*`, no Java APIs, no iOS APIs.** | The UI (`App.kt`), `Greeting`, `sayHello` |
| `androidMain` | Android only | Everything you know: `android.*`, `Context`, Java libraries | `Platform.android.kt`, which reads `Build.VERSION.SDK_INT` |
| `iosMain` | iOS only | Apple frameworks, called from Kotlin (`platform.UIKit.*`, `platform.Foundation.*`) | `Platform.ios.kt` (uses `UIDevice`), `MainViewController.kt` |
| `iosApp` (top level) | iOS only | Swift and SwiftUI | The iOS app itself. **Not a source set**, just an Xcode project. |

Code goes into `commonMain` by default. Move it to `androidMain` or `iosMain` only when it needs a platform API.

### How common code calls platform code: `expect` / `actual`

`commonMain` can't call `Build.VERSION` directly. Instead it declares what it needs, and each platform supplies the answer:

```kotlin
// commonMain/Platform.kt:7
expect fun getPlatform(): Platform                         // "each platform must provide this"

// androidMain/Platform.android.kt:9
actual fun getPlatform(): Platform = AndroidPlatform()     // "Android 37"

// iosMain/Platform.ios.kt:9
actual fun getPlatform(): Platform = IOSPlatform()         // "iOS 27.3"
```

`Greeting.kt:4` calls `getPlatform()` from common code. The compiler picks the right `actual` for each platform. That's why the button shows "Hello, Android 37!" on Android and "Hello, iOS 27.3!" on iOS. For larger cases you can also use a common interface with platform implementations, much like dependency injection.

### Where the Android app starts

This part is ordinary Android:

1. `androidApp/src/main/AndroidManifest.xml:13`: the launcher activity is `.MainActivity`.
2. `androidApp/src/main/kotlin/com/padma/kmplistdemoapp/MainActivity.kt:15-16`:
   ```kotlin
   setContent {
       App()          // ← comes from :shared
   }
   ```
3. `App()` is available because `androidApp/build.gradle.kts:14` has `implementation(project(":shared"))`, just like any library module.

On Android, `shared` builds as a regular Android library (AAR-like), and `commonMain` and `androidMain` compile together into it.

### Where the iOS app starts

1. `iosApp/iosApp/iOSApp.swift:3`: `@main` is the entry point, iOS's equivalent of the launcher activity. It shows `ContentView()` (line 7).
2. `iosApp/iosApp/ContentView.swift:15`: `ContentView` contains `ComposeView()`.
3. `ContentView.swift:5-7`: `ComposeView` wraps a UIKit view controller so SwiftUI can display it, and gets that controller from Kotlin:
   ```swift
   import Shared                                   // line 3: the Kotlin framework
   MainViewControllerKt.MainViewController()        // line 7
   ```
4. `shared/src/iosMain/kotlin/com/padma/kmplistdemoapp/MainViewController.kt:5`:
   ```kotlin
   fun MainViewController() = ComposeUIViewController { App() }
   ```
   `ComposeUIViewController` is the iOS counterpart of `setContent {}`: it hosts Compose inside a UIKit screen.

**Why the name `MainViewControllerKt`?** Kotlin puts top-level functions in a class named after the file, as on the JVM. `MainViewController.kt` therefore becomes `MainViewControllerKt` in Swift.

**How Xcode gets the Kotlin code:** on iOS, `shared` compiles to a native framework called `Shared` (`shared/build.gradle.kts:16-17`). Each Xcode build runs a script phase that calls `./gradlew :shared:embedAndSignAppleFrameworkForXcode` (`iosApp/iosApp.xcodeproj/project.pbxproj:155`). That's why building in Xcode also runs Gradle.

### Both paths side by side

```
Android                                      iOS
───────                                      ───
AndroidManifest.xml → MainActivity           iOSApp.swift (@main) → ContentView
        │                                            │
   setContent { }                          ComposeView (UIViewControllerRepresentable)
        │                                            │
        │                                  MainViewController()   ← iosMain
        │                                            │
        │                                  ComposeUIViewController { }
        └──────────────► App()  ◄────────────────────┘
                    shared/commonMain/App.kt:24
                    (one UI, drawn by Compose on both)
```

### Takeaways for an Android developer

- **Compose works almost as you know it.** `@Composable`, `remember`, `Column` and `MaterialTheme` are the same APIs, but the imports come from JetBrains' multiplatform builds.
- **Resources are different.** Images and strings shared by both apps go in `shared/src/commonMain/composeResources/`. You use them through the generated `Res` class (`Res.drawable.compose_multiplatform` in `App.kt`), not `R`.
- **Your Android tooling still works.** Previews, Logcat and the debugger work for the Android side in Android Studio. For iOS you build and run from Xcode, or with the Gradle iOS test task.
- **SwiftUI here is only a frame.** You'd only touch `iosApp/` for iOS-specific needs like app icons, `Info.plist` permissions or signing.
