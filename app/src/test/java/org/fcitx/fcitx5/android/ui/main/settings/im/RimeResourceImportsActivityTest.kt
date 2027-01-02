/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings.im

import android.view.View
import android.widget.TextView
import androidx.core.view.allViews
import androidx.recyclerview.widget.RecyclerView
import org.fcitx.fcitx5.android.FcitxApplication
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.data.RimeResourceImports.Asset
import org.fcitx.fcitx5.android.data.RimeResourceImports.Binding
import org.fcitx.fcitx5.android.data.RimeResourceImports.Catalog
import org.fcitx.fcitx5.android.data.RimeResourceImports.Kind
import org.fcitx.fcitx5.android.data.RimeResourceImports.Manifest
import org.fcitx.fcitx5.android.data.RimeResourceImports.Resource
import org.fcitx.fcitx5.android.data.RimeResourceImports.Scheme
import org.fcitx.fcitx5.android.ui.main.settings.behavior.editor.EditorApplicationShadow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w320dp-h720dp-xhdpi", application = FcitxApplication::class,
    shadows = [EditorApplicationShadow::class])
class RimeResourceImportsActivityTest {
    private val first = Resource("\$first", "常用词", Kind.DICTIONARY)
    private val second = Resource("\$second", "专业词", Kind.DICTIONARY)
    private val bound = Asset(Kind.DICTIONARY, "medical.dict.yaml", "医学词库")
    private val absent = Asset(Kind.DICTIONARY, "absent.dict.yaml", "已丢失")
    private val catalog = Catalog("profile", "/data", listOf(
        Scheme("one", "方案一", listOf(first, second, Resource("\$rewrite", "滤镜", Kind.REWRITE,
            importable = false, reason = "请改用文件列表"))),
        Scheme("two", "方案二", listOf(first)),
    ), Manifest(listOf(bound, absent, Asset(Kind.AUXILIARY, "codes.yaml", "辅助")),
        listOf(Binding(Kind.DICTIONARY, second.symbol, bound.file, enabled = false))),
        missingAssets = listOf(absent))

    @Test fun existingFilesExcludeDisabledBindingsAndMissingAssetsOnlyForThisTarget() {
        assertEquals(listOf(bound), catalog.availableAssets(first))
        assertTrue(catalog.availableAssets(second).isEmpty())
    }

    @Test fun unboundTargetsAppearAndOnlyRepeatedKindsHaveASection() {
        // Render an already scanned catalog before the activity starts its native observer.
        val controller = Robolectric.buildActivity(RimeResourceImportsActivity::class.java).create()
        try {
            val activity = controller.get()
            ReflectionHelpers.setField(activity, "current", RimeResourceImportsViewModel.State(catalog, busy = false))
            ReflectionHelpers.callInstanceMethod<Unit>(activity, "render")
            val list = activity.window.decorView.allViews.filterIsInstance<RecyclerView>().single()
            list.measure(View.MeasureSpec.makeMeasureSpec(640, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(4200, View.MeasureSpec.EXACTLY))
            list.layout(0, 0, 640, 4200)
            val texts = list.allViews.filterIsInstance<TextView>().filter { it.visibility == View.VISIBLE }
                .map { it.text.toString() }.toList()
            assertTrue(texts.containsAll(listOf("方案一", "方案二", "常用词", "专业词", "滤镜", "医学词库")))
            assertTrue(texts.any { "请改用文件列表" in it })
            assertTrue(texts.any { activity.getString(R.string.resource_import_shared_short, 2) in it })
            assertEquals(1, texts.count { it == activity.getString(R.string.resource_import_type_dictionary) })
            assertEquals(0, texts.count { it == activity.getString(R.string.resource_import_type_rewrite) })
            assertEquals(1, texts.count { it == activity.getString(R.string.resource_import_existing) })
        } finally {
            controller.destroy()
        }
    }
}
