package com.kingzcheung.xime.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SetupWizardLogicTest {

    @Test
    fun `已启用且是默认输入法时跳过向导`() {
        assertEquals(WizardStart.SKIP, decideWizardStart(enabled = true, isDefault = true))
    }

    @Test
    fun `已启用但不是默认时直接弹选择器`() {
        assertEquals(WizardStart.OPEN_PICKER, decideWizardStart(enabled = true, isDefault = false))
    }

    @Test
    fun `未启用时显示启用页`() {
        assertEquals(WizardStart.ENABLE_PAGE, decideWizardStart(enabled = false, isDefault = false))
        assertEquals(WizardStart.ENABLE_PAGE, decideWizardStart(enabled = false, isDefault = true))
    }

    @Test
    fun `默认输入法判断按包名加斜杠前缀`() {
        val pkg = "com.kingzcheung.xime"
        assertTrue(isDefaultImeOf("com.kingzcheung.xime/.service.XimeInputMethodService", pkg))
        assertFalse(isDefaultImeOf("com.google.android.inputmethod.latin/com.android.inputmethod.latin.LatinIME", pkg))
        assertFalse(isDefaultImeOf("com.kingzcheung.ximeplus/.Ime", pkg))
        assertFalse(isDefaultImeOf(null, pkg))
        assertFalse(isDefaultImeOf("", pkg))
    }
}
