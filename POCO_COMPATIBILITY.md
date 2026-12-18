# HyperChanger-POCO — Compatibility audit

Target launcher: com.mi.android.globallauncher
Target build: RELEASE-8.01.03.344-261102-12111435-R
Target ABI: arm64-v8a

## Implementation in this fork

- LSPosed scope now includes com.mi.android.globallauncher alongside com.miui.home.
- Package dispatch recognises both launchers independently.
- Xiaomi System Launcher keeps its existing unprefixed preference keys and default behaviour.
- POCO settings use the home_profile_poco_ namespace inside the existing remote preference group.
- Home settings readers/writers, preset serialization, remote sync, restart recommendations and launcher restart targets are profile-aware.
- Native config staging resolves the selected package's own application data directory.
- The POCO process is recognised by the native entry points and gets a package-specific config path.
- Existing Xiaomi Dart AOT profiles and assembly patches remain unchanged.

## Binary observations from the installed POCO build

The installed APK path was resolved through Package Manager. Its ARM64 libraries were extracted from the installed APK for read-only inspection.

| Library | Size | Findings |
|---|---:|---|
| libapp.so | 32,728,488 bytes | Flutter/Dart AOT; GNU Build ID 4f1bdaed537976c1fb2dd5edfb8b8134 |
| libapp_launcher.so | 16,759,216 bytes | Native Rust/Flutter bridge; MAML, widget, recents and SurfaceControl blur API strings present |

Relevant Dart strings are still present, including BlurCapabilityCheckerImpl, BlurUtilities, isBlurSupported, isBackgroundBlurEnabled and isMiuiLauncher.

The Rust bridge contains strings for MAML widget resource handling, app-widget APIs, recents animation and SurfaceControlTransaction_set_background_blur_radius.

### Offset validation

Previously documented offsets were not reused. Direct inspection of the .344 libapp.so showed that the instructions at the old 0xA07954 and 0xA07A24 locations do not match the previously documented instruction sequences. The old offsets are therefore not valid evidence for this target build.

No POCO-specific Dart AOT, Rust, folder-blur, dock-motion or launch-animation patch is enabled in this initial build.

## Safety gates in the initial test APK

- hc_poco_native_hooks_enabled() is hard-disabled.
- POCO start_in_child and on_libapp_ready paths return before unverified Rust/Dart hooks are installed.
- The native dock motion path is skipped for POCO.
- POCO solidification is disabled.
- Solidification is also disabled globally in the first test build, including the existing UI action; the UI displays a disabled-state notice.
- The Xiaomi System Launcher native patch path remains the existing implementation.

## Compatibility status

### Confirmed at source/configuration level
- POCO package recognition and LSPosed scope registration.
- Separate POCO preference namespace.
- Package-specific native config staging path.
- Profile-aware preset and restart routing.
- ARM64 target libraries and relevant Flutter/Rust/MAML code paths exist in the installed POCO build.

### Pending before enabling POCO hooks
- Exact .344 Dart AOT function boundaries and instruction signatures.
- Rust libapp_launcher.so function signatures and hook ABI.
- POCO folder blur call path and runtime activation conditions.
- POCO dock window title/component matching (DockWmsHook remains Xiaomi-only).
- POCO launch animation and predictive-back hook compatibility.
- POCO solidifier manifest/application-class/native-library merge validation.
- Runtime confirmation on the launcher for folder blur, widgets, dock and startup stability.

## Build and test results

Build status: pending GitHub Actions run.
Automated test inventory: no files were found under app/src/test or app/src/androidTest at audit time. The Android workflow now invokes testDebugUnitTest before assembleDebug.

The original ColdP/HyperChanger repository is not modified. Work is performed on felipeolimadev/HyperChanger-POCO, branch main, with no additional branches.
