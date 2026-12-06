package com.kingzcheung.xime.settings

import android.content.Context
import com.kingzcheung.xime.util.FileLogger

/**
 * 新装 / 清除数据后的首启设置种子：把 `assets/default_settings.json`
 * （[BackupManager.prefsToJson] 同格式的类型化 JSON）合并写入 `kime_settings`。
 *
 * 只在全新状态下应用一次；无论是否应用都写入标记，之后永不再评估，
 * 老用户升级时不会被覆盖。须在任何读取设置的组件之前调用（仅主进程）。
 */
object DefaultSettingsSeeder {

    private const val TAG = "DefaultSettingsSeeder"

    /** 同 SettingsPreferences.PREFS_NAME（私有常量，此处不依赖）。 */
    private const val PREFS_NAME = "kime_settings"

    internal const val ASSET_PATH = "default_settings.json"
    internal const val KEY_SEEDED = "default_settings_seeded"
    private const val KEY_SETUP_COMPLETED = "setup_completed"

    /** 出现任一即视为用户已使用过（非全新安装）：种子覆盖的键 + 主题/深色模式。 */
    internal val USER_VISIBLE_KEYS: Set<String> = setOf(
        "sound_enabled",
        "haptic_mode",
        "show_candidate_comments",
        "association_single_mode",
        "toolbar_buttons",
        "fuzzy_pinyin_rules",
        "ascii_global_fallback",
        "per_app_ascii_rules",
        "keyboard_theme",
        "dark_mode",
        "keyboard_height_dp",
    )

    /** 纯判定（可单测）：未标记、未完成引导、且不含任何用户可见设置键。 */
    internal fun shouldSeed(existingKeys: Set<String>): Boolean =
        KEY_SEEDED !in existingKeys &&
            KEY_SETUP_COMPLETED !in existingKeys &&
            existingKeys.none { it in USER_VISIBLE_KEYS }

    fun seedIfFreshInstall(context: Context) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val existing = prefs.all.keys
            if (KEY_SEEDED in existing) return
            if (shouldSeed(existing)) {
                val bytes = context.assets.open(ASSET_PATH).use { it.readBytes() }
                BackupManager.restorePrefsJson(prefs, bytes)
            }
            prefs.edit().putBoolean(KEY_SEEDED, true).apply()
        } catch (e: Exception) {
            FileLogger.e(TAG, "seed default settings failed", e)
        }
    }
}
