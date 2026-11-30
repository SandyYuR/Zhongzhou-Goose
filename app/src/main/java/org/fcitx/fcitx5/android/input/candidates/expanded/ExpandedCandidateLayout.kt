/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2021-2024 Fcitx5 for Android Contributors
 */
package org.fcitx.fcitx5.android.input.candidates.expanded

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import androidx.constraintlayout.widget.ConstraintLayout
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.data.theme.Theme
import org.fcitx.fcitx5.android.data.theme.ThemeManager
import org.fcitx.fcitx5.android.input.keyboard.BackspaceKey
import org.fcitx.fcitx5.android.input.AutoScaleTextView
import org.fcitx.fcitx5.android.input.keyboard.BaseKeyboard
import org.fcitx.fcitx5.android.input.keyboard.CustomGestureView
import org.fcitx.fcitx5.android.input.keyboard.ImageKeyView
import org.fcitx.fcitx5.android.input.keyboard.ImageLayoutSwitchKey
import org.fcitx.fcitx5.android.input.keyboard.KeyDef
import org.fcitx.fcitx5.android.input.keyboard.ReturnKey
import org.fcitx.fcitx5.android.utils.setVerticalScrollbarThumbColor
import org.fcitx.fcitx5.android.utils.singleSideBorderDrawable
import splitties.dimensions.dp
import splitties.views.backgroundColor
import splitties.views.dsl.constraintlayout.above
import splitties.views.dsl.constraintlayout.bottomOfParent
import splitties.views.dsl.constraintlayout.centerHorizontally
import splitties.views.dsl.constraintlayout.constraintLayout
import splitties.views.dsl.constraintlayout.lParams
import splitties.views.dsl.constraintlayout.leftOfParent
import splitties.views.dsl.constraintlayout.leftToRightOf
import splitties.views.dsl.constraintlayout.rightOfParent
import splitties.views.dsl.constraintlayout.rightToLeftOf
import splitties.views.dsl.constraintlayout.topOfParent
import splitties.views.dsl.core.add
import splitties.views.dsl.core.view
import splitties.views.gravityCenter
import splitties.views.dsl.core.matchParent
import splitties.views.dsl.core.wrapContent
import splitties.views.dsl.recyclerview.recyclerView
import splitties.views.imageResource

@SuppressLint("ViewConstructor")
class ExpandedCandidateLayout(context: Context, theme: Theme) : ConstraintLayout(context) {

    class Keyboard(context: Context, theme: Theme) : BaseKeyboard(context, theme, { Layout }, { null }) {
        override fun currentLayoutSignature(): String = "ExpandedCandidate"

        companion object {
            const val UpBtnLabel = "U"
            const val DownBtnLabel = "D"

            const val UpBtnId = 0xff55
            const val DownBtnId = 0xff56

            val Layout: List<List<KeyDef>> = listOf(
                listOf(
                    ImageLayoutSwitchKey(
                        R.drawable.ic_baseline_arrow_upward_24,
                        to = UpBtnLabel,
                        percentWidth = 1f,
                        variant = KeyDef.Appearance.Variant.Alternative,
                        viewId = UpBtnId,
                        iconSlot = "keys.pageup"
                    )
                ),
                listOf(
                    ImageLayoutSwitchKey(
                        R.drawable.ic_baseline_arrow_downward_24,
                        to = DownBtnLabel,
                        percentWidth = 1f,
                        variant = KeyDef.Appearance.Variant.Alternative,
                        viewId = DownBtnId,
                        iconSlot = "keys.pagedown"
                    )
                ),
                listOf(BackspaceKey(percentWidth = 1f, KeyDef.Appearance.Variant.Alternative)),
                listOf(ReturnKey(percentWidth = 1f))
            )
        }

        val pageUpBtn: ImageKeyView? by lazy { findKeyViewById<ImageKeyView>(UpBtnId) }
        val pageDnBtn: ImageKeyView? by lazy { findKeyViewById<ImageKeyView>(DownBtnId) }
        val backspace: ImageKeyView? by lazy { findKeyViewById<ImageKeyView>(R.id.button_backspace) }
        val `return`: ImageKeyView? by lazy { findKeyViewById<ImageKeyView>(R.id.button_return) }

        override fun onReturnDrawableUpdate(returnDrawable: Int) {
            `return`?.img?.imageResource = returnDrawable
        }

        override fun onReturnDrawableOverride(drawable: Drawable?) {
            if (drawable != null) {
                `return`?.img?.setImageDrawable(drawable)
            }
        }
    }

    companion object {
        /** 「全/字」键在布局里的 tag，测试和窗口都用它定位。 */
        const val SingleFirstKeyTag = "single_first_key"
    }

    private val keyBorder by ThemeManager.prefs.keyBorder
    private val keyVerticalMargin by ThemeManager.prefs.keyVerticalMargin
    private val keyVerticalMarginLandscape by ThemeManager.prefs.keyVerticalMarginLandscape

    val recyclerView = recyclerView {
        // disable item cross-fade animation
        itemAnimator = null
        isVerticalScrollBarEnabled = false
    }

    val tabsContainer = constraintLayout()

    val scrollableTabs = recyclerView {
        itemAnimator = null
        // always show scrollbar
        isScrollbarFadingEnabled = false
        scrollBarSize = dp(1)
        setVerticalScrollbarThumbColor(theme.candidateTextColor)
    }

    val pinnedTabs = recyclerView {
        itemAnimator = null
        // prevent scrolling in pinned tabs at bottom
        overScrollMode = OVER_SCROLL_NEVER
        isNestedScrollingEnabled = false
        isVerticalScrollBarEnabled = false
    }

    /**
     * 「全/字」按键：固定在音节栏下方，不随音节列表滚动。
     *
     * 高度 = 窗口高度 ÷ 右侧按键行数，与右侧翻页、退格、回车键一致；音节栏和固定区都
     * 约束在它上方，所以不会与音节重叠。
     */
    val singleFirstKey = view(::CustomGestureView) {
        val label = view(::AutoScaleTextView) {
            scaleMode = AutoScaleTextView.Mode.Proportional
            textSize = 16f
            isSingleLine = true
            gravity = gravityCenter
            setTextColor(theme.altKeyTextColor)
        }
        tag = SingleFirstKeyTag
        isClickable = true
        background = singleFirstKeyBackground()
        add(label, splitties.views.dsl.core.lParams(matchParent, matchParent))
        setSingleFirstLabel(this, false)
    }

    private fun singleFirstKeyBackground(): android.graphics.drawable.Drawable {
        val inset = dp(2)
        val face = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.RECTANGLE
            cornerRadius = dp(6).toFloat()
            setColor(theme.altKeyBackgroundColor)
        }
        val pressed = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.RECTANGLE
            cornerRadius = dp(6).toFloat()
            setColor(theme.keyPressHighlightColor)
        }
        val states = android.graphics.drawable.StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), pressed)
            addState(intArrayOf(), face)
        }
        return android.graphics.drawable.InsetDrawable(states, inset)
    }

    /** 当前是否「单字优先」。仅界面状态，引擎侧在一次组字结束后会自行清除。 */
    var singleFirst = false
        private set

    fun setSingleFirst(value: Boolean) {
        singleFirst = value
        setSingleFirstLabel(singleFirstKey, value)
    }

    private fun setSingleFirstLabel(key: View, single: Boolean) {
        ((key as? ViewGroup)?.getChildAt(0) as? android.widget.TextView)?.text =
            if (single) "字" else "全"
    }

    var pageUpBtn: ImageKeyView? = null
    var pageDnBtn: ImageKeyView? = null

    val embeddedKeyboard = Keyboard(context, theme).also {
        pageUpBtn = it.pageUpBtn
        pageDnBtn = it.pageDnBtn
    }

    init {
        id = R.id.expanded_candidate_view

        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val inset = dp(if (landscape) keyVerticalMarginLandscape else keyVerticalMargin)
        tabsContainer.background =
            singleSideBorderDrawable(dp(1), theme.dividerColor, Gravity.RIGHT, inset)
        if (!keyBorder) {
            backgroundColor = theme.barColor
            embeddedKeyboard.background =
                singleSideBorderDrawable(dp(1), theme.dividerColor, Gravity.LEFT, inset)
        }

        add(singleFirstKey, lParams {
            matchConstraintPercentWidth = 0.15f
            leftOfParent()
            bottomOfParent()
        })
        add(tabsContainer, lParams {
            matchConstraintPercentWidth = 0.15f
            topOfParent()
            leftOfParent()
            above(singleFirstKey)
        })
        tabsContainer.apply {
            add(scrollableTabs, lParams(matchParent, 0) {
                topOfParent()
                centerHorizontally()
                above(pinnedTabs)
            })
            add(pinnedTabs, lParams(matchParent, wrapContent) {
                bottomOfParent()
                centerHorizontally()
            })
        }
        add(recyclerView, lParams {
            topOfParent()
            leftToRightOf(tabsContainer)
            rightToLeftOf(embeddedKeyboard)
            bottomOfParent()
        })
        add(embeddedKeyboard, lParams {
            matchConstraintPercentWidth = 0.15f
            topOfParent()
            leftToRightOf(recyclerView)
            rightOfParent()
            bottomOfParent()
        })
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val keyHeight = if (h > 0) h / Keyboard.Layout.size else 0
        val lp = singleFirstKey.layoutParams
        if (lp != null && lp.height != keyHeight) {
            lp.height = keyHeight
            singleFirstKey.layoutParams = lp
        }
    }

    fun resetPosition() = resetPosition(0)

    /**
     * 回到列表中的 [position]。
     *
     * 滚动目标必须与 adapter 的 `offset`（= 已绑定数据的全局起点）一致，
     * 否则 `idx = position + offset` 会指向别的候选，点击/长按就会选错词。
     */
    fun resetPosition(position: Int) {
        recyclerView.scrollToPosition(position)
    }
}
