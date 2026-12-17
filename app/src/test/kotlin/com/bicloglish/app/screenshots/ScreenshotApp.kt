package com.bicloglish.app.screenshots

import com.bicloglish.app.BicLogLishApp

/** The real app, minus the launch-time update check (it would put a live dialog over every screen). */
class ScreenshotApp : BicLogLishApp() {
    override fun onCreate() {
        super.onCreate()
        container.updateRepository.autoCheckEnabled = false
    }
}
