package com.kingzcheung.xime.settings

import android.content.Context
import com.kingzcheung.xime.util.FileLogger
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

/**
 * 内置语法模型（随 APK 分发的 XimeGboard.gram）。
 *
 * 首次安装、用户从未配置过语法模型时：自动落盘到 rime 目录并默认启用；
 * 用户停用或删除后（偏好键已存在）完全尊重用户选择，不再干预。
 * 同名文件不是我们装过的版本时不覆盖，用户自行导入的模型优先。
 */
object GramBundledModel {
    private const val TAG = "GramBundledModel"
    private const val ASSET_PATH = "gram/XimeGboard.gram"
    const val FILE_NAME = "XimeGboard.gram"
    const val LANGUAGE = "XimeGboard"

    /** kime_settings 键：`<APK lastUpdateTime>|<已落盘内置模型 sha256>`。 */
    private const val KEY_BUNDLED_VERSION = "gram_bundled_version"

    /** 启动/部署前调用：首次默认启用 + 缺失补回 + APK 升级后刷新内置模型。 */
    @Synchronized
    fun ensureInstalled(context: Context) {
        ensureDefault(context)
        ensureFile(context)
    }

    /** @return 是否执行了默认启用。 */
    @Synchronized
    fun ensureDefault(context: Context): Boolean {
        if (GramPreferences.isConfigured(context)) return false
        val dir = SchemaManager.getRimeDir(context)
        val target = File(dir, FILE_NAME)
        if (!target.isFile && !copyAsset(context, dir, target)) return false
        GramPreferences.setActiveLanguage(context, LANGUAGE)
        GramActivation.applyGlobal(context)
        GramPreferences.setProfileVersion(context, GramActivation.PROFILE_VERSION)
        FileLogger.i(TAG, "bundled grammar model enabled by default")
        return true
    }

    /**
     * 内置模型启用时保证文件就绪：恢复备份（备份不含内置模型）或误删文件后从 assets 补回；
     * APK 升级带来新模型时，只覆盖我们之前装过的那份。
     *
     * @return 是否改写了模型文件。
     */
    @Synchronized
    fun ensureFile(context: Context): Boolean {
        if (GramPreferences.activeLanguage(context) != LANGUAGE) return false
        val dir = SchemaManager.getRimeDir(context)
        val target = File(dir, FILE_NAME)
        if (!target.isFile) return copyAsset(context, dir, target)

        val stamp = apkStamp(context)
        val stored = prefs(context).getString(KEY_BUNDLED_VERSION, null).orEmpty()
        if (stored.substringBefore('|') == stamp) return false
        val assetSha = runCatching { context.assets.open(ASSET_PATH).use(::sha256) }.getOrNull()
            ?: return false
        val fileSha = runCatching { target.inputStream().use(::sha256) }.getOrNull() ?: return false
        val previousSha = stored.substringAfter('|', "")
        val ours = fileSha == assetSha || fileSha == previousSha
        val rewritten = ours && fileSha != assetSha && copyAsset(context, dir, target)
        if (ours) remember(context, stamp, assetSha)
        return rewritten
    }

    private fun remember(context: Context, stamp: String, sha: String) {
        prefs(context).edit().putString(KEY_BUNDLED_VERSION, "$stamp|$sha").apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences("kime_settings", Context.MODE_PRIVATE)

    private fun apkStamp(context: Context): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime.toString()
    }.getOrDefault("")

    private fun sha256(input: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(1 shl 16)
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /** 资产落盘（临时文件 + 改名，magic 校验同 [GramImporter]）。 */
    private fun copyAsset(context: Context, dir: File, target: File): Boolean = try {
        if (!dir.exists()) dir.mkdirs()
        val tmp = File(dir, "$FILE_NAME.tmp")
        context.assets.open(ASSET_PATH).use { input ->
            tmp.outputStream().use { output -> input.copyTo(output) }
        }
        if (!GramImporter.isGramFile(tmp)) {
            tmp.delete()
            false
        } else {
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.delete()
                false
            } else {
                true
            }
        }
    } catch (e: Exception) {
        FileLogger.w(TAG, "copy bundled grammar failed", e)
        false
    }
}
