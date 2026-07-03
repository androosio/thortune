package com.androosio.thortune

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.androosio.thortune.utils.ColorModeUtils
import com.androosio.thortune.utils.ColorModeUtils.ColorMode
import com.androosio.thortune.utils.JdspUtils
import com.androosio.thortune.utils.RootUtils
import com.androosio.thortune.utils.SaturationUtils
import com.androosio.thortune.utils.WhitePointUtils

fun getApplicationName(context: Context): String {
    val applicationInfo = context.applicationInfo
    val stringId = applicationInfo.labelRes
    return if (stringId == 0) applicationInfo.nonLocalizedLabel.toString() else context.getString(stringId)
}

class BootReceiver : BroadcastReceiver() {

    private val tag = "BootReceiver"

    override fun onReceive(context: Context, intent: Intent) {
        // The tweaks are re-applied each boot through the manufacturer's PServer binder.
        if (!RootUtils.hasPServer())
            return

        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_LOCKED_BOOT_COMPLETED)
            return

        Log.d(tag, "Boot completed received")

        val sharedPrefs = AppSettings.getSharedPrefs(context)

        // Display saturation persists via its system property, but re-issue the runtime
        // SurfaceFlinger call as a belt-and-braces fallback once PServer is reachable. This needs
        // no notification, so it runs before the POST_NOTIFICATIONS gate below.
        val saturation = AppSettings.getSaturation(sharedPrefs)
        if (saturation != AppSettings.DEFAULT_SATURATION) {
            Log.d(tag, "Re-applying display saturation at boot: $saturation")
            SaturationUtils.apply(context, saturation)
        }

        // White point: ColorDisplayService persists and re-applies the customer tint itself at
        // boot, but re-issue the binder call as a belt-and-braces fallback in case a firmware
        // update stops auto-restoring it. Like saturation, this needs no notification.
        val whitePoint = AppSettings.getWhitePoint(sharedPrefs)
        if (whitePoint != AppSettings.DEFAULT_WHITE_POINT) {
            Log.d(tag, "Re-applying display white point at boot: $whitePoint")
            WhitePointUtils.apply(context, whitePoint)
        }

        // Colour mode: the runtime modes persist as a system setting and sRGB persists as a
        // SurfaceFlinger prop, so both survive a reboot on their own. Re-issue the runtime modes
        // anyway as a fallback in case the manufacturer firmware resets the setting; sRGB is
        // prop-driven at boot and needs nothing here.
        val colorMode = ColorMode.fromName(AppSettings.getColorMode(sharedPrefs))
        if (colorMode != ColorMode.AUTOMATIC && colorMode.settingValue != null) {
            Log.d(tag, "Re-applying colour mode at boot: $colorMode")
            ColorModeUtils.apply(context, colorMode)
        }
        // Whatever was selected is what SurfaceFlinger has now booted into, so it's the live mode —
        // clears any pending-reboot prompt (including after a reboot to enter/leave sRGB).
        AppSettings.setColorModeActive(sharedPrefs, colorMode.name)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                Log.d(tag, "POST_NOTIFICATIONS not granted; skipping boot tweaks")
                return
            }
        }

        if (AppSettings.getJdspEnabled(sharedPrefs)) {
            createNotificationChannel(context)
            showNotification(context)
            Log.d(tag, "Enabling JamesDSP at boot...")
            JdspUtils.enableJdsp(context)
        }
    }

    private fun createNotificationChannel(context: Context) {
        val channel = NotificationChannel(
            "boot_channel",
            "Boot Notification Channel",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = "Channel for boot notifications" }
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(channel)
    }

    private fun showNotification(context: Context) {
        val builder = NotificationCompat.Builder(context, "boot_channel")
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getApplicationName(context))
            .setContentText("JamesDSP enabled at startup")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)

        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            with(NotificationManagerCompat.from(context)) {
                notify(123, builder.build())
            }
        }
    }
}
