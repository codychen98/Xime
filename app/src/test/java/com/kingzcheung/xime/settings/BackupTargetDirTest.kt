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

    @Test
    fun `file name gets zip extension only when missing`() {
        assertEquals("xime_latest.zip", BackupTargetDir.normalizeFileName("xime_latest"))
        assertEquals("xime_latest.zip", BackupTargetDir.normalizeFileName("  xime_latest.zip "))
        assertEquals("Backup.ZIP", BackupTargetDir.normalizeFileName("Backup.ZIP"))
    }

    @Test
    fun `file name keeps spaces and Chinese`() {
        assertEquals("Xime 完整备份 最新.zip", BackupTargetDir.normalizeFileName("Xime 完整备份 最新"))
    }

    @Test
    fun `invalid file names are rejected`() {
        assertNull(BackupTargetDir.normalizeFileName(""))
        assertNull(BackupTargetDir.normalizeFileName("   "))
        assertNull(BackupTargetDir.normalizeFileName("a/b"))
        assertNull(BackupTargetDir.normalizeFileName("a\\b"))
        assertNull(BackupTargetDir.normalizeFileName("."))
        assertNull(BackupTargetDir.normalizeFileName(".."))
        assertNull(BackupTargetDir.normalizeFileName(".hidden"))
        assertNull(BackupTargetDir.normalizeFileName("a:b"))
        assertNull(BackupTargetDir.normalizeFileName("x".repeat(BackupTargetDir.MAX_FILE_NAME)))
    }

    @Test
    fun `file name at the length limit is accepted`() {
        val name = "x".repeat(BackupTargetDir.MAX_FILE_NAME - 4) + ".zip"
        assertEquals(name, BackupTargetDir.normalizeFileName(name))
    }
}
