package com.closeby.app.ui.room

import android.net.Uri
import android.util.Base64
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.closeby.app.data.model.CoupleRoomState
import com.closeby.app.data.model.MoodEntry
import com.closeby.app.data.model.MoodType
import com.closeby.app.ui.theme.ClayAvatarBadge
import com.closeby.app.ui.theme.ClayCard
import com.closeby.app.ui.theme.ClayIconButton
import com.closeby.app.ui.theme.ClayPrimaryButton
import com.closeby.app.ui.theme.CloseByTheme
import com.closeby.app.ui.theme.CloseByType
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private const val MAX_MOOD_PHOTOS = 4

/**
 * Phase 2 Tactile Wall Calendar + Couple Mood & Multi-Photo Journal.
 * - Color-codes every day by participation count (None / 1 Logged / Both Logged).
 * - Hides `Log Your Mood` until a date is clicked.
 * - Supports attaching up to 4 cropped photos as compact thumbnails (tap to enlarge).
 */
@Composable
fun MoodCalendarDialog(
    state: CoupleRoomState,
    onDismiss: () -> Unit,
    onSaveMood: (dateKey: String, mood: MoodType, reason: String, imagesBase64: List<String>) -> Unit
) {
    val colors = CloseByTheme.colors
    val today = remember { LocalDate.now() }
    var visibleMonth by remember { mutableStateOf(YearMonth.from(today)) }
    var selectedDate by remember { mutableStateOf<LocalDate?>(null) }
    var enlargedPhoto by remember { mutableStateOf<ImageBitmap?>(null) }

    val moodsByDate = remember(state.moods) { state.moods.groupBy { it.dateKey } }
    val monthTitle = remember(visibleMonth) {
        "${visibleMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${visibleMonth.year}"
    }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("MMM d, yyyy") }

    val emptyDayBg = colors.surfaceAlt.copy(alpha = 0.55f)
    val oneLoggedBg = if (colors.isNight) Color(0xFF6B5836) else Color(0xFFF4DC9A)
    val bothLoggedBg = if (colors.isNight) Color(0xFF3E6150) else Color(0xFF9EC4AD)

    // Pending cropped photo callback for whichever date is currently open
    var pendingCropUri by remember { mutableStateOf<Uri?>(null) }
    var onCroppedAttached by remember { mutableStateOf<((String) -> Unit)?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) pendingCropUri = uri
    }

    if (pendingCropUri != null) {
        ClayImageCropDialog(
            imageUri = pendingCropUri!!,
            title = "Crop Day Photo",
            confirmLabel = "Attach",
            outputWidth = 560,
            outputHeight = 420,
            maxBytes = 150_000,
            onDismiss = { pendingCropUri = null },
            onConfirmCroppedJpeg = { bytes ->
                val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                onCroppedAttached?.invoke(b64)
                pendingCropUri = null
            }
        )
    }

    if (enlargedPhoto != null) {
        PhotoLightboxDialog(
            bitmap = enlargedPhoto!!,
            onDismiss = { enlargedPhoto = null }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            @Suppress("DEPRECATION")
            dialogWindow?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }

        val scrollState = rememberScrollState()

        LaunchedEffect(selectedDate) {
            if (selectedDate != null) {
                delay(150)
                scrollState.animateScrollTo(scrollState.maxValue)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            ClayCard(
                stitched = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(scrollState)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Mood Calendar",
                            color = colors.text,
                            style = CloseByType.title
                        )
                        Text(
                            text = "Daily feelings, notes & photos",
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

                // Month switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surfaceAlt)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ClayIconButton(
                        icon = Icons.Rounded.ChevronLeft,
                        contentDescription = "Previous month",
                        containerColor = colors.surface,
                        onClick = { visibleMonth = visibleMonth.minusMonths(1) }
                    )
                    Text(
                        text = monthTitle,
                        color = colors.text,
                        style = CloseByType.bodyBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
                    )
                    ClayIconButton(
                        icon = Icons.Rounded.ChevronRight,
                        contentDescription = "Next month",
                        containerColor = colors.surface,
                        onClick = { visibleMonth = visibleMonth.plusMonths(1) }
                    )
                }

                // Weekday headers
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
                        Text(
                            text = d,
                            color = colors.subtext,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Calendar grid
                val firstOfMonth = visibleMonth.atDay(1)
                val leadingBlanks = firstOfMonth.dayOfWeek.value % 7
                val daysInMonth = visibleMonth.lengthOfMonth()
                val totalCells = ((leadingBlanks + daysInMonth + 6) / 7) * 7

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (rowStart in 0 until totalCells step 7) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (c in 0 until 7) {
                                val cellIndex = rowStart + c
                                val dayNum = cellIndex - leadingBlanks + 1
                                if (dayNum !in 1..daysInMonth) {
                                    Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                                } else {
                                    val date = visibleMonth.atDay(dayNum)
                                    val key = date.toString()
                                    val entries = moodsByDate[key].orEmpty()
                                    val distinctCount = entries.map { it.authorRole }.distinct().size
                                    val hasPhoto = entries.any { it.allImages.isNotEmpty() }
                                    val isSelected = date == selectedDate
                                    val isToday = date == today

                                    val cellBg = when {
                                        distinctCount >= 2 -> bothLoggedBg
                                        distinctCount == 1 -> oneLoggedBg
                                        else -> emptyDayBg
                                    }
                                    val cellBorder = when {
                                        isSelected -> colors.coral
                                        isToday -> colors.coral.copy(alpha = 0.6f)
                                        else -> Color.Transparent
                                    }
                                    val numColor = if (distinctCount >= 2 && !colors.isNight) {
                                        Color(0xFF1F382C)
                                    } else if (distinctCount == 1 && !colors.isNight) {
                                        Color(0xFF4A3920)
                                    } else {
                                        colors.text
                                    }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(cellBg)
                                            .border(
                                                width = if (isSelected) 2.2.dp else if (isToday) 1.4.dp else 0.dp,
                                                color = cellBorder,
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null
                                            ) {
                                                selectedDate = if (selectedDate == date) null else date
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = dayNum.toString(),
                                                color = numColor,
                                                style = CloseByType.captionBold.copy(fontFeatureSettings = "tnum")
                                            )
                                            if (entries.isNotEmpty()) {
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    entries.take(2).forEach { e ->
                                                        Box(
                                                            modifier = Modifier
                                                                .size(5.dp)
                                                                .clip(CircleShape)
                                                                .background(Color(e.mood.colorHex))
                                                        )
                                                    }
                                                    if (hasPhoto) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(5.dp)
                                                                .clip(CircleShape)
                                                                .background(Color(0xFFFFFBF5))
                                                                .border(1.dp, colors.coral, CircleShape)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot("None", emptyDayBg)
                    LegendDot("1 Logged", oneLoggedBg)
                    LegendDot("Both Logged", bothLoggedBg)
                }

                if (selectedDate == null) {
                    Text(
                        text = "Tap any day to view or log your mood",
                        color = colors.subtext,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    )
                }

                AnimatedVisibility(visible = selectedDate != null) {
                    val activeDate = selectedDate ?: return@AnimatedVisibility
                    val selectedKey = activeDate.toString()
                    val selectedEntries = moodsByDate[selectedKey].orEmpty()
                    val myEntry = selectedEntries.firstOrNull { it.authorRole == state.myRole }
                    val partnerEntry = selectedEntries.firstOrNull { it.authorRole == state.myRole.opposite }

                    var moodDraft by remember(selectedKey, myEntry?.mood) {
                        mutableStateOf(myEntry?.mood ?: MoodType.COZY)
                    }
                    var reasonDraft by remember(selectedKey, myEntry?.reason) {
                        mutableStateOf(myEntry?.reason ?: "")
                    }
                    var photoListDraft by remember(selectedKey, myEntry?.updatedAtMillis) {
                        mutableStateOf(myEntry?.allImages ?: emptyList())
                    }
                    var showNoteEditor by remember(selectedKey) { mutableStateOf(false) }

                    if (showNoteEditor) {
                        MoodNoteEditorDialog(
                            dateLabel = activeDate.format(dateFormatter),
                            initialText = reasonDraft,
                            onCancel = { showNoteEditor = false },
                            onSave = { savedText ->
                                reasonDraft = savedText
                                showNoteEditor = false
                                onSaveMood(
                                    selectedKey,
                                    moodDraft,
                                    savedText,
                                    photoListDraft
                                )
                            }
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = activeDate.format(dateFormatter),
                                color = colors.coral,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = colors.surfaceAlt,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 44.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { selectedDate = null }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Hide",
                                        color = colors.subtext,
                                        style = CloseByType.captionBold,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }

                        // Partner's separate read-only note section (always shown when a day is selected)
                        if (partnerEntry != null) {
                            MoodSummaryCard(
                                entry = partnerEntry,
                                onTapPhoto = { enlargedPhoto = it }
                            )
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.surface.copy(alpha = 0.7f))
                                    .border(BorderStroke(1.2.dp, colors.border), RoundedCornerShape(16.dp))
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ClayAvatarBadge(role = state.myRole.opposite, size = 28.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${state.partner.name}'s Note • View only",
                                        color = colors.text,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = "Hasn't logged a mood or note for this day yet.",
                                        color = colors.subtext,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        // Your own separate editable mood & note section
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(colors.surfaceAlt)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ClayAvatarBadge(role = state.myRole, size = 28.dp)
                                Column {
                                    Text(
                                        text = "${state.me.name}'s Mood & Note",
                                        color = colors.text,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = "Only you can edit",
                                        color = colors.subtext,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                MoodType.entries.take(3).forEach { m ->
                                    MoodChip(m, moodDraft == m, Modifier.weight(1f)) { moodDraft = m }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                MoodType.entries.drop(3).forEach { m ->
                                    MoodChip(m, moodDraft == m, Modifier.weight(1f)) { moodDraft = m }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.surface)
                                    .border(BorderStroke(1.2.dp, colors.border), RoundedCornerShape(14.dp))
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { showNoteEditor = true }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Your note (tap to write)",
                                        color = colors.subtext,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    if (reasonDraft.isNotBlank()) {
                                        Text(
                                            text = reasonDraft,
                                            color = colors.text,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    } else {
                                        Text(
                                            text = "e.g., Missed you today ☕",
                                            color = colors.subtext.copy(alpha = 0.7f),
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Edit note",
                                    tint = colors.coral,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            // Compact thumbnails row (tap to enlarge, tap × to remove)
                            if (photoListDraft.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    photoListDraft.forEachIndexed { idx, b64 ->
                                        val thumb = rememberDecodedBase64Bitmap(b64, targetSizePx = 160)
                                        if (thumb != null) {
                                            Box(modifier = Modifier.size(68.dp)) {
                                                Image(
                                                    bitmap = thumb,
                                                    contentDescription = "Day photo ${idx + 1}",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .border(1.2.dp, colors.border, RoundedCornerShape(10.dp))
                                                        .clickable(
                                                            interactionSource = remember { MutableInteractionSource() },
                                                            indication = null
                                                        ) { enlargedPhoto = thumb }
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .size(34.dp)
                                                        .clickable(
                                                            interactionSource = remember { MutableInteractionSource() },
                                                            indication = null
                                                        ) {
                                                            photoListDraft = photoListDraft.toMutableList().apply { removeAt(idx) }
                                                        },
                                                    contentAlignment = Alignment.TopEnd
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .padding(3.dp)
                                                            .size(22.dp)
                                                            .clip(CircleShape)
                                                            .background(Color(0xCC2E2119)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Close,
                                                            contentDescription = "Remove photo",
                                                            tint = Color(0xFFFFFBF5),
                                                            modifier = Modifier.size(13.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ClayPrimaryButton(
                                    text = "Photo ${photoListDraft.size}/$MAX_MOOD_PHOTOS",
                                    enabled = photoListDraft.size < MAX_MOOD_PHOTOS,
                                    onClick = {
                                        onCroppedAttached = { newB64 ->
                                            if (photoListDraft.size < MAX_MOOD_PHOTOS) {
                                                photoListDraft = photoListDraft + newB64
                                            }
                                        }
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    containerColor = colors.surface,
                                    borderColor = colors.border,
                                    contentColor = colors.text,
                                    modifier = Modifier.weight(1f)
                                )
                                ClayPrimaryButton(
                                    text = "Save Mood",
                                    onClick = {
                                        onSaveMood(
                                            selectedKey,
                                            moodDraft,
                                            reasonDraft,
                                            photoListDraft
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun MoodNoteEditorDialog(
    dateLabel: String,
    initialText: String,
    onCancel: () -> Unit,
    onSave: (String) -> Unit
) {
    val colors = CloseByTheme.colors
    var draft by remember(initialText) { mutableStateOf(initialText) }
    val focusRequester = remember { FocusRequester() }

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            @Suppress("DEPRECATION")
            dialogWindow?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }

        LaunchedEffect(Unit) {
            delay(80)
            runCatching { focusRequester.requestFocus() }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onCancel
                ),
            contentAlignment = Alignment.TopCenter
        ) {
            ClayCard(
                stitched = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 28.dp, start = 16.dp, end = 16.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Your Note • $dateLabel",
                            color = colors.text,
                            style = CloseByType.bodyBold,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        ClayIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Close",
                            onClick = onCancel
                        )
                    }

                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it.take(240) },
                        placeholder = { Text("e.g., Missed you today ☕") },
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = colors.text,
                            unfocusedTextColor = colors.text,
                            focusedBorderColor = colors.coral,
                            unfocusedBorderColor = colors.border
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                    )

                    Text(
                        text = "${draft.length}/240",
                        color = colors.subtext,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.End,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ClayPrimaryButton(
                            text = "Cancel",
                            onClick = onCancel,
                            containerColor = colors.surfaceAlt,
                            borderColor = colors.border,
                            contentColor = colors.text,
                            modifier = Modifier.weight(1f)
                        )
                        ClayPrimaryButton(
                            text = "Save",
                            onClick = { onSave(draft) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoLightboxDialog(
    bitmap: ImageBitmap,
    onDismiss: () -> Unit
) {
    val colors = CloseByTheme.colors
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xD61A120D))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            ClayCard(modifier = Modifier.fillMaxWidth()) {
                Box {
                    Image(
                        bitmap = bitmap,
                        contentDescription = "Enlarged photo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(4f / 3f)
                            .clip(RoundedCornerShape(24.dp))
                    )
                    ClayIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close",
                        containerColor = colors.surface.copy(alpha = 0.94f),
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    val colors = CloseByTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color)
                .border(0.8.dp, colors.border, RoundedCornerShape(3.dp))
        )
        Text(
            text = label,
            color = colors.subtext,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun MoodChip(
    mood: MoodType,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = CloseByTheme.colors
    val tint = Color(mood.colorHex)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) tint.copy(alpha = 0.28f) else colors.surface,
        border = BorderStroke(if (selected) 2.dp else 1.2.dp, if (selected) tint else colors.border),
        modifier = modifier.defaultMinSize(minHeight = 48.dp)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(mood.emoji, fontSize = 16.sp)
            Text(
                text = mood.label,
                color = colors.text,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MoodSummaryCard(
    entry: MoodEntry,
    onTapPhoto: (ImageBitmap) -> Unit
) {
    val colors = CloseByTheme.colors
    val accent = Color(entry.mood.colorHex)
    val images = entry.allImages
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(accent.copy(alpha = 0.16f))
            .border(BorderStroke(1.2.dp, accent.copy(alpha = 0.55f)), RoundedCornerShape(16.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ClayAvatarBadge(role = entry.authorRole, size = 34.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${entry.authorName} • ${entry.mood.emoji} ${entry.mood.label}",
                    color = colors.text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "View only",
                    color = colors.subtext,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
                if (entry.reason.isNotBlank()) {
                    Text(
                        text = entry.reason,
                        color = colors.subtext,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        if (images.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                images.forEachIndexed { idx, b64 ->
                    val bmp = rememberDecodedBase64Bitmap(b64, targetSizePx = 160)
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = "${entry.authorName}'s photo ${idx + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { onTapPhoto(bmp) }
                        )
                    }
                }
            }
        }
    }
}
