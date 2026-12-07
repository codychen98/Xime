package com.kingzcheung.xime.broadcast

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.kingzcheung.xime.settings.BackupTargetDir
import com.kingzcheung.xime.settings.RimeExportManager
import com.kingzcheung.xime.util.FileLogger
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * 外部触发「保存完整备份到下载目录」（MacroDroid / Tasker / adb 等自动化入口）。
 *
 * action: `com.kingzcheung.xime.action.FULL_BACKUP`
 * extra : `path`（可选）保存目录，仅限 Download 及其子目录，缺省为 Download
 * extra : `name`（可选）固定文件名，缺 `.zip` 时自动补上；同名文件存在时**替换**。
 *         不带 `name` 时为 `Xime完整备份-<机型>-<日期>.zip`，同名时系统改名为 `(n)`。
 *
 * 替换其他应用创建的同名文件（如同步盘重新写过的文件）需要「所有文件访问权限」：
 * 系统设置 → 应用 → 特殊应用权限 → 所有文件访问 → Xime，或
 * `adb shell appops set --uid com.kingzcheung.xime MANAGE_EXTERNAL_STORAGE allow`。
 * 未授予时只能替换本应用创建的文件，否则保存为 `name (1).zip` 并在结果中提示。
 *
 * 用法示例：
 * - MacroDroid（无需 root）：动作「Send Intent」→ Broadcast，
 *   Action = `com.kingzcheung.xime.action.FULL_BACKUP`，Target package = `com.kingzcheung.xime`，
 *   Extra `path` = `/storage/emulated/0/Download/Backup`，Extra `name` = `xime_latest`
 * - shell：`am broadcast -a com.kingzcheung.xime.action.FULL_BACKUP -p com.kingzcheung.xime
 *   --es path "/storage/emulated/0/Download/Backup" --es name "xime_latest"`
 *
 * 结果：Toast 提示；am 输出 `result=-1 data="<完整路径>"` 为成功，`result=0 data="error: ..."` 为失败。
 *
 * 安全性：按用户选择不做调用方校验，任何应用都能触发备份；包只写到公共 Download 下，
 * 其他应用在分区存储下默认读不到本应用创建的文件。
 */
class FullBackupReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FULL_BACKUP) return
        val appContext = context.applicationContext
        val pending = goAsync()
        val rawPath = intent.getStringExtra(EXTRA_PATH).orEmpty()
        val rawName = intent.getStringExtra(EXTRA_NAME)
        thread(name = "full-backup") {
            val (code, message) = try {
                runBackup(appContext, rawPath, rawName)
            } catch (e: Exception) {
                Activity.RESULT_CANCELED to "error: ${e.message}"
            }
            FileLogger.i(TAG, "broadcast backup: $message")
            Handler(Looper.getMainLooper()).post {
                Toast.makeText(appContext, "Xime backup: $message", Toast.LENGTH_LONG).show()
            }
            pending.resultCode = code
            pending.resultData = message
            pending.finish()
        }
    }

    private fun runBackup(context: Context, rawPath: String, rawName: String?): Pair<Int, String> {
        val dir = BackupTargetDir.normalize(rawPath)
            ?: return Activity.RESULT_CANCELED to "error: path must be under Download/: $rawPath"
        val fileName = rawName?.let {
            BackupTargetDir.normalizeFileName(it)
                ?: return Activity.RESULT_CANCELED to "error: invalid name: $it"
        }
        if (!running.compareAndSet(false, true)) {
            return Activity.RESULT_CANCELED to "error: a backup is already running"
        }
        try {
            val exported = if (fileName == null) {
                RimeExportManager.exportArchive(context, dir)
            } else {
                RimeExportManager.exportArchiveReplacing(context, dir, fileName)
            }
            val result = exported.getOrElse {
                return Activity.RESULT_CANCELED to "error: ${it.message}"
            }
            if (!result.savedToDownloads) {
                return Activity.RESULT_CANCELED to "error: could not write to ${BackupTargetDir.displayPath(dir)}"
            }
            val path = "${BackupTargetDir.displayPath(dir)}/${result.fileName}"
            val hint = if (fileName != null && result.fileName != fileName) " $HINT_ALL_FILES_ACCESS" else ""
            return Activity.RESULT_OK to path + hint
        } finally {
            running.set(false)
        }
    }

    companion object {
        private const val TAG = "FullBackupReceiver"
        const val ACTION_FULL_BACKUP = "com.kingzcheung.xime.action.FULL_BACKUP"
        const val EXTRA_PATH = "path"
        const val EXTRA_NAME = "name"
        private const val HINT_ALL_FILES_ACCESS = "(grant All files access to always replace)"
        private val running = AtomicBoolean(false)
    }
}
