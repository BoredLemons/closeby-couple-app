package com.closeby.app.ui.room

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.closeby.app.data.model.CoupleRoomState
import com.closeby.app.data.model.PicDrop
import com.closeby.app.data.model.PicDropCardColor
import com.closeby.app.data.model.PicDropType
import com.closeby.app.ui.theme.ClayAvatarBadge
import com.closeby.app.ui.theme.ClayCard
import com.closeby.app.ui.theme.ClayIconButton
import com.closeby.app.ui.theme.ClayPrimaryButton
import com.closeby.app.ui.theme.CloseByTheme
import com.closeby.app.ui.theme.CloseByType
import com.closeby.app.util.DateUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PicDropDialog(
    state: CoupleRoomState,
    onDismiss: () -> Unit,
    onPostPhoto: (ByteArray, String) -> Unit,
    onPostSketch: (ByteArray, String) -> Unit,
    onPostNote: (String, PicDropCardColor) -> Unit,
    onDeleteDrop: (String) -> Unit,
    onSetCurrentDrop: (PicDrop) -> Unit
) {
    val colors = CloseByTheme.colors
    val scope = rememberCoroutineScope()
    var composeMode by remember { mutableStateOf(false) }
    var composeTab by remember { mutableStateOf(PicDropType.PHOTO) }
    val currentDropId = state.currentPicDrop?.id
    var selectedDropId by remember(currentDropId) {
        mutableStateOf(currentDropId)
    }
    var confirmDeleteId by remember { mutableStateOf<String?>(null) }

    // Photo state
    var pendingCropUri by remember { mutableStateOf<Uri?>(null) }
    var croppedPhotoBytes by remember { mutableStateOf<ByteArray?>(null) }
    var photoCaption by remember { mutableStateOf("") }

    // Sketch state
    val strokes = remember { mutableStateListOf<ClaySketchStroke>() }
    var selectedColor by remember { mutableStateOf(CLAY_SKETCH_PRESETS.first()) }
    var brushIndex by remember { mutableIntStateOf(1) }
    var sketchCanvasSize by remember { mutableStateOf(IntSize(1, 1)) }
    var sketchCaption by remember { mutableStateOf("") }

    // Note state
    var noteText by remember { mutableStateOf("") }
    var noteColor by remember { mutableStateOf(PicDropCardColor.BUTTER_CREAM) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) pendingCropUri = uri
    }

    if (pendingCropUri != null) {
        ClayImageCropDialog(
            imageUri = pendingCropUri!!,
            title = "Square Pic Drop",
            confirmLabel = "Use Photo",
            outputWidth = 600,
            outputHeight = 600,
            maxBytes = 180_000,
            onDismiss = { pendingCropUri = null },
            onConfirmCroppedJpeg = { bytes ->
                croppedPhotoBytes = bytes
                pendingCropUri = null
            }
        )
    }

    val selectedDrop = state.picDrops.firstOrNull { it.id == selectedDropId } ?: state.picDrops.firstOrNull()
    val canDeleteSelected = selectedDrop != null && (
        if (state.isDemoMode) selectedDrop.authorRole == state.myRole
        else selectedDrop.authorUid == state.me.uid
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ClayCard(
            stitched = true,
            showLip = true,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .padding(horizontal = 16.dp, vertical = 12.dp)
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (composeMode) {
                            ClayIconButton(
                                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                onClick = { composeMode = false }
                            )
                        }
                        Column {
                            Text(
                                text = if (composeMode) "New Pic Drop" else "Pic Drop",
                                color = colors.text,
                                style = CloseByType.title
                            )
                            Text(
                                text = if (composeMode) {
                                    "Updates partner's home widget"
                                } else {
                                    "${state.picDrops.size}/20 saved drops"
                                },
                                color = colors.subtext,
                                style = CloseByType.caption
                            )
                        }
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
                if (!composeMode) {
                    // FEED / VIEWER MODE
                    if (selectedDrop == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(22.dp))
                                .background(colors.surfaceAlt)
                                .border(BorderStroke(2.dp, colors.border), RoundedCornerShape(22.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(20.dp)
                            ) {
                                Text("📷", fontSize = 38.sp)
                                Text(
                                    text = "Start your first drop",
                                    color = colors.text,
                                    style = CloseByType.bodyBold
                                )
                                Text(
                                    text = "Send a photo, sketch, or sticky note right to your partner's widget.",
                                    color = colors.subtext,
                                    style = CloseByType.caption,
                                    textAlign = TextAlign.Center
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                                ) {
                                    listOf(
                                        Triple(PicDropType.PHOTO, "📸", "Photo"),
                                        Triple(PicDropType.SKETCH, "✏️", "Sketch"),
                                        Triple(PicDropType.NOTE, "📝", "Note")
                                    ).forEach { (type, emoji, label) ->
                                        Surface(
                                            onClick = {
                                                composeTab = type
                                                composeMode = true
                                            },
                                            shape = RoundedCornerShape(999.dp),
                                            color = colors.surface,
                                            border = BorderStroke(1.5.dp, colors.border),
                                            modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = "$emoji $label",
                                                    color = colors.text,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // Selected Drop Author Bar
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
                                ClayAvatarBadge(role = selectedDrop.authorRole, size = 30.dp)
                                Column {
                                    Text(
                                        text = selectedDrop.authorName.ifBlank { "Partner" },
                                        color = colors.text,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    val timeText = if (selectedDrop.createdAtMillis > 10L) {
                                        DateUtils.formatRelativeTime(selectedDrop.createdAtMillis)
                                    } else {
                                        "Sample drop"
                                    }
                                    Text(
                                        text = "${dropTypeLabel(selectedDrop.type)} • $timeText",
                                        color = colors.subtext,
                                        style = CloseByType.caption
                                    )
                                }
                            }
                            if (canDeleteSelected) {
                                if (confirmDeleteId == selectedDrop.id) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Surface(
                                            onClick = { confirmDeleteId = null },
                                            shape = RoundedCornerShape(12.dp),
                                            color = colors.surfaceAlt,
                                            modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    "Cancel",
                                                    color = colors.text,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                                )
                                            }
                                        }
                                        Surface(
                                            onClick = {
                                                onDeleteDrop(selectedDrop.id)
                                                confirmDeleteId = null
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            color = Color(0xFFA44B37),
                                            modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    "Delete",
                                                    color = Color(0xFFFFFBF5),
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    ClayIconButton(
                                        icon = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete drop",
                                        tint = colors.coral,
                                        onClick = { confirmDeleteId = selectedDrop.id }
                                    )
                                }
                            }
                        }

                        // 1:1 Main Preview Card
                        PicDropPreviewCard(drop = selectedDrop)

                        // Current Widget Pin Badge or "Set as Current Widget" action (fixed 48dp slot prevents jump)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selectedDrop.id == currentDropId) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (colors.isNight) Color(0xFF31423A) else Color(0xFFE3ECE6))
                                        .border(
                                            BorderStroke(1.2.dp, colors.sage),
                                            RoundedCornerShape(999.dp)
                                        )
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PushPin,
                                        contentDescription = null,
                                        tint = if (colors.isNight) Color(0xFFDCECE2) else Color(0xFF23362C),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Current on widget",
                                        color = if (colors.isNight) Color(0xFFDCECE2) else Color(0xFF23362C),
                                        style = CloseByType.captionBold
                                    )
                                }
                            } else {
                                ClayPrimaryButton(
                                    text = "Set as current widget",
                                    leadingIcon = Icons.Rounded.PushPin,
                                    containerColor = colors.chrome,
                                    borderColor = colors.chromeBorder,
                                    contentColor = colors.text,
                                    onClick = { onSetCurrentDrop(selectedDrop) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        // Rolling History Strip (up to 20)
                        if (state.picDrops.size > 1) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "RECENT DROPS",
                                    color = colors.subtext,
                                    style = CloseByType.captionBold
                                )
                                LazyRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(state.picDrops, key = { it.id }) { drop ->
                                        val isActive = drop.id == selectedDrop.id
                                        PicDropThumbnail(
                                            drop = drop,
                                            isSelected = isActive,
                                            isCurrent = drop.id == currentDropId,
                                            onClick = { selectedDropId = drop.id }
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // COMPOSE MODE
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.surfaceAlt)
                            .border(BorderStroke(1.5.dp, colors.border), RoundedCornerShape(16.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PicDropType.entries.forEach { tab ->
                            val active = tab == composeTab
                            Surface(
                                onClick = { composeTab = tab },
                                shape = RoundedCornerShape(12.dp),
                                color = if (active) colors.coralDeep else Color.Transparent,
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = when (tab) {
                                            PicDropType.PHOTO -> "Photo"
                                            PicDropType.SKETCH -> "Sketch"
                                            PicDropType.NOTE -> "Note"
                                        },
                                        color = if (active) Color(0xFFFFFBF5) else colors.text,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }

                    when (composeTab) {
                        PicDropType.PHOTO -> {
                            val photoBmp = remember(croppedPhotoBytes) {
                                croppedPhotoBytes?.let {
                                    runCatching { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }.getOrNull()
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(colors.surfaceAlt)
                                    .border(BorderStroke(2.dp, colors.border), RoundedCornerShape(22.dp))
                                    .clickable {
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (photoBmp != null) {
                                    Image(
                                        bitmap = photoBmp,
                                        contentDescription = "Cropped drop preview",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PhotoLibrary,
                                            contentDescription = "Pick photo",
                                            tint = colors.coral,
                                            modifier = Modifier.size(36.dp)
                                        )
                                        Text(
                                            text = "Tap to pick & crop a square photo",
                                            color = colors.subtext,
                                            style = CloseByType.captionBold
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = photoCaption,
                                onValueChange = { if (it.length <= 80) photoCaption = it },
                                label = { Text("Caption (optional)") },
                                supportingText = { Text("${photoCaption.length}/80") },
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

                        PicDropType.SKETCH -> {
                            ClaySketchStudio(
                                strokes = strokes,
                                selectedColor = selectedColor,
                                onSelectColor = { selectedColor = it },
                                brushIndex = brushIndex,
                                onSelectBrushIndex = { brushIndex = it },
                                canvasSize = sketchCanvasSize,
                                onCanvasSizeChanged = { sketchCanvasSize = it },
                                placeholder = "Draw here ✏️"
                            )

                            OutlinedTextField(
                                value = sketchCaption,
                                onValueChange = { if (it.length <= 80) sketchCaption = it },
                                label = { Text("Caption (optional)") },
                                supportingText = { Text("${sketchCaption.length}/80") },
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

                        PicDropType.NOTE -> {
                            // Live sticky-card preview
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1.15f)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(Color(noteColor.bgHex))
                                    .border(BorderStroke(2.dp, colors.border), RoundedCornerShape(22.dp))
                                    .padding(20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = noteText.ifBlank { "Your sticky note preview..." },
                                    color = Color(noteColor.textHex).copy(alpha = if (noteText.isBlank()) 0.5f else 1f),
                                    fontSize = 18.sp,
                                    lineHeight = 25.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center
                                )
                            }

                            // 4 clay card color swatches
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PicDropCardColor.entries.forEach { card ->
                                    val active = card == noteColor
                                    Surface(
                                        onClick = { noteColor = card },
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color(card.bgHex),
                                        border = BorderStroke(
                                            width = if (active) 2.5.dp else 1.5.dp,
                                            color = if (active) colors.coral else colors.border
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = if (card == PicDropCardColor.WARM_COCOA) "Cocoa" else card.label.split(" ").first(),
                                                color = Color(card.textHex),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = noteText,
                                onValueChange = { if (it.length <= 140) noteText = it },
                                label = { Text("Sticky Note") },
                                placeholder = { Text("Thinking of you!") },
                                supportingText = { Text("${noteText.length}/140") },
                                minLines = 3,
                                maxLines = 4,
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
                }
                }

                // Pinned Thumb-Zone Bottom CTA Bar
                Box(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    if (!composeMode) {
                        ClayPrimaryButton(
                            text = "+ New Drop",
                            onClick = { composeMode = true },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        when (composeTab) {
                            PicDropType.PHOTO -> Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ClayPrimaryButton(
                                    text = if (croppedPhotoBytes != null) "Repick" else "Pick Photo",
                                    onClick = {
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    containerColor = colors.surfaceAlt,
                                    borderColor = colors.border,
                                    contentColor = colors.text,
                                    modifier = Modifier.weight(1f)
                                )
                                ClayPrimaryButton(
                                    text = "Drop Photo",
                                    enabled = croppedPhotoBytes != null,
                                    onClick = {
                                        val bytes = croppedPhotoBytes ?: return@ClayPrimaryButton
                                        onPostPhoto(bytes, photoCaption)
                                        croppedPhotoBytes = null
                                        photoCaption = ""
                                        composeMode = false
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            PicDropType.SKETCH -> ClayPrimaryButton(
                                text = "Drop Sketch",
                                enabled = strokes.isNotEmpty(),
                                onClick = {
                                    val snapshotStrokes = strokes.toList()
                                    val cw = sketchCanvasSize.width
                                    val ch = sketchCanvasSize.height
                                    val captionCopy = sketchCaption
                                    strokes.clear()
                                    sketchCaption = ""
                                    composeMode = false
                                    scope.launch {
                                        val bytes = withContext(Dispatchers.Default) {
                                            renderClaySketchToJpeg(snapshotStrokes, cw, ch)
                                        }
                                        onPostSketch(bytes, captionCopy)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            PicDropType.NOTE -> ClayPrimaryButton(
                                text = "Drop Note",
                                enabled = noteText.isNotBlank(),
                                onClick = {
                                    onPostNote(noteText, noteColor)
                                    noteText = ""
                                    composeMode = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PicDropPreviewCard(drop: PicDrop) {
    val colors = CloseByTheme.colors
    if (drop.type == PicDropType.NOTE) {
        val card = PicDropCardColor.fromName(drop.cardColor)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(card.bgHex))
                .border(BorderStroke(2.dp, colors.border), RoundedCornerShape(22.dp))
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = drop.text,
                color = Color(card.textHex),
                fontSize = 20.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
        }
    } else {
        val bmp = rememberDecodedBase64Bitmap(drop.imageBase64, targetSizePx = 600)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(if (drop.type == PicDropType.SKETCH) Color(0xFFFFFBF5) else colors.surfaceAlt)
                    .border(BorderStroke(2.dp, colors.border), RoundedCornerShape(22.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = dropTypeLabel(drop.type),
                        contentScale = if (drop.type == PicDropType.SKETCH) ContentScale.Fit else ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = "Image unavailable",
                        color = colors.subtext,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (drop.text.isNotBlank()) {
                Text(
                    text = drop.text,
                    color = colors.text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun PicDropThumbnail(
    drop: PicDrop,
    isSelected: Boolean,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    val colors = CloseByTheme.colors
    val shape = RoundedCornerShape(14.dp)
    val borderColor = if (isSelected) colors.coral else colors.border
    val borderWidth = if (isSelected) 2.5.dp else 1.5.dp

    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(shape)
            .background(
                when (drop.type) {
                    PicDropType.NOTE -> Color(PicDropCardColor.fromName(drop.cardColor).bgHex)
                    PicDropType.SKETCH -> Color(0xFFFFFBF5)
                    PicDropType.PHOTO -> colors.surfaceAlt
                }
            )
            .border(BorderStroke(borderWidth, borderColor), shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (drop.type == PicDropType.NOTE) {
            Text(
                text = drop.text,
                color = Color(PicDropCardColor.fromName(drop.cardColor).textHex),
                fontSize = 8.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(4.dp)
            )
        } else {
            val bmp = rememberDecodedBase64Bitmap(drop.imageBase64, targetSizePx = 168)
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = dropTypeLabel(drop.type),
                    contentScale = if (drop.type == PicDropType.SKETCH) ContentScale.Fit else ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(if (drop.type == PicDropType.SKETCH) "✏️" else "📷", fontSize = 18.sp)
            }
        }
        if (isCurrent) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(11.dp)
                    .clip(CircleShape)
                    .background(colors.coral)
                    .border(BorderStroke(1.5.dp, colors.surface), CircleShape)
            )
        }
    }
}

private fun dropTypeLabel(type: PicDropType): String = when (type) {
    PicDropType.PHOTO -> "Photo"
    PicDropType.SKETCH -> "Sketch"
    PicDropType.NOTE -> "Note"
}
