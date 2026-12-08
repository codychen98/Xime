package com.kingzcheung.xime.settings

import com.kingzcheung.xime.keyboard.GestureAction
import com.kingzcheung.xime.ui.keyboard.modeChangeLongPressItems
import com.kingzcheung.xime.ui.keyboard.shiftLongPressAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 内置 xime.yaml 手机 26 键（qwerty / qwerty_en）的 fcitx5 风格默认布局。 */
class DefaultQwertyLayoutAssetTest {

    private val sections = listOf("qwerty", "qwerty_en")

    @Test
    fun `行为 三字母行 加无中英键的控制行 无常驻数字行`() {
        val yaml = ximeYamlText()
        for (section in sections) {
            val rows = KeysConfigHelper.parseKeyboardLayoutYamlText(yaml, section)
                ?: error("xime.yaml 缺少 $section rows")
            assertEquals(section, 4, rows.size)
            assertEquals(section, listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"), rows[0])
            assertEquals(section, listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"), rows[1])
            assertEquals(section, listOf("shift", "z", "x", "c", "v", "b", "n", "m", "delete"), rows[2])
            assertEquals(section, listOf("mode_change", "comma", "space", "period", "enter"), rows[3])
            assertFalse(section, "earth" in rows.flatten())
            assertFalse(section, rows.any { row -> row.any { it in "0123456789" } })
        }
    }

    @Test
    fun `字母第一行下滑数字字面 第二三行保留下滑符号 无常驻数字行`() {
        val yaml = ximeYamlText()
        val qpDigits = listOf(
            "q" to "1", "w" to "2", "e" to "3", "r" to "4", "t" to "5",
            "y" to "6", "u" to "7", "i" to "8", "o" to "9", "p" to "0",
        )
        for (section in sections) {
            val keys = KeysConfigHelper.parseKeyboardYamlSection(yaml, section)!!
            for (d in listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")) {
                assertNull("$section 不应有常驻数字键 $d", keys[d])
            }
            for ((k, digit) in qpDigits) {
                val swipe = keys[k]?.swipeDown ?: error("$section/$k 缺少下滑")
                assertEquals("$section/$k swipe_down", GestureAction.COMMIT_LITERAL_DIGIT, swipe.action)
                assertEquals("$section/$k swipe_down", digit, swipe.value)
                // 对象写法 label 可空；键面提示回退 value（与 KeyboardLayout 一致）
                val face = swipe.label.ifEmpty { swipe.value }
                assertEquals("$section/$k face", digit, face)
            }
            assertEquals("@", keys["a"]?.swipeDown?.value)
            assertEquals("'", keys["z"]?.swipeDown?.value)
        }
    }

    @Test
    fun `字母长按 第一行数字字面 第二三行与下滑同符号`() {
        val yaml = ximeYamlText()
        val qpDigits = listOf(
            "q" to "1", "w" to "2", "e" to "3", "r" to "4", "t" to "5",
            "y" to "6", "u" to "7", "i" to "8", "o" to "9", "p" to "0",
        )
        val rowSymbols = listOf(
            "a" to "@", "s" to "*", "d" to "+", "f" to "-", "g" to "=",
            "h" to "/", "j" to "_", "k" to "(", "l" to ")",
            "z" to "'", "x" to ":", "c" to "\"", "v" to "?", "b" to "!",
            "n" to "~", "m" to "\\",
        )
        for (section in sections) {
            val keys = KeysConfigHelper.parseKeyboardYamlSection(yaml, section)!!
            for ((k, digit) in qpDigits) {
                val lp = KeysConfigHelper.letterDirectLongPressAction(keys[k]?.longPress)
                    ?: error("$section/$k 缺少直接长按")
                assertEquals("$section/$k", GestureAction.COMMIT_LITERAL_DIGIT, lp.action)
                assertEquals("$section/$k", digit, lp.value)
                assertFalse("$section/$k", lp.bubble)
            }
            for ((k, sym) in rowSymbols) {
                val swipe = keys[k]?.swipeDown?.value
                assertEquals("$section/$k swipe_down", sym, swipe)
                val lp = KeysConfigHelper.letterDirectLongPressAction(keys[k]?.longPress)
                    ?: error("$section/$k 缺少直接长按")
                assertEquals("$section/$k", GestureAction.COMMIT, lp.action)
                assertEquals("$section/$k", sym, lp.value)
                assertFalse("$section/$k", lp.bubble)
            }
        }
    }

    @Test
    fun `拼音逗号句号全角 英文半角`() {
        val yaml = ximeYamlText()
        val zh = KeysConfigHelper.parseKeyboardYamlSection(yaml, "qwerty")!!
        assertEquals("，", zh["comma"]!!.tap!!.label)
        assertEquals("，", zh["comma"]!!.tap!!.value)
        assertEquals("。", zh["period"]!!.tap!!.label)
        assertEquals("。", zh["period"]!!.tap!!.value)
        val en = KeysConfigHelper.parseKeyboardYamlSection(yaml, "qwerty_en")!!
        assertEquals(",", en["comma"]!!.tap!!.label)
        assertEquals(",", en["comma"]!!.tap!!.value)
        assertEquals(".", en["period"]!!.tap!!.label)
        assertEquals(".", en["period"]!!.tap!!.value)
    }

    @Test
    fun `符号键打开符号面板且无长按菜单 shift 长按锁定大写`() {
        val yaml = ximeYamlText()
        for (section in sections) {
            val keys = KeysConfigHelper.parseKeyboardYamlSection(yaml, section)!!
            val mc = keys["mode_change"]!!
            assertEquals(section, "符号", mc.tap!!.label)
            assertEquals(section, GestureAction.COMMAND, mc.tap!!.action)
            assertEquals(section, "symbol", mc.tap!!.value)
            assertNull(section, mc.longPress)
            assertNull(section, modeChangeLongPressItems(mc.tap, mc.longPress?.values))

            val shiftLp = shiftLongPressAction(keys["shift"]!!.longPress)
            assertEquals(section, GestureAction.COMMAND, shiftLp!!.action)
            assertEquals(section, "shift_caps", shiftLp.value)
        }
    }

    @Test
    fun `字母键上滑显式关闭 不回退旧默认上滑表`() {
        val yaml = ximeYamlText()
        for (section in sections) {
            val keys = KeysConfigHelper.parseKeyboardYamlSection(yaml, section)!!
            for (k in 'a'..'z') {
                val swipeUp = keys[k.toString()]?.swipeUp ?: error("$section/$k 缺少 swipe_up")
                assertEquals("$section/$k", GestureAction.NONE, swipeUp.action)
                assertEquals("$section/$k", "", swipeUp.label)
                assertEquals("$section/$k", "", swipeUp.value)
            }
        }
    }

    @Test
    fun `字母键面恒大写`() {
        assertEquals(Pair(true, true), KeysConfigHelper.parseLetterCaseTexts(ximeYamlText(), null))
    }

    @Test
    fun `未改绑的 mode_change 仍回退数字和常用符号长按`() {
        assertEquals(listOf("number", "common_symbol"), modeChangeLongPressItems(null, null))
        assertEquals(
            listOf("number", "common_symbol"),
            modeChangeLongPressItems(KeyAction(GestureAction.COMMAND, value = "mode_change"), null)
        )
        assertTrue(modeChangeLongPressItems(KeyAction(GestureAction.COMMAND, value = "symbol"), null) == null)
    }

    private fun ximeYamlText(): String {
        var dir: File? = File(System.getProperty("user.dir")).absoluteFile
        while (dir != null) {
            listOf("src/main/assets/xime.yaml", "app/src/main/assets/xime.yaml")
                .map { File(dir, it) }
                .firstOrNull { it.exists() }
                ?.let { return it.readText() }
            dir = dir.parentFile
        }
        error("找不到 xime.yaml")
    }
}
