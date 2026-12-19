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
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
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
import com.closeby.app.util.DateUtils

class AnniversaryWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AnniversaryWidget()
}

class AnniversaryWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = CloseByPreferences(context).getWidgetSnapshot()
        provideContent {
            AnniversaryContent(context, snapshot)
        }
    }

    @Composable
    private fun AnniversaryContent(context: Context, s: WidgetSnapshot) {
        val openUsIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_START_TAB, AppTab.US.routeKey)
        }
        val daysLeft = DateUtils.daysUntil(s.nextMilestoneTargetEpochDay)
        val countText = when {
            daysLeft > 0L -> daysLeft.toString()
            daysLeft == 0L -> "Today"
            else -> "${-daysLeft}d ago"
        }
        val subLabel = when {
            daysLeft > 0L -> if (daysLeft == 1L) "day left" else "days left"
            daysLeft == 0L -> "celebrate!"
            else -> "memory"
        }

        val textDark = ColorProvider(Color(0xFF46372E))
        val textMuted = ColorProvider(Color(0xFF857266))
        val coral = ColorProvider(Color(0xFFD97A64))

        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ImageProvider(R.drawable.widget_clay_card_bg))
                .clickable(actionStartActivity(openUsIntent))
                .padding(14.dp)
        ) {
            Column(modifier = GlanceModifier.fillMaxSize()) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = s.nextMilestoneIcon,
                        style = TextStyle(fontSize = 18.sp)
                    )
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    Box(
                        modifier = GlanceModifier
                            .background(ImageProvider(R.drawable.widget_soft_pill_bg))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "NEXT",
                            style = TextStyle(color = textMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.defaultWeight())

                Text(
                    text = countText,
                    style = TextStyle(
                        color = coral,
                        fontSize = if (daysLeft > 0L) 34.sp else 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = subLabel.uppercase(),
                    style = TextStyle(color = textMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                )

                Spacer(modifier = GlanceModifier.defaultWeight())

                Text(
                    text = s.nextMilestoneTitle,
                    maxLines = 1,
                    style = TextStyle(color = textDark, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                )
                Text(
                    text = DateUtils.formatDate(s.nextMilestoneTargetEpochDay),
                    maxLines = 1,
                    style = TextStyle(color = textMuted, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                )
            }
        }
    }
}
