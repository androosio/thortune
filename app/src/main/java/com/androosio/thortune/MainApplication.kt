package com.androosio.thortune

import android.app.Application
import com.androosio.thortune.utils.stageAssetsIfNeeded

class MainApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Stage bundled scripts, configs and the JamesDSP engine into private filesDir (once per
        // install/update).
        stageAssetsIfNeeded(applicationContext)
    }
}
