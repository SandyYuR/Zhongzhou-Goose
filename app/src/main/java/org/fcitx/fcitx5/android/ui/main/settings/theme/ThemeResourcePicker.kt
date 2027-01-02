/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings.theme

import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import android.widget.LinearLayout.LayoutParams
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.utils.settingsColor
import splitties.dimensions.dp

/** Search stays visible while the resource list scrolls inside the dialog. */
internal class ThemeResourcePicker(
    private val list: RecyclerView,
    @StringRes hintRes: Int,
    onSearch: (String) -> Unit,
) {
    private val empty = TextView(list.context).apply {
        setText(R.string.theme_resource_no_match)
        setTextColor(context.settingsColor(com.google.android.material.R.attr.colorOnSurfaceVariant))
        gravity = Gravity.CENTER
        setPadding(dp(16), dp(20), dp(16), dp(20))
        isVisible = false
    }

    val root = LinearLayout(list.context).apply {
        orientation = LinearLayout.VERTICAL
        isFocusableInTouchMode = true
        val search = TextInputLayout(context).apply {
            setHint(hintRes)
            endIconMode = TextInputLayout.END_ICON_CLEAR_TEXT
            addView(TextInputEditText(context).apply {
                setSingleLine()
                imeOptions = EditorInfo.IME_ACTION_DONE
                doAfterTextChanged {
                    onSearch(it?.toString().orEmpty().trim())
                    updateEmptyState()
                }
            }, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }
        addView(search, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            setMargins(dp(16), dp(8), dp(16), dp(2))
        })
        addView(empty, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(list, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        updateEmptyState()
    }

    fun updateEmptyState() {
        val hasItems = requireNotNull(list.adapter).itemCount > 0
        empty.isVisible = !hasItems
        list.isVisible = hasItems
    }
}
