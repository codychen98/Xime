package com.kingzcheung.xime.ui.settings

import com.kingzcheung.xime.R
import com.kingzcheung.xime.i18n.tr

import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.service.AppLanguageRules
import com.kingzcheung.xime.settings.SettingsPreferences

/**
 * 应用默认语言设置页。
 *
 * 顶部：未设置规则的应用使用的全局兜底语言（跟随方案 / 中文 / 英文）。
 * 下方：输入法自动记录的「用过的应用」，每个应用可设 跟随默认 / 中文 / 英文。
 * 不申请 QUERY_ALL_PACKAGES：包可见性限制下取不到应用名时直接显示包名。
 * 修改立即写入 prefs，下一次输入框获得焦点时生效。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppLanguageSettingsContent(onBack: () -> Unit) {
    val context = LocalContext.current
    var fallback by remember { mutableStateOf(SettingsPreferences.getAsciiGlobalFallback(context)) }
    var rules by remember { mutableStateOf(SettingsPreferences.getPerAppAsciiRules(context)) }
    val apps = remember { SettingsPreferences.getAsciiLearnedApps(context) }
    val labels = remember(apps) {
        val pm = context.packageManager
        apps.associate { it.pkg to appLabel(pm, it.pkg) }
    }

    val fallbackOptions = listOf(
        AppLanguageRules.LANG_FOLLOW to tr(R.string.s_gensuifangan),
        AppLanguageRules.LANG_CHINESE to tr(R.string.s_yuyan_zhongwen),
        AppLanguageRules.LANG_ENGLISH to tr(R.string.s_yuyan_yingwen),
    )
    val appOptions = listOf(
        AppLanguageRules.LANG_FOLLOW to tr(R.string.s_gensuimoren),
        AppLanguageRules.LANG_CHINESE to tr(R.string.s_yuyan_zhongwen),
        AppLanguageRules.LANG_ENGLISH to tr(R.string.s_yuyan_yingwen),
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = { Text(tr(R.string.s_yingyongmorenyuyan)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = tr(R.string.s_fanhui),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
        ) {
            item(key = "fallback") {
                SettingsSection(title = tr(R.string.s_weishezhiyingyongdemorenyuyan)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = tr(R.string.s_weishezhiyingyong_shuoming),
                            style = MaterialTheme.typography.bodySmall,
                            color = settingsSecondaryColor(),
                        )
                        LanguageChoiceRow(
                            options = fallbackOptions,
                            selected = fallback,
                            onSelect = { lang ->
                                SettingsPreferences.setAsciiGlobalFallback(context, lang)
                                fallback = lang
                            },
                        )
                    }
                }
            }

            item(key = "apps_header") {
                Text(
                    text = tr(R.string.s_yongguodeyingyong),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            if (apps.isEmpty()) {
                item(key = "apps_empty") {
                    Text(
                        text = tr(R.string.s_zanwuyongguodeyingyong),
                        style = MaterialTheme.typography.bodyMedium,
                        color = settingsSecondaryColor(),
                    )
                }
            } else {
                items(apps, key = { it.pkg }) { app ->
                    val label = labels[app.pkg] ?: app.pkg
                    SettingsSection(title = label) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (label != app.pkg) {
                                Text(
                                    text = app.pkg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = settingsSecondaryColor(),
                                )
                            }
                            LanguageChoiceRow(
                                options = appOptions,
                                selected = rules[app.pkg] ?: AppLanguageRules.LANG_FOLLOW,
                                onSelect = { lang ->
                                    SettingsPreferences.setPerAppAsciiRule(context, app.pkg, lang)
                                    rules = AppLanguageRules.withRule(rules, app.pkg, lang)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LanguageChoiceRow(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (value, label) ->
            FilterChip(
                selected = selected == value,
                onClick = { if (selected != value) onSelect(value) },
                label = { Text(label) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
        }
    }
}

private fun appLabel(pm: PackageManager, pkg: String): String = try {
    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
} catch (e: Exception) {
    pkg
}
