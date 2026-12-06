package com.kingzcheung.xime.rime

import com.kingzcheung.xime.util.FileLogger
import java.io.File

/**
 * 方案 `grammar/language` 指向的 `.gram` 不存在时，librime 的 octagram 初始化会卡住，
 * 之后按键全部吞掉（编码在涨但不出候选）。
 *
 * 部署前把这类失效引用临时停用：注释掉 language 行，并把 grammar 段改名成
 * grammar_disabled，等模型导入后重新部署即可恢复。
 */
internal object GrammarGuard {

    private const val TAG = "GrammarGuard"
    private val languagePattern = Regex("(?m)^\\s*language:\\s*(\\S+)\\s*$")

    /** @return 被临时停用的方案数。 */
    fun neutraliseMissing(rimeDir: File): Int {
        val gramNames = rimeDir.listFiles { f -> f.isFile && f.name.endsWith(".gram", ignoreCase = true) }
            ?.map { f -> f.name.substring(0, f.name.length - ".gram".length) }
            ?.toSet()
            .orEmpty()
        val schemaFiles = rimeDir.listFiles { f -> f.isFile && f.name.endsWith(".schema.yaml") }
            ?: return 0
        var touched = 0
        for (schemaFile in schemaFiles) {
            val text = runCatching { schemaFile.readText() }.getOrNull() ?: continue
            val patched = neutralise(text, gramNames) ?: continue
            try {
                schemaFile.writeText(patched)
                touched++
                FileLogger.w(TAG, "grammar model missing, disabled in ${schemaFile.name}")
            } catch (e: Exception) {
                FileLogger.e(TAG, "failed to disable missing grammar in ${schemaFile.name}", e)
            }
        }
        return touched
    }

    /** 纯文本变换：模型存在或无 grammar 段时返回 null（无需改写）。 */
    fun neutralise(text: String, gramNames: Set<String>): String? {
        if (!text.contains("grammar:")) return null
        val language = languagePattern.find(text.substringAfter("grammar:", ""))
            ?.groupValues?.getOrNull(1)
            ?.trim('\'', '"')
            ?: return null
        if (language in gramNames) return null
        val patched = text.lines().joinToString("\n") { line ->
            when {
                line.trimStart().startsWith("grammar:") -> line.replaceFirst("grammar:", "grammar_disabled:")
                line.trimStart().startsWith("language:") && line.contains(language) -> "# $line"
                else -> line
            }
        }
        return patched.takeIf { it != text }
    }
}
