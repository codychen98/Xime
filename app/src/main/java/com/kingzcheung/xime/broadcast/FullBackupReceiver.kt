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
 *
 * 用法示例：
 * - MacroDroid（无需 root）：动作「Send Intent」→ Broadcast，
 *   Action = `com.kingzcheung.xime.action.FULL_BACKUP`，Target package = `com.kingzcheung.xime`，
 *   Extra `path` = `/storage/emulated/0/Download/Backup`
 * - shell：`am broadcast -a com.kingzcheung.xime.action.FULL_BACKUP -p com.kingzcheung.xime
 *   --es path "/storage/emulated/0/Download/Backup"`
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
        thread(name = "full-backup") {
            val (code, message) = try {
                runBackup(appContext, rawPath)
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

    private fun runBackup(context: Context, rawPath: String): Pair<Int, String> {
        val dir = BackupTargetDir.normalize(rawPath)
            ?: return Activity.RESULT_CANCELED to "error: path must be under Download/: $rawPath"
        if (!running.compareAndSet(false, true)) {
            return Activity.RESULT_CANCELED to "error: a backup is already running"
        }
        try {
            val result = RimeExportManager.exportArchive(context, dir).getOrElse {
                return Activity.RESULT_CANCELED to "error: ${it.message}"
            }
            if (!result.savedToDownloads) {
                return Activity.RESULT_CANCELED to "error: could not write to ${BackupTargetDir.displayPath(dir)}"
            }
            return Activity.RESULT_OK to "${BackupTargetDir.displayPath(dir)}/${result.fileName}"
        } finally {
            running.set(false)
        }
    }

    companion object {
        private const val TAG = "FullBackupReceiver"
        const val ACTION_FULL_BACKUP = "com.kingzcheung.xime.action.FULL_BACKUP"
        const val EXTRA_PATH = "path"
        private val running = AtomicBoolean(false)
    }
}
