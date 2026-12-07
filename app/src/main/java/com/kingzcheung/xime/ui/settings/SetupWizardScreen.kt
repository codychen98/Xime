package com.kingzcheung.xime.ui.settings

import com.kingzcheung.xime.R

import com.kingzcheung.xime.i18n.tr

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kingzcheung.xime.ui.ContentMaxWidth
import kotlinx.coroutines.delay

/** 向导内主操作按钮：限制最大宽度，避免平板上被拉伸得过宽。 */
private fun Modifier.wizardButton(): Modifier =
    this.widthIn(max = 360.dp).fillMaxWidth().padding(vertical = 10.dp)

/**
 * 单页设置向导：未启用时引导去系统设置启用；已启用后自动弹出系统输入法选择器，
 * 选中曦码（成为默认输入法）即自动完成设置。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupWizardScreen(onCompleted: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    val latestOnCompleted by rememberUpdatedState(onCompleted)

    var isEnabled by remember { mutableStateOf(isXimeEnabled(context)) }
    var resumeCount by remember { mutableIntStateOf(0) }
    // 每次 resume 只自动弹一次选择器，避免用户关闭后反复弹出
    var pickerShownForResume by remember { mutableIntStateOf(-1) }
    var finished by remember { mutableStateOf(false) }

    fun finishIfDefault(): Boolean {
        if (finished || !isXimeDefault(context)) return finished
        finished = true
        completeSetup(context)
        latestOnCompleted()
        return true
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isEnabled = isXimeEnabled(context)
                resumeCount++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 轮询：启用状态与默认输入法都可能在系统界面里被改变
    LaunchedEffect(Unit) {
        while (!finished) {
            isEnabled = isXimeEnabled(context)
            if (isEnabled && finishIfDefault()) break
            delay(if (isEnabled) 1000 else 2000)
        }
    }

    // showInputMethodPicker 需要本窗口持有焦点：等焦点回来后稍作延迟再弹
    LaunchedEffect(isEnabled, windowFocused, resumeCount) {
        if (!isEnabled || !windowFocused || resumeCount == 0) return@LaunchedEffect
        if (finishIfDefault() || pickerShownForResume == resumeCount) return@LaunchedEffect
        delay(300)
        if (!finishIfDefault()) {
            pickerShownForResume = resumeCount
            showImePicker(context)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = { Text(tr(R.string.s_shezhixiangdao)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val viewportHeight = maxHeight
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = viewportHeight)
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Column(
                    modifier = Modifier.widthIn(max = ContentMaxWidth),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    WizardHeader()
                    if (isEnabled) {
                        PickImeSection(onPick = { showImePicker(context) })
                    } else {
                        EnableImeSection(onRecheck = { isEnabled = isXimeEnabled(context) })
                    }
                }
            }
        }
    }
}

@Composable
private fun WizardHeader() {
    Text(
        text = tr(R.string.s_ximashurufa),
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary
    )
    Spacer(Modifier.height(8.dp))
    Text(
        text = tr(R.string.s_jiyu_rime_yinqingde_android_sh_4b613),
        style = MaterialTheme.typography.bodyMedium,
        color = settingsSecondaryColor()
    )
    Spacer(Modifier.height(48.dp))
}

@Composable
private fun EnableImeSection(onRecheck: () -> Unit) {
    val context = LocalContext.current
    Text(
        text = tr(R.string.s_qiyongximashurufa),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold
    )
    Spacer(Modifier.height(12.dp))
    Text(
        text = tr(R.string.s_setup_enable_hint),
        style = MaterialTheme.typography.bodyMedium,
        color = settingsSecondaryColor(),
        textAlign = TextAlign.Center
    )
    Spacer(Modifier.height(24.dp))
    Button(
        onClick = { context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) },
        modifier = Modifier.wizardButton()
    ) {
        Text(tr(R.string.s_quxitongshezhiqiyong))
    }
    Spacer(Modifier.height(12.dp))
    Text(
        text = tr(R.string.s_qingxianzaixitongshezhizhongqi_97b2c),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error
    )
    Spacer(Modifier.height(12.dp))
    OutlinedButton(onClick = onRecheck, modifier = Modifier.wizardButton()) {
        Text(tr(R.string.s_jianchazhuangtai))
    }
}

@Composable
private fun PickImeSection(onPick: () -> Unit) {
    Text(
        text = tr(R.string.s_setup_enabled_one_more_step),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary
    )
    Spacer(Modifier.height(12.dp))
    Text(
        text = tr(R.string.s_setup_pick_xime_hint),
        style = MaterialTheme.typography.bodyMedium,
        color = settingsSecondaryColor(),
        textAlign = TextAlign.Center
    )
    Spacer(Modifier.height(24.dp))
    Button(onClick = onPick, modifier = Modifier.wizardButton()) {
        Text(tr(R.string.s_xuanzeximashurufa))
    }
}
