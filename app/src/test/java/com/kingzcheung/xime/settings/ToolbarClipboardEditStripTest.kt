package com.kingzcheung.xime.settings

import org.junit.Assert.assertEquals
import org.junit.Test

/** 工具栏剥离「编辑剪贴板」id 的纯函数单测。 */
class ToolbarClipboardEditStripTest {

    @Test
    fun `strips builtin and plugin clipboard_edit ids`() {
        val input = listOf(
            "clipboard",
            "clipboard_edit",
            "emoji",
            "com.kingzcheung.xime.plugin.clipboard_edit:open",
            "undo",
            "redo",
        )
        assertEquals(
            listOf("clipboard", "emoji", "undo", "redo"),
            SettingsPreferences.stripClipboardEditToolbarIds(input),
        )
    }

    @Test
    fun `leaves unrelated ids unchanged`() {
        val input = listOf("clipboard", "emoji", "undo", "redo")
        assertEquals(input, SettingsPreferences.stripClipboardEditToolbarIds(input))
    }
}
