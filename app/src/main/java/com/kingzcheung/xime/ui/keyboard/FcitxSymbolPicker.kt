package com.kingzcheung.xime.ui.keyboard

import com.kingzcheung.xime.R
import com.kingzcheung.xime.i18n.tr
import com.kingzcheung.xime.ui.theme.glassRim

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kingzcheung.xime.data.FcitxSymbolCategory
import com.kingzcheung.xime.data.FcitxSymbolData
import com.kingzcheung.xime.data.FcitxSymbolPaging
import com.kingzcheung.xime.data.RecentUsageStore
import com.kingzcheung.xime.settings.KeysConfigHelper
import com.kingzcheung.xime.ui.isTablet
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val DELETE_REPEAT_START_MS = 400L
private const val DELETE_REPEAT_INTERVAL_MS = 50L

/**
 * fcitx5-android 风格符号选择器：顶部分类标签、每页 28 个（10/10/8 + 退格）、
 * 左右滑动跨分类连续翻页、分类内页码指示条、底行 ABC / , / 空格 / . / 回车。
 * 点符号直接上屏（不经 rime）并记入最近使用，选择器保持打开直到点 ABC。
 */
@Composable
fun FcitxSymbolPicker(
    onCommit: (String) -> Unit,
    onDelete: () -> Unit,
    onEnter: () -> Unit,
    onClose: () -> Unit,
    enterLabel: String,
    backgroundColor: Color,
    textColor: Color,
    accentColor: Color,
    keyBgColor: Color,
    specialKeyBgColor: Color,
    specialKeyTextColor: Color,
    bottomPaddingDp: Int = 0,
    modifier: Modifier = Modifier,
    onHapticFeedback: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val isTablet = isTablet()
    val kbKey = KeysConfigHelper.getKeyboardKeyConfig()
    val keyCornerRadius = keyCornerRadiusFor(kbKey, "symbol", isTablet)
    val (spacingX, spacingY) = kbKey.spacingFor("symbol")
    val padX = ((spacingX ?: 2f) / 2f).dp
    val padY = ((spacingY ?: 2f) / 2f).dp

    // 最近使用只在打开时读取一次：打开期间点按只持久化，不重排当前页，便于连续输入
    val categories = remember {
        listOf(
            FcitxSymbolCategory(
                FcitxSymbolData.RECENT_LABEL,
                RecentUsageStore.get(context, RecentUsageStore.KEY_RECENT_SYMBOLS),
            )
        ) + FcitxSymbolData.categories
    }
    val pages = remember(categories) { FcitxSymbolPaging.pages(categories) }
    val pagerState = rememberPagerState(
        initialPage = FcitxSymbolPaging.firstPageOf(pages, 1),
        pageCount = { pages.size },
    )
    val scope = rememberCoroutineScope()
    val currentPage = pages[pagerState.currentPage.coerceIn(0, pages.lastIndex)]

    val tap: (() -> Unit) -> () -> Unit = { action -> { onHapticFeedback?.invoke(); action() } }
    val commitSymbol: (String) -> Unit = { symbol ->
        RecentUsageStore.record(context, RecentUsageStore.KEY_RECENT_SYMBOLS, symbol)
        onCommit(symbol)
    }

    CompositionLocalProvider(LocalKeyCornerRadius provides keyCornerRadius) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(backgroundColor)
                .padding(horizontal = 2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().height(44.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                categories.forEachIndexed { index, category ->
                    CategoryTab(
                        label = category.label,
                        selected = index == currentPage.categoryIndex,
                        textColor = textColor,
                        selectedColor = accentColor.copy(alpha = 0.3f),
                        onClick = tap {
                            scope.launch { pagerState.scrollToPage(FcitxSymbolPaging.firstPageOf(pages, index)) }
                        },
                    )
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxWidth().weight(3f),
            ) { pageIndex ->
                val rows = FcitxSymbolPaging.rows(pages[pageIndex].symbols)
                Column(modifier = Modifier.fillMaxSize()) {
                    rows.forEachIndexed { rowIndex, rowSymbols ->
                        Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                            rowSymbols.forEach { symbol ->
                                PickerKey(
                                    text = symbol,
                                    backgroundColor = keyBgColor,
                                    textColor = textColor,
                                    padX = padX,
                                    padY = padY,
                                    onClick = tap { commitSymbol(symbol) },
                                )
                            }
                            val usedCells = if (rowIndex == rows.lastIndex) {
                                FcitxSymbolPaging.PAGE_SIZE - FcitxSymbolPaging.ROW_SIZE * 2
                            } else {
                                FcitxSymbolPaging.ROW_SIZE
                            }
                            repeat(usedCells - rowSymbols.size) { Spacer(Modifier.weight(1f)) }
                            if (rowIndex == rows.lastIndex) {
                                DeleteKey(
                                    backgroundColor = specialKeyBgColor,
                                    iconColor = specialKeyTextColor,
                                    padX = padX,
                                    padY = padY,
                                    onDelete = tap(onDelete),
                                )
                            }
                        }
                    }
                }
            }

            PageIndicator(
                pageCount = currentPage.pageCountInCategory,
                currentPage = currentPage.pageInCategory,
                activeColor = accentColor,
                inactiveColor = textColor.copy(alpha = 0.2f),
            )

            Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                PickerKey("ABC", specialKeyBgColor, specialKeyTextColor, padX, padY, weight = 1.5f, onClick = tap(onClose))
                PickerKey(",", keyBgColor, textColor, padX, padY, onClick = tap { onCommit(",") })
                PickerKey("", keyBgColor, textColor, padX, padY, weight = 5f, onClick = tap { onCommit(" ") })
                PickerKey(".", keyBgColor, textColor, padX, padY, onClick = tap { onCommit(".") })
                PickerKey(enterLabel, accentColor, backgroundColor, padX, padY, weight = 1.5f, fontSizeSp = 14, onClick = tap(onEnter))
            }

            Spacer(modifier = Modifier.height(bottomPaddingDp.dp))
        }
    }
}

@Composable
private fun RowScope.CategoryTab(
    label: String,
    selected: Boolean,
    textColor: Color,
    selectedColor: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .padding(horizontal = 2.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(LocalKeyCornerRadius.current))
            .background(if (selected) selectedColor else Color.Transparent)
            .tolerantClick(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 15.sp,
            maxLines = 1,
            textAlign = TextAlign.Center,
            color = if (selected) textColor else textColor.copy(alpha = 0.6f),
        )
    }
}

@Composable
private fun RowScope.PickerKey(
    text: String,
    backgroundColor: Color,
    textColor: Color,
    padX: Dp,
    padY: Dp,
    weight: Float = 1f,
    fontSizeSp: Int = 18,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val shape = RoundedCornerShape(LocalKeyCornerRadius.current)
    Box(
        modifier = Modifier
            .weight(weight)
            .fillMaxHeight()
            .padding(horizontal = padX, vertical = padY)
            .clip(shape)
            .background(glassFill(if (isPressed) lerp(backgroundColor, Color.Black, 0.2f) else backgroundColor))
            .glassRim(shape)
            .tolerantClick(showRipple = false, interactionSource = interactionSource, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = fontSizeSp.sp,
            maxLines = 1,
            textAlign = TextAlign.Center,
            color = textColor,
            fontFamily = AppFonts.keyFontFamily,
        )
    }
}

/** 退格键（占两格）：按下即删一个，按住超过 400ms 后连续删除。 */
@Composable
private fun RowScope.DeleteKey(
    backgroundColor: Color,
    iconColor: Color,
    padX: Dp,
    padY: Dp,
    onDelete: () -> Unit,
) {
    var isPressed by remember { mutableStateOf(false) }
    val currentOnDelete by rememberUpdatedState(onDelete)
    val shape = RoundedCornerShape(LocalKeyCornerRadius.current)
    Box(
        modifier = Modifier
            .weight(2f)
            .fillMaxHeight()
            .padding(horizontal = padX, vertical = padY)
            .clip(shape)
            .background(glassFill(if (isPressed) lerp(backgroundColor, Color.Black, 0.2f) else backgroundColor))
            .glassRim(shape)
            .pointerInput(Unit) {
                coroutineScope {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        isPressed = true
                        currentOnDelete()
                        val repeatJob = launch {
                            delay(DELETE_REPEAT_START_MS)
                            while (true) {
                                currentOnDelete()
                                delay(DELETE_REPEAT_INTERVAL_MS)
                            }
                        }
                        waitForUpOrCancellation()
                        repeatJob.cancel()
                        isPressed = false
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.Backspace,
            contentDescription = tr(R.string.s_shanchu),
            tint = iconColor,
            modifier = Modifier.size(22.dp),
        )
    }
}

/** fcitx5 式页码条：当前分类每页一段，当前页高亮。 */
@Composable
private fun PageIndicator(
    pageCount: Int,
    currentPage: Int,
    activeColor: Color,
    inactiveColor: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .padding(horizontal = 24.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        repeat(pageCount) { index ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(1.dp))
                    .background(if (index == currentPage) activeColor else inactiveColor)
            )
        }
    }
}
