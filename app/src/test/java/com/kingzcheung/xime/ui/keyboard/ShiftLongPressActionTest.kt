package com.kingzcheung.xime.ui.keyboard

import com.kingzcheung.xime.keyboard.GestureAction
import com.kingzcheung.xime.settings.KeyAction
import com.kingzcheung.xime.settings.LongPressAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShiftLongPressActionTest {

    @Test
    fun `单个 command 长按动作被采用`() {
        val lp = LongPressAction(values = listOf(KeyAction(GestureAction.COMMAND, value = "shift_caps")))
        val action = shiftLongPressAction(lp)
        assertEquals(GestureAction.COMMAND, action!!.action)
        assertEquals("shift_caps", action.value)
    }

    @Test
    fun `未配置 多项 或 none 时不检测长按`() {
        assertNull(shiftLongPressAction(null))
        assertNull(shiftLongPressAction(LongPressAction(values = emptyList())))
        assertNull(
            shiftLongPressAction(
                LongPressAction(
                    values = listOf(
                        KeyAction(GestureAction.COMMAND, value = "shift_caps"),
                        KeyAction(GestureAction.COMMAND, value = "shift_single"),
                    )
                )
            )
        )
        assertNull(shiftLongPressAction(LongPressAction(values = listOf(KeyAction(GestureAction.NONE)))))
        assertNull(shiftLongPressAction(LongPressAction(values = listOf(KeyAction(null, value = "x")))))
    }
}
