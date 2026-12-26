package com.closeby.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.closeby.app.MainActivity
import com.closeby.app.R
import com.closeby.app.data.local.CloseByPreferences
import com.closeby.app.data.local.WidgetSnapshot
import com.closeby.app.data.model.AppTab
import com.closeby.app.data.model.LightingMode
import com.closeby.app.util.DateUtils

class DaysTogetherWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DaysTogetherWidget()
}

class DaysTogetherWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = CloseByPreferences(context).getWidgetSnapshot()
        provideContent {
            DaysTogetherContent(context, snapshot)
        }
    }

    @Composable
    private fun DaysTogetherContent(context: Context, s: WidgetSnapshot) {
        val openUsIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_START_TAB, AppTab.US.routeKey)
        }
        val isNight = s.lightingMode == LightingMode.NIGHT
        val cardBg = if (isNight) R.drawable.widget_clay_card_bg_night else R.drawable.widget_clay_card_bg
        val coral = ColorProvider(if (isNight) Color(0xFFE0856F) else Color(0xFFD97A64))
        val textMuted = ColorProvider(if (isNight) Color(0xFFCBB9A6) else Color(0xFF857266))
        val days = DateUtils.daysTogether(s.relationshipStartEpochDay)

        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ImageProvider(cardBg))
                .clickable(actionStartActivity(openUsIntent))
                .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "♥",
                    style = TextStyle(color = coral, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                )
                Text(
                    text = days.toString(),
                    style = TextStyle(
                        color = coral,
                        fontSize = if (days >= 1000L) 18.sp else 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = "DAYS",
                    maxLines = 1,
                    style = TextStyle(color = textMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}
