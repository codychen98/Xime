package com.kingzcheung.xime.broadcast

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.kingzcheung.xime.R
import com.kingzcheung.xime.i18n.tr
import com.kingzcheung.xime.rime.RimeEngine
import com.kingzcheung.xime.service.AsciiModeController
import com.kingzcheung.xime.service.XimeInputMethodService
import com.kingzcheung.xime.settings.SettingsPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 外部中西文切换广播端点（MacroDroid / Tasker / adb 等自动化入口）。
 *
 * action:  `com.kingzcheung.xime.action.ASCII_MODE`
 * extra :  `state` = "toggle"（默认，中西文互换）| "english" | "chinese"
 *
 * 语义为**粘性覆盖**：跨输入会话生效（XIME 的中西文态默认是会话级的——收起键盘回到
 * 中文；外部覆盖绕过该行为），直到用户在键盘上手动切换（长按空格 / 菜单开关，视为
 * 用户接管并清除覆盖）或再次广播变更。密码输入框的临时强制英文不受影响。
 *
 * 用法示例：
 * - MacroDroid（无需 root）：动作「Send Intent」→ Broadcast，
 *   Action = `com.kingzcheung.xime.action.ASCII_MODE`，
 *   Target package = `com.kingzcheung.xime`，Extra 字段 `state` = `english` / `chinese` / `toggle`
 * - MacroDroid / Termux（root shell）：
 *   `am broadcast -a com.kingzcheung.xime.action.ASCII_MODE --es state english`
 *
 * 安全性：仅切换中西文模式，不接收文本数据；exported 的最坏影响是其他应用翻转输入
 * 模式（无隐私数据面）。
 */
class AsciiModeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_ASCII_MODE) return
        val state = (intent.getStringExtra(EXTRA_STATE) ?: STATE_TOGGLE).lowercase()

        val service = XimeInputMethodService.instance
        val currentOverride = SettingsPreferences.getAsciiModeOverride(context)
        // 当前有效态：外部覆盖优先，其次运行中引擎实况，缺省视为中文（普通方案默认）
        val currentAscii = when (currentOverride) {
            SettingsPreferences.ASCII_OVERRIDE_ENGLISH -> true
            SettingsPreferences.ASCII_OVERRIDE_CHINESE -> false
            else -> if (service != null && RimeEngine.isInitialized()) {
                runCatching { service.rimeEngine.isAsciiMode() }.getOrDefault(false)
            } else false
        }

        when (state) {
            STATE_ENGLISH -> apply(context, service, true)
            STATE_CHINESE -> apply(context, service, false)
            else -> apply(context, service, !currentAscii) // toggle
        }
    }

    private fun apply(context: Context, service: XimeInputMethodService?, toEnglish: Boolean) {
        SettingsPreferences.setAsciiModeOverride(
            context,
            if (toEnglish) SettingsPreferences.ASCII_OVERRIDE_ENGLISH else SettingsPreferences.ASCII_OVERRIDE_CHINESE
        )
        // 自动化接管本次访问：清除访问内手动切换，下个输入框按覆盖生效
        service?.asciiModeController?.onExternalOverride()
        // 服务在运行时立即切换当前会话；引擎已在目标态则只落覆盖（下次会话起生效）
        if (service != null && RimeEngine.isInitialized()) {
            val engineAscii = runCatching { service.rimeEngine.isAsciiMode() }.getOrDefault(toEnglish)
            if (engineAscii != toEnglish) {
                service.serviceScope.launch(Dispatchers.IO) {
                    service.asciiModeController.switchAscii(AsciiModeController.Reason.EXTERNAL)
                }
            }
        }
        Toast.makeText(
            context,
            if (toEnglish) tr(R.string.s_yiqiehuanweiyingwen) else tr(R.string.s_yiqiehuanweizhongwen),
            Toast.LENGTH_SHORT
        ).show()
    }

    companion object {
        const val ACTION_ASCII_MODE = "com.kingzcheung.xime.action.ASCII_MODE"
        const val EXTRA_STATE = "state"
        const val STATE_TOGGLE = "toggle"
        const val STATE_ENGLISH = "english"
        const val STATE_CHINESE = "chinese"
    }
}
