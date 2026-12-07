package com.unival.iotmanager

import android.app.Application
import com.unival.iotmanager.di.AppContainer

class IotApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
