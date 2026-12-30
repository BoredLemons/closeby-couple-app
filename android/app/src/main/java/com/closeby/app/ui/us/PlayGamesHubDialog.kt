package com.closeby.app.ui.us

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.closeby.app.data.model.CoupleRoomState
import com.closeby.app.data.model.DrawGuessStatus
import com.closeby.app.data.model.QuizRoundStatus
import com.closeby.app.ui.theme.ClayCard
import com.closeby.app.ui.theme.ClayIconButton
import com.closeby.app.ui.theme.CloseByTheme
import com.closeby.app.ui.theme.CloseByType

@Composable
fun PlayGamesHubDialog(
    state: CoupleRoomState,
    onDismiss: () -> Unit,
    onOpenDrawGuess: () -> Unit,
    onOpenCoupleQuiz: () -> Unit
) {
    val colors = CloseByTheme.colors

    val activeDg = state.drawGuessRounds.firstOrNull { it.status == DrawGuessStatus.ACTIVE }
    val dgIsMyTurn = activeDg != null && activeDg.drawerRole != state.myRole
    val dgSubtitle = when {
        activeDg == null -> "Sketch a clue with 3 guesses"
        dgIsMyTurn -> "${activeDg.drawerName.ifBlank { state.partner.name }} drew something for you!"
        else -> "Waiting for ${state.partner.name} to guess"
    }
    val dgBadge = when {
        dgIsMyTurn -> "Your turn"
        activeDg != null -> "Waiting"
        else -> "Play"
    }

    val activeQuiz = state.quizRounds.firstOrNull { it.status == QuizRoundStatus.WAITING_FOR_PARTNER }
    val quizIsMyTurn = activeQuiz != null && activeQuiz.starterRole != state.myRole
    val quizSubtitle = when {
        activeQuiz == null -> "1-question Answer & Reveal rounds"
        quizIsMyTurn -> "${activeQuiz.starterName.ifBlank { state.partner.name }} asked a question!"
        else -> "Waiting for ${state.partner.name} to answer"
    }
    val quizBadge = when {
        quizIsMyTurn -> "Your turn"
        activeQuiz != null -> "Waiting"
        else -> "Play"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ClayCard(
            stitched = true,
            showLip = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Play & Games",
                            color = colors.text,
                            style = CloseByType.title
                        )
                        Text(
                            text = "Cozy games for the two of you",
                            color = colors.subtext,
                            style = CloseByType.caption
                        )
                    }
                    ClayIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close",
                        onClick = onDismiss
                    )
                }

                GameHubRow(
                    emoji = "🎨",
                    title = "Draw & Guess",
                    subtitle = dgSubtitle,
                    badgeLabel = dgBadge,
                    isUrgent = dgIsMyTurn,
                    iconBg = colors.butter,
                    onClick = onOpenDrawGuess
                )

                GameHubRow(
                    emoji = "💛",
                    title = "Couple Quiz",
                    subtitle = quizSubtitle,
                    badgeLabel = quizBadge,
                    isUrgent = quizIsMyTurn,
                    iconBg = colors.blush,
                    onClick = onOpenCoupleQuiz
                )
            }
        }
    }
}

@Composable
private fun GameHubRow(
    emoji: String,
    title: String,
    subtitle: String,
    badgeLabel: String,
    isUrgent: Boolean,
    iconBg: Color,
    onClick: () -> Unit
) {
    val colors = CloseByTheme.colors
    ClayCard(
        cornerRadius = 18.dp,
        containerColor = colors.surfaceAlt,
        borderColor = if (isUrgent) colors.coral else colors.border,
        showLip = true,
        lipColor = if (isUrgent) colors.coralDeep else colors.lip,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Text(text = emoji, fontSize = 20.sp)
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        color = colors.text,
                        style = CloseByType.bodyBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isUrgent) colors.coralDeep else colors.surface,
                        border = BorderStroke(
                            width = 1.2.dp,
                            color = colors.coralDeep
                        )
                    ) {
                        Text(
                            text = badgeLabel,
                            color = if (isUrgent) Color(0xFFFFFBF5) else colors.coralDeep,
                            style = CloseByType.captionBold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Text(
                    text = subtitle,
                    color = colors.subtext,
                    style = CloseByType.caption,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
