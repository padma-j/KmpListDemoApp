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

## Why CI uses Azul Zulu JDK 21, not 17 (2026-12-21)

**Question:** Why do you need Azul Zulu JDK 21, what's wrong with 17?

### Short answer

Nothing is wrong with 17 in general. **This project has already chosen 21**: `gradle/gradle-daemon-jvm.properties` tells Gradle to run on Azul Zulu 21. CI installs exactly that, so it builds the way your Mac does.

```properties
# gradle/gradle-daemon-jvm.properties (generated with the project)
toolchainVendor=AZUL
toolchainVersion=21
```

### Your Mac already uses 21, not 17

Your shell's `JAVA_HOME` points to Zulu 17, but Gradle ignores it for this project:

```
$ ./gradlew --version
Daemon JVM:    Compatible with Java 21, Azul Zulu (from gradle/gradle-daemon-jvm.properties)
```

When the project was created, Gradle found no Zulu 21 on your Mac. It downloaded one into `~/.gradle/jdks/` (`zulu21…jdk21.0.11`), using the download links in the same file. Every build since, on the command line or in Android Studio, has run on that JDK 21.

### What would happen with JDK 17 in CI

- **It wouldn't fail:** Gradle would see that 17 doesn't match, then download Zulu 21 itself.
- **Every run would pay for it:** each run would download and unpack an extra JDK unless that was cached too.
- **The logs would mislead:** they'd show JDK 17 installed while the build actually ran on 21.
- **Temurin 21 has the same problem:** the file also pins the **vendor** (Azul), so Gradle would still download Zulu.

Installing Zulu 21 up front skips the download and makes the CI setup match the project's own settings.

### Three different "Java versions" in a KMP project

| What | Version here | Set in |
|---|---|---|
| JDK that **runs Gradle** (the daemon) | Zulu 21 | `gradle/gradle-daemon-jvm.properties` |
| Java version of the **app's bytecode** | 11 | `jvmTarget = JVM_11` and `VERSION_11` in the `build.gradle.kts` files |
| JDK in **your shell** (`JAVA_HOME`) | Zulu 17 | `~/.zshrc`; ignored by this project's Gradle builds |

Running Gradle on 21 doesn't change what the app needs: the compiled code still targets Java 11, which every supported Android version runs. On iOS, Kotlin/Native compiles to native code and no JVM runs at all.

### Could the project use 17 instead?

Yes. Running `./gradlew updateDaemonJvm --jvm-version=17` rewrites the pin. But that changes a Gradle file for no gain: 21 is the newer long-term-support release, and the current Kotlin, AGP and Gradle versions support it.

## Does using one Java version everywhere make builds faster? (2026-12-21)

**Question:** Would using the same Java version in all three places save time and improve performance?

### Short answer

**No, not noticeably.** The JDK that does the real work, the one running Gradle, is already the same everywhere: Zulu 21 on your Mac and in CI. The other two settings don't make builds or the app faster.

### Measured on this Mac

I ran the same up-to-date Android build (`./gradlew :androidApp:assembleDebug`) three times with the shell on JDK 17 and three times on JDK 21:

| Run | Shell on JDK 17 | Shell on JDK 21 |
|---|---|---|
| 1 | 1.54 s | 0.40 s |
| 2 | 0.36 s | 0.38 s |
| 3 | 0.36 s | 0.38 s |

Run 1 was slower only because it came first. After that the times match, and `./gradlew --status` showed **a single Gradle daemon** served both: Gradle starts the daemon on Zulu 21 whatever `JAVA_HOME` says.

### Each setting, one by one

| Setting | Now | Change it to 21? |
|---|---|---|
| JDK that runs Gradle | Zulu 21 | Already 21, on your Mac and in CI. This is the one that matters for build speed. |
| Shell `JAVA_HOME` | Zulu 17 | **No speed gain.** It only starts the small `gradlew` launcher, which hands the build to the Zulu 21 daemon. Switching would make `java -version` match the build, which avoids confusion, but nothing gets faster. |
| App's Java target (`jvmTarget`) | 11 | **No speed gain.** Android doesn't run Java bytecode: D8 converts it to DEX for the Android runtime (ART). The target only decides which Java language features and APIs you may use, and newer library APIs on older devices need extra setup ("core library desugaring"). It has nothing to do with the JDK running Gradle. |

### What actually makes this project's builds faster

- **Gradle's configuration cache and build cache** are already on in `gradle.properties`. That's why an up-to-date build takes under half a second.
- **A warm Gradle daemon** keeps compiled build logic in memory between builds.
- **In CI**, the slow part is downloading things on a fresh machine: Gradle dependencies, the Kotlin/Native compiler (`~/.konan`) and a JDK. The CI plan caches the first two and installs the exact JDK Gradle wants, so Gradle doesn't download one.
