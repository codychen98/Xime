package com.kingzcheung.xime.service

import org.json.JSONArray
import org.json.JSONObject

/**
 * 按应用默认语言（中/英）的纯逻辑：规则 JSON 编解码、已学习应用列表维护、
 * 新输入会话的 ascii 决策链。无 Android 依赖（org.json 除外），可 JVM 单测。
 *
 * 决策优先级（高 → 低）：
 * 1. 密码类输入框 → 英文
 * 2. 本次访问内的手动切换（visit-sticky，仅内存）
 * 3. 按应用规则（per_app_ascii_rules）
 * 4. 外部粘性覆盖（MacroDroid / Tasker 广播）
 * 5. 全局兜底语言（ascii_global_fallback："" 跟随方案 / english / chinese）
 * 6. 方案声明的默认值（ascii_mode reset）
 */
object AppLanguageRules {

    const val LANG_ENGLISH = "english"
    const val LANG_CHINESE = "chinese"

    /** 全局兜底 / 规则值：空串 = 跟随方案（无规则） */
    const val LANG_FOLLOW = ""

    /** 已学习应用列表上限，超出时淘汰最久未使用的 */
    const val LEARNED_APPS_CAP = 100

    private const val KEY_PKG = "pkg"
    private const val KEY_LAST_USED = "lastUsed"

    data class LearnedApp(val pkg: String, val lastUsed: Long)

    /** 规范化语言值：仅接受 english / chinese，其余（含 null）视为跟随 */
    fun normalizeLanguage(value: String?): String = when (value) {
        LANG_ENGLISH, LANG_CHINESE -> value
        else -> LANG_FOLLOW
    }

    /** 语言值 → ascii 目标：english = true，chinese = false，跟随 = null */
    fun languageToAscii(value: String?): Boolean? = when (normalizeLanguage(value)) {
        LANG_ENGLISH -> true
        LANG_CHINESE -> false
        else -> null
    }

    fun parseRules(json: String?): Map<String, String> {
        if (json.isNullOrBlank()) return emptyMap()
        return try {
            val obj = JSONObject(json)
            obj.keys().asSequence()
                .filter { it.isNotBlank() }
                .mapNotNull { pkg ->
                    val lang = normalizeLanguage(obj.optString(pkg, ""))
                    if (lang == LANG_FOLLOW) null else pkg to lang
                }
                .toMap()
        } catch (e: Exception) {
            emptyMap()
        }
    }

    fun serializeRules(rules: Map<String, String>): String {
        val obj = JSONObject()
        rules.forEach { (pkg, lang) ->
            val normalized = normalizeLanguage(lang)
            if (pkg.isNotBlank() && normalized != LANG_FOLLOW) obj.put(pkg, normalized)
        }
        return obj.toString()
    }

    /** 返回设置（或移除，lang 为跟随时）某应用规则后的新映射，不修改入参 */
    fun withRule(rules: Map<String, String>, pkg: String, lang: String?): Map<String, String> {
        if (pkg.isBlank()) return rules
        val normalized = normalizeLanguage(lang)
        return if (normalized == LANG_FOLLOW) rules - pkg else rules + (pkg to normalized)
    }

    fun parseLearnedApps(json: String?): List<LearnedApp> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            (0 until arr.length())
                .mapNotNull { i ->
                    val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                    val pkg = obj.optString(KEY_PKG, "")
                    if (pkg.isBlank()) null else LearnedApp(pkg, obj.optLong(KEY_LAST_USED, 0L))
                }
                .distinctBy { it.pkg }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun serializeLearnedApps(apps: List<LearnedApp>): String {
        val arr = JSONArray()
        apps.forEach { app ->
            arr.put(JSONObject().put(KEY_PKG, app.pkg).put(KEY_LAST_USED, app.lastUsed))
        }
        return arr.toString()
    }

    /**
     * 记录一次应用使用：已存在则更新 lastUsed，否则追加；超过 [cap] 时淘汰最久未使用的。
     * 结果按 lastUsed 降序（最近使用在前）。pkg 为空时原样返回。
     */
    fun recordLearnedApp(
        apps: List<LearnedApp>,
        pkg: String?,
        now: Long,
        cap: Int = LEARNED_APPS_CAP,
    ): List<LearnedApp> {
        if (pkg.isNullOrBlank()) return apps
        val updated = apps.filter { it.pkg != pkg } + LearnedApp(pkg, now)
        return updated.sortedByDescending { it.lastUsed }.take(cap.coerceAtLeast(1))
    }

    /**
     * 新输入会话的 ascii 目标（true = 英文）。
     *
     * @param pkg 当前输入框所属应用包名（EditorInfo.packageName，可为 null）
     * @param isPassword 是否密码类输入框
     * @param visitManualAscii 本次访问内用户手动切换的结果，null = 未切换
     * @param rules 按应用规则映射
     * @param overrideAscii 外部粘性覆盖，null = 未设置
     * @param globalFallback 全局兜底语言（"" / english / chinese）
     * @param schemaDefaultAscii 当前方案是否声明默认英文
     */
    fun decide(
        pkg: String?,
        isPassword: Boolean,
        visitManualAscii: Boolean?,
        rules: Map<String, String>,
        overrideAscii: Boolean?,
        globalFallback: String?,
        schemaDefaultAscii: Boolean,
    ): Boolean {
        if (isPassword) return true
        if (visitManualAscii != null) return visitManualAscii
        val appRule = if (pkg.isNullOrBlank()) null else languageToAscii(rules[pkg])
        return appRule
            ?: overrideAscii
            ?: languageToAscii(globalFallback)
            ?: schemaDefaultAscii
    }
}
