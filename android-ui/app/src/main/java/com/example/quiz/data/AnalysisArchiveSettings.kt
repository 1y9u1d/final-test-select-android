package com.example.quiz.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import java.io.File

/** AI 解析 Markdown 的存放位置（用户可在设置页修改），默认 /sdcard/Script/analyze.md。 */
object AnalysisArchiveSettings {
    @SuppressLint("SdCardPath")
    const val DEFAULT_PATH = "/sdcard/Script/analyze.md"
    private const val PREFS_NAME = "quiz_analysis_archive"
    private const val KEY_PATH = "analysis_archive_path"

    fun currentPath(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PATH, DEFAULT_PATH)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: DEFAULT_PATH

    fun file(context: Context): File = File(currentPath(context))

    fun setPath(context: Context, path: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit(commit = true) { putString(KEY_PATH, path) }
    }

    fun reset(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit(commit = true) { remove(KEY_PATH) }
    }

    /**
     * 默认路径位于共享存储。Android 11+ 需要“所有文件访问权限”才可写入任意目录；
     * Android 10 及以下使用传统写外部存储权限。
     */
    fun hasWriteAccess(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
}
