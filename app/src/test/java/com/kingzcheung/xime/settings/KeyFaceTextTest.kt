package com.kingzcheung.xime.settings

import org.junit.Assert.assertEquals
import org.junit.Test

/** 英文键盘键帽文案：见 [KeysConfigHelper.asciiKeyFaceText]。 */
class KeyFaceTextTest {

    @Test
    fun `自定义 label 与提交值不同时显示 label`() {
        // qqq: { label: "123", value: "mode_change_number" }
        assertEquals(
            "123",
            KeysConfigHelper.asciiKeyFaceText(
                tapLabel = "123",
                rawCommitValue = "mode_change_number",
                isShifted = false,
            )
        )
    }

    @Test
    fun `字母键仍用提交值以跟随 shift`() {
        // 内置英文键盘 tap: "q" —— label 与提交值同字，不能把 "q" 当自定义文案
        assertEquals(
            "q",
            KeysConfigHelper.asciiKeyFaceText("q", "q", isShifted = false)
        )
        assertEquals(
            "Q",
            KeysConfigHelper.asciiKeyFaceText("q", "q", isShifted = true)
        )
    }

    @Test
    fun `无 label 时用提交值`() {
        assertEquals(
            "q",
            KeysConfigHelper.asciiKeyFaceText(null, "q", isShifted = false)
        )
        assertEquals(
            "Q",
            KeysConfigHelper.asciiKeyFaceText("", "q", isShifted = true)
        )
    }

    @Test
    fun `label 与提交值仅大小写不同时仍用提交值`() {
        assertEquals(
            "a",
            KeysConfigHelper.asciiKeyFaceText("A", "a", isShifted = false)
        )
        assertEquals(
            "A",
            KeysConfigHelper.asciiKeyFaceText("a", "a", isShifted = true)
        )
    }

    @Test
    fun `合并键 label 与代表字母不同时显示 label`() {
        // qw: { label: "qw", value: "q" }
        assertEquals(
            "qw",
            KeysConfigHelper.asciiKeyFaceText("qw", "q", isShifted = false)
        )
    }

    @Test
    fun `letter_case upper 时非 shift 也显示大写 自定义 label 不受影响`() {
        assertEquals("Q", KeysConfigHelper.asciiKeyFaceText("q", "q", isShifted = false, letterCaseUpper = true))
        assertEquals("Q", KeysConfigHelper.asciiKeyFaceText(null, "q", isShifted = false, letterCaseUpper = true))
        assertEquals("qw", KeysConfigHelper.asciiKeyFaceText("qw", "q", isShifted = false, letterCaseUpper = true))
    }

    @Test
    fun `letter_case 解析 默认 auto 且 custom 覆盖 default`() {
        val upper = "keyboard:\n  qwerty:\n    letter_case: upper\n  qwerty_en:\n    letter_case: upper\n"
        val auto = "keyboard:\n  qwerty_en:\n    letter_case: auto\n"
        val none = "keyboard:\n  qwerty:\n    button_layout: standard\n"
        assertEquals(Pair(false, false), KeysConfigHelper.parseLetterCaseTexts(none, null))
        assertEquals(Pair(true, true), KeysConfigHelper.parseLetterCaseTexts(upper, null))
        assertEquals(Pair(true, false), KeysConfigHelper.parseLetterCaseTexts(upper, auto))
        assertEquals(null, KeysConfigHelper.parseLetterCaseYamlText("keyboard:\n  qwerty:\n    letter_case: shout\n", "qwerty"))
    }
}
