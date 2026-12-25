package com.closeby.app.widget

import android.content.Context
import androidx.glance.appwidget.updateAll

object WidgetUpdater {
    suspend fun updateAllWidgets(context: Context) {
        runCatching { DistanceBatteryWidget().updateAll(context) }
        runCatching { AnniversaryWidget().updateAll(context) }
        runCatching { PicDropWidget().updateAll(context) }
        runCatching { DaysTogetherWidget().updateAll(context) }
    }
}
