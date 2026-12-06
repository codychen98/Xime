package com.kingzcheung.xime.scheme

import com.kingzcheung.xime.settings.SchemaManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 内置包含雾凇拼音（构建期 downloadRimeScheme 叠加 rime-ice 包）：
 * 全新安装默认启用并选中 rime_ice，且方案默认英文（ascii_mode reset: 1）。
 */
class BuiltinRimeIceDefaultTest {

    private fun assetsRimeDir(): File {
        var dir: File? = File(System.getProperty("user.dir")).absoluteFile
        while (dir != null) {
            File(dir, "src/main/assets/rime").takeIf { it.isDirectory }?.let { return it }
            File(dir, "app/src/main/assets/rime").takeIf { it.isDirectory }?.let { return it }
            dir = dir.parentFile
        }
        error("assets/rime not found")
    }

    @Test
    fun `内置清单首个方案是雾凇拼音`() {
        assertEquals("rime_ice", SchemaManager.BUILTIN_SCHEMAS.first())
    }

    @Test
    fun `全新安装按内置资产推导出启用并选中 rime_ice`() {
        val installed = SchemeFiles.installedSchemaIds(assetsRimeDir())
        assertTrue("assets/rime 缺少 rime_ice.schema.yaml", "rime_ice" in installed)

        val enabled = SchemeLogic.initialEnabled(SchemaManager.BUILTIN_SCHEMAS, installed)
        assertEquals("rime_ice", enabled.first())
        assertTrue("wubi86" in enabled)
        assertEquals("rime_ice", SchemeLogic.pickCurrent("rime_ice", enabled))
        assertEquals("rime_ice", SchemeLogic.pickCurrent("", enabled))
    }

    @Test
    fun `种子 default_custom 的 schema_list 以 rime_ice 开头`() {
        val text = File(assetsRimeDir(), "default.custom.yaml").readText()
        val (stripped, schemas) = SchemaManager.stripSchemaListBlock(text)
        assertEquals("rime_ice", schemas.first())
        assertTrue("wubi86" in schemas)
        assertTrue("剥离后不应残留 schema_list", "schema_list:" !in stripped)
        assertEquals("rime_ice", SchemeLogic.pickCurrent("rime_ice", schemas))
    }

    @Test
    fun `雾凇方案 ascii_mode 默认英文`() {
        val lines = File(assetsRimeDir(), "rime_ice.schema.yaml").readLines()
        val start = lines.indexOfFirst { it.trim() == "- name: ascii_mode" }
        assertTrue("rime_ice.schema.yaml 没有 ascii_mode 开关", start >= 0)
        val block = lines.drop(start + 1).takeWhile { !it.trim().startsWith("- ") && it.isNotBlank() }
        assertTrue("ascii_mode 缺少 reset: 1：$block", block.any { it.trim() == "reset: 1" })
    }
}
