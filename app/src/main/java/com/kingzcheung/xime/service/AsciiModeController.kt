package com.kingzcheung.xime.service

import com.kingzcheung.xime.R

import com.kingzcheung.xime.i18n.tr

import android.view.inputmethod.EditorInfo
import com.kingzcheung.xime.rime.RimeEngine
import com.kingzcheung.xime.settings.SchemaManager
import com.kingzcheung.xime.settings.SettingsPreferences
import com.kingzcheung.xime.util.FileLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * ascii（中/西文）模式唯一控制入口。
 *
 * 状态权威：rime 引擎的 ascii_mode option。不持久化到 user.yaml，
 * 历史 var/option/ascii_mode 残留值无人读取，不再影响初始状态。
 *
 * 每个输入框的初始中/英由 [AppLanguageRules.decide] 决定：密码框 > 本次访问内手动切换 >
 * 按应用规则 > 外部粘性覆盖 > 全局兜底 > 方案默认。
 *
 * 「访问」（visit）：用户连续使用同一应用的期间。手动切换只在本次访问内保持
 * （跨输入框、收起/打开键盘仍有效），仅存内存；应用退到后台（[endVisit]，由
 * onUnbindInput 触发）或输入框所属包名变化时访问结束，规则重新生效。
 *
 * 引擎 ascii 的写入场景（均收敛到本类）：
 * - [switchAscii]：切换（用户显式 / 面板同步 / 外部自动化，[Reason] 区分语义）
 * - [applyStartDecision]：新输入会话的确定性决策
 * - [applySchemaDefault]：会话内切换方案后重新套用决策
 * - [restoreDefaultChoice]：会话结束归位（密码框临时态不残留）
 */
internal class AsciiModeController(private val service: XimeInputMethodService) {

    /** 当前访问所属包名；"" = 无访问（未绑定 / 包名未知） */
    @Volatile
    private var visitPkg: String = ""

    /** 本次访问内用户手动切换的结果；null = 未切换 */
    @Volatile
    private var visitManualAscii: Boolean? = null

    /** 当前输入框是否密码类（会话内切换方案时沿用） */
    @Volatile
    private var currentPassword: Boolean = false

    /** 访问结束：清除访问内手动切换（应用退到后台 / 输入连接解绑） */
    internal fun endVisit() {
        if (visitPkg.isNotEmpty() || visitManualAscii != null) {
            FileLogger.i(XimeInputMethodService.TAG, "endVisit: pkg=$visitPkg, manual=$visitManualAscii")
        }
        visitPkg = ""
        visitManualAscii = null
    }

    /**
     * restartInput（restarting=true）时密码属性是否变化。浏览器（GeckoView/WebView）的网页
     * 输入框共用同一个 View，切换输入框只走 restartInput，需据此重新套用决策。
     */
    internal fun passwordChanged(attribute: EditorInfo?): Boolean =
        EditorInfoClassifier.isPasswordEditor(attribute) != currentPassword

    /** 外部自动化（广播）写入粘性覆盖：接管本次访问，清除访问内手动切换 */
    internal fun onExternalOverride() {
        visitManualAscii = null
    }

    /** 旧版「已学习应用」残留 pref 是否已清理（每进程一次） */
    @Volatile
    private var legacyLearnedAppsRemoved: Boolean = false

    /** 新输入框开始：包名变化视为新访问（兜底） */
    private fun beginSession(pkg: String) {
        removeLegacyLearnedAppsOnce()
        if (pkg == visitPkg) return
        visitPkg = pkg
        visitManualAscii = null
    }

    private fun removeLegacyLearnedAppsOnce() {
        if (legacyLearnedAppsRemoved) return
        legacyLearnedAppsRemoved = true
        try {
            SettingsPreferences.removeLegacyAsciiLearnedApps(service)
        } catch (e: Exception) {
            FileLogger.e(XimeInputMethodService.TAG, "removeLegacyAsciiLearnedApps failed: ${e.message}")
        }
    }

    /** 按决策链计算目标 ascii（true = 英文） */
    private fun decideTarget(password: Boolean, schemaDefaultAscii: Boolean): Boolean =
        AppLanguageRules.decide(
            pkg = visitPkg,
            isPassword = password,
            visitManualAscii = visitManualAscii,
            rules = SettingsPreferences.getPerAppAsciiRules(service),
            overrideAscii = overrideAscii(),
            globalFallback = SettingsPreferences.getAsciiGlobalFallback(service),
            schemaDefaultAscii = schemaDefaultAscii,
        )

    /** 切换原因：仅用于日志溯源（均不持久化） */
    enum class Reason {
        /** 用户显式中西文切换（主键盘切换键、菜单中西开关）：清除外部粘性覆盖，用户意图优先 */
        USER_TOGGLE,

        /** 面板上下文同步（进/出数字·符号面板、面板内中西键） */
        PANEL_SYNC,

        /** 外部自动化切换（MacroDroid / Tasker 广播端点）：配合粘性覆盖，不清除覆盖 */
        EXTERNAL,
    }

    /**
     * 外部粘性覆盖（MacroDroid / Tasker）："ascii" = 英文，"chinese" = 中文，"" = 未设置。
     * 优先级低于按应用规则与访问内手动切换（见 [AppLanguageRules]）。用户键盘手动切换会清除。
     */
    private fun overrideAscii(): Boolean? = when (SettingsPreferences.getAsciiModeOverride(service)) {
        SettingsPreferences.ASCII_OVERRIDE_ENGLISH -> true
        SettingsPreferences.ASCII_OVERRIDE_CHINESE -> false
        else -> null
    }

    /**
     * 切换引擎 ascii 模式（toggle 语义），完成后权威同步 uiState 与键盘布局。
     * 由 ImeKeyRouter 在 key-processing 线程调用：toggleAsciiMode 阻塞等待 rimeLock
     * （部署/维护持锁时排队，完成后自动切换），不静默失败、不阻塞主线程。
     * 返回 false 仅表示引擎不可用（session 创建失败）。
     */
    internal suspend fun switchAscii(reason: Reason): Boolean {
        // 用户显式切换 = 用户接管，清除外部粘性覆盖（自动化不再跨会话生效）
        if (reason == Reason.USER_TOGGLE) {
            SettingsPreferences.setAsciiModeOverride(service, "")
        }
        val candState = service.candidateState.value
        val pendingEnglish = candState.pendingEnglishText
        FileLogger.i(
            XimeInputMethodService.TAG,
            "switchAscii[$reason]: start, pendingEnglish='${if (pendingEnglish.isEmpty()) "-" else pendingEnglish}', " +
                "isComposing=${candState.isComposing}, candidates=${candState.candidates.size}"
        )
        if (pendingEnglish.isNotEmpty()) {
            // 英文直接上屏模式：编码字符已逐字落盘，切模式只需结束本轮输入（清状态），
            // 不可再 commitText 否则会重复输出整个词。
            withContext(Dispatchers.Main) {
                service.candidateState.value = service.candidateState.value.copy(
                    pendingEnglishText = "",
                    associationCandidates = emptyList()
                )
            }
        } else if (candState.isComposing) {
            if (candState.candidates.isNotEmpty()) {
                service.keyRouter.selectCandidateAsync(0)
            } else {
                val input = candState.inputText
                if (input.isNotEmpty()) {
                    withContext(Dispatchers.Main) {
                        service.commitText(input)
                    }
                    service.rimeEngine.clearComposition()
                }
            }
        }
        val t0 = System.nanoTime()
        if (!service.rimeEngine.toggleAsciiMode()) {
            FileLogger.e(XimeInputMethodService.TAG, "switchAscii[$reason]: toggleAsciiMode FAILED (engine unavailable)")
            withContext(Dispatchers.Main) {
                android.widget.Toast.makeText(service, tr(R.string.s_shurufayinqingbukeyong_qingsha_73e8c), android.widget.Toast.LENGTH_SHORT).show()
            }
            return false
        }
        val ascii = service.rimeEngine.isAsciiMode()
        // 密码框内的切换属临时态，不作为本次访问的手动选择
        if (reason == Reason.USER_TOGGLE && !currentPassword) {
            visitManualAscii = ascii
        }
        FileLogger.i(
            XimeInputMethodService.TAG,
            "switchAscii[$reason]: toggleAsciiMode ok, took ${(System.nanoTime() - t0) / 1_000_000}ms, rime ascii=$ascii"
        )
        withContext(Dispatchers.Main) {
            // 显式同步 uiState.isAsciiMode（权威源 = rime 引擎状态），
            // 不依赖 updateUI 链路异步回写，避免键盘 UI 与 rime 状态脱钩。
            FileLogger.i(XimeInputMethodService.TAG, "switchAscii[$reason]: rime ascii=$ascii, ui before=${service.uiState.value.isAsciiMode}")
            service.uiState.value = service.uiState.value.copy(isAsciiMode = ascii)
            service.updateUI()
            // 主线程直接权威下发键盘布局切换（与 rime 状态一致），
            // 不依赖 Compose LaunchedEffect 侦测 uiState 后再异步 dispatch（部分机型调度延迟导致 UI 不更新）。
            val schemaId = service.rimeEngine.getCurrentSchema()
            service.keyboardViewModel.dispatch(
                com.kingzcheung.xime.ui.keyboard.KeyboardDispatchAction.AsciiModeChanged(ascii, schemaId)
            )
        }
        return true
    }

    /**
     * 当前方案是否声明默认英文（`ascii_mode reset: 1`，如内置纯英文方案）。
     * 这类方案在会话开始/结束时都必须保持英文，不能套用「默认中文」策略。
     */
    private fun schemaDefaultsToAscii(): Boolean {
        val schemaId = service.rimeEngine.getCurrentSchema()
        return schemaId.isNotEmpty() && SchemaManager.isAsciiDefaultSchema(service, schemaId)
    }

    /**
     * 切换方案后立即按决策链重新套用 ascii（方案默认值随新方案变化）。
     *
     * 新会话由 [applyStartDecision] 处理；但用户在当前会话里从中文方案切到 english
     * 时也必须立刻进入英文键盘，不能等下一次 onStartInput。
     */
    internal fun applySchemaDefault(schemaId: String): Boolean {
        if (!RimeEngine.isInitialized()) return service.uiState.value.isAsciiMode
        val schemaDefault = schemaId.isNotEmpty() && SchemaManager.isAsciiDefaultSchema(service, schemaId)
        val target = decideTarget(currentPassword, schemaDefault)
        if (service.rimeEngine.isAsciiMode() != target) {
            service.rimeEngine.setOption("ascii_mode", target)
            FileLogger.i(
                XimeInputMethodService.TAG,
                "applySchemaDefault: schema=$schemaId, ascii ${!target} -> $target"
            )
        }
        return target
    }

    /**
     * 新输入会话的 ascii 决策（决策链见类注释）。
     * 设置引擎选项并返回目标模式，供调用方同步 uiState 与键盘布局。
     */
    internal fun applyStartDecision(attribute: EditorInfo?): Boolean {
        beginSession(attribute?.packageName.orEmpty())
        val password = EditorInfoClassifier.isPasswordEditor(attribute)
        currentPassword = password
        if (!RimeEngine.isInitialized()) return service.uiState.value.isAsciiMode
        val target = decideTarget(password, schemaDefaultsToAscii())
        if (service.rimeEngine.isAsciiMode() != target) {
            service.rimeEngine.setOption("ascii_mode", target)
            FileLogger.i(
                XimeInputMethodService.TAG,
                "applyStartDecision: ascii ${!target} -> $target " +
                    "(pkg=$visitPkg, password=$password, manual=$visitManualAscii, override=${overrideAscii()})"
            )
        }
        return target
    }

    /**
     * 会话结束归位：引擎 ascii 回落到当前访问的决策结果（不含密码框临时态）。
     */
    internal fun restoreDefaultChoice() {
        currentPassword = false
        if (!RimeEngine.isInitialized()) return
        val target = decideTarget(password = false, schemaDefaultAscii = schemaDefaultsToAscii())
        if (service.rimeEngine.isAsciiMode() != target) {
            service.rimeEngine.setOption("ascii_mode", target)
            FileLogger.i(XimeInputMethodService.TAG, "restoreDefaultChoice: ascii ${!target} -> $target")
        }
    }
}
