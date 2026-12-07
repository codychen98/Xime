package com.kingzcheung.xime.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FcitxSymbolDataTest {

    private fun split(s: String): List<String> = s.split(" ")

    @Test
    fun `七个符号分类按 fcitx5 顺序`() {
        assertEquals(
            listOf("1?#", "( )", "⇄", "±", "①", "◇", "[全]"),
            FcitxSymbolData.categories.map { it.label }
        )
    }

    @Test
    fun `1?# 三页内容与 fcitx5 一致`() {
        val numbers = FcitxSymbolData.categories[0]
        assertEquals(84, numbers.symbols.size)
        val pages = FcitxSymbolPaging.pages(listOf(numbers))
        assertEquals(3, pages.size)
        assertEquals(
            listOf(
                split("1 2 3 4 5 6 7 8 9 0"),
                split("! @ # $ % ^ & * ( )"),
                listOf("'", "\"", "=", "_", "`", ":", ";", "?"),
            ),
            FcitxSymbolPaging.rows(pages[0].symbols)
        )
        assertEquals(
            listOf(
                listOf("~", "|", "+", "-", "\\", "/", "[", "]", "{", "}"),
                split("< > “ ” · ‘ ’ ¡ ¿ ¥"),
                split("€ £ ¢ © ® ℗ ™ ℠"),
            ),
            FcitxSymbolPaging.rows(pages[1].symbols)
        )
        assertEquals(
            listOf(
                split("° § № † ‡ ‥ … ‰ ※ ‾"),
                split("⁄ ‼ ⁇ ⁈ ⁉ √ π ± × ÷"),
                split("¶ ∆ ¤ µ ‹ › « »"),
            ),
            FcitxSymbolPaging.rows(pages[2].symbols)
        )
    }

    @Test
    fun `展平页序跨分类连续 且首页下标正确`() {
        val categories = listOf(FcitxSymbolCategory(FcitxSymbolData.RECENT_LABEL, emptyList())) +
            FcitxSymbolData.categories
        val pages = FcitxSymbolPaging.pages(categories)
        // 空的最近使用也占一页
        assertEquals(0, pages[0].categoryIndex)
        assertTrue(pages[0].symbols.isEmpty())
        assertEquals(1, FcitxSymbolPaging.firstPageOf(pages, 1))
        // 1?# 共 3 页，其后紧接 ( ) 首页
        assertEquals(4, FcitxSymbolPaging.firstPageOf(pages, 2))
        assertEquals(1, pages[3].categoryIndex)
        assertEquals(2, pages[3].pageInCategory)
        assertEquals(3, pages[3].pageCountInCategory)
        assertEquals(split("( ) [ ] { } （ ） ［ ］"), FcitxSymbolPaging.rows(pages[4].symbols)[0])
        // 每页不超过 28 个，且展平后不丢不重
        assertTrue(pages.all { it.symbols.size <= FcitxSymbolPaging.PAGE_SIZE })
        assertEquals(categories.sumOf { it.symbols.size }, pages.sumOf { it.symbols.size })
        assertEquals(0, FcitxSymbolPaging.firstPageOf(pages, 99))
    }
}
