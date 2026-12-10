/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.core

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DirectRimeDeploymentInputsTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun unchangedTimeContentEditRecompilesSourceBackedConfigsAndKeepsOtherArtifacts() {
        val user = temp.newFolder("user")
        val shared = temp.newFolder("shared")
        val state = temp.newFolder("records")
        val source = File(user, "test.schema.yaml").apply { writeText("old") }
        val build = File(user, "build").apply { mkdir() }
        val output = File(build, source.name).apply { writeText("compiled") }
        val orphan = File(build, "only.schema.yaml").apply { writeText("only copy") }
        val table = File(build, "test.table.bin").apply { writeText("dictionary") }
        val first = DirectRimeDeploymentInputs(state)
        first.inspect(user, shared).completed()
        first.inspect(user, shared).invalidateSourceBackedConfigs()
        assertTrue(output.exists())
        val originalTime = source.lastModified()
        source.writeText("new")
        assertTrue(source.setLastModified(originalTime))
        val reopened = DirectRimeDeploymentInputs(state)
        val edit = reopened.inspect(user, shared)
        edit.invalidateSourceBackedConfigs()
        assertFalse(output.exists())
        assertEquals("only copy", orphan.readText())
        assertEquals("dictionary", table.readText())
        assertTrue(reopened.inspect(user, shared).needsRecheck)
        edit.completed()
        assertFalse(reopened.inspect(user, shared).needsRecheck)
        assertTrue(runCatching { DirectRimeMaintenanceFiles.clearCompiledResources(user, shared) }.isFailure)
        assertTrue(orphan.exists() && table.exists())
    }
}
