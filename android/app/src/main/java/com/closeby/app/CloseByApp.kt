package com.closeby.app

import android.app.Application
import com.closeby.app.notifications.CloseByNotifications
import com.closeby.app.worker.SyncWorker
import com.google.firebase.FirebaseApp
import org.maplibre.android.MapLibre

class CloseByApp : Application() {
    override fun onCreate() {
        super.onCreate()

        runCatching { MapLibre.getInstance(this) }

        if (BuildConfig.HAS_FIREBASE_CONFIG) {
            runCatching { FirebaseApp.initializeApp(this) }
        }

        CloseByNotifications.createChannels(this)
        SyncWorker.schedulePeriodicSync(this)
    }
}
