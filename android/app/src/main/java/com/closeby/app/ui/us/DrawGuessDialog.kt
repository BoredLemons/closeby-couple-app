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
import com.closeby.app.ui.room.rememberDecodedBase64Bitmap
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

private val DG_PALETTE = listOf(
    Color(0xFF46372E), // Espresso
    Color(0xFFD97A64), // Coral
    Color(0xFF728C7E), // Sage
    Color(0xFF6C8EAD), // Dusty Blue
    Color(0xFFE8B84B), // Butter
    Color(0xFFFFFBF5)  // Warm Cream White
)

private val DG_BRUSH_SIZES = listOf(6f, 12f, 22f)

private data class DgStroke(
    val color: Color,
    val widthPx: Float,
    val points: List<Offset>
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DrawGuessDialog(
    state: CoupleRoomState,
    onDismiss: () -> Unit,
    onCreateRound: (ByteArray, String, DrawGuessCategory, List<String>) -> Unit,
    onSubmitGuess: (DrawGuessRound, String) -> Unit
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
    val strokes = remember { mutableStateListOf<DgStroke>() }
    var activePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var brushColor by remember { mutableStateOf(DG_PALETTE.first()) }
    var brushIdx by remember { mutableIntStateOf(1) }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }
    var isSending by remember { mutableStateOf(false) }

    // Guesser state
    var guessInput by remember(activeRound?.id) { mutableStateOf("") }
    var revealedHints by remember(activeRound?.id) { mutableStateOf(setOf<Int>()) }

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
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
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
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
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
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
                        // Drawer waiting card
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = colors.butter,
                            border = BorderStroke(1.5.dp, colors.butterDeep),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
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
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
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

                    // 1:1 Sketch Canvas
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xFFFFFBF5))
                            .border(BorderStroke(2.dp, colors.border), RoundedCornerShape(22.dp))
                            .onSizeChanged { canvasSize = it }
                            .pointerInput(brushColor, brushIdx) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    down.consume()
                                    activePoints = listOf(down.position)
                                    drag(down.id) { change ->
                                        change.consume()
                                        activePoints = activePoints + change.position
                                    }
                                    if (activePoints.isNotEmpty()) {
                                        strokes.add(DgStroke(brushColor, DG_BRUSH_SIZES[brushIdx], activePoints))
                                    }
                                    activePoints = emptyList()
                                }
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            fun drawOne(s: DgStroke) {
                                if (s.points.size == 1) {
                                    drawCircle(s.color, s.widthPx / 2f, s.points.first())
                                } else if (s.points.size > 1) {
                                    val path = Path().apply {
                                        moveTo(s.points[0].x, s.points[0].y)
                                        for (i in 1 until s.points.size) lineTo(s.points[i].x, s.points[i].y)
                                    }
                                    drawPath(
                                        path = path,
                                        color = s.color,
                                        style = Stroke(s.widthPx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                    )
                                }
                            }
                            strokes.forEach { drawOne(it) }
                            if (activePoints.isNotEmpty()) drawOne(DgStroke(brushColor, DG_BRUSH_SIZES[brushIdx], activePoints))
                        }
                        if (strokes.isEmpty() && activePoints.isEmpty()) {
                            Text(
                                text = "Sketch your clue here 🎨",
                                color = Color(0xFF8F7C6C),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                    }

                    // Palette (weight(1f) 44dp touch cells around 34dp swatches; cream swatch labeled as eraser)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DG_PALETTE.forEach { swatch ->
                            val active = swatch == brushColor
                            val isEraser = swatch == Color(0xFFFFFBF5)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { brushColor = swatch },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                        .border(
                                            width = if (active) 3.dp else 1.5.dp,
                                            color = if (active) colors.coral else colors.border,
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isEraser) {
                                        Text(
                                            text = "E",
                                            color = Color(0xFF6B5B4E),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Brush sizes + Undo / Clear (dimmed when disabled)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            DG_BRUSH_SIZES.forEachIndexed { idx, sz ->
                                val active = idx == brushIdx
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .clickable { brushIdx = idx },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(if (active) colors.coral.copy(alpha = 0.2f) else colors.surfaceAlt)
                                            .border(1.5.dp, if (active) colors.coral else colors.border, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size((sz * 0.7f + 4f).dp)
                                                .clip(CircleShape)
                                                .background(colors.text)
                                        )
                                    }
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val canEdit = strokes.isNotEmpty() && !isSending
                            ClayIconButton(
                                icon = Icons.AutoMirrored.Rounded.Undo,
                                contentDescription = "Undo",
                                enabled = canEdit,
                                onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) }
                            )
                            ClayIconButton(
                                icon = Icons.Rounded.Refresh,
                                contentDescription = "Clear",
                                enabled = canEdit,
                                tint = colors.coral,
                                onClick = { strokes.clear() }
                            )
                        }
                    }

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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = hint1,
                            onValueChange = { if (it.length <= 60) hint1 = it },
                            label = { Text("Hint 1") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = colors.text,
                                unfocusedTextColor = colors.text,
                                focusedBorderColor = colors.coral,
                                unfocusedBorderColor = colors.border
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = hint2,
                            onValueChange = { if (it.length <= 60) hint2 = it },
                            label = { Text("Hint 2") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = colors.text,
                                unfocusedTextColor = colors.text,
                                focusedBorderColor = colors.coral,
                                unfocusedBorderColor = colors.border
                            ),
                            modifier = Modifier.weight(1f)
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
                        text = "RECENT ROUNDS",
                        color = colors.subtext,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    finishedRounds.take(10).forEach { round ->
                        val cat = DrawGuessCategory.fromName(round.category)
                        val thumb = rememberDecodedBase64Bitmap(round.imageBase64, targetSizePx = 120)
                        val won = round.status == DrawGuessStatus.WON
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = colors.surfaceAlt,
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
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
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${cat.label} • ${round.guesses.size}/3 tries",
                                        color = colors.subtext,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (won) colors.sage else colors.coralDeep
                                ) {
                                    Text(
                                        text = if (won) "🎉 Passed" else "😅 Missed",
                                        color = if (won) {
                                            if (colors.isNight) Color(0xFFFFFBF5) else Color(0xFF23362C)
                                        } else {
                                            Color(0xFFFFFBF5)
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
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
                                    renderDgSketchToJpeg(strokeCopy, cw, ch)
                                }
                                onCreateRound(bytes, ansCopy, catCopy, hintsCopy)
                                isSending = false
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

private fun renderDgSketchToJpeg(strokes: List<DgStroke>, canvasW: Int, canvasH: Int): ByteArray {
    val outSize = 600
    val bitmap = Bitmap.createBitmap(outSize, outSize, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    canvas.drawColor(AndroidColor.parseColor("#FFFBF5"))
    val sx = outSize.toFloat() / canvasW.coerceAtLeast(1)
    val sy = outSize.toFloat() / canvasH.coerceAtLeast(1)

    strokes.forEach { stroke ->
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = stroke.color.toArgb()
            style = if (stroke.points.size == 1) Paint.Style.FILL else Paint.Style.STROKE
            strokeWidth = stroke.widthPx * ((sx + sy) / 2f)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        if (stroke.points.size == 1) {
            val pt = stroke.points.first()
            canvas.drawCircle(pt.x * sx, pt.y * sy, paint.strokeWidth / 2f, paint)
        } else if (stroke.points.size > 1) {
            val path = AndroidPath().apply {
                moveTo(stroke.points[0].x * sx, stroke.points[0].y * sy)
                for (i in 1 until stroke.points.size) lineTo(stroke.points[i].x * sx, stroke.points[i].y * sy)
            }
            canvas.drawPath(path, paint)
        }
    }
    val baos = ByteArrayOutputStream()
    var quality = 85
    var bytes: ByteArray
    do {
        baos.reset()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
        bytes = baos.toByteArray()
        quality -= 10
    } while (bytes.size > 180_000 && quality >= 30)
    bitmap.recycle()
    return bytes
}
