package com.kingzcheung.xime.ui.settings

import com.kingzcheung.xime.service.AppLanguageRules.LANG_CHINESE
import com.kingzcheung.xime.service.AppLanguageRules.LANG_ENGLISH
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 应用选择器的过滤与分组：搜索匹配应用名 / 包名（忽略大小写），
 * 有规则的置顶，规则里找不到的包以包名补进置顶组。
 */
class LaunchableAppsTest {

    private val mix = LaunchableApp("com.mixplorer", "MiXplorer")
    private val wechat = LaunchableApp("com.tencent.mm", "微信")
    private val waterfox = LaunchableApp("net.waterfox.android.release", "Waterfox")
    private val apps = listOf(mix, wechat, waterfox)

    private fun pkgs(list: List<LaunchableApp>) = list.map { it.pkg }

    @Test
    fun `无规则无搜索词_全部在其余组且保持顺序`() {
        val grouped = filterAndGroup(apps, emptyMap(), "")
        assertTrue(grouped.withRule.isEmpty())
        assertEquals(pkgs(apps), pkgs(grouped.others))
    }

    @Test
    fun `有规则的应用置顶_不出现在其余组`() {
        val grouped = filterAndGroup(apps, mapOf(wechat.pkg to LANG_CHINESE), "")
        assertEquals(listOf(wechat.pkg), pkgs(grouped.withRule))
        assertEquals(listOf(mix.pkg, waterfox.pkg), pkgs(grouped.others))
    }

    @Test
    fun `非法规则值视为无规则`() {
        val grouped = filterAndGroup(apps, mapOf(wechat.pkg to "klingon", mix.pkg to ""), "")
        assertTrue(grouped.withRule.isEmpty())
        assertEquals(3, grouped.others.size)
    }

    @Test
    fun `规则包不在列表中时以包名补进置顶组末尾_按包名排序`() {
        val rules = mapOf("z.gone" to LANG_ENGLISH, wechat.pkg to LANG_CHINESE, "a.gone" to LANG_CHINESE)
        val grouped = filterAndGroup(apps, rules, "")
        assertEquals(listOf(wechat.pkg, "a.gone", "z.gone"), pkgs(grouped.withRule))
        assertEquals("a.gone", grouped.withRule[1].label)
        assertEquals(null, grouped.withRule[1].icon)
    }

    @Test
    fun `搜索匹配应用名_忽略大小写`() {
        assertEquals(listOf(mix.pkg), pkgs(filterAndGroup(apps, emptyMap(), "mix").others))
        assertEquals(listOf(wechat.pkg), pkgs(filterAndGroup(apps, emptyMap(), "微").others))
        assertEquals(listOf(waterfox.pkg), pkgs(filterAndGroup(apps, emptyMap(), "WATER").others))
    }

    @Test
    fun `搜索匹配包名`() {
        assertEquals(listOf(wechat.pkg), pkgs(filterAndGroup(apps, emptyMap(), "tencent").others))
    }

    @Test
    fun `搜索同时作用于两组_含孤立规则包`() {
        val rules = mapOf(wechat.pkg to LANG_CHINESE, "org.gone" to LANG_ENGLISH)
        val grouped = filterAndGroup(apps, rules, "gone")
        assertEquals(listOf("org.gone"), pkgs(grouped.withRule))
        assertTrue(grouped.others.isEmpty())
    }

    @Test
    fun `搜索词首尾空白被忽略_纯空白匹配全部`() {
        assertEquals(listOf(mix.pkg), pkgs(filterAndGroup(apps, emptyMap(), "  mix ").others))
        assertEquals(3, filterAndGroup(apps, emptyMap(), "   ").others.size)
    }

    @Test
    fun `无匹配时两组皆空`() {
        val grouped = filterAndGroup(apps, mapOf(wechat.pkg to LANG_CHINESE), "nothing-here")
        assertTrue(grouped.withRule.isEmpty())
        assertTrue(grouped.others.isEmpty())
    }
}
