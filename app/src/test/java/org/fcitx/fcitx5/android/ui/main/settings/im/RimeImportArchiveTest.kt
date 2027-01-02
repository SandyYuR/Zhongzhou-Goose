/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings.im

import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.view.allViews
import androidx.fragment.app.FragmentActivity
import org.fcitx.fcitx5.android.FcitxApplication
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.core.RawConfig
import org.fcitx.fcitx5.android.data.RimeSchemeAddition
import org.fcitx.fcitx5.android.ui.main.settings.behavior.editor.EditorApplicationShadow
import org.fcitx.fcitx5.android.utils.appContext
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = FcitxApplication::class, shadows = [EditorApplicationShadow::class])
class RimeImportArchiveTest {
    private fun accepts(vararg paths: String): Boolean {
        val archive = File.createTempFile("profile-validation-", ".zip", appContext.cacheDir)
        try {
            ZipOutputStream(archive.outputStream()).use { zip ->
                for (path in paths) {
                    zip.putNextEntry(ZipEntry(path))
                    if (!path.endsWith('/')) zip.write("fixture".toByteArray())
                    zip.closeEntry()
                }
            }
            val activity = Robolectric.buildActivity(RimeImportActivity::class.java).get()
            val validate = RimeImportActivity::class.java.getDeclaredMethod("validateRimeArchive", File::class.java)
                .apply { isAccessible = true }
            return try { validate.invoke(activity, archive); true }
            catch (e: java.lang.reflect.InvocationTargetException) {
                if (e.cause is IllegalArgumentException) false else throw e
            }
        } finally { archive.delete() }
    }

    @Test fun acceptsFlatAndWrappedConfigurationsWithNormalizedDotPaths() {
        for (config in listOf("default.yaml", "default.custom.yaml")) {
            assertTrue(accepts(config, "lua/test.lua"))
            assertTrue(accepts("wrapper/", "wrapper/$config", "wrapper/lua/test.lua"))
            assertTrue(accepts("./$config"))
            assertTrue(accepts("./wrapper/./$config"))
        }
    }

    @Test fun acceptsAnIncrementalPackOnlyWhenItsSchemaIsAtThePayloadRoot() {
        assertTrue(accepts("demo.schema.yaml", "dicts/demo.dict.yaml"))
        assertTrue(accepts("./pack/demo.schema.yaml", "pack/lua/module.lua"))
        assertFalse(accepts("pack/demo.schema.yaml", "other/readme.txt"))
        assertFalse(accepts("demo.dict.yaml", "README.txt"))
    }

    @Test fun additionPreviewOpensEveryGroupWithoutTruncatingPathsOrBuildingAllRows() {
        val controller = Robolectric.buildActivity(FragmentActivity::class.java)
        val activity = controller.get().apply { setTheme(R.style.Theme_FcitxSettings_Base_Light) }
        try {
            controller.setup()
            val target = RawConfig(arrayOf(RawConfig("Profile", "test"), RawConfig("Path", "/local")))
            val script = "lua/" + "a".repeat(215) + ".lua"
            val files = List(1_000) { "dicts/$it.dict.yaml" }
            val plan = RimeSchemeAddition.Plan(
                listOf("new.schema.yaml") + files + script,
                listOf("already-there.txt"), listOf("default.yaml"), "fixture"
            )
            val preview = activity.schemeAdditionPreview(target, plan)
            val controls = preview.allViews.filterIsInstance<TextView>().toList()
            assertTrue(controls.size < 20)
            assertTrue(controls.any { it.text.contains("Lua") })
            fun open(label: Int, expected: List<String>) {
                controls.single { it.text.toString() == activity.getString(label, expected.size) }.performClick()
                val dialog = ShadowDialog.getLatestDialog() as AlertDialog
                val list = requireNotNull(dialog.listView)
                assertEquals(expected.size, list.count)
                for (position in expected.indices) assertEquals(expected[position], list.getItemAtPosition(position))
                val last = list.adapter.getView(list.count - 1, null, list) as TextView
                assertEquals(expected.last(), last.text.toString())
                assertNull(last.ellipsize)
                dialog.dismiss()
            }
            open(R.string.rime_scheme_zip_new_files, plan.added)
            open(R.string.rime_scheme_zip_kept_files, plan.kept)
            open(R.string.rime_scheme_zip_excluded_files, plan.excluded)
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test fun rejectsMixedAndMultipleRootsIncludingEmptySiblings() {
        assertFalse(accepts("wrapper/default.yaml", "extra/"))
        assertFalse(accepts("wrapper/default.yaml", "readme.txt"))
        assertFalse(accepts("one/default.yaml", "two/default.custom.yaml"))
        assertFalse(accepts("one/two/default.yaml"))
        assertFalse(accepts("wrapper/metadata.json"))
    }

    @Test fun rejectsUnsafeFilesAndDirectoryEntries() {
        for (path in listOf("../escape", "/absolute/", "dir/../../escape/", "dir\\escape")) {
            assertFalse(path, accepts("default.yaml", path))
        }
    }
}
