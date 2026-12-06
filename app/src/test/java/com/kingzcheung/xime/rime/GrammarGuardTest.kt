package com.kingzcheung.xime.rime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class GrammarGuardTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val schema = "schema:\n  schema_id: wanxiang\n" +
        "grammar:\n  language: wanxiang-lts-zh-hans\n  collocation_max_length: 5\n" +
        "translator:\n  dictionary: wanxiang\n"

    @Test
    fun `模型缺失时停用 grammar 段并注释 language`() {
        val out = GrammarGuard.neutralise(schema, emptySet())!!
        assertTrue(out.contains("grammar_disabled:"))
        assertTrue(out.contains("#   language: wanxiang-lts-zh-hans"))
        assertFalse(Regex("(?m)^grammar:").containsMatchIn(out))
        assertTrue(out.contains("  dictionary: wanxiang"))
    }

    @Test
    fun `模型存在时不改写`() {
        assertNull(GrammarGuard.neutralise(schema, setOf("wanxiang-lts-zh-hans")))
    }

    @Test
    fun `无 grammar 段或已停用时不改写`() {
        assertNull(GrammarGuard.neutralise("schema:\n  schema_id: rime_ice\n", emptySet()))
        val disabled = GrammarGuard.neutralise(schema, emptySet())!!
        assertNull(GrammarGuard.neutralise(disabled, emptySet()))
    }

    @Test
    fun `按目录扫描只改模型缺失的方案`() {
        val rimeDir = tmp.newFolder("rime")
        val missing = File(rimeDir, "wanxiang.schema.yaml").apply { writeText(schema) }
        val present = File(rimeDir, "other.schema.yaml").apply {
            writeText("grammar:\n  language: XimeGboard\n")
        }
        File(rimeDir, "XimeGboard.gram").writeText("Rime::Grammar/1.0")

        assertEquals(1, GrammarGuard.neutraliseMissing(rimeDir))
        assertTrue(missing.readText().contains("grammar_disabled:"))
        assertEquals("grammar:\n  language: XimeGboard\n", present.readText())
    }
}
