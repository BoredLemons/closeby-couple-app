package com.closeby.app.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.closeby.app.MainActivity
import com.closeby.app.R
import com.closeby.app.data.local.CloseByPreferences
import com.closeby.app.data.local.WidgetSnapshot
import com.closeby.app.data.model.AppTab
import com.closeby.app.data.model.LightingMode
import com.closeby.app.data.model.PicDropCardColor
import com.closeby.app.data.model.PicDropType
import com.closeby.app.data.repo.CloseByRepository
import java.io.File

class PicDropWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PicDropWidget()
}

class RefreshPicDropAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        CloseByRepository(context).refreshPicDropWidgetNow()
    }
}

class PicDropWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = CloseByPreferences(context).getWidgetSnapshot()
        val cachedBmp = loadLatestPicDropBitmap(context)
        provideContent {
            PicDropContent(context, snapshot, cachedBmp)
        }
    }

    private fun loadLatestPicDropBitmap(context: Context): Bitmap? {
        val file = File(context.filesDir, "widget_pic_drop_latest.jpg")
        if (!file.exists() || file.length() == 0L) return null
        return runCatching {
            val opts = BitmapFactory.Options().apply {
                inSampleSize = 2 // <= 300x300 RGB_565 to stay light on RemoteViews Binder IPC
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        }.getOrNull()
    }

    @Composable
    private fun PicDropContent(context: Context, s: WidgetSnapshot, dropBitmap: Bitmap?) {
        val openPicDropIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_START_TAB, AppTab.ROOM.routeKey)
            putExtra(MainActivity.EXTRA_OPEN_MODAL, MainActivity.MODAL_PIC_DROP)
        }
        val isNight = s.lightingMode == LightingMode.NIGHT
        val frameBg = if (isNight) R.drawable.widget_clay_card_bg_night else R.drawable.widget_clay_card_bg
        val pillBg = if (isNight) R.drawable.widget_chrome_pill_bg_night else R.drawable.widget_chrome_pill_bg
        val textPrimary = ColorProvider(if (isNight) Color(0xFFFFF4E6) else Color(0xFF46372E))
        val textMuted = ColorProvider(if (isNight) Color(0xFFCBB9A6) else Color(0xFF857266))

        val dropType = PicDropType.entries.firstOrNull { it.name == s.latestPicDropType }
        val hasImageDrop = (dropType == PicDropType.PHOTO || dropType == PicDropType.SKETCH) && dropBitmap != null
        val isSketch = dropType == PicDropType.SKETCH

        // Outer tactile clay frame so the widget feels like a miniature framed polaroid / sketch board
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ImageProvider(frameBg))
                .clickable(actionStartActivity(openPicDropIntent))
                .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            when {
                hasImageDrop -> {
                    Box(
                        modifier = GlanceModifier
                            .fillMaxSize()
                            .cornerRadius(18.dp)
                            .background(
                                ColorProvider(
                                    if (isSketch) Color(0xFFFFFBF5)
                                    else if (isNight) Color(0xFF231C17)
                                    else Color(0xFFEDE2D5)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            provider = ImageProvider(dropBitmap!!),
                            contentDescription = "Latest Pic Drop",
                            // Sketches use Fit so drawings always auto-resize inside the frame with zero clipping
                            contentScale = if (isSketch) ContentScale.Fit else ContentScale.Crop,
                            modifier = GlanceModifier
                                .fillMaxSize()
                                .cornerRadius(18.dp)
                        )
                        if (s.latestPicDropText.isNotBlank()) {
                            Box(
                                modifier = GlanceModifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 5.dp),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                Box(
                                    modifier = GlanceModifier
                                        .background(ColorProvider(Color(0xB82B221C)))
                                        .cornerRadius(8.dp)
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = s.latestPicDropText,
                                        maxLines = 1,
                                        style = TextStyle(
                                            color = ColorProvider(Color(0xFFFFFBF5)),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                dropType == PicDropType.NOTE && s.latestPicDropText.isNotBlank() -> {
                    val card = PicDropCardColor.fromName(s.latestPicDropCardColor)
                    Box(
                        modifier = GlanceModifier
                            .fillMaxSize()
                            .background(ColorProvider(Color(card.bgHex)))
                            .cornerRadius(18.dp)
                            .padding(start = 6.dp, end = 6.dp, top = 26.dp, bottom = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = s.latestPicDropText,
                            maxLines = 4,
                            style = TextStyle(
                                color = ColorProvider(Color(card.textHex)),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                        )
                    }
                }

                else -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = "📷", style = TextStyle(fontSize = 20.sp))
                        Text(
                            text = "Pic Drop",
                            maxLines = 1,
                            style = TextStyle(
                                color = textPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = "Tap to send",
                            maxLines = 1,
                            style = TextStyle(
                                color = textMuted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }
                }
            }

            // Compact GPS-free manual refresh button (top-end)
            Box(
                modifier = GlanceModifier.fillMaxSize().padding(4.dp),
                contentAlignment = Alignment.TopEnd
            ) {
                Box(
                    modifier = GlanceModifier
                        .size(30.dp)
                        .background(ImageProvider(pillBg))
                        .clickable(actionRunCallback<RefreshPicDropAction>()),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_refresh),
                        contentDescription = "Refresh Pic Drop",
                        colorFilter = ColorFilter.tint(textPrimary),
                        modifier = GlanceModifier.size(14.dp)
                    )
                }
            }
        }
    }
}
