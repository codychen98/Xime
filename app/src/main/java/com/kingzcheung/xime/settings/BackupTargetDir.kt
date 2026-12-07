package com.kingzcheung.xime.settings

/**
 * 外部触发完整备份时的目标目录：只允许 Download/ 及其子目录
 * （MediaStore.Downloads 的 RELATIVE_PATH 只接受这里，且无需存储权限）。
 */
object BackupTargetDir {

    const val ROOT = "Download"
    private val storagePrefixes = listOf("/storage/emulated/0/", "/sdcard/", "/mnt/sdcard/")
    private val illegalChars = Regex("[\\\\:*?\"<>|\\u0000-\\u001f]")

    /**
     * 接受完整路径（`/storage/emulated/0/Download/...`、`/sdcard/Download/...`）
     * 或 `Download/...`；返回 RELATIVE_PATH（如 `Download/Sync Folder/Backup`）。
     * 空串/空白返回 [ROOT]；`..`、`.`、非法字符、Download 以外的位置返回 null。
     */
    fun normalize(input: String): String? {
        var path = input.trim().replace('\\', '/')
        if (path.isEmpty()) return ROOT
        storagePrefixes.firstOrNull { path.startsWith(it) }?.let { path = path.removePrefix(it) }
        if (path.startsWith("/")) return null
        val segments = path.split('/').filter { it.isNotEmpty() }
        if (segments.isEmpty() || !segments.first().equals(ROOT, ignoreCase = true)) return null
        val rest = segments.drop(1)
        if (rest.any { it.isBlank() || it == "." || it == ".." || it != it.trim() || illegalChars.containsMatchIn(it) }) {
            return null
        }
        return (listOf(ROOT) + rest).joinToString("/")
    }

    /**
     * 广播 extra `name` 指定的固定文件名：去首尾空白，不以 `.zip` 结尾（不区分大小写）时补上。
     * 空白、含 `/` 或 `\`、`.`/`..`、以 `.` 开头、非法字符、超过 [MAX_FILE_NAME] 返回 null。
     */
    fun normalizeFileName(input: String): String? {
        val name = input.trim()
        if (name.isEmpty() || name.startsWith(".") || name.contains('/') || illegalChars.containsMatchIn(name)) {
            return null
        }
        val withExt = if (name.endsWith(".zip", ignoreCase = true)) name else "$name.zip"
        return withExt.takeIf { it.length <= MAX_FILE_NAME }
    }

    const val MAX_FILE_NAME = 120

    /** 给用户看的完整路径。 */
    fun displayPath(relativePath: String): String = "/storage/emulated/0/$relativePath"
}
