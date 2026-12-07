package com.kingzcheung.xime.data

/** 符号选择器的一页：所属分类、分类内页序与该分类总页数。 */
data class FcitxSymbolPage(
    val categoryIndex: Int,
    val pageInCategory: Int,
    val pageCountInCategory: Int,
    val symbols: List<String>,
)

/**
 * fcitx5 风格分页：每页 28 个（10 + 10 + 8，第三行右侧为退格），各分类依次展平成一串页，
 * 左右滑动跨分类连续翻页。空分类（如尚无最近使用）也占一页，保证其标签可达。
 */
object FcitxSymbolPaging {

    const val PAGE_SIZE = 28
    const val ROW_SIZE = 10

    fun pages(categories: List<FcitxSymbolCategory>): List<FcitxSymbolPage> =
        categories.flatMapIndexed { index, category ->
            val chunks = category.symbols.chunked(PAGE_SIZE).ifEmpty { listOf(emptyList()) }
            chunks.mapIndexed { page, symbols ->
                FcitxSymbolPage(index, page, chunks.size, symbols)
            }
        }

    /** 分类首页在展平页序中的下标；分类不存在返回 0。 */
    fun firstPageOf(pages: List<FcitxSymbolPage>, categoryIndex: Int): Int =
        pages.indexOfFirst { it.categoryIndex == categoryIndex }.coerceAtLeast(0)

    /** 一页拆成三行：10 / 10 / 余下（最多 8）。 */
    fun rows(symbols: List<String>): List<List<String>> = listOf(
        symbols.take(ROW_SIZE),
        symbols.drop(ROW_SIZE).take(ROW_SIZE),
        symbols.drop(ROW_SIZE * 2).take(PAGE_SIZE - ROW_SIZE * 2),
    )
}
