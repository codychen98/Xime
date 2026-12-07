package com.kingzcheung.xime.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class BackupFileReplacerTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun source(content: String): File = tmp.newFile().apply { writeText(content) }

    private fun partials(dir: File): List<String> =
        dir.list().orEmpty().filter { it.endsWith(".partial") }

    @Test
    fun `creates missing folders and writes the file`() {
        val dir = File(tmp.root, "Download/Sync Folder/Backup")
        val result = BackupFileReplacer.replaceInDir(dir, "xime_latest.zip", source("new"), now = 1L)
        assertEquals(File(dir, "xime_latest.zip"), result)
        assertEquals("new", result.readText())
        assertEquals(listOf("xime_latest.zip"), dir.list()!!.toList())
    }

    @Test
    fun `replaces an existing file with the same name without a suffix copy`() {
        val dir = tmp.newFolder("Backup")
        File(dir, "xime_latest.zip").writeText("old")
        BackupFileReplacer.replaceInDir(dir, "xime_latest.zip", source("new"), now = 2L)
        assertEquals("new", File(dir, "xime_latest.zip").readText())
        assertEquals(listOf("xime_latest.zip"), dir.list()!!.toList())
    }

    @Test
    fun `other files in the folder are untouched`() {
        val dir = tmp.newFolder("Backup")
        File(dir, "other.zip").writeText("keep")
        BackupFileReplacer.replaceInDir(dir, "xime_latest.zip", source("new"), now = 3L)
        assertEquals("keep", File(dir, "other.zip").readText())
    }

    @Test
    fun `a folder with the target name fails and leaves no partial`() {
        val dir = tmp.newFolder("Backup")
        File(dir, "xime_latest.zip").mkdir()
        try {
            BackupFileReplacer.replaceInDir(dir, "xime_latest.zip", source("new"), now = 4L)
            fail("expected IOException")
        } catch (expected: IOException) {
            assertTrue(File(dir, "xime_latest.zip").isDirectory)
        }
        assertTrue(partials(dir).isEmpty())
    }

    @Test
    fun `missing source keeps the old file and leaves no partial`() {
        val dir = tmp.newFolder("Backup")
        File(dir, "xime_latest.zip").writeText("old")
        val missing = File(tmp.root, "does-not-exist.zip")
        try {
            BackupFileReplacer.replaceInDir(dir, "xime_latest.zip", missing, now = 5L)
            fail("expected an exception")
        } catch (expected: Exception) {
            assertFalse(missing.exists())
        }
        assertEquals("old", File(dir, "xime_latest.zip").readText())
        assertTrue(partials(dir).isEmpty())
    }
}
