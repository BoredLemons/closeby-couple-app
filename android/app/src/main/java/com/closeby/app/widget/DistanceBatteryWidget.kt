package com.closeby.app.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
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
import com.closeby.app.data.model.BusyActivity
import com.closeby.app.data.model.LightingMode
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
        val mapBg = if (snapshot.hasBothLocations) {
            WidgetMapTileRenderer.loadCachedBitmap(context)
        } else {
            null
        }
        provideContent {
            DistanceBatteryContent(context, snapshot, mapBg)
        }
    }

    @Composable
    private fun DistanceBatteryContent(context: Context, s: WidgetSnapshot, mapBg: Bitmap?) {
        val openMapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_START_TAB, AppTab.LOCATION.routeKey)
        }
        val isNight = s.lightingMode == LightingMode.NIGHT
        val cardBg = if (isNight) R.drawable.widget_clay_card_bg_night else R.drawable.widget_clay_card_bg
        val pillBg = if (isNight) R.drawable.widget_soft_pill_bg_night else R.drawable.widget_soft_pill_bg
        val textDark = ColorProvider(if (isNight) Color(0xFFFFF4E6) else Color(0xFF46372E))
        val textMuted = ColorProvider(if (isNight) Color(0xFFCBB9A6) else Color(0xFF857266))
        val coralColor = if (isNight) Color(0xFFE0856F) else Color(0xFFD97A64)
        val coral = ColorProvider(coralColor)
        val creamText = ColorProvider(Color(0xFFFFFBF5))
        val trackColor = if (isNight) Color(0xFF4A3B31) else Color(0xFFDFD0BE)
        val isLow = s.partnerBattery <= 20
        val batteryFillColor = if (isLow) coralColor else Color(0xFF728C7E)
        val myAvatar = if (s.myRole == PartnerRole.BOY) R.drawable.avatar_boy else R.drawable.avatar_girl
        val partnerAvatar = if (s.myRole == PartnerRole.BOY) R.drawable.avatar_girl else R.drawable.avatar_boy
        val statusText = when {
            s.partnerIsFree -> "🟢 ${s.partnerName} • Free"
            s.partnerBusyActivity == BusyActivity.READING -> "📖 ${s.partnerName} • Busy"
            else -> "💻 ${s.partnerName} • Busy"
        }

        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ImageProvider(cardBg))
                .clickable(actionStartActivity(openMapIntent))
                .padding(bottom = 2.dp)
                .padding(if (mapBg != null) 2.dp else 0.dp)
        ) {
            // Map tile background when cached & both locations available (framed inside clay border!)
            if (mapBg != null) {
                Image(
                    provider = ImageProvider(mapBg),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = GlanceModifier.fillMaxSize().cornerRadius(24.dp)
                )
            }

            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                // Header row: partner status pill left + relative time & refresh right
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = GlanceModifier
                            .background(ImageProvider(pillBg))
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = statusText,
                            maxLines = 1,
                            style = TextStyle(color = textDark, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    Text(
                        text = DateUtils.formatRelativeTime(s.partnerUpdatedAtMillis),
                        maxLines = 1,
                        style = TextStyle(color = textMuted, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                    )
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Box(
                        modifier = GlanceModifier
                            .size(44.dp)
                            .background(ImageProvider(pillBg))
                            .clickable(actionRunCallback<RefreshTelemetryAction>()),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_widget_refresh),
                            contentDescription = "Refresh location",
                            colorFilter = ColorFilter.tint(textDark),
                            modifier = GlanceModifier.size(16.dp)
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.defaultWeight())

                // Center row: cream-ringed avatars connected by dashed coral line + distance pill
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = GlanceModifier
                                .size(44.dp)
                                .cornerRadius(22.dp)
                                .background(ColorProvider(Color(0xFFFFFBF5)))
                                .padding(2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                provider = ImageProvider(myAvatar),
                                contentDescription = s.myName,
                                contentScale = ContentScale.Crop,
                                modifier = GlanceModifier.size(40.dp).cornerRadius(20.dp)
                            )
                        }
                        Text(
                            text = s.myName,
                            maxLines = 1,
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
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = if (s.hasBothLocations) {
                                    GeoUtils.formatDistance(s.distanceKm)
                                } else {
                                    "GPS…"
                                },
                                style = TextStyle(color = creamText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = GlanceModifier
                                .size(44.dp)
                                .cornerRadius(22.dp)
                                .background(ColorProvider(Color(0xFFFFFBF5)))
                                .padding(2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                provider = ImageProvider(partnerAvatar),
                                contentDescription = s.partnerName,
                                contentScale = ContentScale.Crop,
                                modifier = GlanceModifier.size(40.dp).cornerRadius(20.dp)
                            )
                        }
                        Text(
                            text = s.partnerName,
                            maxLines = 1,
                            style = TextStyle(color = textDark, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.defaultWeight())

                // Bottom row: partner battery & charging status
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .background(ImageProvider(pillBg))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val icon = when {
                        s.partnerCharging -> "⚡"
                        isLow -> "🪫"
                        else -> "🔋"
                    }
                    Text(
                        text = "$icon ${s.partnerName}",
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
                            .background(ColorProvider(trackColor)),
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
