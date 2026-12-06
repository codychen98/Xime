package com.kingzcheung.xime.rime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 内置语法模型由 downloadGrammarModel 下载进 assets；缺失或损坏时 librime 无法加载搭配模型。 */
class GrammarAssetTest {

    private fun gramAsset(): File {
        var dir: File? = File(System.getProperty("user.dir")).absoluteFile
        while (dir != null) {
            File(dir, "src/main/assets/gram/XimeGboard.gram").takeIf { it.isFile }?.let { return it }
            File(dir, "app/src/main/assets/gram/XimeGboard.gram").takeIf { it.isFile }?.let { return it }
            dir = dir.parentFile
        }
        error("assets/gram/XimeGboard.gram not found")
    }

    @Test
    fun `内置语法模型存在且为 octagram 格式`() {
        val file = gramAsset()
        assertTrue("模型文件过小", file.length() > 1_000_000)
        val magic = "Rime::Grammar"
        val head = file.inputStream().use { input -> ByteArray(magic.length).also { input.read(it) } }
        assertEquals(magic, String(head, Charsets.US_ASCII))
    }
}
