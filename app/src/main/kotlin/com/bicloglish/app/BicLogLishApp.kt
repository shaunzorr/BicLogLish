package com.bicloglish.app

import android.app.Application
import com.bicloglish.app.di.AppContainer

class BicLogLishApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
