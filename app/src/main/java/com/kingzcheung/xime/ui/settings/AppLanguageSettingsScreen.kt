package com.kingzcheung.xime.ui.settings

import com.kingzcheung.xime.R
import com.kingzcheung.xime.i18n.tr

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.service.AppLanguageRules
import com.kingzcheung.xime.settings.SettingsPreferences

/**
 * 应用默认语言设置页。
 *
 * 顶部：未设置规则的应用使用的全局兜底语言（跟随方案 / 中文 / 英文）。
 * 下方：应用选择器——所有有桌面图标的应用，可按应用名或包名搜索；
 * 已设置规则的应用置顶，每个应用可设 跟随默认 / 中文 / 英文。
 * 修改立即写入 prefs，下一次输入框获得焦点时生效。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppLanguageSettingsContent(onBack: () -> Unit) {
    val context = LocalContext.current
    var fallback by remember { mutableStateOf(SettingsPreferences.getAsciiGlobalFallback(context)) }
    var rules by remember { mutableStateOf(SettingsPreferences.getPerAppAsciiRules(context)) }
    var apps by remember { mutableStateOf<List<LaunchableApp>?>(null) }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        apps = loadLaunchableApps(context)
    }

    val grouped = remember(apps, rules, query) { filterAndGroup(apps.orEmpty(), rules, query) }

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
    val onRuleChange: (String, String) -> Unit = { pkg, lang ->
        SettingsPreferences.setPerAppAsciiRule(context, pkg, lang)
        rules = AppLanguageRules.withRule(rules, pkg, lang)
    }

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
            verticalArrangement = Arrangement.spacedBy(8.dp),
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

            item(key = "search") {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(tr(R.string.s_sousuoyingyong)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                )
            }

            when {
                apps == null -> item(key = "loading") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(
                            text = tr(R.string.s_zhengzaijiazaiyingyong),
                            style = MaterialTheme.typography.bodyMedium,
                            color = settingsSecondaryColor(),
                        )
                    }
                }
                grouped.withRule.isEmpty() && grouped.others.isEmpty() -> item(key = "no_match") {
                    Text(
                        text = tr(R.string.s_meiyoupipeideyingyong),
                        style = MaterialTheme.typography.bodyMedium,
                        color = settingsSecondaryColor(),
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                }
                else -> {
                    appSection("header_with_rule", tr(R.string.s_yishezhiguize), grouped.withRule, rules, appOptions, onRuleChange)
                    appSection("header_others", tr(R.string.s_quanbuyingyong), grouped.others, rules, appOptions, onRuleChange)
                }
            }
        }
    }
}

private fun LazyListScope.appSection(
    headerKey: String,
    title: String,
    apps: List<LaunchableApp>,
    rules: Map<String, String>,
    options: List<Pair<String, String>>,
    onRuleChange: (String, String) -> Unit,
) {
    if (apps.isEmpty()) return
    item(key = headerKey) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
    items(apps, key = { it.pkg }) { app ->
        AppRuleRow(
            app = app,
            options = options,
            selected = AppLanguageRules.normalizeLanguage(rules[app.pkg]),
            onSelect = { lang -> onRuleChange(app.pkg, lang) },
        )
    }
}

@Composable
private fun AppRuleRow(
    app: LaunchableApp,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val iconModifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                if (app.icon != null) {
                    Image(bitmap = app.icon, contentDescription = null, modifier = iconModifier)
                } else {
                    Box(modifier = iconModifier.background(MaterialTheme.colorScheme.surfaceVariant))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (app.label != app.pkg) {
                        Text(
                            text = app.pkg,
                            style = MaterialTheme.typography.bodySmall,
                            color = settingsSecondaryColor(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            LanguageChoiceRow(options = options, selected = selected, onSelect = onSelect)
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
