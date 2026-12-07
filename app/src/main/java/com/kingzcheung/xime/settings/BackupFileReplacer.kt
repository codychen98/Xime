package com.kingzcheung.xime.settings

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.BaseColumns
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import java.io.File
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * 把已生成的备份包写到 `Download/<dir>/<name>`，同名文件存在时**替换**（广播 extra `name`）。
 *
 * - 有「所有文件访问权限」（MANAGE_EXTERNAL_STORAGE）或 Android 9：直接文件 I/O，
 *   任何应用创建的同名文件都能替换（MediaStore 索引由 FUSE 自动跟随）。
 * - 无该权限：走 MediaStore，只能删除本应用自己创建的同名条目；其他应用（如 pCloud）
 *   或重装前留下的同名文件不可见，系统会把新文件命名为 `name (1).zip`——
 *   返回的 [Saved.name] 是实际文件名，调用方据此提示。
 *
 * 失败时不残留临时文件；写入失败时旧文件保持不变。
 */
object BackupFileReplacer {

    data class Saved(val uri: Uri?, val name: String)

    fun save(context: Context, source: File, relativeDir: String, fileName: String): Saved {
        val now = System.currentTimeMillis()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || hasAllFilesAccess()) {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStorageDirectory(), relativeDir)
            val target = replaceInDir(dir, fileName, source, now)
            return Saved(scanFile(context, target), target.name)
        }
        return replaceViaMediaStore(context.contentResolver, source, relativeDir, fileName, now)
    }

    /** 文件 I/O 改名得到的文件不会自动进 MediaStore 索引（设备实测），需主动扫描，否则文件选择器看不到。 */
    private fun scanFile(context: Context, file: File): Uri? {
        val latch = CountDownLatch(1)
        var uri: Uri? = null
        MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf("application/zip")) { _, scanned ->
            uri = scanned
            latch.countDown()
        }
        latch.await(SCAN_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        return uri
    }

    private fun hasAllFilesAccess(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()

    /** 先写 `<name>.<now>.partial`，成功后删旧文件再改名；任何一步失败都清掉 partial。 */
    internal fun replaceInDir(dir: File, fileName: String, source: File, now: Long): File {
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException("cannot create folder $dir")
        val target = File(dir, fileName)
        if (target.isDirectory) throw IOException("$target is a folder")
        val partial = File(dir, "$fileName.$now.partial")
        try {
            source.copyTo(partial, overwrite = true)
            if (target.exists() && !target.delete()) throw IOException("cannot delete old $target")
            if (!partial.renameTo(target)) throw IOException("cannot rename to $target")
        } finally {
            if (partial.exists()) partial.delete()
        }
        return target
    }

    /**
     * 新文件先以 `<base>.partial-<now>.zip`（保持 .zip 扩展名，否则 MediaStore 会按 MIME 改写）
     * 挂起写入，成功后删除本应用的同名旧条目，再改名为 [fileName]。
     * 改名失败时旧文件已删，保留新文件并返回其实际名称，不丢备份。
     */
    @RequiresApi(Build.VERSION_CODES.Q)
    private fun replaceViaMediaStore(
        resolver: ContentResolver,
        source: File,
        relativeDir: String,
        fileName: String,
        now: Long,
    ): Saved {
        val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val oldUris = queryOwn(resolver, collection, relativeDir, fileName)
        val tempName = "${fileName.dropLast(".zip".length)}.partial-$now.zip"
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, tempName)
            put(MediaStore.Downloads.MIME_TYPE, "application/zip")
            put(MediaStore.Downloads.RELATIVE_PATH, relativeDir)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values) ?: throw IOException("MediaStore insert failed")
        try {
            resolver.openOutputStream(uri)?.use { output ->
                source.inputStream().use { it.copyTo(output) }
            } ?: throw IOException("cannot open $tempName for writing")
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
        oldUris.forEach { resolver.delete(it, null, null) }
        val renamed = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.IS_PENDING, 0)
        }
        try {
            resolver.update(uri, renamed, null, null)
        } catch (e: Exception) {
            android.util.Log.e(TAG, "rename to $fileName failed", e)
            resolver.update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
        }
        return Saved(uri, queryDisplayName(resolver, uri) ?: fileName)
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun queryOwn(resolver: ContentResolver, collection: Uri, relativeDir: String, fileName: String): List<Uri> {
        val selection = "${MediaStore.Downloads.RELATIVE_PATH}=? AND ${MediaStore.Downloads.DISPLAY_NAME}=?"
        val args = arrayOf("$relativeDir/", fileName)
        return resolver.query(collection, arrayOf(BaseColumns._ID), selection, args, null)
            ?.use { cursor ->
                generateSequence { if (cursor.moveToNext()) cursor.getLong(0) else null }
                    .map { Uri.withAppendedPath(collection, it.toString()) }
                    .toList()
            }
            .orEmpty()
    }

    private fun queryDisplayName(resolver: ContentResolver, uri: Uri): String? =
        resolver.query(uri, arrayOf(MediaStore.Downloads.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }

    private const val TAG = "BackupFileReplacer"
    private const val SCAN_TIMEOUT_SECONDS = 10L
}
