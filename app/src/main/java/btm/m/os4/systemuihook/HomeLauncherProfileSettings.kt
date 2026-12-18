// SPDX-License-Identifier: AGPL-3.0-or-later
package btm.m.os4.systemuihook

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle

internal const val KEY_HOME_ACTIVE_LAUNCHER_PROFILE = "home_launcher_active_profile"
internal const val HOME_PROFILE_PREFERENCE_PREFIX = "home_profile_poco_"
internal const val HOME_SOLIDIFIER_ENABLED_IN_TEST_BUILD = false

internal enum class HomeLauncherProfile(
    val packageName: String,
    val preferencePrefix: String,
    val displayName: String,
    val versionName: String,
    val nativeHooksEnabled: Boolean,
    val solidificationEnabled: Boolean,
) {
    XIAOMI_SYSTEM(
        packageName = "com.miui.home",
        preferencePrefix = "",
        displayName = "Xiaomi System Launcher",
        versionName = RequiredVersions.DESKTOP_VERSION_NAME,
        nativeHooksEnabled = true,
        solidificationEnabled = true,
    ),
    POCO(
        packageName = "com.mi.android.globallauncher",
        preferencePrefix = HOME_PROFILE_PREFERENCE_PREFIX,
        displayName = "POCO Launcher",
        versionName = RequiredVersions.POCO_LAUNCHER_VERSION_NAME,
        nativeHooksEnabled = true,
        solidificationEnabled = false,
    );

    companion object {
        fun forPackage(packageName: String?): HomeLauncherProfile? =
            entries.firstOrNull { it.packageName == packageName }

        fun fromStored(value: String?): HomeLauncherProfile =
            entries.firstOrNull { it.name == value } ?: XIAOMI_SYSTEM
    }
}

/**
 * A namespaced view over the existing remote preference group. The Xiaomi profile
 * keeps the legacy, unprefixed keys; POCO uses its own prefix so neither launcher
 * can overwrite the other's settings. The wrapper is deliberately transparent to
 * existing settings stores and preset serialization.
 */
internal class HomeProfileSharedPreferences(
    internal val base: SharedPreferences,
    val profile: HomeLauncherProfile,
) : SharedPreferences {
    private val prefix = profile.preferencePrefix
    private val listenerBridges =
        java.util.concurrent.ConcurrentHashMap<SharedPreferences.OnSharedPreferenceChangeListener,
            SharedPreferences.OnSharedPreferenceChangeListener>()

    private fun key(value: String?): String = prefix + (value ?: "")

    override fun getAll(): MutableMap<String, *> =
        base.all.entries.asSequence()
            .filter { it.key.startsWith(prefix) }
            .associateTo(linkedMapOf()) { it.key.removePrefix(prefix) to it.value }

    override fun getString(key: String?, defValue: String?): String? =
        base.getString(key(key), defValue)

    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
        base.getStringSet(key(key), defValues?.toMutableSet())?.toMutableSet()

    override fun getInt(key: String?, defValue: Int): Int = base.getInt(key(key), defValue)
    override fun getLong(key: String?, defValue: Long): Long = base.getLong(key(key), defValue)
    override fun getFloat(key: String?, defValue: Float): Float = base.getFloat(key(key), defValue)
    override fun getBoolean(key: String?, defValue: Boolean): Boolean = base.getBoolean(key(key), defValue)
    override fun contains(key: String?): Boolean = base.contains(key(key))

    override fun edit(): SharedPreferences.Editor =
        ProfileEditor(base.edit(), prefix, base.all.keys.toSet())

    override fun registerOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?,
    ) {
        if (listener == null) return
        val bridge = SharedPreferences.OnSharedPreferenceChangeListener { _, changedKey ->
            if (changedKey == null) {
                listener.onSharedPreferenceChanged(this, null)
            } else if (prefix.isEmpty()) {
                listener.onSharedPreferenceChanged(this, changedKey)
            } else if (changedKey.startsWith(prefix)) {
                listener.onSharedPreferenceChanged(this, changedKey.removePrefix(prefix))
            }
        }
        listenerBridges[listener] = bridge
        base.registerOnSharedPreferenceChangeListener(bridge)
    }

    override fun unregisterOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?,
    ) {
        if (listener == null) return
        listenerBridges.remove(listener)?.let(base::unregisterOnSharedPreferenceChangeListener)
    }

    private class ProfileEditor(
        private val delegate: SharedPreferences.Editor,
        private val prefix: String,
        private val existingKeys: Set<String>,
    ) : SharedPreferences.Editor {
        private fun key(value: String?): String = prefix + (value ?: "")
        override fun putString(key: String?, value: String?): SharedPreferences.Editor {
            delegate.putString(key(key), value); return this
        }
        override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor {
            delegate.putStringSet(key(key), values?.toMutableSet()); return this
        }
        override fun putInt(key: String?, value: Int): SharedPreferences.Editor {
            delegate.putInt(key(key), value); return this
        }
        override fun putLong(key: String?, value: Long): SharedPreferences.Editor {
            delegate.putLong(key(key), value); return this
        }
        override fun putFloat(key: String?, value: Float): SharedPreferences.Editor {
            delegate.putFloat(key(key), value); return this
        }
        override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor {
            delegate.putBoolean(key(key), value); return this
        }
        override fun remove(key: String?): SharedPreferences.Editor {
            delegate.remove(key(key)); return this
        }
        override fun clear(): SharedPreferences.Editor {
            existingKeys.filter { it.startsWith(prefix) }.forEach(delegate::remove)
            return this
        }
        override fun commit(): Boolean = delegate.commit()
        override fun apply() = delegate.apply()
    }
}

internal fun homeBasePreferences(preferences: SharedPreferences): SharedPreferences =
    (preferences as? HomeProfileSharedPreferences)?.base ?: preferences

internal fun activeHomeLauncherProfile(preferences: SharedPreferences): HomeLauncherProfile =
    HomeLauncherProfile.fromStored(
        homeBasePreferences(preferences).getString(KEY_HOME_ACTIVE_LAUNCHER_PROFILE, null),
    )

internal fun homeLauncherPreferences(
    preferences: SharedPreferences,
    packageName: String? = null,
): SharedPreferences {
    val existing = preferences as? HomeProfileSharedPreferences
    val base = existing?.base ?: preferences
    val profile = HomeLauncherProfile.forPackage(packageName)
        ?: existing?.profile
        ?: activeHomeLauncherProfile(base)
    if (profile.preferencePrefix.isEmpty()) return base
    if (existing?.profile == profile) return existing
    return HomeProfileSharedPreferences(base, profile)
}

internal fun homeLauncherRestartScope(preferences: SharedPreferences): ScopeApplication =
    if (activeHomeLauncherProfile(preferences) == HomeLauncherProfile.POCO)
        ScopeApplication.POCO_LAUNCHER else ScopeApplication.DESKTOP

internal fun homeLauncherRestartScopes(context: Context): Set<ScopeApplication> {
    val preferences = context.getSharedPreferences(REMOTE_PREFERENCE_GROUP, Context.MODE_PRIVATE)
    return setOf(homeLauncherRestartScope(preferences))
}

internal fun selectHomeLauncherProfile(
    context: Context,
    service: io.github.libxposed.service.XposedService?,
    profile: HomeLauncherProfile,
) {
    val local = context.getSharedPreferences(REMOTE_PREFERENCE_GROUP, Context.MODE_PRIVATE)
    local.edit().putString(KEY_HOME_ACTIVE_LAUNCHER_PROFILE, profile.name).apply()
    service?.getRemotePreferences(REMOTE_PREFERENCE_GROUP)?.edit()
        ?.putString(KEY_HOME_ACTIVE_LAUNCHER_PROFILE, profile.name)?.apply()
    val profilePreferences = homeLauncherPreferences(local, profile.packageName)
    stageHomeRecentsNativeConfig(
        context,
        readHomeRecentsSettings(profilePreferences),
        readHomeFolderSettings(profilePreferences),
        readHomeMaterialSettings(profilePreferences),
        readHomeNativeDockSettings(profilePreferences),
        targetPackageName = profile.packageName,
    )
}

@Composable
internal fun HomeLauncherProfileSelector(
    selected: HomeLauncherProfile,
    onSelected: (HomeLauncherProfile) -> Unit,
) {
    val context = LocalContext.current
    val service by HookApplication.service.collectAsStateWithLifecycle()
    InterfaceSwitchPreference(
        title = tr("home_launcher_profile_use_poco", "Usar perfil do POCO Launcher"),
        summary = if (selected == HomeLauncherProfile.POCO) {
            tr(
                "home_launcher_profile_poco_summary",
                "As configurações são independentes para com.mi.android.globallauncher. O mesmo pipeline de hooks LSPosed é usado; cada patch específico só ativa após validar sua assinatura. Solidificação não é suportada.",
            )
        } else {
            tr(
                "home_launcher_profile_miui_summary",
                "Desativado: as alterações são aplicadas ao Xiaomi System Launcher (com.miui.home).",
            )
        },
        checked = selected == HomeLauncherProfile.POCO,
        onCheckedChange = { enabled ->
            val profile = if (enabled) HomeLauncherProfile.POCO else HomeLauncherProfile.XIAOMI_SYSTEM
            if (profile != selected) {
                selectHomeLauncherProfile(context, service, profile)
                onSelected(profile)
            }
        },
    )
}

internal fun completeHomeLauncherProfilePreset(values: org.json.JSONObject) {
    if (!values.has(KEY_HOME_ACTIVE_LAUNCHER_PROFILE)) {
        values.put(
            KEY_HOME_ACTIVE_LAUNCHER_PROFILE,
            org.json.JSONObject().put("type", "string").put("value", HomeLauncherProfile.XIAOMI_SYSTEM.name),
        )
    }
}
