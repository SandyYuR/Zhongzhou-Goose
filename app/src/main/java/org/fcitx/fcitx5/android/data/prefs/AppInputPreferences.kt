/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.data.prefs

import android.content.Context
import androidx.preference.PreferenceManager
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.fcitx.fcitx5.android.core.CapabilityFlag
import org.fcitx.fcitx5.android.core.CapabilityFlags

/** Missing fields inherit the active scheme or global input setting. */
@Serializable
internal data class AppInputRule(
    val preedit: String? = null,
    val options: Map<String, Boolean> = emptyMap(),
    val editorContext: Boolean = false,
) {
    val empty get() = preedit == null && options.isEmpty() && !editorContext

    init {
        require(preedit == null || preedit in PREEDIT_MODES)
        require(options.size <= MAX_OPTIONS && options.keys.all(::validOption))
    }

    // The native boundary uses the same !name convention as Rime's option notifications.
    fun initialOptions(): Array<String>? = options.takeIf { it.isNotEmpty() }?.map { (name, enabled) ->
        if (enabled) name else "!$name"
    }?.toTypedArray()

    companion object {
        val PREEDIT_MODES = listOf("No", "ComposingText", "CommitPreview")
        val COMMON_OPTIONS = listOf("ascii_mode", "ascii_punct", "full_shape")
        const val MAX_OPTIONS = 32
        private val optionName = Regex("[a-zA-Z][a-zA-Z0-9_.-]{0,63}")
        private fun validOption(name: String) = name != "private_mode" && optionName.matches(name)

        fun parseExtraOptions(text: String): Map<String, Boolean>? {
            val result = linkedMapOf<String, Boolean>()
            for (line in text.lineSequence()) {
                if (line.isBlank()) continue
                val name = line.substringBefore('=').trim()
                if (!validOption(name) || name in COMMON_OPTIONS || name in result) return null
                result[name] = when (line.substringAfter('=', "").trim()) {
                    "1", "true" -> true
                    "0", "false" -> false
                    else -> return null
                }
            }
            return result.takeIf { it.size <= MAX_OPTIONS - COMMON_OPTIONS.size }
        }
    }
}

internal class AppInputPreferences(context: Context) {
    private val prefs = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
    private val ownPackage = context.packageName

    fun rule(packageName: String): AppInputRule? {
        if (!validPackage(packageName)) return null
        return runCatching {
            val value = prefs.getString(RULE_PREFIX + packageName, null) ?: return null
            Json.decodeFromString<AppInputRule>(value)
        }.getOrNull()
    }

    fun save(packageName: String, rule: AppInputRule) {
        require(validPackage(packageName))
        val key = RULE_PREFIX + packageName
        val editor = prefs.edit()
        if (rule.empty) editor.remove(key) else editor.putString(key, Json.encodeToString(rule))
        editor.apply()
    }

    fun rules(): Map<String, AppInputRule> = prefs.all.keys.asSequence()
        .filter { it.startsWith(RULE_PREFIX) }
        .map { it.removePrefix(RULE_PREFIX) }
        .mapNotNull { name -> rule(name)?.let { name to it } }
        .toMap().toSortedMap()

    var rememberRecent: Boolean
        get() = try {
            prefs.getBoolean(REMEMBER_RECENT, false)
        } catch (_: ClassCastException) {
            // A malformed restored value must never opt the user into recording.
            false
        }
        set(enabled) {
            prefs.edit().putBoolean(REMEMBER_RECENT, enabled).apply()
            if (!enabled) clearRecent()
        }

    // Called on the IME main thread, once per real input field. Never enumerate installed apps.
    fun remember(packageName: String, flags: CapabilityFlags) {
        if (!rememberRecent || packageName == ownPackage || !validPackage(packageName)) return
        if (flags.flags and (CapabilityFlag.PasswordOrSensitive.flag or CapabilityFlag.Disable.flag) != 0UL) return
        recent.remove(packageName)
        recent.add(0, packageName)
        if (recent.size > 12) recent.removeAt(recent.lastIndex)
    }

    fun recentPackages(): List<String> = if (rememberRecent) recent.toList() else emptyList()
    fun clearRecent() = recent.clear()

    companion object {
        private const val RULE_PREFIX = "app_input_rule."
        private const val REMEMBER_RECENT = "app_input_remember_recent"
        // This list is shared only by the in-process IME and settings UI. Never back it up.
        private val recent = mutableListOf<String>()
        private val packagePattern = Regex("[A-Za-z][A-Za-z0-9_]*(?:[.][A-Za-z][A-Za-z0-9_]*)+")
        fun validPackage(name: String) = name == "android" || (name.length <= 255 && packagePattern.matches(name))
    }
}
