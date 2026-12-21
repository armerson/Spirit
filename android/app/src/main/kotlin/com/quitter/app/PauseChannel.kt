package com.quitter.app

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.telecom.TelecomManager
import android.view.accessibility.AccessibilityManager
import androidx.core.graphics.drawable.toBitmap
import io.flutter.plugin.common.BinaryMessenger
import io.flutter.plugin.common.MethodChannel
import java.io.ByteArrayOutputStream
import kotlin.concurrent.thread

/** Lets the Flutter settings page set up [PauseService]. */
internal class PauseChannel(private val activity: Activity, messenger: BinaryMessenger) {
    init {
        MethodChannel(messenger, "spirit.pause").setMethodCallHandler { call, result ->
            when (call.method) {
                "isEnabled" -> result.success(isEnabled())
                "openAccessibilitySettings" -> {
                    activity.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    result.success(null)
                }
                "openAppInfo" -> {
                    activity.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", activity.packageName, null),
                        ),
                    )
                    result.success(null)
                }
                "preview" -> {
                    activity.startActivity(PauseActivity.intent(activity, null))
                    result.success(null)
                }
                "installedApps" -> thread {
                    val apps = runCatching { installedApps() }
                    Handler(Looper.getMainLooper()).post {
                        apps.fold(
                            { result.success(it) },
                            { result.error("installed_apps", it.message, null) },
                        )
                    }
                }
                else -> result.notImplemented()
            }
        }
    }

    private fun isEnabled(): Boolean =
        activity.getSystemService(AccessibilityManager::class.java)
            ?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .orEmpty()
            .any {
                val service = it.resolveInfo.serviceInfo
                service.packageName == activity.packageName &&
                    service.name == PauseService::class.java.name
            }

    /** Apps the user can open, leaving out ones that should never be slowed down. */
    private fun installedApps(): List<Map<String, Any>> {
        val packages = activity.packageManager
        val dialer = activity.getSystemService(TelecomManager::class.java)?.defaultDialerPackage
        val excluded = setOf(activity.packageName, "com.android.settings", dialer)
        val launchable = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packages.queryIntentActivities(launchable, 0)
            .distinctBy { it.activityInfo.packageName }
            .filter { it.activityInfo.packageName !in excluded }
            .map {
                val icon = ByteArrayOutputStream()
                it.loadIcon(packages).toBitmap(ICON_SIZE, ICON_SIZE)
                    .compress(Bitmap.CompressFormat.PNG, 100, icon)
                mapOf(
                    "package" to it.activityInfo.packageName,
                    "name" to it.loadLabel(packages).toString(),
                    "icon" to icon.toByteArray(),
                )
            }
    }

    private companion object {
        const val ICON_SIZE = 96
    }
}
