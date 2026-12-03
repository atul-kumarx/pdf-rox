package com.example.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object AppShareHelper {

    fun shareAppApk(context: Context, scope: CoroutineScope? = null) {
        val welcomeMessage = """
            🛡️ Welcome to PDFROX!

            🚀 Modern, Fast & Offline-first PDF Reader and Manager.
            👨‍💻 Developed by Cyber Awareness Team — Atul Kumar
            🎯 Motto: Learn • Secure • Defend

            📲 Install the attached PDFROX APK file directly on your Android device to get started!
        """.trimIndent()

        val shareBlock: suspend () -> Unit = {
            try {
                val appInfo = context.applicationInfo
                val originalApk = File(appInfo.sourceDir)

                if (!originalApk.exists()) {
                    withContext(Dispatchers.Main) {
                        shareFallbackText(context, welcomeMessage)
                    }
                } else {
                    // Prepare target APK in app cache for FileProvider access
                    val apkDir = File(context.cacheDir, "shared_apk")
                    if (!apkDir.exists()) {
                        apkDir.mkdirs()
                    }
                    val targetApk = File(apkDir, "PDFROX_CyberAwareness.apk")

                    // Copy APK if absent or size mismatch
                    if (!targetApk.exists() || targetApk.length() != originalApk.length()) {
                        FileInputStream(originalApk).use { input ->
                            FileOutputStream(targetApk).use { output ->
                                input.copyTo(output)
                            }
                        }
                    }

                    val apkUri: Uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        targetApk
                    )

                    withContext(Dispatchers.Main) {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/vnd.android.package-archive"
                            putExtra(Intent.EXTRA_STREAM, apkUri)
                            putExtra(Intent.EXTRA_SUBJECT, "PDFROX - PDF Reader & Manager (Cyber Awareness)")
                            putExtra(Intent.EXTRA_TEXT, welcomeMessage)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }

                        val chooser = Intent.createChooser(shareIntent, "Share PDFROX APK").apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }

                        // Grant URI permission explicitly to target handlers
                        val resInfoList = context.packageManager.queryIntentActivities(
                            chooser,
                            PackageManager.MATCH_DEFAULT_ONLY
                        )
                        for (resolveInfo in resInfoList) {
                            val packageName = resolveInfo.activityInfo.packageName
                            context.grantUriPermission(
                                packageName,
                                apkUri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                        }

                        context.startActivity(chooser)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Sharing app info...", Toast.LENGTH_SHORT).show()
                    shareFallbackText(context, welcomeMessage)
                }
            }
        }

        if (scope != null) {
            scope.launch(Dispatchers.IO) { shareBlock() }
        } else {
            kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch { shareBlock() }
        }
    }

    private fun shareFallbackText(context: Context, text: String) {
        val textIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "PDFROX - PDF Reader & Manager")
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(textIntent, "Share PDFROX"))
    }
}
