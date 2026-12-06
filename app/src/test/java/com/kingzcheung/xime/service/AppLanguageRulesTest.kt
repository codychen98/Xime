package com.kingzcheung.xime.service

import com.kingzcheung.xime.service.AppLanguageRules.LANG_CHINESE
import com.kingzcheung.xime.service.AppLanguageRules.LANG_ENGLISH
import com.kingzcheung.xime.service.AppLanguageRules.LANG_FOLLOW
import com.kingzcheung.xime.service.AppLanguageRules.LearnedApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * AppLanguageRules：规则 JSON 编解码、已学习应用列表、会话 ascii 决策优先级链
 * （密码框 > 访问内手动切换 > 按应用规则 > 外部覆盖 > 全局兜底 > 方案默认）。
 */
class AppLanguageRulesTest {

    private val wechat = "com.tencent.mm"
    private val mixplorer = "com.mixplorer"
    private val rules = mapOf(wechat to LANG_CHINESE, mixplorer to LANG_ENGLISH)

    private fun decide(
        pkg: String? = wechat,
        isPassword: Boolean = false,
        visitManual: Boolean? = null,
        rules: Map<String, String> = this.rules,
        override: Boolean? = null,
        fallback: String? = LANG_FOLLOW,
        schemaDefault: Boolean = false,
    ) = AppLanguageRules.decide(pkg, isPassword, visitManual, rules, override, fallback, schemaDefault)

    // ── 决策链 ──

    @Test
    fun `密码框始终英文_压过所有其他来源`() {
        assertTrue(decide(isPassword = true, visitManual = false, override = false, fallback = LANG_CHINESE))
    }

    @Test
    fun `访问内手动切换压过按应用规则`() {
        assertTrue(decide(pkg = wechat, visitManual = true))
        assertFalse(decide(pkg = mixplorer, visitManual = false))
    }

    @Test
    fun `按应用规则压过外部覆盖与兜底`() {
        assertFalse(decide(pkg = wechat, override = true, fallback = LANG_ENGLISH, schemaDefault = true))
        assertTrue(decide(pkg = mixplorer, override = false, fallback = LANG_CHINESE))
    }

    @Test
    fun `无规则时外部覆盖压过兜底与方案默认`() {
        assertTrue(decide(pkg = "x.y", override = true, fallback = LANG_CHINESE))
        assertFalse(decide(pkg = "x.y", override = false, fallback = LANG_ENGLISH, schemaDefault = true))
    }

    @Test
    fun `无规则无覆盖时全局兜底压过方案默认`() {
        assertTrue(decide(pkg = "x.y", fallback = LANG_ENGLISH, schemaDefault = false))
        assertFalse(decide(pkg = "x.y", fallback = LANG_CHINESE, schemaDefault = true))
    }

    @Test
    fun `兜底为跟随方案时使用方案默认`() {
        assertTrue(decide(pkg = "x.y", fallback = LANG_FOLLOW, schemaDefault = true))
        assertFalse(decide(pkg = "x.y", fallback = LANG_FOLLOW, schemaDefault = false))
        assertTrue(decide(pkg = "x.y", fallback = null, schemaDefault = true))
        assertTrue(decide(pkg = "x.y", fallback = "garbage", schemaDefault = true))
    }

    @Test
    fun `包名为空或null时跳过按应用规则`() {
        assertTrue(decide(pkg = null, fallback = LANG_ENGLISH))
        assertTrue(decide(pkg = "", fallback = LANG_ENGLISH))
    }

    @Test
    fun `规则值非法时视为无规则`() {
        val bad = mapOf(wechat to "klingon")
        assertTrue(decide(pkg = wechat, rules = bad, fallback = LANG_ENGLISH))
    }

    // ── 语言值 ──

    @Test
    fun `语言值规范化与ascii映射`() {
        assertEquals(LANG_ENGLISH, AppLanguageRules.normalizeLanguage("english"))
        assertEquals(LANG_CHINESE, AppLanguageRules.normalizeLanguage("chinese"))
        assertEquals(LANG_FOLLOW, AppLanguageRules.normalizeLanguage("ascii"))
        assertEquals(LANG_FOLLOW, AppLanguageRules.normalizeLanguage(null))
        assertEquals(true, AppLanguageRules.languageToAscii(LANG_ENGLISH))
        assertEquals(false, AppLanguageRules.languageToAscii(LANG_CHINESE))
        assertNull(AppLanguageRules.languageToAscii(LANG_FOLLOW))
    }

    // ── 规则 JSON ──

    @Test
    fun `规则JSON往返`() {
        val json = AppLanguageRules.serializeRules(rules)
        assertEquals(rules, AppLanguageRules.parseRules(json))
    }

    @Test
    fun `规则JSON容错_空串null损坏与非法值`() {
        assertTrue(AppLanguageRules.parseRules(null).isEmpty())
        assertTrue(AppLanguageRules.parseRules("").isEmpty())
        assertTrue(AppLanguageRules.parseRules("{not json").isEmpty())
        assertEquals(
            mapOf(wechat to LANG_CHINESE),
            AppLanguageRules.parseRules("""{"com.tencent.mm":"chinese","a.b":"klingon","c.d":""}""")
        )
    }

    @Test
    fun `序列化丢弃跟随与非法值`() {
        val json = AppLanguageRules.serializeRules(mapOf(wechat to LANG_CHINESE, "a.b" to "", "" to LANG_ENGLISH))
        assertEquals(mapOf(wechat to LANG_CHINESE), AppLanguageRules.parseRules(json))
    }

    @Test
    fun `withRule设置覆盖与移除_不修改入参`() {
        val original = mapOf(wechat to LANG_CHINESE)
        assertEquals(LANG_ENGLISH, AppLanguageRules.withRule(original, wechat, LANG_ENGLISH)[wechat])
        assertEquals(LANG_ENGLISH, AppLanguageRules.withRule(original, mixplorer, LANG_ENGLISH)[mixplorer])
        assertTrue(AppLanguageRules.withRule(original, wechat, LANG_FOLLOW).isEmpty())
        assertEquals(original, AppLanguageRules.withRule(original, "", LANG_ENGLISH))
        assertEquals(mapOf(wechat to LANG_CHINESE), original)
    }

    // ── 已学习应用 ──

    @Test
    fun `记录新应用_追加并按最近使用排序`() {
        val apps = listOf(LearnedApp("a", 10))
        val updated = AppLanguageRules.recordLearnedApp(apps, "b", 20)
        assertEquals(listOf("b", "a"), updated.map { it.pkg })
        assertEquals(1, apps.size)
    }

    @Test
    fun `记录已有应用_更新时间不重复`() {
        val apps = listOf(LearnedApp("a", 10), LearnedApp("b", 5))
        val updated = AppLanguageRules.recordLearnedApp(apps, "b", 30)
        assertEquals(listOf(LearnedApp("b", 30), LearnedApp("a", 10)), updated)
    }

    @Test
    fun `超过上限淘汰最久未使用`() {
        val apps = listOf(LearnedApp("a", 10), LearnedApp("b", 20), LearnedApp("c", 30))
        val updated = AppLanguageRules.recordLearnedApp(apps, "d", 40, cap = 3)
        assertEquals(listOf("d", "c", "b"), updated.map { it.pkg })
    }

    @Test
    fun `空包名不记录`() {
        val apps = listOf(LearnedApp("a", 10))
        assertEquals(apps, AppLanguageRules.recordLearnedApp(apps, null, 20))
        assertEquals(apps, AppLanguageRules.recordLearnedApp(apps, "", 20))
    }

    @Test
    fun `已学习应用JSON往返与容错`() {
        val apps = listOf(LearnedApp("a", 10), LearnedApp("b", 20))
        assertEquals(apps, AppLanguageRules.parseLearnedApps(AppLanguageRules.serializeLearnedApps(apps)))
        assertTrue(AppLanguageRules.parseLearnedApps(null).isEmpty())
        assertTrue(AppLanguageRules.parseLearnedApps("[broken").isEmpty())
        assertEquals(
            listOf(LearnedApp("a", 1)),
            AppLanguageRules.parseLearnedApps("""[{"pkg":"a","lastUsed":1},{"pkg":""},{"x":1},{"pkg":"a","lastUsed":2}]""")
        )
    }
}
