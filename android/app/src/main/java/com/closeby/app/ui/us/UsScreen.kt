package com.closeby.app.ui.us

import android.app.DatePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.closeby.app.BuildConfig
import com.closeby.app.data.model.CoupleRoomState
import com.closeby.app.data.model.DrawGuessStatus
import com.closeby.app.data.model.PartnerRole
import com.closeby.app.ui.room.rememberDecodedBase64Bitmap
import com.closeby.app.ui.theme.ClayAvatarBadge
import com.closeby.app.ui.theme.ClayCard
import com.closeby.app.ui.theme.ClayPrimaryButton
import com.closeby.app.ui.theme.CloseByTheme
import com.closeby.app.ui.theme.HeartbeatLine
import com.closeby.app.util.DateUtils
import java.time.LocalDate

@Composable
fun UsScreen(
    state: CoupleRoomState,
    onOpenAlbums: () -> Unit,
    onOpenDrawGuess: () -> Unit,
    onOpenAddMilestone: () -> Unit,
    onDeleteMilestone: (String) -> Unit,
    onUpdateStartDate: (Long) -> Unit,
    onOpenPairingSettings: () -> Unit,
    onSimulatePoke: () -> Unit,
    onSimulateHeart: () -> Unit,
    onSimulateFridgeNote: () -> Unit,
    onSimulateLattePhoto: () -> Unit,
    onSimulateLatteComment: () -> Unit,
    onSimulateLighting: () -> Unit,
    onSimulateMood: () -> Unit,
    onSimulateLowBattery: () -> Unit,
    onResetDemoBattery: () -> Unit,
    onTogglePartnerStatus: () -> Unit,
    onSwitchDemoPov: () -> Unit
) {
    val colors = CloseByTheme.colors
    val context = LocalContext.current
    val daysTogether = DateUtils.daysTogether(state.relationshipStartEpochDay)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Couple Hero Status Card
        ClayCard(stitched = true, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ClayAvatarBadge(role = state.me.role, size = 60.dp)
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = colors.surfaceAlt
                        ) {
                            Text(
                                text = "${state.me.name} • ${if (state.me.isFree) "Free" else "Working"}",
                                color = colors.text,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = daysTogether.toString(),
                            color = colors.coral,
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Black,
                            lineHeight = 36.sp
                        )
                        Text(
                            text = "DAYS TOGETHER",
                            color = colors.subtext,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        HeartbeatLine(
                            modifier = Modifier.width(52.dp).height(12.dp),
                            color = colors.coral
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ClayAvatarBadge(role = state.partner.role, size = 60.dp)
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = colors.surfaceAlt
                        ) {
                            Text(
                                text = "${state.partner.name} • ${if (state.partner.isFree) "Free" else "Working"}",
                                color = colors.text,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                // Edit Start Date chip
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.surfaceAlt)
                        .clickable {
                            val current = LocalDate.ofEpochDay(state.relationshipStartEpochDay)
                            DatePickerDialog(
                                context,
                                { _, y, m, d ->
                                    onUpdateStartDate(LocalDate.of(y, m + 1, d).toEpochDay())
                                },
                                current.year,
                                current.monthValue - 1,
                                current.dayOfMonth
                            ).show()
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EditCalendar,
                        contentDescription = null,
                        tint = colors.subtext,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Since ${DateUtils.formatDate(state.relationshipStartEpochDay)}",
                        color = colors.subtext,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Albums Entry Card
        val albumPreviewItems = androidx.compose.runtime.remember(
            state.roomPhotos,
            state.latteArt,
            state.moods,
            state.picDrops
        ) {
            buildAlbumItems(state)
        }
        ClayCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 22.dp,
            onClick = onOpenAlbums
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Albums",
                            color = colors.text,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = if (albumPreviewItems.isEmpty()) {
                                "Your shared photos & sketches"
                            } else {
                                "${albumPreviewItems.size} saved ${if (albumPreviewItems.size == 1) "memory" else "memories"}"
                            },
                            color = colors.subtext,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = colors.surfaceAlt,
                        border = BorderStroke(1.2.dp, colors.border)
                    ) {
                        Text(
                            text = "Browse",
                            color = colors.coralDeep,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
                if (albumPreviewItems.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        albumPreviewItems.take(4).forEach { item ->
                            val bmp = rememberDecodedBase64Bitmap(item.imageBase64, targetSizePx = 140)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(58.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (item.isSketch) Color(0xFFFFFBF5) else colors.surfaceAlt)
                                    .border(BorderStroke(1.dp, colors.border), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = item.areaLabel,
                                        contentScale = if (item.isSketch) ContentScale.Fit else ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                        repeat((4 - albumPreviewItems.size).coerceAtLeast(0)) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Play & Games Card (Draw & Guess + future Couple Quiz)
        val activeDg = state.drawGuessRounds.firstOrNull { it.status == DrawGuessStatus.ACTIVE }
        val dgStatusLabel = when {
            activeDg == null -> "Start a round"
            activeDg.drawerRole != state.myRole -> "Your turn to guess!"
            else -> "Waiting for ${state.partner.name}..."
        }
        ClayCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 22.dp,
            onClick = onOpenDrawGuess
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Play & Games",
                            color = colors.text,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = dgStatusLabel,
                            color = colors.subtext,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    val actionLabel = when {
                        activeDg == null -> "Play"
                        activeDg.drawerRole != state.myRole -> "Guess"
                        else -> "View"
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (activeDg != null && activeDg.drawerRole != state.myRole) colors.coralDeep else colors.surfaceAlt,
                        border = BorderStroke(
                            1.2.dp,
                            if (activeDg != null && activeDg.drawerRole != state.myRole) colors.coralDeep else colors.border
                        )
                    ) {
                        Text(
                            text = actionLabel,
                            color = if (activeDg != null && activeDg.drawerRole != state.myRole) Color(0xFFFFFBF5) else colors.text,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = colors.butter,
                        border = BorderStroke(1.dp, colors.butterDeep)
                    ) {
                        Text(
                            text = "🎨 Draw & Guess",
                            color = Color(0xFF4A3928),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = colors.surfaceAlt,
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Text(
                            text = "Couple Quiz • Soon",
                            color = colors.subtext,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Milestones Header
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = "Milestones",
                    color = colors.text,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = "Syncs to your 1×1 Anniversary Widget",
                    color = colors.subtext,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            ClayPrimaryButton(
                text = "+ Add",
                onClick = onOpenAddMilestone
            )
        }

        // Milestones List
        if (state.milestones.isEmpty()) {
            ClayCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "No milestones yet — add your next anniversary or trip!",
                    color = colors.subtext,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            state.milestones.forEach { milestone ->
                val daysLeft = DateUtils.daysUntil(milestone.targetEpochDay)
                ClayCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surfaceAlt),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = milestone.icon, fontSize = 20.sp)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = milestone.title,
                                color = colors.text,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = DateUtils.formatDate(milestone.targetEpochDay),
                                color = colors.subtext,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = when {
                                    daysLeft > 0L -> "${daysLeft}d"
                                    daysLeft == 0L -> "Today"
                                    else -> "${-daysLeft}d ago"
                                },
                                color = colors.coral,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black
                            )
                            if (daysLeft > 0L) {
                                Text(
                                    text = "left",
                                    color = colors.subtext,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        IconButton(onClick = { onDeleteMilestone(milestone.id) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete milestone",
                                tint = colors.subtext,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Demo Mode Live Testing Controls
        if (BuildConfig.ENABLE_DEMO_MODE && state.isDemoMode) {
            ClayCard(modifier = Modifier.fillMaxWidth(), containerColor = colors.surfaceAlt) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "TEST NOTIFICATIONS & WIDGETS (DEMO)",
                        color = colors.subtext,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp
                    )
                    val myLabel = if (state.myRole == PartnerRole.BOY) "Boy" else "Girl"
                    val otherLabel = if (state.myRole == PartnerRole.BOY) "Girl" else "Boy"
                    ClayPrimaryButton(
                        text = "⇄ Switch POV: $myLabel → $otherLabel",
                        onClick = onSwitchDemoPov,
                        containerColor = colors.surface,
                        borderColor = colors.coral,
                        contentColor = colors.coral,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ClayPrimaryButton(
                            text = "👉 Poke",
                            onClick = onSimulatePoke,
                            containerColor = colors.butter,
                            borderColor = colors.butterDeep,
                            contentColor = Color(0xFF4A3928),
                            modifier = Modifier.weight(1f)
                        )
                        ClayPrimaryButton(
                            text = "💖 Heart",
                            onClick = onSimulateHeart,
                            containerColor = colors.blush,
                            borderColor = colors.coral,
                            contentColor = Color(0xFF5C2E2E),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ClayPrimaryButton(
                            text = "📝 Fridge Note",
                            onClick = onSimulateFridgeNote,
                            containerColor = colors.surface,
                            borderColor = colors.border,
                            contentColor = colors.text,
                            modifier = Modifier.weight(1f)
                        )
                        ClayPrimaryButton(
                            text = "☕ Today's Pour",
                            onClick = onSimulateLattePhoto,
                            containerColor = colors.surface,
                            borderColor = colors.border,
                            contentColor = colors.text,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ClayPrimaryButton(
                            text = "💛 Café Note",
                            onClick = onSimulateLatteComment,
                            containerColor = colors.butter,
                            borderColor = colors.butterDeep,
                            contentColor = Color(0xFF4A3928),
                            modifier = Modifier.weight(1f)
                        )
                        ClayPrimaryButton(
                            text = "🌙 Day / Night",
                            onClick = onSimulateLighting,
                            containerColor = colors.surface,
                            borderColor = colors.border,
                            contentColor = colors.text,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ClayPrimaryButton(
                            text = "😊 Mood Log",
                            onClick = onSimulateMood,
                            containerColor = colors.sage,
                            borderColor = colors.sageDeep,
                            contentColor = Color(0xFF23362C),
                            modifier = Modifier.weight(1f)
                        )
                        ClayPrimaryButton(
                            text = "Partner Status",
                            onClick = onTogglePartnerStatus,
                            containerColor = colors.sage,
                            borderColor = colors.sageDeep,
                            contentColor = Color(0xFF23362C),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ClayPrimaryButton(
                            text = "15% Alert",
                            onClick = onSimulateLowBattery,
                            containerColor = colors.coral,
                            borderColor = colors.coralDeep,
                            modifier = Modifier.weight(1f)
                        )
                        ClayPrimaryButton(
                            text = "Reset 78%",
                            onClick = onResetDemoBattery,
                            containerColor = colors.surface,
                            borderColor = colors.border,
                            contentColor = colors.text,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.navigationBarsPadding().height(104.dp))
    }
}
