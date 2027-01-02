/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings.theme

import android.content.Context
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.core.AuxiliaryPanel
import org.fcitx.fcitx5.android.core.CandidateWord
import org.fcitx.fcitx5.android.core.FcitxEvent
import org.fcitx.fcitx5.android.core.FormattedText
import org.fcitx.fcitx5.android.core.PanelTip
import org.fcitx.fcitx5.android.data.prefs.AppPrefs
import org.fcitx.fcitx5.android.data.theme.Theme
import org.fcitx.fcitx5.android.data.theme.ThemeManager
import org.fcitx.fcitx5.android.data.theme.ThemeResource
import org.fcitx.fcitx5.android.input.candidates.applyFloatingCandidateWindowStyle
import org.fcitx.fcitx5.android.input.candidates.floating.FloatingCandidatesOrientation
import org.fcitx.fcitx5.android.input.candidates.floating.LabeledCandidateItemUi
import org.fcitx.fcitx5.android.input.floatingCandidateMinWidth
import org.fcitx.fcitx5.android.input.font.FontRole
import org.fcitx.fcitx5.android.input.font.FontSets
import org.fcitx.fcitx5.android.input.preedit.PreeditUi
import splitties.dimensions.dp
import splitties.views.dsl.core.matchParent
import splitties.views.dsl.core.wrapContent
import kotlin.math.ceil

/** Render the same highlights, fonts and nine-patch surfaces as the floating IME panel. */
internal class ThemeCandidatePreview(context: Context) : ViewGroup(context) {
    private var renderedTheme: Theme? = null
    private var renderedFonts: FontSets.Snapshot? = null
    private val panel = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        pivotX = 0f
        pivotY = 0f
    }

    init {
        clipChildren = false
        addView(panel, wrapContent, wrapContent)
    }

    override fun onDetachedFromWindow() {
        renderedFonts = null
        super.onDetachedFromWindow()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (renderedFonts == null) renderedTheme?.let { setTheme(it) }
    }

    fun setTheme(theme: Theme, editingColors: Boolean = false) {
        val prefs = AppPrefs.getInstance().candidates
        val orientation = prefs.orientation.getValue()
        val reversed = orientation == FloatingCandidatesOrientation.VerticalReversed
        val vertical = orientation == FloatingCandidatesOrientation.Vertical || reversed
        val radius = dp(prefs.candidateHighlightRadius.getValue()).toFloat()
        val fontSize = prefs.fontSize.getValue().toFloat()
        val horizontalPadding = dp(prefs.itemPaddingHorizontal.getValue())
        val verticalPadding = dp(prefs.itemPaddingVertical.getValue())
        val setup: TextView.() -> Unit = {
            textSize = fontSize
            typeface = FontSets.resolveTypeface(FontRole.Candidate, typeface)
            setPadding(horizontalPadding, verticalPadding, horizontalPadding, verticalPadding)
        }

        panel.removeAllViews()
        applyFloatingCandidateWindowStyle(
            panel, theme, dp(prefs.windowPadding.getValue()), dp(prefs.windowRadius.getValue()).toFloat()
        )
        panel.minimumWidth = panel.floatingCandidateMinWidth(vertical)
        val previous = renderedTheme
        val reuse = editingColors && previous != null && previous.name == theme.name && previous.isDark == theme.isDark
        val binding = ThemeManager.binding(theme, ThemeResource.FONTS)
        FontSets.withPreviewFontSet(context, binding, null, if (reuse) renderedFonts else null) {
            renderedTheme = theme
            renderedFonts = FontSets.previewSnapshot
            val items = LinearLayout(context).apply {
                this.orientation = if (vertical) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
            }
            val samples = listOf(R.string.theme_candidate_first, R.string.theme_candidate_second)
            for ((index, sample) in samples.withIndex()) {
                val item = LabeledCandidateItemUi(context, theme, setup, radius)
                // An active candidate uses the highlight foreground for every span, including its comment.
                val comment = if (index == 0) "" else context.getString(R.string.theme_candidate_second_comment)
                item.update(CandidateWord("${index + 1}. ", context.getString(sample), comment), active = index == 0)
                items.addView(item.root, if (reversed) 0 else -1,
                    LinearLayout.LayoutParams(if (vertical) matchParent else wrapContent, wrapContent))
            }
            panel.addView(items, matchParent, wrapContent)
            if (AppPrefs.getInstance().keyboard.auxiliaryGradient.getValue()) {
                val preedit = PreeditUi(context, theme, setup, initialSurface = theme.barColor,
                    candidateSizeSp = { fontSize })
                val hint = PanelTip("info", context.getString(R.string.theme_candidate_hint))
                preedit.update(FcitxEvent.InputPanelEvent.Data().copy(
                    preedit = FormattedText(arrayOf("nh"), intArrayOf(0), -1),
                    auxiliary = AuxiliaryPanel(listOf(hint), emptyList())
                ))
                panel.addView(preedit.root, if (reversed) -1 else 0, LinearLayout.LayoutParams(matchParent, wrapContent))
            }
        }
    }

    // Keep the configured geometry, then fit the whole sample into the editor's header.
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        panel.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED)
        val w = panel.measuredWidth.coerceAtLeast(1)
        val h = panel.measuredHeight.coerceAtLeast(1)
        val maxWidth = resolveSize(w, widthMeasureSpec)
        val maxHeight = minOf(dp(104), resolveSize(h, heightMeasureSpec))
        val scale = minOf(1f, maxWidth.toFloat() / w, maxHeight.toFloat() / h)
        panel.scaleX = scale
        panel.scaleY = scale
        setMeasuredDimension(resolveSize(ceil(w * scale).toInt(), widthMeasureSpec),
            resolveSize(ceil(h * scale).toInt(), heightMeasureSpec))
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        panel.layout(0, 0, panel.measuredWidth, panel.measuredHeight)
    }
}
