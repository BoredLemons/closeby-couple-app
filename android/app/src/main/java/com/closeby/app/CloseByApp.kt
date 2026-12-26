package com.closeby.app

import android.app.Application
import com.closeby.app.notifications.CloseByNotifications
import com.closeby.app.worker.SyncWorker
import com.google.firebase.FirebaseApp

class CloseByApp : Application() {
    override fun onCreate() {
        super.onCreate()

        // MapLibre is initialized lazily in LocationScreen / WidgetMapTileRenderer
        // to avoid loading native GL/C++ libs during background SyncWorker wakeups.

        if (BuildConfig.HAS_FIREBASE_CONFIG) {
            runCatching { FirebaseApp.initializeApp(this) }
        }

        CloseByNotifications.createChannels(this)
        SyncWorker.schedulePeriodicSync(this)
    }
}
