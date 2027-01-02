/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.setup

import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.core.RawConfig
import org.fcitx.fcitx5.android.core.engine.RimeEngineSelection
import org.fcitx.fcitx5.android.core.engine.RimeEngineState
import org.fcitx.fcitx5.android.ui.main.settings.SettingsRoute
import org.fcitx.fcitx5.android.ui.main.settings.im.RimeEngineManagerActivity
import org.fcitx.fcitx5.android.ui.main.settings.im.RimeImportActivity
import org.fcitx.fcitx5.android.ui.main.wanxiang.WanxiangUpdateActivity
import org.fcitx.fcitx5.android.utils.AppUtil

internal enum class SchemeSource(@StringRes val label: Int) {
    Installed(R.string.rime_schema_selector_title),
    Wanxiang(R.string.wanxiang_update),
    Archive(R.string.direct_rime_import),
    Engine(R.string.rime_engine_variants_title),
    Backup(R.string.setup_scheme_restore);

    fun open(context: Context) {
        when (this) {
            Installed -> AppUtil.launchMainToRoute(context, SettingsRoute.inputSchemes(context))
            Wanxiang -> context.startActivity(Intent(context, WanxiangUpdateActivity::class.java))
            Archive -> context.startActivity(Intent(context, RimeImportActivity::class.java))
            Engine -> context.startActivity(Intent(context, RimeEngineManagerActivity::class.java))
            Backup -> AppUtil.launchMainToRoute(context, SettingsRoute.DataBackup)
        }
    }
}

/** Optional actions for a selected IME without a deployed scheme. */
internal data class SetupSchemeGuide(@StringRes val hint: Int, val sources: List<SchemeSource>) {
    companion object {
        fun from(selector: RawConfig, state: RimeEngineState, evo: Boolean): SetupSchemeGuide? {
            if (state.activation != null || selector.findByName("Error") != null) return null
            val items = selector.findByName("Items")?.value ?: return null
            val existing = items.lineSequence().any { it.startsWith("0\t") }
            val hint = when {
                existing -> R.string.setup_scheme_installed
                evo -> R.string.setup_scheme_evo
                else -> R.string.setup_scheme_classic
            }
            return SetupSchemeGuide(hint, buildList {
                if (existing) add(SchemeSource.Installed)
                add(SchemeSource.Wanxiang)
                if (state.active == RimeEngineSelection.Builtin) add(SchemeSource.Archive)
                add(SchemeSource.Engine)
                add(SchemeSource.Backup)
            })
        }
    }
}
