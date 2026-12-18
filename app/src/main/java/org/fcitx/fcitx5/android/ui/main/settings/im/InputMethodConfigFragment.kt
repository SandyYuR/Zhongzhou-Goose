/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2021-2025 Fcitx5 for Android Contributors
 */
package org.fcitx.fcitx5.android.ui.main.settings.im

import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.fcitx.fcitx5.android.ui.main.MainViewModel
import org.fcitx.fcitx5.android.utils.toast
import android.content.Intent
import android.text.TextUtils
import android.widget.TextView
import androidx.preference.Preference
import androidx.preference.PreferenceScreen
import androidx.preference.PreferenceViewHolder
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.core.FcitxAPI
import org.fcitx.fcitx5.android.core.RawConfig
import org.fcitx.fcitx5.android.data.prefs.AppPrefs
import org.fcitx.fcitx5.android.data.prefs.ManagedPreference
import org.fcitx.fcitx5.android.ui.main.modified.MySwitchPreference
import org.fcitx.fcitx5.android.ui.main.settings.FcitxPreferenceFragment
import org.fcitx.fcitx5.android.ui.main.settings.SettingsRoute
import org.fcitx.fcitx5.android.ui.main.settings.assistant.rime.RimeAssistantActivity
import org.fcitx.fcitx5.android.utils.lazyRoute

class InputMethodConfigFragment : FcitxPreferenceFragment() {
    private val mainModel: MainViewModel by activityViewModels()
    val args by lazyRoute<SettingsRoute.InputMethodConfig>()

    override fun getPageTitle(): String = args.name

    override suspend fun obtainConfig(fcitx: FcitxAPI): RawConfig =
        fcitx.getImConfig(args.uniqueName)

    override suspend fun saveConfig(fcitx: FcitxAPI, newConfig: RawConfig) {
        fcitx.setImConfig(args.uniqueName, newConfig)
    }

    override fun decoratePreferenceScreen(screen: PreferenceScreen) {
        if (args.uniqueName != RIME_UNIQUE_NAME) return
        screen.addPreference(object : Preference(screen.context) {
            override fun onBindViewHolder(holder: PreferenceViewHolder) {
                super.onBindViewHolder(holder)
                (holder.findViewById(android.R.id.summary) as? TextView)?.apply {
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                }
            }
        }.apply {
            key = "rime_engine_variants"
            setTitle(R.string.rime_engine_variants_title)
            setSummary(R.string.rime_engine_variants_summary)
            isIconSpaceReserved = false
            isSingleLineTitle = false
            widgetLayoutResource = R.layout.preference_settings_navigation
            intent = Intent(context, RimeEngineManagerActivity::class.java)
        })
        screen.addPreference(Preference(screen.context).apply {
            key = "rime_configuration_assistant"
            setTitle(R.string.rime_assistant_title)
            setSummary(R.string.rime_assistant_summary)
            isIconSpaceReserved = false
            isSingleLineTitle = false
            widgetLayoutResource = R.layout.preference_settings_navigation
            intent = Intent(context, RimeAssistantActivity::class.java)
        })
        screen.addPreference(Preference(screen.context).apply {
            key = "rime_resource_imports"
            setTitle(R.string.rime_resource_imports)
            setSummary(R.string.rime_resource_imports_summary)
            isIconSpaceReserved = false
            widgetLayoutResource = R.layout.preference_settings_navigation
            intent = Intent(context, RimeResourceImportsActivity::class.java)
        })
        screen.addPreference(Preference(screen.context).apply {
            key = "rime_clean_deploy"
            setTitle(R.string.rime_clean_deploy)
            setSummary(R.string.rime_clean_deploy_summary)
            isIconSpaceReserved = false
            setOnPreferenceClickListener { confirmCleanDeployment(this); true }
        })
    }

    /**
     * 「中州韵」页由引擎的 `desc` 树生成，Rime 会话与密码框开关在引擎配置项之后追加。
     * 「输入类型」已迁到「启用的输入方案」页，按方案逐个调整。
     */
    override fun postDecoratePreferenceScreen(screen: PreferenceScreen) {
        if (args.uniqueName != RIME_UNIQUE_NAME) return
        fun addSwitch(pref: ManagedPreference.PBool, title: Int, summary: Int) {
            screen.addPreference(MySwitchPreference(requireContext()).apply {
                key = pref.key
                setTitle(title)
                setSummary(summary)
                setDefaultValue(pref.defaultValue)
                isIconSpaceReserved = false
                isSingleLineTitle = false
            })
        }
        val keyboard = AppPrefs.getInstance().keyboard
        addSwitch(
            keyboard.useSingleRimeSession,
            R.string.use_single_rime_session,
            R.string.use_single_rime_session_summary
        )
        addSwitch(
            keyboard.startInChineseMode,
            R.string.start_in_chinese_mode,
            R.string.start_in_chinese_mode_summary
        )
        addSwitch(
            keyboard.allowImeInPasswordFields,
            R.string.allow_ime_in_password_fields,
            R.string.allow_ime_in_password_fields_summary
        )
    }

    private fun confirmCleanDeployment(preference: Preference) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val target = mainModel.fcitx.runOnReady { getAddonSubConfig("rime", "clean-deploy-target") }
                val path = requireNotNull(target.findByName("Target")?.findByName("Path")?.value)
                MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.rime_clean_deploy)
                    .setMessage(getString(R.string.rime_clean_deploy_confirm, path))
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(android.R.string.ok) { _, _ ->
                        viewLifecycleOwner.lifecycleScope.launch {
                            preference.isEnabled = false
                            try {
                                mainModel.fcitx.runOnReady { setAddonSubConfig("rime", "clean-deploy", target) }
                                context?.toast(R.string.done)
                            } catch (cancelled: CancellationException) { throw cancelled }
                            catch (error: Exception) { context?.toast(error) }
                            finally { preference.isEnabled = true }
                        }
                    }.show()
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) { context?.toast(error) }
        }
    }

    companion object {
        private const val RIME_UNIQUE_NAME = "rime"
    }
}
