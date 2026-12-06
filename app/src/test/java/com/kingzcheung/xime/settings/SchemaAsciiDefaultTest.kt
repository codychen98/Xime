package com.kingzcheung.xime.settings

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.io.File

/**
 * 「方案声明默认英文」判定：内置 English 方案靠 `switches.ascii_mode.reset: 1`
 * 在切换方案/新输入会话时保持英文；普通中文方案 reset 0 或未声明，不受影响。
 */
class SchemaAsciiDefaultTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun contextWithRimeDir(): Pair<Context, File> {
        val filesDir = tmp.newFolder("files")
        val rimeDir = File(filesDir, "rime").apply { mkdirs() }
        val context = mock<Context>()
        whenever(context.filesDir).thenReturn(filesDir)
        return context to rimeDir
    }

    private fun writeSchema(rimeDir: File, id: String, content: String) {
        File(rimeDir, "$id.schema.yaml").writeText(content)
    }

    @Test
    fun `ascii_mode reset 1 视为默认英文方案`() {
        val (context, rimeDir) = contextWithRimeDir()
        writeSchema(
            rimeDir, "english",
            """
            schema:
              schema_id: english
              name: English
            switches:
              - name: ascii_mode
                reset: 1
                states: [ 中文, 英文 ]
            """.trimIndent(),
        )
        assertTrue(SchemaManager.isAsciiDefaultSchema(context, "english"))
    }

    @Test
    fun `reset 0 或未声明不算默认英文`() {
        val (context, rimeDir) = contextWithRimeDir()
        writeSchema(
            rimeDir, "wubi86",
            """
            schema:
              schema_id: wubi86
              name: 五笔86
            switches:
              - name: ascii_mode
                reset: 0
                states: [ 中文, 英文 ]
            """.trimIndent(),
        )
        writeSchema(
            rimeDir, "pinyin_simp",
            """
            schema:
              schema_id: pinyin_simp
              name: 简体拼音
            switches:
              - name: ascii_mode
                states: [ 中文, 英文 ]
            """.trimIndent(),
        )
        assertFalse(SchemaManager.isAsciiDefaultSchema(context, "wubi86"))
        assertFalse(SchemaManager.isAsciiDefaultSchema(context, "pinyin_simp"))
        assertFalse(SchemaManager.isAsciiDefaultSchema(context, "missing"))
        assertNull(SchemaManager.schemaSwitchReset(context, "pinyin_simp", "ascii_punct"))
    }

    /** 内置雾凇拼音：默认英文 + 半角标点（对齐 fcitx5-android 标点插件关闭）。 */
    @Test
    fun `内置雾凇方案声明 ascii_mode 与 ascii_punct reset 1`() {
        val switches = SchemaManager.parseSchemaSwitches(repoFile("rime/rime_ice.schema.yaml"))
        val asciiMode = switches.firstOrNull { it.name == "ascii_mode" }
        assertNotNull(asciiMode)
        assertEquals(1, asciiMode!!.reset)
        val asciiPunct = switches.firstOrNull { it.name == "ascii_punct" }
        assertNotNull(asciiPunct)
        assertEquals(1, asciiPunct!!.reset)
    }

    /** 内置包只含雾凇拼音一套方案：rime-wubi 的 English 方案与 english_spacing.lua 不再打包。 */
    @Test
    fun `内置资产不再包含 English 方案`() {
        assertNull(repoFileOrNull("rime/english.schema.yaml"))
        assertNull(repoFileOrNull("rime/lua/english_spacing.lua"))
    }

    private fun repoFile(rel: String): File = repoFileOrNull(rel) ?: error("$rel not found")

    private fun repoFileOrNull(rel: String): File? {
        var dir: File? = File(System.getProperty("user.dir")).absoluteFile
        while (dir != null) {
            File(dir, "src/main/assets/$rel").takeIf { it.isFile }?.let { return it }
            File(dir, "app/src/main/assets/$rel").takeIf { it.isFile }?.let { return it }
            dir = dir.parentFile
        }
        return null
    }
}
