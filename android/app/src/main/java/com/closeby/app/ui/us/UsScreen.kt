package com.closeby.app.ui.us

import android.app.DatePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.closeby.app.BuildConfig
import com.closeby.app.data.model.CoupleRoomState
import com.closeby.app.data.model.DrawGuessStatus
import com.closeby.app.data.model.Milestone
import com.closeby.app.data.model.PartnerRole
import com.closeby.app.data.model.QuizRoundStatus
import com.closeby.app.ui.room.rememberDecodedBase64Bitmap
import com.closeby.app.ui.theme.ClayAvatarBadge
import com.closeby.app.ui.theme.ClayCard
import com.closeby.app.ui.theme.ClayPrimaryButton
import com.closeby.app.ui.theme.CloseByTheme
import com.closeby.app.ui.theme.CloseByType
import com.closeby.app.ui.theme.HeartbeatLine
import com.closeby.app.util.DateUtils
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UsScreen(
    state: CoupleRoomState,
    onOpenAlbums: () -> Unit,
    onOpenGamesHub: () -> Unit,
    onOpenDrawGuess: () -> Unit,
    onOpenCoupleQuiz: () -> Unit,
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
    var demoLabExpanded by remember { mutableStateOf(false) }
    var pendingDeleteMilestone by remember { mutableStateOf<Milestone?>(null) }
    val nextUpcomingId = remember(state.milestones) {
        state.milestones
            .filter { DateUtils.daysUntil(it.targetEpochDay) >= 0L }
            .minByOrNull { it.targetEpochDay }
            ?.id
    }

    pendingDeleteMilestone?.let { milestone ->
        Dialog(onDismissRequest = { pendingDeleteMilestone = null }) {
            ClayCard(stitched = true, showLip = true, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(milestone.icon, fontSize = 30.sp)
                    Text(
                        text = "Remove \"${milestone.title}\"?",
                        color = colors.text,
                        style = CloseByType.title,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "This removes it for both of you and updates the Anniversary Widget.",
                        color = colors.subtext,
                        style = CloseByType.caption,
                        textAlign = TextAlign.Center
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ClayPrimaryButton(
                            text = "Cancel",
                            onClick = { pendingDeleteMilestone = null },
                            containerColor = colors.surfaceAlt,
                            borderColor = colors.border,
                            contentColor = colors.text,
                            modifier = Modifier.weight(1f)
                        )
                        ClayPrimaryButton(
                            text = "Delete",
                            onClick = {
                                onDeleteMilestone(milestone.id)
                                pendingDeleteMilestone = null
                            },
                            containerColor = colors.coralDeep,
                            borderColor = colors.coralDeep,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Couple Hero Status Card
        ClayCard(stitched = true, showLip = true, modifier = Modifier.fillMaxWidth()) {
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
                            color = colors.surfaceAlt,
                            border = BorderStroke(1.dp, colors.border)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                state.me.isFree && colors.isNight -> colors.sage
                                                state.me.isFree -> colors.sageDeep
                                                else -> colors.coral
                                            }
                                        )
                                )
                                Text(
                                    text = state.me.name,
                                    color = colors.text,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = daysTogether.toString(),
                            color = colors.coral,
                            style = CloseByType.display.copy(fontSize = 34.sp, lineHeight = 36.sp)
                        )
                        Text(
                            text = "DAYS TOGETHER",
                            color = colors.subtext,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.7.sp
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
                            color = colors.surfaceAlt,
                            border = BorderStroke(1.dp, colors.border)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                state.partner.isFree && colors.isNight -> colors.sage
                                                state.partner.isFree -> colors.sageDeep
                                                else -> colors.coral
                                            }
                                        )
                                )
                                Text(
                                    text = state.partner.name,
                                    color = colors.text,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }

                // Edit Start Date chip (>= 44dp touch height)
                Row(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 44.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.surfaceAlt)
                        .border(BorderStroke(1.dp, colors.border), RoundedCornerShape(999.dp))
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
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EditCalendar,
                        contentDescription = null,
                        tint = colors.subtext,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Since ${DateUtils.formatDate(state.relationshipStartEpochDay)}",
                        color = colors.subtext,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Albums Entry Card
        val albumPreviewItems = remember(
            state.roomPhotos,
            state.latteArt,
            state.moods,
            state.picDrops,
            state.drawGuessRounds
        ) {
            buildAlbumItems(state)
        }
        ClayCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 22.dp,
            showLip = true,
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
                            style = CloseByType.title
                        )
                        Text(
                            text = if (albumPreviewItems.isEmpty()) {
                                "Your shared photos & sketches"
                            } else {
                                "${albumPreviewItems.size} saved ${if (albumPreviewItems.size == 1) "memory" else "memories"}"
                            },
                            color = colors.subtext,
                            style = CloseByType.caption
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = colors.coral.copy(alpha = 0.14f),
                        border = BorderStroke(1.2.dp, colors.coral)
                    ) {
                        Text(
                            text = "Browse →",
                            color = colors.coral,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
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

        // Play & Games Card (Draw & Guess + Couple Quiz)
        val activeDg = state.drawGuessRounds.firstOrNull { it.status == DrawGuessStatus.ACTIVE }
        val dgMyTurn = activeDg != null && activeDg.drawerRole != state.myRole
        val activeQuiz = state.quizRounds.firstOrNull { it.status == QuizRoundStatus.WAITING_FOR_PARTNER }
        val quizMyTurn = activeQuiz != null && activeQuiz.starterRole != state.myRole
        val anyMyTurn = dgMyTurn || quizMyTurn
        val anyActive = activeDg != null || activeQuiz != null
        val gamesStatusLabel = when {
            dgMyTurn && quizMyTurn -> "2 games waiting for your turn!"
            dgMyTurn -> "Your turn in Draw & Guess!"
            quizMyTurn -> "Your turn in Couple Quiz!"
            activeDg != null -> "Waiting for ${state.partner.name} to guess"
            activeQuiz != null -> "Waiting for ${state.partner.name} to answer"
            else -> "Draw & Guess or Couple Quiz"
        }
        ClayCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 22.dp,
            showLip = true,
            onClick = onOpenGamesHub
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
                            style = CloseByType.title
                        )
                        Text(
                            text = gamesStatusLabel,
                            color = colors.subtext,
                            style = CloseByType.caption
                        )
                    }
                    val actionLabel = when {
                        anyMyTurn -> "Your Turn"
                        anyActive -> "View"
                        else -> "Play"
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (anyMyTurn) colors.coralDeep else colors.coral.copy(alpha = 0.14f),
                        border = BorderStroke(
                            1.2.dp,
                            colors.coralDeep
                        )
                    ) {
                        Text(
                            text = actionLabel,
                            color = if (anyMyTurn) Color(0xFFFFFBF5) else if (colors.isNight) colors.coral else colors.coralDeep,
                            style = CloseByType.captionBold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = onOpenDrawGuess,
                        shape = RoundedCornerShape(999.dp),
                        color = if (dgMyTurn) colors.coralDeep else colors.butter,
                        border = BorderStroke(1.dp, if (dgMyTurn) colors.coralDeep else colors.butterDeep),
                        modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "🎨 Draw & Guess",
                                color = if (dgMyTurn) Color(0xFFFFFBF5) else Color(0xFF4A3928),
                                style = CloseByType.captionBold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                    Surface(
                        onClick = onOpenCoupleQuiz,
                        shape = RoundedCornerShape(999.dp),
                        color = if (quizMyTurn) colors.coralDeep else colors.blush,
                        border = BorderStroke(1.dp, if (quizMyTurn) colors.coralDeep else colors.coral.copy(alpha = 0.5f)),
                        modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "💛 Couple Quiz",
                                color = if (quizMyTurn) Color(0xFFFFFBF5) else Color(0xFF5C2E2E),
                                style = CloseByType.captionBold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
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
                    style = CloseByType.title
                )
                Text(
                    text = "Syncs to your 1×1 Anniversary Widget",
                    color = colors.subtext,
                    style = CloseByType.caption
                )
            }
            ClayPrimaryButton(
                text = "+ Add",
                onClick = onOpenAddMilestone
            )
        }

        // Milestones List
        if (state.milestones.isEmpty()) {
            ClayCard(showLip = true, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("💖", fontSize = 28.sp)
                    Text(
                        text = "No milestones yet",
                        color = colors.text,
                        style = CloseByType.bodyBold
                    )
                    Text(
                        text = "Add your next anniversary, birthday, or trip to start a countdown.",
                        color = colors.subtext,
                        style = CloseByType.caption,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    ClayPrimaryButton(
                        text = "+ Add First Milestone",
                        onClick = onOpenAddMilestone
                    )
                }
            }
        } else {
            state.milestones.forEach { milestone ->
                val daysLeft = DateUtils.daysUntil(milestone.targetEpochDay)
                val isNext = milestone.id == nextUpcomingId
                ClayCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp, showLip = isNext) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = milestone.title,
                                    color = colors.text,
                                    style = CloseByType.bodyBold
                                )
                                if (isNext) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = colors.butter
                                    ) {
                                        Text(
                                            text = "NEXT",
                                            color = Color(0xFF4A3928),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = DateUtils.formatDate(milestone.targetEpochDay),
                                color = colors.subtext,
                                style = CloseByType.caption
                            )
                        }
                        val countLabel = when {
                            daysLeft > 0L -> "${daysLeft}d"
                            daysLeft == 0L -> "Today"
                            else -> "${-daysLeft}d ago"
                        }
                        if (isNext) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = colors.coral
                            ) {
                                Text(
                                    text = countLabel,
                                    color = Color(0xFFFFFBF5),
                                    style = CloseByType.captionBold.copy(
                                        fontSize = 13.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        } else {
                            Text(
                                text = countLabel,
                                color = if (daysLeft < 0L) colors.subtext else colors.coral,
                                style = CloseByType.captionBold.copy(
                                    fontSize = 13.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                        }
                        IconButton(
                            onClick = { pendingDeleteMilestone = milestone },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Milestone options",
                                tint = colors.subtext,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Collapsible Demo Mode Live Testing Controls (debug builds only)
        if (BuildConfig.ENABLE_DEMO_MODE && state.isDemoMode) {
            ClayCard(modifier = Modifier.fillMaxWidth(), containerColor = colors.surfaceAlt) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { demoLabExpanded = !demoLabExpanded }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Demo Lab (11 tools)",
                            color = colors.subtext,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (demoLabExpanded) "Hide" else "Show",
                                color = colors.coral,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Icon(
                                imageVector = if (demoLabExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (demoLabExpanded) "Hide Demo Lab" else "Show Demo Lab",
                                tint = colors.coral,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (demoLabExpanded) {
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
                        val sageBtnText = if (colors.isNight) Color(0xFFFFFBF5) else Color(0xFF23362C)
                        ClayPrimaryButton(
                            text = "😊 Mood Log",
                            onClick = onSimulateMood,
                            containerColor = colors.sage,
                            borderColor = colors.sageDeep,
                            contentColor = sageBtnText,
                            modifier = Modifier.weight(1f)
                        )
                        ClayPrimaryButton(
                            text = "Partner Status",
                            onClick = onTogglePartnerStatus,
                            containerColor = colors.sage,
                            borderColor = colors.sageDeep,
                            contentColor = sageBtnText,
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
        }

        Spacer(modifier = Modifier.navigationBarsPadding().height(104.dp))
    }
}
