/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2026 Fcitx5 for Android Contributors
 */
package org.fcitx.fcitx5.android.input.voice

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.provider.Settings
import android.speech.RecognitionService
import timber.log.Timber

/**
 * A RecognitionService implementation installed on the device that can be bound with
 * `SpeechRecognizer.createSpeechRecognizer(context, component)`.
 *
 * [unavailableReason] is non-null when the service is installed but cannot be bound the way
 * the client asks for it (not exported, or protected by a permission this app does not hold),
 * so the picker can show *why* an engine will not work instead of failing on start.
 */
data class RecognitionServiceCandidate(
    val component: ComponentName,
    val label: String,
    val unavailableReason: RecognitionServiceUnavailable? = null
) {
    val available: Boolean get() = unavailableReason == null
}

/** Why a RecognitionService cannot serve this app. */
enum class RecognitionServiceUnavailable {
    /** Not installed, disabled, or not advertising `android.speech.RecognitionService`. */
    NOT_INSTALLED,

    /** Declared `android:exported="false"`: nothing outside its own package can bind it. */
    NOT_EXPORTED,

    /** The service declares a permission this app does not hold. */
    MISSING_PERMISSION,

    /** `Settings.Secure.voice_recognition_service` is empty: no default engine is configured. */
    NOT_CONFIGURED,

    /** The configured default service is not protected by BIND_SPEECH_RECOGNITION_SERVICE. */
    NOT_A_RECOGNITION_SERVICE
}

/**
 * Enumerates installed [RecognitionService] implementations. This requires the
 * `android.speech.RecognitionService` intent to be declared in the manifest `<queries>`.
 */
object RecognitionServiceRegistry {

    /** `Settings.Secure` key holding the framework's default recognition service. */
    private const val DEFAULT_SERVICE_SETTING = "voice_recognition_service"

    /** Only a genuine RecognitionService carries this signature permission. */
    private const val BIND_SPEECH_RECOGNITION_SERVICE =
        "android.permission.BIND_SPEECH_RECOGNITION_SERVICE"

    fun query(context: Context): List<RecognitionServiceCandidate> {
        val pm = context.packageManager
        val intent = Intent(RecognitionService.SERVICE_INTERFACE)
        return try {
            pm.queryIntentServices(intent, 0).orEmpty()
                .mapNotNull { info ->
                    val si = info.serviceInfo ?: return@mapNotNull null
                    val component = ComponentName(si.packageName, si.name)
                    RecognitionServiceCandidate(
                        component = component,
                        label = si.loadLabel(pm).toString(),
                        unavailableReason = probeService(context, si),
                    )
                }
                .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
        } catch (e: Exception) {
            Timber.w(e, "failed to query recognition services")
            emptyList()
        }
    }

    fun isAvailable(context: Context, component: ComponentName): Boolean =
        probe(context, component) == null

    /**
     * Verify that [component] can be bound by this app, without starting a session.
     *
     * Mirrors the checks the framework performs at `startListening` but reports them up
     * front, so a preference that points at an uninstalled, non-exported or
     * permission-protected service fails with a specific reason instead of a silent
     * `ERROR_CLIENT` later.
     *
     * @return null when the component can be bound, otherwise the reason it cannot.
     */
    fun probe(context: Context, component: ComponentName): RecognitionServiceUnavailable? {
        val si = serviceInfo(context, component) ?: return RecognitionServiceUnavailable.NOT_INSTALLED
        return probeService(context, si)
    }

    /**
     * The service the framework would use when no component is passed to
     * `SpeechRecognizer.createSpeechRecognizer(context)`, or null when the device has none
     * configured. This is *not* the same as "whatever package handles the intent": a default
     * has to be selected in the system voice-input settings.
     */
    fun defaultComponent(context: Context): ComponentName? = try {
        Settings.Secure.getString(context.contentResolver, DEFAULT_SERVICE_SETTING)
            ?.takeIf { it.isNotBlank() }
            ?.let { ComponentName.unflattenFromString(it) }
    } catch (e: Exception) {
        Timber.w(e, "failed to read the default recognition service")
        null
    }

    /**
     * Label of the configured default service, or null when it is missing or unreadable.
     * Used by the picker so the system-default entry names the engine it will actually use.
     */
    fun defaultServiceLabel(context: Context): String? {
        val component = defaultComponent(context) ?: return null
        val si = serviceInfo(context, component) ?: return null
        return try {
            si.loadLabel(context.packageManager).toString().takeIf { it.isNotBlank() }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Availability of the system default engine. Validates the configured component the way
     * the framework does: a default that is not protected by
     * [BIND_SPEECH_RECOGNITION_SERVICE] is not a RecognitionService at all, and binding it
     * fails at start-listening time.
     */
    fun probeDefault(context: Context): RecognitionServiceUnavailable? {
        val component = defaultComponent(context) ?: return RecognitionServiceUnavailable.NOT_CONFIGURED
        val si = serviceInfo(context, component) ?: return RecognitionServiceUnavailable.NOT_INSTALLED
        // The default is bound by the system on our behalf, so `exported` is not the gate here;
        // the framework's own condition is the signature permission below.
        if (si.permission != BIND_SPEECH_RECOGNITION_SERVICE) {
            return RecognitionServiceUnavailable.NOT_A_RECOGNITION_SERVICE
        }
        return null
    }

    private fun probeService(context: Context, si: ServiceInfo): RecognitionServiceUnavailable? {
        if (!si.exported) return RecognitionServiceUnavailable.NOT_EXPORTED
        val permission = si.permission ?: return null
        return if (holdsPermission(context, permission)) {
            null
        } else {
            RecognitionServiceUnavailable.MISSING_PERMISSION
        }
    }

    @Suppress("DEPRECATION")
    private fun holdsPermission(context: Context, permission: String): Boolean = try {
        context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
    } catch (e: Exception) {
        false
    }

    private fun serviceInfo(context: Context, component: ComponentName): ServiceInfo? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getServiceInfo(component, PackageManager.ComponentInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getServiceInfo(component, 0)
        }
    } catch (e: PackageManager.NameNotFoundException) {
        null
    } catch (e: Exception) {
        Timber.w(e, "failed to resolve %s", component.flattenToShortString())
        null
    }

    /**
     * Parse a stored flattened component name (`package/class`); empty or unparseable
     * values mean "use the system default service".
     */
    fun parseComponent(raw: String?): ComponentName? {
        if (raw.isNullOrBlank()) return null
        return try {
            ComponentName.unflattenFromString(raw)
        } catch (e: Exception) {
            null
        }
    }
}