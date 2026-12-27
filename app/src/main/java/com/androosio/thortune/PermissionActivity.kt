package com.androosio.thortune

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

/**
 * Launcher activity: asks for POST_NOTIFICATIONS once, then hands over to [MainActivity].
 *
 * The permission is optional — it only allows the "JamesDSP enabled at startup" notification
 * posted by [BootReceiver]. Nothing else depends on it, so the app opens whatever the user
 * answers. (Once Android stops showing the prompt after repeated denials, the launcher returns
 * "denied" immediately and we simply continue.)
 */
class PermissionActivity : AppCompatActivity() {

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { openMain() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED

        if (granted) openMain() else requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun openMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
