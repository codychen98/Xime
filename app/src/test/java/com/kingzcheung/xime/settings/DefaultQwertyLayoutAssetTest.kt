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
    private val digits = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")

    @Test
    fun `行为 数字行 加三字母行 加无中英键的控制行`() {
        val yaml = ximeYamlText()
        for (section in sections) {
            val rows = KeysConfigHelper.parseKeyboardLayoutYamlText(yaml, section)
                ?: error("xime.yaml 缺少 $section rows")
            assertEquals(section, 5, rows.size)
            assertEquals(section, digits, rows[0])
            assertEquals(section, listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"), rows[1])
            assertEquals(section, listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"), rows[2])
            assertEquals(section, listOf("shift", "z", "x", "c", "v", "b", "n", "m", "delete"), rows[3])
            assertEquals(section, listOf("mode_change", "comma", "space", "period", "enter"), rows[4])
            assertFalse(section, "earth" in rows.flatten())
        }
    }

    @Test
    fun `数字行先上屏首候选 字母第一行无下滑数字`() {
        val yaml = ximeYamlText()
        for (section in sections) {
            val keys = KeysConfigHelper.parseKeyboardYamlSection(yaml, section)!!
            for (d in digits) {
                val tap = keys[d]?.tap ?: error("$section 缺少数字键 $d")
                assertEquals("$section/$d", GestureAction.COMMIT_DIGIT_AFTER_FIRST, tap.action)
                assertEquals("$section/$d", d, tap.value)
            }
            for (k in listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p")) {
                assertNull("$section/$k 不应有下滑", keys[k]?.swipeDown)
            }
            assertEquals("@", keys["a"]?.swipeDown?.value)
            assertEquals("'", keys["z"]?.swipeDown?.value)
        }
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
