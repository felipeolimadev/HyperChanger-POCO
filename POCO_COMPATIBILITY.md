# HyperChanger-POCO — Compatibility audit

Target package: com.mi.android.globallauncher
Target build: RELEASE-8.01.03.344-261102-12111435-R
Target ABI: arm64-v8a

## Implemented in the fork

- LSPosed scope includes com.mi.android.globallauncher alongside com.miui.home.
- Kotlin package dispatch recognises both launchers independently.
- Xiaomi System Launcher keeps its existing unprefixed preference keys and default behaviour.
- POCO settings use the home_profile_poco_ namespace inside the existing remote preference group.
- Home settings readers/writers, preset serialization, remote sync, restart recommendations and launcher restart targets are profile-aware.
- Native config staging resolves the selected package's own application data directory.
- Native process/path detection recognises the POCO package.
- Custom-icon preferences are profile-specific. The POCO profile cannot apply or restore the system icon archive because /data/system/theme/icons is global; Xiaomi's existing apply/restore behavior remains intact. If POCO consumes that same global archive, Xiaomi-profile icon changes may also be visible in POCO until true per-launcher resource isolation is implemented.
- Existing Xiaomi Dart AOT profiles and assembly patches remain unchanged.
- The installed POCO HOME activity resolves to com.mi.android.globallauncher/com.miui.home.launcher.Launcher.

## Binary observations from the installed POCO build

The installed APK path was resolved through Package Manager. Its ARM64 libraries were extracted from the installed APK for read-only inspection.

| Library | Size | Findings |
|---|---:|---|
| libapp.so | 32,728,488 bytes | Flutter/Dart AOT; GNU Build ID 4f1bdaed537976c1fb2dd5edfb8b8134 |
| libapp_launcher.so | 16,759,216 bytes | Native Rust/Flutter bridge; MAML, widget, recents and SurfaceControl blur API strings present |
| libnative_widget_sdk.so | 2,806,040 bytes | Native widget SDK dependency |
| libresources_frb.so | 1,506,016 bytes | Flutter-Rust bridge resource library |

The POCO bridge depends on librust_maml_sdk.so, libnative_widget_sdk.so, libresources_frb.so, libhyper_os_flutter.so and a set of libhyper_os_*_public.so system libraries.

Relevant Dart strings remain present, including BlurCapabilityCheckerImpl, BlurUtilities, isBlurSupported, isBackgroundBlurEnabled and isMiuiLauncher.

The libapp_launcher.so dynamic symbol table imports Bundle_get_boolean, Bundle_contains_key, Bundle_clone, Bundle_drop, ActivityInfo_get_meta_data and PackageItemInfo_get_meta_data from its dependencies. The widget capability implementation resolves those symbols and validates the defining ELF's function sizes, hashes, relationships and live executable bytes against schema_abi::contract before installing hooks. A successful ABI match on this exact POCO build has not yet been observed.

## Offset and signature audit

Previously documented Dart offsets were not reused. Direct inspection of the .344 libapp.so showed that instructions at old 0xA07954 and 0xA07A24 locations do not match the previously documented sequences.

The checked-in Dart widget profiles currently describe 8.01.02.7748, 8.01.02.8593, 8.01.02.9239 and 8.01.03.338; they do not contain a verified .344 profile.

The dock-reveal profiles require exact libapp build IDs for releases 8583, 8593, 9239 and 338. The installed .344 Build ID does not match those profiles, so the dock-reveal resolver rejects this build.

Other folder-spacing, full-glass and native-dock resolvers use instruction-shape checks, uniqueness checks and live preimage validation. Their exact candidate matches have not yet been verified against the installed .344 image. They are not allowed to fall back to the old fixed Dart offsets.

## Initial test build safety model

- The shared native resolver pipeline is enabled for POCO, but each individual patch is fail-closed behind exact instruction signatures, unique candidate checks and live preimage validation.
- No old Xiaomi RVAs are used as POCO fallbacks.
- The Rust widget ABI verifier must match function sizes, hashes, relationships and live executable bytes before installing a hook.
- Dart AOT widget profiles and dock-reveal build-ID profiles do not currently match the inspected .344 build, so those resolvers reject it.
- SystemUI predictive-back and Home launch-animation hooks remain Xiaomi-profile-only.
- DockWmsHook has a POCO HOME component matcher, but it is not currently wired into a POCO hook path; actual WindowManager title matching remains pending.
- POCO custom-icon apply/restore is disabled because the MIUI theme archive is system-global; per-launcher icon-resource isolation remains pending.
- POCO solidification is disabled.
- Solidification is also disabled globally in the first test build, including the existing UI action; the UI displays a disabled-state notice.
- Xiaomi System Launcher native patch paths remain unchanged.

## Compatibility status

### Confirmed at source/configuration level
- POCO package recognition and LSPosed scope registration.
- Separate POCO preference namespace and profile-aware presets.
- Package-specific native config staging path and restart routing.
- Installed HOME activity component.
- ARM64 Flutter/Dart and Rust/MAML libraries and relevant strings.
- Old Dart offsets rejected for the inspected .344 binary.

### Pending before enabling fixed POCO-specific patches
- Exact .344 Dart AOT function boundaries and instruction signatures.
- Runtime result of the Rust widget ABI contract against the dependency ELF files.
- Positive signature matches for folder spacing, folder blur, full glass and native dock.
- POCO dock WindowManager title matching.
- POCO launch animation and predictive-back hook compatibility.
- Per-launcher custom-icon archive isolation.
- POCO solidifier manifest/application-class/native-library merge validation.
- Runtime confirmation of launcher startup, folders, widgets, dock and blur.

## Build and test results

Build status: successful. GitHub Actions run 50380136957 (commit 6dee16327315b5592cd620d4140a97603fccdc45) passed testDebugUnitTest and assembleDebug; artifact 17263652147 (HyperChanger-debug) was uploaded.

Final APK metadata:
- File: app-debug.apk
- Package: btm.m.os4.systemuihook
- Version: 1.2.3 (versionCode 1020339)
- minSdk: 35; targetSdk/compileSdk: 37
- Native ABI: arm64-v8a only (13 native libraries)
- Size: 120,290,881 bytes
- SHA-256: 20946641e2448ecb337661f3ff43e3fb0e753cdd1bc28d85d19d9838654a7c10
- Build type: Debug, signed with the workflow's debug key.

Automated test inventory: no files were found under app/src/test or app/src/androidTest at audit time. The workflow's testDebugUnitTest task passed, but there were no test cases to execute. The assembleDebug task, including native ARM64 compilation, also passed.

The original ColdP/HyperChanger repository is not modified. Work is performed on felipeolimadev/HyperChanger-POCO, branch main, with no additional branches.
