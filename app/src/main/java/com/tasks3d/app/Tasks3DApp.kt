package com.tasks3d.app

import android.app.Application

class Tasks3DApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashHandler.install(this)
    }
}
