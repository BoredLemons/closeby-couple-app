package com.closeby.app.ui.us

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.closeby.app.data.model.CoupleRoomState
import com.closeby.app.data.model.DrawGuessCategory
import com.closeby.app.data.model.DrawGuessRound
import com.closeby.app.data.model.DrawGuessStatus
import com.closeby.app.ui.room.CLAY_SKETCH_PRESETS
import com.closeby.app.ui.room.ClaySketchStroke
import com.closeby.app.ui.room.ClaySketchStudio
import com.closeby.app.ui.room.rememberDecodedBase64Bitmap
import com.closeby.app.ui.room.renderClaySketchToJpeg
import com.closeby.app.ui.theme.ClayAvatarBadge
import com.closeby.app.ui.theme.ClayCard
import com.closeby.app.ui.theme.ClayIconButton
import com.closeby.app.ui.theme.ClayPrimaryButton
import com.closeby.app.ui.theme.CloseByTheme
import com.closeby.app.ui.theme.CloseByType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DrawGuessDialog(
    state: CoupleRoomState,
    onDismiss: () -> Unit,
    onCreateRound: (ByteArray, String, DrawGuessCategory, List<String>) -> Unit,
    onSubmitGuess: (DrawGuessRound, String) -> Unit,
    onDeleteRound: (String) -> Unit
) {
    val colors = CloseByTheme.colors
    val scope = rememberCoroutineScope()

    val activeRound = state.drawGuessRounds.firstOrNull { it.status == DrawGuessStatus.ACTIVE }
    val finishedRounds = state.drawGuessRounds.filter { it.status != DrawGuessStatus.ACTIVE }

    // Composer state
    var selectedCategory by remember { mutableStateOf(DrawGuessCategory.FOOD) }
    var answerInput by remember { mutableStateOf("") }
    var hint1 by remember { mutableStateOf("") }
    var hint2 by remember { mutableStateOf("") }
    var showOptionalHints by remember { mutableStateOf(false) }
    val strokes = remember { mutableStateListOf<ClaySketchStroke>() }
    var brushColor by remember { mutableStateOf(CLAY_SKETCH_PRESETS.first()) }
    var brushIdx by remember { mutableIntStateOf(1) }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }
    var isSending by remember { mutableStateOf(false) }

    // Guesser state
    var guessInput by remember(activeRound?.id) { mutableStateOf("") }
    var revealedHints by remember(activeRound?.id) { mutableStateOf(setOf<Int>()) }
    var confirmDeleteRoundId by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ClayCard(
            stitched = true,
            showLip = true,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Pinned Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Draw & Guess",
                            color = colors.text,
                            style = CloseByType.title
                        )
                        Text(
                            text = when {
                                activeRound == null -> "Draw something for ${state.partner.name}!"
                                activeRound.drawerRole != state.myRole -> {
                                    val left = 3 - activeRound.guesses.size
                                    "Your turn • $left ${if (left == 1) "guess" else "guesses"} left"
                                }
                                else -> "Waiting for ${state.partner.name} to guess"
                            },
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

                // Scrollable Middle Zone
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                if (activeRound != null) {
                    val cat = DrawGuessCategory.fromName(activeRound.category)
                    val isMyTurnToGuess = activeRound.drawerRole != state.myRole
                    val bmp = rememberDecodedBase64Bitmap(activeRound.imageBase64, targetSizePx = 600)

                    // Category + author bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ClayAvatarBadge(role = activeRound.drawerRole, size = 30.dp)
                            Text(
                                text = "By ${activeRound.drawerName.ifBlank { state.partner.name }}",
                                color = colors.text,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = colors.surfaceAlt,
                            border = BorderStroke(1.2.dp, colors.border)
                        ) {
                            Text(
                                text = "${cat.emoji} ${cat.label}",
                                color = colors.text,
                                style = CloseByType.captionBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // 1:1 Drawing Card
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xFFFFFBF5))
                            .border(BorderStroke(2.dp, colors.border), RoundedCornerShape(22.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = "Drawing to guess",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text("Loading drawing...", color = colors.subtext, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Previous wrong guesses (FlowRow so long guesses wrap cleanly)
                    if (activeRound.guesses.isNotEmpty()) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "Tried:",
                                color = colors.subtext,
                                style = CloseByType.captionBold,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                            activeRound.guesses.forEach { g ->
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = colors.surfaceAlt,
                                    border = BorderStroke(1.dp, colors.border)
                                ) {
                                    Text(
                                        text = g,
                                        color = colors.text,
                                        style = CloseByType.captionBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (isMyTurnToGuess) {
                        // Revealable Hints (reveal only the tapped hint)
                        if (activeRound.hints.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                activeRound.hints.forEachIndexed { idx, h ->
                                    val revealed = idx in revealedHints
                                    Surface(
                                        onClick = { revealedHints = revealedHints + idx },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (revealed) colors.butter else colors.surfaceAlt,
                                        border = BorderStroke(1.2.dp, if (revealed) colors.butterDeep else colors.border),
                                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 44.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.CenterStart) {
                                            Text(
                                                text = if (revealed) "Hint ${idx + 1}: $h" else "Tap to reveal Hint ${idx + 1} 💡",
                                                color = if (revealed) Color(0xFF4A3928) else colors.text,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = guessInput,
                            onValueChange = { if (it.length <= 60) guessInput = it },
                            label = { Text("Your guess") },
                            placeholder = { Text("Type word or phrase...") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = colors.text,
                                unfocusedTextColor = colors.text,
                                focusedBorderColor = colors.coral,
                                unfocusedBorderColor = colors.border
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        // Drawer waiting card + option to cancel/delete active round
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = colors.butter,
                            border = BorderStroke(1.5.dp, colors.butterDeep),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Secret Answer: ${activeRound.answer}",
                                    color = Color(0xFF4A3928),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Black
                                )
                                Text(
                                    text = "${activeRound.guesses.size}/3 guesses used • Waiting for ${state.partner.name}",
                                    color = Color(0xFF6B5335),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                if (confirmDeleteRoundId == activeRound.id) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        ClayPrimaryButton(
                                            text = "Keep",
                                            onClick = { confirmDeleteRoundId = null },
                                            containerColor = colors.surfaceAlt,
                                            borderColor = colors.border,
                                            contentColor = colors.text,
                                            modifier = Modifier.weight(1f)
                                        )
                                        ClayPrimaryButton(
                                            text = "Delete",
                                            onClick = {
                                                onDeleteRound(activeRound.id)
                                                confirmDeleteRoundId = null
                                            },
                                            containerColor = Color(0xFFA44B37),
                                            borderColor = Color(0xFF7D3424),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                } else {
                                    val deleteInk = if (colors.isNight) colors.coral else Color(0xFFA44B37)
                                    Surface(
                                        onClick = { confirmDeleteRoundId = activeRound.id },
                                        shape = RoundedCornerShape(12.dp),
                                        color = colors.surface,
                                        border = BorderStroke(1.2.dp, deleteInk),
                                        modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            androidx.compose.material3.Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete round",
                                                tint = deleteInk,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "Delete round",
                                                color = deleteInk,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // NEW ROUND COMPOSER
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(DrawGuessCategory.entries) { cat ->
                            val active = cat == selectedCategory
                            Surface(
                                onClick = { selectedCategory = cat },
                                shape = RoundedCornerShape(999.dp),
                                color = if (active) colors.coralDeep else colors.surfaceAlt,
                                border = BorderStroke(1.2.dp, if (active) colors.coralDeep else colors.border),
                                modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${cat.emoji} ${cat.label}",
                                        color = if (active) Color(0xFFFFFBF5) else colors.text,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }

                    ClaySketchStudio(
                        strokes = strokes,
                        selectedColor = brushColor,
                        onSelectColor = { brushColor = it },
                        brushIndex = brushIdx,
                        onSelectBrushIndex = { brushIdx = it },
                        canvasSize = canvasSize,
                        onCanvasSizeChanged = { canvasSize = it },
                        placeholder = "Sketch your clue here 🎨",
                        enabled = !isSending
                    )

                    OutlinedTextField(
                        value = answerInput,
                        onValueChange = { if (it.length <= 60) answerInput = it },
                        label = { Text("Secret word or phrase") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = colors.text,
                            unfocusedTextColor = colors.text,
                            focusedBorderColor = colors.coral,
                            unfocusedBorderColor = colors.border
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    val hintCount = listOf(hint1, hint2).count { it.isNotBlank() }
                    Surface(
                        onClick = { showOptionalHints = !showOptionalHints },
                        shape = RoundedCornerShape(12.dp),
                        color = colors.surfaceAlt,
                        border = BorderStroke(1.2.dp, if (hintCount > 0) colors.butterDeep else colors.border),
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 44.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = when {
                                    showOptionalHints -> "Hide optional hints"
                                    hintCount > 0 -> "Optional hints ($hintCount/2 added)"
                                    else -> "+ Add optional hints (0/2)"
                                },
                                color = colors.text,
                                style = CloseByType.captionBold
                            )
                            Text(
                                text = if (showOptionalHints) "▴" else "▾",
                                color = colors.subtext,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    if (showOptionalHints) {
                        OutlinedTextField(
                            value = hint1,
                            onValueChange = { if (it.length <= 60) hint1 = it },
                            label = { Text("Hint 1 (optional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = colors.text,
                                unfocusedTextColor = colors.text,
                                focusedBorderColor = colors.coral,
                                unfocusedBorderColor = colors.border
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = hint2,
                            onValueChange = { if (it.length <= 60) hint2 = it },
                            label = { Text("Hint 2 (optional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = colors.text,
                                unfocusedTextColor = colors.text,
                                focusedBorderColor = colors.coral,
                                unfocusedBorderColor = colors.border
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Recent Finished Rounds
                if (finishedRounds.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(colors.border)
                    )
                    Text(
                        text = "RECENT ROUNDS (tap to delete)",
                        color = colors.subtext,
                        style = CloseByType.captionBold
                    )
                    finishedRounds.take(10).forEach { round ->
                        val cat = DrawGuessCategory.fromName(round.category)
                        val thumb = rememberDecodedBase64Bitmap(round.imageBase64, targetSizePx = 120)
                        val won = round.status == DrawGuessStatus.WON
                        val expanded = confirmDeleteRoundId == round.id
                        Surface(
                            onClick = {
                                confirmDeleteRoundId = if (expanded) null else round.id
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = colors.surfaceAlt,
                            border = BorderStroke(1.dp, if (expanded) colors.coral else colors.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFFFFFBF5))
                                            .border(BorderStroke(1.dp, colors.border), RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (thumb != null) {
                                            Image(
                                                bitmap = thumb,
                                                contentDescription = round.answer,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Text(cat.emoji, fontSize = 16.sp)
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = round.answer,
                                            color = colors.text,
                                            style = CloseByType.bodyBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${cat.label} • ${round.guesses.size}/3 tries",
                                            color = colors.subtext,
                                            style = CloseByType.caption,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (won) colors.sage else Color(0xFFA44B37)
                                    ) {
                                        Text(
                                            text = if (won) "🎉 Won" else "😅 Miss",
                                            color = if (won) {
                                                if (colors.isNight) Color(0xFFFFFBF5) else Color(0xFF23362C)
                                            } else {
                                                Color(0xFFFFFBF5)
                                            },
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                if (expanded) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        ClayPrimaryButton(
                                            text = "Cancel",
                                            onClick = { confirmDeleteRoundId = null },
                                            containerColor = colors.surface,
                                            borderColor = colors.border,
                                            contentColor = colors.text,
                                            modifier = Modifier.weight(1f)
                                        )
                                        ClayPrimaryButton(
                                            text = "Delete",
                                            onClick = {
                                                onDeleteRound(round.id)
                                                confirmDeleteRoundId = null
                                            },
                                            containerColor = Color(0xFFA44B37),
                                            borderColor = Color(0xFF7D3424),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                }

                // Pinned Thumb-Zone Bottom CTA Bar
                if (activeRound == null) {
                    ClayPrimaryButton(
                        text = if (isSending) "Sending..." else "Send Drawing",
                        enabled = strokes.isNotEmpty() && answerInput.isNotBlank() && !isSending,
                        onClick = {
                            val strokeCopy = strokes.toList()
                            val cw = canvasSize.width
                            val ch = canvasSize.height
                            val ansCopy = answerInput
                            val catCopy = selectedCategory
                            val hintsCopy = listOf(hint1, hint2).filter { it.isNotBlank() }
                            isSending = true
                            scope.launch {
                                val bytes = withContext(Dispatchers.Default) {
                                    renderClaySketchToJpeg(strokeCopy, cw, ch)
                                }
                                onCreateRound(bytes, ansCopy, catCopy, hintsCopy)
                                isSending = false
                                showOptionalHints = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    )
                } else if (activeRound.drawerRole != state.myRole) {
                    ClayPrimaryButton(
                        text = "Submit Guess (${3 - activeRound.guesses.size} left)",
                        enabled = guessInput.isNotBlank(),
                        onClick = {
                            onSubmitGuess(activeRound, guessInput)
                            guessInput = ""
                        },
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    )
                }
            }
        }
    }
}
