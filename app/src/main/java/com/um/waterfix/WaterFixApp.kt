package com.um.waterfix

import android.app.Application
import com.google.firebase.FirebaseApp

/**
 * WaterFix application entry point.
 * Firebase is initialized automatically via the google-services plugin ContentProvider,
 * this explicit call is a safe no-op guard for tests and unusual launch paths.
 */
class WaterFixApp : Application() {
    override fun onCreate() {
        super.onCreate()
        if (FirebaseApp.getApps(this).isEmpty()) {
            FirebaseApp.initializeApp(this)
        }
    }
}
