package com.kingzcheung.xime.ui.settings

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.kingzcheung.xime.service.AppLanguageRules
import com.kingzcheung.xime.util.FileLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale

/**
 * 应用默认语言页的应用选择器数据源。
 *
 * 只列「有桌面图标的应用」（MAIN/LAUNCHER），依赖 manifest 的 <queries> 声明，
 * 不申请 QUERY_ALL_PACKAGES。
 */
data class LaunchableApp(
    val pkg: String,
    val label: String,
    val icon: ImageBitmap? = null,
)

/** 已设置规则的应用（置顶）与其余应用，两组都已按搜索词过滤 */
data class GroupedApps(
    val withRule: List<LaunchableApp>,
    val others: List<LaunchableApp>,
)

private const val TAG = "LaunchableApps"
private const val ICON_SIZE_DP = 48

/**
 * 读取所有可启动应用，按应用名（本地化排序）排列。在 IO 线程执行，永不抛异常：
 * 单个应用读取失败时跳过该应用，图标失败时只丢图标。
 */
suspend fun loadLaunchableApps(context: Context): List<LaunchableApp> = withContext(Dispatchers.IO) {
    try {
        val pm = context.packageManager
        val iconPx = (ICON_SIZE_DP * context.resources.displayMetrics.density).toInt().coerceAtLeast(1)
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        val resolved = pm.queryIntentActivities(intent, 0)
        val collator = Collator.getInstance(Locale.getDefault())
        resolved
            .distinctBy { it.activityInfo?.packageName }
            .mapNotNull { toLaunchableApp(pm, it, iconPx) }
            .sortedWith { a, b -> collator.compare(a.label, b.label) }
    } catch (e: Exception) {
        FileLogger.w(TAG, "加载应用列表失败", e)
        emptyList()
    }
}

private fun toLaunchableApp(pm: PackageManager, info: ResolveInfo, iconPx: Int): LaunchableApp? {
    val pkg = info.activityInfo?.packageName
    if (pkg.isNullOrBlank()) return null
    return try {
        val label = info.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
        val icon = try {
            info.loadIcon(pm)?.toBitmap(iconPx, iconPx)?.asImageBitmap()
        } catch (e: Exception) {
            null
        }
        LaunchableApp(pkg, label, icon)
    } catch (e: Exception) {
        FileLogger.w(TAG, "读取应用信息失败: $pkg", e)
        null
    }
}

/**
 * 按搜索词过滤并分组（纯函数，可 JVM 单测）。
 *
 * - 搜索词匹配应用名或包名，忽略大小写；空白搜索词匹配全部。
 * - 有规则的应用置顶；规则里有、但应用列表里找不到的包（已卸载 / 不可见）
 *   以包名作为名称追加在置顶组末尾，保证规则总能被移除。
 * - 两组内部保持 [apps] 的原有顺序。
 */
fun filterAndGroup(
    apps: List<LaunchableApp>,
    rules: Map<String, String>,
    query: String,
): GroupedApps {
    val q = query.trim()
    fun matches(app: LaunchableApp): Boolean =
        q.isEmpty() || app.label.contains(q, ignoreCase = true) || app.pkg.contains(q, ignoreCase = true)
    fun hasRule(pkg: String): Boolean =
        AppLanguageRules.normalizeLanguage(rules[pkg]) != AppLanguageRules.LANG_FOLLOW

    val known = apps.map { it.pkg }.toSet()
    val orphans = rules.keys
        .filter { it.isNotBlank() && it !in known && hasRule(it) }
        .sorted()
        .map { LaunchableApp(pkg = it, label = it) }
    val (ruled, rest) = apps.partition { hasRule(it.pkg) }
    return GroupedApps(
        withRule = (ruled + orphans).filter(::matches),
        others = rest.filter(::matches),
    )
}
