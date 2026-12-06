package com.kingzcheung.xime.rime

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 旧版 `builtin` 占位版本只清 "0.0.0"，用户从市场装过的真实版本不动。 */
class BuiltinPlaceholderVersionTest {

    @Test
    fun `legacy placeholder is recognized`() {
        assertTrue(RimeConfigHelper.isLegacyBuiltinPlaceholder("0.0.0"))
    }

    @Test
    fun `missing record is not a placeholder`() {
        assertFalse(RimeConfigHelper.isLegacyBuiltinPlaceholder(null))
    }

    @Test
    fun `real market versions are kept`() {
        assertFalse(RimeConfigHelper.isLegacyBuiltinPlaceholder("2.2.2"))
        assertFalse(RimeConfigHelper.isLegacyBuiltinPlaceholder("v0.0.1"))
        assertFalse(RimeConfigHelper.isLegacyBuiltinPlaceholder(""))
    }
}
