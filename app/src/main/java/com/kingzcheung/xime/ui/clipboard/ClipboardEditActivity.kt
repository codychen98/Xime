package com.kingzcheung.xime.ui.clipboard

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.kingzcheung.xime.R
import com.kingzcheung.xime.clipboard.ClipboardManager
import com.kingzcheung.xime.i18n.tr
import com.kingzcheung.xime.util.FileLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * 剪贴板条目编辑（fcitx5-android ClipboardEditActivity 的移植）。
 *
 * 行为与 fcitx5 对齐（布局 activity_clipboard_edit.xml 同构）：
 * - 窗口贴顶（Gravity.TOP）的编辑页；
 * - 多行 EditText（minLines 4 / maxLines 8 / 垂直滚动条，内部滚动拖动查看全文），
 *   预填条目原文并**保留换行**（键盘内单行面板无法承载的编辑场景）；
 * - 「复制」左下：保存并写入系统剪贴板；「取消」右下：放弃；「确定」右下：保存回剪贴板历史；
 * - 保存后条目时间戳更新（排到剪贴板列表最前）；
 * - onStop 直接结束（fcitx5 同款），onNewIntent 支持连开。
 *
 * 入口：剪贴板面板长按菜单「编辑」；工具栏「编辑剪贴板」按钮（编辑最近一条文本条目）。
 */
class ClipboardEditActivity : Activity() {

    private val scope: CoroutineScope = MainScope()

    private lateinit var editText: EditText
    private var entryId: Long = -1L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.attributes.gravity = Gravity.TOP
        setContentView(buildContentView())
        editText.requestFocus()
        inputMethodManager.showSoftInput(editText, InputMethodManager.SHOW_IMPLICIT)
        processIntent(intent)
    }

    private fun buildContentView(): LinearLayout {
        val density = resources.displayMetrics.density
        fun padDp(v: Int) = (v * density).toInt()

        val dark = (resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val bg = if (dark) 0xFF1C1B1F.toInt() else 0xFFF7F2FA.toInt()
        val fg = if (dark) 0xFFE6E1E5.toInt() else 0xFF1D1B20.toInt()
        val sub = if (dark) 0xFF49454F.toInt() else 0xFF79747E.toInt()
        val field = if (dark) 0xFF2B2930.toInt() else 0xFFE7E0EC.toInt()

        fun roundedBg(color: Int, radiusDp: Float) = GradientDrawable().apply {
            setColor(color)
            cornerRadius = radiusDp * density
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(padDp(20), padDp(16), padDp(20), padDp(8))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        root.addView(TextView(this).apply {
            text = tr(R.string.s_bianjijiantieban)
            setTextColor(fg)
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
        })
        (root.getChildAt(0).layoutParams as LinearLayout.LayoutParams).bottomMargin = padDp(12)

        // fcitx5 同构：EditText 自身滚动（scrollbars vertical，minLines 4 / maxLines 8）
        editText = EditText(this).apply {
            setBackgroundDrawable(roundedBg(field, 10f))
            setTextColor(fg)
            setHintTextColor(sub)
            setPadding(padDp(12), padDp(10), padDp(12), padDp(10))
            textSize = 15f
            isSingleLine = false
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 4
            maxLines = 8
            gravity = Gravity.TOP or Gravity.START
            isVerticalScrollBarEnabled = true
            scrollBarStyle = View.SCROLLBARS_INSIDE_INSET
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
        }
        root.addView(editText, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = padDp(4) })

        fun button(label: String, onClick: () -> Unit): Button = Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 14f
            setTextColor(fg)
            setBackgroundDrawable(roundedBg(field, 18f))
            minWidth = 0
            minimumWidth = 0
            setPadding(padDp(18), padDp(10), padDp(18), padDp(10))
            setOnClickListener { onClick() }
        }

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        row.addView(button(tr(R.string.s_fuzhi)) { finishEditing(copy = true) })
        row.addView(TextView(this), LinearLayout.LayoutParams(0, 1, 1f)) // 弹性占位：复制靠左，取消/确定靠右
        row.addView(button(tr(R.string.s_quxiao)) { finish() })
        (row.getChildAt(2).layoutParams as LinearLayout.LayoutParams).marginEnd = padDp(8)
        row.addView(button(tr(R.string.s_queding)) { finishEditing(copy = false) })
        root.addView(row, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        return root
    }

    private fun finishEditing(copy: Boolean) {
        if (entryId <= 0) {
            finish()
            return
        }
        // fcitx5 同款：原样保存（含空文本），复制时同步写入系统剪贴板
        val text = editText.text?.toString() ?: ""
        val manager = ClipboardManager.getInstance(this)
        scope.launch {
            manager.updateClipboardItem(entryId, text)
            if (copy) {
                manager.copyToSystemClipboard(text)
            }
        }
        finish()
    }

    private fun setEntry(text: String, id: Long) {
        entryId = id
        editText.setText(text)
        editText.setSelection(text.length)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        processIntent(intent)
    }

    private fun processIntent(intent: Intent) {
        val id = intent.getLongExtra(EXTRA_ENTRY_ID, -1L)
        if (id <= 0) {
            finish()
            return
        }
        scope.launch(Dispatchers.IO) {
            // 剪贴板条目列表当前值（Room Flow，时间倒序）；图片条目不可编辑
            val item = ClipboardManager.getInstance(this@ClipboardEditActivity)
                .clipboardItems.value.firstOrNull { it.id == id }
            if (item == null || item.isImage) {
                launch(Dispatchers.Main) { finish() }
                return@launch
            }
            launch(Dispatchers.Main) { setEntry(item.text, item.id) }
        }
    }

    override fun onStop() {
        super.onStop()
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }

    private val inputMethodManager: InputMethodManager
        get() = getSystemService(InputMethodManager::class.java)

    companion object {
        private const val TAG = "ClipboardEditActivity"
        const val EXTRA_ENTRY_ID = "entry_id"

        /** 从 IME 上下文（键盘面板/工具栏）拉起编辑页的统一入口。 */
        fun launch(context: Context, entryId: Long) {
            val intent = Intent(context, ClipboardEditActivity::class.java)
                .putExtra(EXTRA_ENTRY_ID, entryId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
                .onFailure { FileLogger.e(TAG, "launch failed: ${it.message}") }
        }
    }
}
