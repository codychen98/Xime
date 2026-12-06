package com.kingzcheung.xime.settings

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DefaultSettingsSeederTest {

    private fun seedAsset(): JSONObject =
        JSONObject(File("src/main/assets/${DefaultSettingsSeeder.ASSET_PATH}").readText(Charsets.UTF_8))

    @Test
    fun `empty prefs seed`() {
        assertTrue(DefaultSettingsSeeder.shouldSeed(emptySet()))
    }

    @Test
    fun `internal keys alone still seed`() {
        assertTrue(DefaultSettingsSeeder.shouldSeed(setOf("rime_installation_id", "schema_list_migrated")))
    }

    @Test
    fun `marker blocks seeding`() {
        assertFalse(DefaultSettingsSeeder.shouldSeed(setOf(DefaultSettingsSeeder.KEY_SEEDED)))
    }

    @Test
    fun `completed setup blocks seeding`() {
        assertFalse(DefaultSettingsSeeder.shouldSeed(setOf("setup_completed")))
    }

    @Test
    fun `any user visible key blocks seeding`() {
        for (key in DefaultSettingsSeeder.USER_VISIBLE_KEYS) {
            assertFalse(key, DefaultSettingsSeeder.shouldSeed(setOf(key)))
        }
    }

    @Test
    fun `asset keys are all user visible keys`() {
        val keys = seedAsset().keys().asSequence().toSet()
        assertTrue(keys.isNotEmpty())
        assertTrue((keys - DefaultSettingsSeeder.USER_VISIBLE_KEYS).toString(),
            DefaultSettingsSeeder.USER_VISIBLE_KEYS.containsAll(keys))
    }

    @Test
    fun `asset excludes personal and sync data`() {
        val keys = seedAsset().keys().asSequence().toSet()
        for (key in keys) {
            assertFalse(key, key.contains("webdav", ignoreCase = true))
            assertFalse(key, key.startsWith("plugin_cfg"))
        }
        assertFalse(keys.contains("rime_installation_id"))
        assertFalse(keys.contains("per_app_ascii_rules"))
        assertFalse(keys.contains("ascii_mode_override"))
        assertFalse(keys.contains("setup_completed"))
        assertFalse(keys.contains(DefaultSettingsSeeder.KEY_SEEDED))
    }

    @Test
    fun `asset entries use valid types`() {
        val root = seedAsset()
        val validTypes = setOf("b", "i", "l", "f", "s", "ss")
        for (key in root.keys()) {
            val entry = root.getJSONObject(key)
            assertTrue(key, entry.getString("t") in validTypes)
            assertTrue(key, entry.has("v"))
        }
    }

    @Test
    fun `asset values match approved defaults`() {
        val root = seedAsset()
        assertFalse(root.getJSONObject("sound_enabled").getBoolean("v"))
        assertEquals("disabled", root.getJSONObject("haptic_mode").getString("v"))
        assertFalse(root.getJSONObject("show_candidate_comments").getBoolean("v"))
        assertTrue(root.getJSONObject("association_single_mode").getBoolean("v"))
        assertEquals("english", root.getJSONObject("ascii_global_fallback").getString("v"))
        assertEquals("i", root.getJSONObject("keyboard_height_dp").getString("t"))
        assertEquals(321, root.getJSONObject("keyboard_height_dp").getInt("v"))
        assertEquals(
            "clipboard,emoji,undo,redo,com.kingzcheung.xime.plugin.clipboard_edit:open",
            root.getJSONObject("toolbar_buttons").getString("v"),
        )
    }

    @Test
    fun `asset fuzzy rules are known catalog ids`() {
        val arr = seedAsset().getJSONObject("fuzzy_pinyin_rules").getJSONArray("v")
        val ids = (0 until arr.length()).map { arr.getString(it) }.toSet()
        val catalog = FuzzyPinyinRules.all.map { it.id }.toSet()
        assertEquals(19, ids.size)
        assertEquals(catalog, ids)
    }
}
