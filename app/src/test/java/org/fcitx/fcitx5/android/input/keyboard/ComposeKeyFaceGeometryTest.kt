package org.fcitx.fcitx5.android.input.keyboard

import android.graphics.Rect
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.core.view.allViews
import androidx.lifecycle.setViewTreeLifecycleOwner
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.fcitx.fcitx5.android.FcitxApplication
import org.fcitx.fcitx5.android.core.InputMethodEntry
import org.fcitx.fcitx5.android.data.prefs.AppPrefs
import org.fcitx.fcitx5.android.data.prefs.SplitKeyboardStateManager
import org.fcitx.fcitx5.android.data.theme.ThemeManager
import org.fcitx.fcitx5.android.data.theme.ThemePreset
import org.fcitx.fcitx5.android.ui.main.settings.behavior.editor.EditorApplicationShadow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30, 35], application = FcitxApplication::class, shadows = [EditorApplicationShadow::class])
class ComposeKeyFaceGeometryTest {
    @Test fun gridSwipeHintsFollowTheOverrideAcrossStyleRefreshAndReturn() {
        val layout = Json.parseToJsonElement("""{
          "preview":{"sections":[{"type":"grid","columns":2,"rows":2,"keys":[
            {"type":"LayoutSwitchKey","label":"切换","column":0,"row":0,"rowSpan":2,
             "composeOverride":{"type":"LayoutSwitchKey","label":"选字","swipeDownLabel":"下页",
               "swipeDown":{"macro":[{"type":"tap","keys":[{"fcitx":"Page_Down"}]}]}}},
            {"type":"MacroKey","label":"编辑","column":1,"row":0,
             "tap":{"macro":[{"type":"text","text":"a"}]},
             "composeOverride":{"type":"MacroKey","independentColor":true,"label":"撤销",
               "tap":{"macro":[{"type":"text","text":"b"}]},"swipeUpLabel":"上页",
               "swipeUp":{"macro":[{"type":"tap","keys":[{"fcitx":"Page_Up"}]}]}}},
            {"type":"BackspaceKey","column":1,"row":1}
          ]}]}
        }""").jsonObject
        val context = RuntimeEnvironment.getApplication()
        SplitKeyboardStateManager.init(context)
        val labels = ThemeManager.prefs.showKeyAltLabels
        val previous = labels.getValue()
        TextKeyboard.withPreviewLayout(layout) {
            val ime = InputMethodEntry("preview")
            val keyboard = TextKeyboard(context, ThemePreset.PixelLight, ime, isPreview = true)
            try {
                labels.setValue(true)
                keyboard.setLayoutVariantOverride(LayoutVariant.Docked)
                keyboard.onInputMethodUpdate(ime)
                keyboard.measure(View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(360, View.MeasureSpec.EXACTLY))
                keyboard.layout(0, 0, 600, 360)
                val base = keyboard.allViews.filterIsInstance<AltTextKeyView>().map { it.def }.toList()
                assertEquals(2, base.size)
                repeat(2) {
                    keyboard.onCompositionStateChanged(true)
                    keyboard.refreshStyleLight()
                    val keys = keyboard.allViews.filterIsInstance<AltTextKeyView>().toList()
                    val down = keys.single { it.mainText.text.toString() == "选字" }
                    val up = keys.single { it.mainText.text.toString() == "撤销" }
                    assertEquals("下页", down.altText1.text.toString())
                    assertEquals(View.VISIBLE, down.altText1.visibility)
                    assertEquals("上页", up.altText.text.toString())
                    assertEquals(View.VISIBLE, up.altText.visibility)
                    assertTrue(down.shouldTriggerAltBySwipe(10, SwipeSymbolDirection.Up))
                    assertFalse(down.shouldTriggerAltBySwipe(-10, SwipeSymbolDirection.Up))
                    assertTrue(up.shouldTriggerAltBySwipe(-10, SwipeSymbolDirection.Down))
                    assertFalse(up.shouldTriggerAltBySwipe(10, SwipeSymbolDirection.Down))
                    assertTrue(base.none { it.directionalSwipeLabels })
                    keyboard.onCompositionStateChanged(false)
                    keyboard.allViews.filterIsInstance<AltTextKeyView>().forEach { key ->
                        assertFalse(key.renderedAppearance.directionalSwipeLabels)
                        assertEquals(View.GONE, key.altText.visibility)
                        assertEquals(View.GONE, key.altText1.visibility)
                    }
                }
            } finally {
                labels.setValue(previous)
                keyboard.onDetach()
            }
        }
    }

    private fun faceWidths(keys: List<AltTextKeyView>) = keys.map { key ->
        key.measure(View.MeasureSpec.makeMeasureSpec(200, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(100, View.MeasureSpec.EXACTLY))
        key.layout(0, 0, 200, 100)
        key.bounds.width()
    }

    @Test fun releasingAHeldPairAppliesCapsLockToTheReplacementWithoutChangingItsTextMacro() {
        val layout = Json.parseToJsonElement("""{"default":[[{
          "type":"MacroKey","label":"X C","tap":{"macro":[{"type":"tap","keys":[{"fcitx":"X"}]}]},
          "composeOverride":{"type":"MacroKey","label":"a","tap":{"macro":[{"type":"text","text":"a"}]}}
        }]]}""").jsonObject
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().visible()
        SplitKeyboardStateManager.init(activity.get())
        try {
            TextKeyboard.withPreviewLayout(layout) {
                val ime = InputMethodEntry("rime")
                val keyboard = TextKeyboard(activity.get(), ThemePreset.PixelLight, ime, isPreview = true)
                try {
                    activity.get().setContentView(keyboard)
                    keyboard.setViewTreeLifecycleOwner(activity.get())
                    keyboard.setLayoutVariantOverride(LayoutVariant.Docked)
                    keyboard.onInputMethodUpdate(ime)
                    keyboard.onAttach()
                    ReflectionHelpers.callInstanceMethod<Unit>(keyboard, "onAction",
                        ReflectionHelpers.ClassParameter.from(KeyAction::class.java, KeyAction.CapsAction(true)),
                        ReflectionHelpers.ClassParameter.from(KeyActionListener.Source::class.java, KeyActionListener.Source.Keyboard))
                    val actions = mutableListOf<KeyAction>()
                    keyboard.keyActionListener = KeyActionListener { action, _ -> actions += action }
                    keyboard.measure(View.MeasureSpec.makeMeasureSpec(640, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(320, View.MeasureSpec.EXACTLY))
                    keyboard.layout(0, 0, 640, 320)
                    fun key() = keyboard.allViews.filterIsInstance<AltTextKeyView>().single()
                    val original = key()
                    val hit = Rect(0, 0, original.width, original.height)
                    keyboard.offsetDescendantRectToMyCoords(original, hit)
                    assertTrue(!hit.isEmpty)
                    val downTime = SystemClock.uptimeMillis()
                    fun dispatch(action: Int, time: Long) {
                        val event = MotionEvent.obtain(downTime, time, action, hit.exactCenterX(), hit.exactCenterY(), 0)
                        try { assertTrue(keyboard.dispatchTouchEvent(event)) } finally { event.recycle() }
                    }
                    dispatch(MotionEvent.ACTION_DOWN, downTime)
                    assertTrue(original.isPressed)
                    keyboard.onCompositionStateChanged(true)
                    assertSame(original, key())
                    dispatch(MotionEvent.ACTION_UP, downTime + 30)
                    val replacement = key()
                    assertNotSame(original, replacement)
                    assertEquals(View.VISIBLE, replacement.mainText.visibility)
                    assertEquals("A", replacement.mainText.text.toString())
                    shadowOf(Looper.getMainLooper()).idle()
                    assertEquals(listOf(KeyAction.CommitAction("a"), KeyAction.MacroConsumedAction), actions)
                } finally {
                    keyboard.onDetach()
                }
            }
        } finally {
            activity.get().finish()
            activity.pause().stop().destroy()
        }
    }

    @Test fun immediateAndDeferredLetterGroupReplacementsKeepTheActualEdgeKeyFaces() {
        val context = RuntimeEnvironment.getApplication()
        SplitKeyboardStateManager.init(context)
        val expand = AppPrefs.getInstance().keyboard.expandKeypressArea
        val previous = expand.getValue()
        val layout = Json.parseToJsonElement("""{"default":[[
          {"type":"AlphabetKey","main":"W","alt":"1","weight":0.2,"displayText":"W E",
           "composeOverride":{"type":"AlphabetKey","main":"W","alt":"1","displayText":"WRE"}},
          {"type":"AlphabetKey","main":"B","alt":"2","weight":0.2,"displayText":"B N",
           "composeOverride":{"type":"AlphabetKey","main":"B","alt":"2","displayText":"B M"}}
        ]]}""").jsonObject
        try {
            expand.setValue(true)
            TextKeyboard.withPreviewLayout(layout) {
                val ime = InputMethodEntry("rime")
                val keyboard = TextKeyboard(context, ThemePreset.PixelLight, initialIme = ime, isPreview = true)
                try {
                    keyboard.setLayoutVariantOverride(LayoutVariant.Docked)
                    keyboard.onInputMethodUpdate(ime)
                    fun keys() = keyboard.allViews.filterIsInstance<AltTextKeyView>().toList()
                    val original = keys()
                    assertEquals(2, original.size)
                    assertTrue(original.first().layoutMarginLeft > 0f)
                    assertTrue(original.last().layoutMarginRight > 0f)
                    val widths = faceWidths(original)
                    assertTrue(widths.all { it in 1 until 200 })
                    original.last().isPressed = true
                    keyboard.onCompositionStateChanged(true)
                    val immediate = keys()
                    assertNotSame(original.first(), immediate.first())
                    assertSame(original.last(), immediate.last())
                    original.last().isPressed = false
                    ReflectionHelpers.callInstanceMethod<Unit>(keyboard, "flushDeferredComposeRecreations")
                    val replaced = keys()
                    assertNotSame(original.last(), replaced.last())
                    assertEquals(
                        listOf(listOf("keys.letter.w", "keys.letter.r", "keys.letter.e"), listOf("keys.letter.b", "keys.letter.m")),
                        replaced.map { it.themedLetterIconSlots }
                    )
                    assertEquals(widths, faceWidths(replaced))
                    keyboard.onCompositionStateChanged(false)
                    assertEquals(widths, faceWidths(keys()))
                } finally {
                    keyboard.onDetach()
                }
            }
        } finally {
            expand.setValue(previous)
        }
    }
}
