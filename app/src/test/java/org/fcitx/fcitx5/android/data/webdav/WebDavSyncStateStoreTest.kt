/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.data.webdav

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WebDavSyncStateStoreTest {
    @Test
    fun stateFilesAreScopedToDestinationAndAccountButNotPassword() {
        val directory = File("state")
        val first = WebDavConfig("https://example.com/dav/", "sync", "alice", "old-password")
        val otherDirectory = first.copy(remoteDir = "other")
        val otherAccount = first.copy(username = "bob")

        val firstFile = WebDavSyncStateStore.fileForTarget(directory, first)
        assertNotEquals(firstFile, WebDavSyncStateStore.fileForTarget(directory, otherDirectory))
        assertNotEquals(firstFile, WebDavSyncStateStore.fileForTarget(directory, otherAccount))
        assertEquals(
            firstFile,
            WebDavSyncStateStore.fileForTarget(directory, first.copy(password = "new-password"))
        )
        assertTrue(firstFile.name.startsWith("webdav-sync-state-"))
        assertTrue(firstFile.name.endsWith(".json"))
    }
}
