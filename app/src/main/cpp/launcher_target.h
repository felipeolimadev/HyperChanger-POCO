// SPDX-License-Identifier: AGPL-3.0-or-later
#pragma once

#include <cstdio>
#include <string>
#include <string_view>
#include <unistd.h>

// Runtime package identity is derived from this process, not from a global
// "home" constant. Keep the two launcher profiles distinct.
inline const char *hc_launcher_package_for_name(const char *name) {
    if (name == nullptr) return nullptr;
    const std::string_view value(name);
    const auto matches = [&value](std::string_view package) {
        return value == package ||
            (value.size() > package.size() &&
             value.starts_with(package) && value[package.size()] == ':');
    };
    if (matches("com.miui.home")) return "com.miui.home";
    if (matches("com.mi.android.globallauncher")) return "com.mi.android.globallauncher";
    return nullptr;
}

inline const char *hc_launcher_package() {
    static thread_local char process_name[256]{};
    FILE *file = std::fopen("/proc/self/cmdline", "r");
    if (file == nullptr) return nullptr;
    const size_t size = std::fread(process_name, 1, sizeof(process_name) - 1, file);
    std::fclose(file);
    if (size == 0) return nullptr;
    process_name[size] = '\0';
    return hc_launcher_package_for_name(process_name);
}

inline bool hc_is_launcher_process() {
    return hc_launcher_package() != nullptr;
}

inline bool hc_is_poco_launcher() {
    const char *package = hc_launcher_package();
    return package != nullptr && std::string_view(package) == "com.mi.android.globallauncher";
}

inline std::string hc_launcher_files_dir() {
    const char *package = hc_launcher_package();
    if (package == nullptr) return {};
    return "/data/user/" + std::to_string(static_cast<unsigned>(getuid() / 100000)) +
        "/" + package + "/files";
}

inline std::string hc_launcher_file_path(const char *name) {
    if (name == nullptr || name[0] == '\0') return {};
    const std::string dir = hc_launcher_files_dir();
    return dir.empty() ? std::string{} : dir + "/" + name;
}

inline bool hc_launcher_apk_path_matches(std::string_view path) {
    return path.find("/com.miui.home-") != std::string_view::npos ||
        path.find("/com.mi.android.globallauncher-") != std::string_view::npos ||
        path.find("/com.miui.home/") != std::string_view::npos ||
        path.find("/com.mi.android.globallauncher/") != std::string_view::npos;
}

inline bool hc_launcher_apk_path_is_poco(std::string_view path) {
    return path.find("/com.mi.android.globallauncher-") != std::string_view::npos ||
        path.find("/com.mi.android.globallauncher/") != std::string_view::npos;
}

// Use the same LSPosed native resolver pipeline as Xiaomi. Individual
// Dart/Rust/blur targets remain fail-closed behind exact signatures, uniqueness
// and live-preimage checks. Never use Xiaomi RVAs as a POCO fallback.
inline constexpr bool hc_poco_native_hooks_enabled() { return true; }
inline constexpr bool hc_poco_solidification_enabled() { return false; }
