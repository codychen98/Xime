package com.kingzcheung.xime.ui.settings

import android.content.Context
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import com.kingzcheung.xime.scheme.SchemeStore
import com.kingzcheung.xime.settings.SchemaManager
import com.kingzcheung.xime.settings.SettingsPreferences

/** 首次打开应用（setup_completed == false）时向导的起始状态。 */
enum class WizardStart {
    /** 已启用且已是默认输入法：静默完成设置，不显示向导。 */
    SKIP,
    /** 已启用但不是默认：直接弹出系统输入法选择器。 */
    OPEN_PICKER,
    /** 未启用：显示启用页。 */
    ENABLE_PAGE
}

fun decideWizardStart(enabled: Boolean, isDefault: Boolean): WizardStart = when {
    enabled && isDefault -> WizardStart.SKIP
    enabled -> WizardStart.OPEN_PICKER
    else -> WizardStart.ENABLE_PAGE
}

/** [defaultImeId] 为 Settings.Secure.DEFAULT_INPUT_METHOD 的值，形如 `包名/服务类名`。 */
fun isDefaultImeOf(defaultImeId: String?, packageName: String): Boolean =
    defaultImeId?.startsWith("$packageName/") == true

fun isXimeEnabled(context: Context): Boolean {
    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        ?: return false
    return imm.enabledInputMethodList.any { it.packageName == context.packageName }
}

fun isXimeDefault(context: Context): Boolean {
    val id = try {
        Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
    } catch (e: SecurityException) {
        null
    }
    return isDefaultImeOf(id, context.packageName)
}

/** 仅在调用方窗口持有焦点时生效（系统限制）。 */
fun showImePicker(context: Context) {
    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
    imm?.showInputMethodPicker()
}

/**
 * 标记设置完成。当前方案设为第一个已启用的方案，
 * 否则 currentSchema 可能停留在未启用的方案上，导致键盘无法输入中文。
 */
fun completeSetup(context: Context) {
    val enabled = SchemaManager.getEnabledSchemas(context)
    if (enabled.isNotEmpty()) {
        SchemeStore.setCurrent(context, enabled.first())
    }
    SettingsPreferences.setSetupCompleted(context, true)
}

/** 已启用且已是默认输入法时静默完成设置并返回 true（不显示向导）。 */
fun skipWizardIfReady(context: Context): Boolean {
    val start = decideWizardStart(isXimeEnabled(context), isXimeDefault(context))
    if (start != WizardStart.SKIP) return false
    completeSetup(context)
    return true
}
