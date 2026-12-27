package dev.cheonha.app

import android.app.Application
import dev.cheonha.app.update.Updater

class CheonhaApp : Application() {
    lateinit var updater: Updater
        private set

    override fun onCreate() {
        super.onCreate()
        updater = Updater(this)
    }
}
