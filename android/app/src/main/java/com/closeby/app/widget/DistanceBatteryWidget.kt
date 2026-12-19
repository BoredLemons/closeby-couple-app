package com.closeby.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.closeby.app.MainActivity
import com.closeby.app.R
import com.closeby.app.data.local.CloseByPreferences
import com.closeby.app.data.local.WidgetSnapshot
import com.closeby.app.data.model.AppTab
import com.closeby.app.data.model.PartnerRole
import com.closeby.app.util.DateUtils
import com.closeby.app.util.GeoUtils
import com.closeby.app.worker.SyncWorker

class DistanceBatteryWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DistanceBatteryWidget()
}

class RefreshTelemetryAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        SyncWorker.enqueueImmediateSync(context)
    }
}

class DistanceBatteryWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = CloseByPreferences(context).getWidgetSnapshot()
        provideContent {
            DistanceBatteryContent(context, snapshot)
        }
    }

    @Composable
    private fun DistanceBatteryContent(context: Context, s: WidgetSnapshot) {
        val openMapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_START_TAB, AppTab.LOCATION.routeKey)
        }
        val textDark = ColorProvider(Color(0xFF46372E))
        val textMuted = ColorProvider(Color(0xFF857266))
        val coral = ColorProvider(Color(0xFFD97A64))
        val creamText = ColorProvider(Color(0xFFFFFBF5))
        val isLow = s.partnerBattery <= 20
        val batteryFillColor = if (isLow) Color(0xFFD97A64) else Color(0xFF728C7E)
        val myAvatar = if (s.myRole == PartnerRole.BOY) R.drawable.avatar_boy else R.drawable.avatar_girl
        val partnerAvatar = if (s.myRole == PartnerRole.BOY) R.drawable.avatar_girl else R.drawable.avatar_boy

        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ImageProvider(R.drawable.widget_clay_card_bg))
                .clickable(actionStartActivity(openMapIntent))
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Column(modifier = GlanceModifier.fillMaxSize()) {
                // Header row: status + last updated + manual refresh button
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "● CLOSEBY",
                        style = TextStyle(color = coral, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    Text(
                        text = DateUtils.formatRelativeTime(s.partnerUpdatedAtMillis),
                        style = TextStyle(color = textMuted, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                    )
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Box(
                        modifier = GlanceModifier
                            .size(26.dp)
                            .background(ImageProvider(R.drawable.widget_soft_pill_bg))
                            .clickable(actionRunCallback<RefreshTelemetryAction>()),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_widget_refresh),
                            contentDescription = "Refresh location",
                            modifier = GlanceModifier.size(14.dp)
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.defaultWeight())

                // Center row: avatars connected by dashed coral line + distance pill
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(
                            provider = ImageProvider(myAvatar),
                            contentDescription = s.myName,
                            contentScale = ContentScale.Crop,
                            modifier = GlanceModifier.size(40.dp).cornerRadius(20.dp)
                        )
                        Text(
                            text = s.myName,
                            style = TextStyle(color = textDark, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        )
                    }

                    Box(
                        modifier = GlanceModifier.defaultWeight().padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.widget_dashed_line),
                            contentDescription = null,
                            modifier = GlanceModifier.fillMaxWidth().height(4.dp)
                        )
                        Box(
                            modifier = GlanceModifier
                                .background(ImageProvider(R.drawable.widget_coral_pill_bg))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (s.hasBothLocations) {
                                    GeoUtils.formatDistance(s.distanceKm)
                                } else {
                                    "GPS…"
                                },
                                style = TextStyle(color = creamText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(
                            provider = ImageProvider(partnerAvatar),
                            contentDescription = s.partnerName,
                            contentScale = ContentScale.Crop,
                            modifier = GlanceModifier.size(40.dp).cornerRadius(20.dp)
                        )
                        Text(
                            text = s.partnerName,
                            style = TextStyle(color = textDark, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.defaultWeight())

                // Bottom row: partner battery & charging status
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .background(ImageProvider(R.drawable.widget_soft_pill_bg))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val icon = when {
                        s.partnerCharging -> "⚡"
                        isLow -> "🪫"
                        else -> "🔋"
                    }
                    Text(
                        text = "$icon ${s.partnerName}'s Battery",
                        style = TextStyle(color = textDark, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    // Mini visual battery indicator using tinted blocks
                    val filledDp = ((s.partnerBattery / 100f) * 56f).coerceIn(6f, 56f).dp
                    Box(
                        modifier = GlanceModifier
                            .width(56.dp)
                            .height(8.dp)
                            .cornerRadius(4.dp)
                            .background(ColorProvider(Color(0xFFDFD0BE))),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Box(
                            modifier = GlanceModifier
                                .width(filledDp)
                                .height(8.dp)
                                .cornerRadius(4.dp)
                                .background(ColorProvider(batteryFillColor))
                        ) {}
                    }
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Text(
                        text = "${s.partnerBattery}%",
                        style = TextStyle(
                            color = if (isLow) coral else textDark,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }
    }
}
