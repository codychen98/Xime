package com.kingzcheung.xime.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackupTargetDirTest {

    @Test
    fun `full storage path under Download keeps spaces in folder names`() {
        assertEquals(
            "Download/Sync Folder/PCloud Sync/Backup",
            BackupTargetDir.normalize("/storage/emulated/0/Download/Sync Folder/PCloud Sync/Backup"),
        )
    }

    @Test
    fun `sdcard alias relative form and trailing slashes are accepted`() {
        assertEquals("Download/Backup", BackupTargetDir.normalize("/sdcard/Download/Backup/"))
        assertEquals("Download/Backup", BackupTargetDir.normalize("Download/Backup"))
        assertEquals("Download/Backup", BackupTargetDir.normalize("download//Backup"))
        assertEquals("Download", BackupTargetDir.normalize("/storage/emulated/0/Download"))
    }

    @Test
    fun `blank means the default Download folder`() {
        assertEquals("Download", BackupTargetDir.normalize(""))
        assertEquals("Download", BackupTargetDir.normalize("   "))
    }

    @Test
    fun `locations outside Download and traversal are rejected`() {
        assertNull(BackupTargetDir.normalize("/storage/emulated/0/Documents/Backup"))
        assertNull(BackupTargetDir.normalize("/data/data/com.kingzcheung.xime"))
        assertNull(BackupTargetDir.normalize("Download/../Documents"))
        assertNull(BackupTargetDir.normalize("Download/./x"))
        assertNull(BackupTargetDir.normalize("Download/a:b"))
        assertNull(BackupTargetDir.normalize("Backup"))
    }
}
