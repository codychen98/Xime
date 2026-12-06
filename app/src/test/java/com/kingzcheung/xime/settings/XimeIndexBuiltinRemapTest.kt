package com.kingzcheung.xime.settings

import com.kingzcheung.xime.scheme.SchemeFiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** The market `builtin` entry (rime-wubi) must never share the internal builtin package id. */
class XimeIndexBuiltinRemapTest {

    private val directIndex = """
        index_version: 1
        updated_at: "2026-12-06"
        schemas:
          - id: builtin
            name: 默认方案
            currentVersion: 2.2.1
          - id: rime-ice
            name: 雾凇拼音
            currentVersion: 2026.06.30
    """.trimIndent()

    @Test
    fun `parseDirectIndex renames builtin entry to rime-wubi`() {
        val ids = XimeIndexParser.parseDirectIndex(directIndex).schemas.map { it.id }
        assertEquals(listOf(XimeIndexParser.MARKET_BUILTIN_LOCAL_ID, "rime-ice"), ids)
        assertFalse(SchemeFiles.BUILTIN_PACKAGE_ID in ids)
    }

    @Test
    fun `remap keeps every other field`() {
        val original = MarketScheme(id = "builtin", name = "默认方案", currentVersion = "2.2.1")
        val remapped = XimeIndexParser.remapBuiltinId(listOf(original)).single()
        assertEquals(original.copy(id = "rime-wubi"), remapped)
    }

    @Test
    fun `remap drops builtin when rime-wubi already exists`() {
        val real = MarketScheme(id = "rime-wubi", name = "rime-wubi", currentVersion = "3.0.0")
        val result = XimeIndexParser.remapBuiltinId(
            listOf(MarketScheme(id = "builtin", currentVersion = "2.2.1"), real),
        )
        assertEquals(listOf(real), result)
    }

    @Test
    fun `remap leaves lists without builtin untouched`() {
        val schemes = listOf(MarketScheme(id = "rime-ice"), MarketScheme(id = "cangjie"))
        assertEquals(schemes, XimeIndexParser.remapBuiltinId(schemes))
    }

    @Test
    fun `item for remapped entry is not an update without a rime-wubi record`() {
        val scheme = XimeIndexParser.parseDirectIndex(directIndex).schemas.first()
        val item = XimeIndexParser.toItem(scheme, "1.0.0", installedVersion = null)
        assertFalse(item.hasUpdate)
    }
}
