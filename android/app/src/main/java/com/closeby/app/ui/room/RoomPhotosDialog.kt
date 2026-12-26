package com.closeby.app.ui.room

import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.closeby.app.data.model.CoupleRoomState
import com.closeby.app.data.model.PhotoSlot
import com.closeby.app.data.model.RoomPhoto
import com.closeby.app.ui.theme.ClayCard
import com.closeby.app.ui.theme.ClayIconButton
import com.closeby.app.ui.theme.ClayPrimaryButton
import com.closeby.app.ui.theme.CloseByTheme
import com.closeby.app.ui.theme.CloseByType
import com.closeby.app.util.DateUtils

/**
 * Helper to decode a Base64 JPEG into Compose ImageBitmap safely.
 */
fun decodeRoomPhotoBitmap(base64: String): ImageBitmap? {
    if (base64.isBlank()) return null
    return runCatching {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }.getOrNull()
}

/**
 * Phase 2 Replaceable Wall Polaroids Gallery (all 3 twine slots).
 * Uses the matte-clay 4:3 cropper before uploading.
 */
@Composable
fun PolaroidsGalleryDialog(
    state: CoupleRoomState,
    onDismiss: () -> Unit,
    onUploadPhoto: (PhotoSlot, ByteArray, String) -> Unit,
    onSaveCaption: (PhotoSlot, String) -> Unit,
    onClearPhoto: (PhotoSlot) -> Unit
) {
    val colors = CloseByTheme.colors
    val slots = remember {
        listOf(PhotoSlot.POLAROID_1, PhotoSlot.POLAROID_2, PhotoSlot.POLAROID_3)
    }
    var activeSlot by remember { mutableStateOf(PhotoSlot.POLAROID_1) }
    var pendingSlot by remember { mutableStateOf<PhotoSlot?>(null) }
    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCaption by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && pendingSlot != null) {
            pendingUri = uri
        }
    }

    if (pendingUri != null && pendingSlot != null) {
        val slot = pendingSlot!!
        ClayImageCropDialog(
            imageUri = pendingUri!!,
            title = "Crop ${slot.label}",
            confirmLabel = "Crop & Pin",
            onDismiss = {
                pendingUri = null
                pendingSlot = null
            },
            onConfirmCroppedJpeg = { bytes ->
                onUploadPhoto(slot, bytes, pendingCaption)
                pendingUri = null
                pendingSlot = null
            }
        )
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
                .padding(horizontal = 16.dp, vertical = 22.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Wall Polaroids",
                            color = colors.text,
                            style = CloseByType.title
                        )
                        Text(
                            text = "Pick a slot to edit or replace",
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

                // 3-slot horizontal thumbnail flipper (cuts scroll height ~65%)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    slots.forEachIndexed { idx, slot ->
                        val p = state.roomPhotos[slot.id]
                        val thumb = rememberDecodedBase64Bitmap(p?.imageBase64 ?: "", targetSizePx = 120)
                        val selected = slot == activeSlot
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) colors.coral.copy(alpha = 0.14f) else colors.surfaceAlt)
                                .border(
                                    BorderStroke(
                                        width = if (selected) 2.5.dp else 1.2.dp,
                                        color = if (selected) colors.coral else colors.border
                                    ),
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable { activeSlot = slot }
                                .padding(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(4f / 3f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(colors.surface),
                                contentAlignment = Alignment.Center
                            ) {
                                if (thumb != null) {
                                    Image(
                                        bitmap = thumb,
                                        contentDescription = slot.label,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Text("📷", fontSize = 16.sp)
                                }
                            }
                            Text(
                                text = "Slot ${idx + 1}",
                                color = if (selected) colors.coral else colors.subtext,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }

                val activePhoto = state.roomPhotos[activeSlot.id] ?: RoomPhoto(slotId = activeSlot.id)
                val activeTilt = when (activeSlot) {
                    PhotoSlot.POLAROID_1 -> -1.0f
                    PhotoSlot.POLAROID_2 -> 0.9f
                    else -> -0.6f
                }
                PolaroidSlotCard(
                    slot = activeSlot,
                    photo = activePhoto,
                    tiltDegrees = activeTilt,
                    onPickPhoto = { currentCaption ->
                        pendingSlot = activeSlot
                        pendingCaption = currentCaption
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onSaveCaption = { cap -> onSaveCaption(activeSlot, cap) },
                    onClearPhoto = { onClearPhoto(activeSlot) }
                )
            }
        }
    }
}

/**
 * Phase 2 Shelf Picture Frame dialog (beside the retro camera on the left shelf).
 */
@Composable
fun ShelfFrameDialog(
    state: CoupleRoomState,
    onDismiss: () -> Unit,
    onUploadPhoto: (PhotoSlot, ByteArray, String) -> Unit,
    onSaveCaption: (PhotoSlot, String) -> Unit,
    onClearPhoto: (PhotoSlot) -> Unit
) {
    val colors = CloseByTheme.colors
    val slot = PhotoSlot.SHELF_FRAME
    val photo = state.roomPhotos[slot.id] ?: RoomPhoto(slotId = slot.id)
    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var captionDraft by remember(photo.caption) { mutableStateOf(photo.caption) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) pendingUri = uri
    }

    if (pendingUri != null) {
        ClayImageCropDialog(
            imageUri = pendingUri!!,
            title = "Crop Shelf Frame",
            confirmLabel = "Crop & Frame",
            onDismiss = { pendingUri = null },
            onConfirmCroppedJpeg = { bytes ->
                onUploadPhoto(slot, bytes, captionDraft)
                pendingUri = null
            }
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        ClayCard(stitched = true, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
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
                            text = "Shelf Picture Frame",
                            color = colors.text,
                            style = CloseByType.title
                        )
                        Text(
                            text = if (photo.updatedAtMillis > 0L) {
                                "By ${photo.authorName} • ${DateUtils.formatRelativeTime(photo.updatedAtMillis)}"
                            } else {
                                "Add a favorite photo to the shelf!"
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

                PolaroidSlotCard(
                    slot = slot,
                    photo = photo,
                    tiltDegrees = 0f,
                    externalCaption = captionDraft,
                    onExternalCaptionChange = { captionDraft = it },
                    onPickPhoto = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onSaveCaption = { cap -> onSaveCaption(slot, cap) },
                    onClearPhoto = { onClearPhoto(slot) }
                )
            }
        }
    }
}

@Composable
private fun PolaroidSlotCard(
    slot: PhotoSlot,
    photo: RoomPhoto,
    tiltDegrees: Float,
    externalCaption: String? = null,
    onExternalCaptionChange: ((String) -> Unit)? = null,
    onPickPhoto: (String) -> Unit,
    onSaveCaption: (String) -> Unit,
    onClearPhoto: () -> Unit
) {
    val colors = CloseByTheme.colors
    var localCaption by remember(photo.caption) { mutableStateOf(photo.caption) }
    var confirmClear by remember(slot.id, photo.imageBase64) { mutableStateOf(false) }
    val caption = externalCaption ?: localCaption
    val setCaption: (String) -> Unit = { v ->
        val clipped = v.take(120)
        if (onExternalCaptionChange != null) onExternalCaptionChange(clipped)
        else localCaption = clipped
    }
    val bmp = rememberDecodedBase64Bitmap(photo.imageBase64, targetSizePx = 480)
    val canSaveCaption = caption.trim() != photo.caption.trim() && caption.isNotBlank()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { rotationZ = tiltDegrees }
            .shadow(5.dp, RoundedCornerShape(16.dp), ambientColor = Color(0x303A291D))
            .clip(RoundedCornerShape(16.dp))
            .background(if (colors.isNight) colors.chrome else Color(0xFFFFFDF8))
            .border(BorderStroke(1.5.dp, colors.border), RoundedCornerShape(16.dp))
            .padding(10.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceAlt),
                contentAlignment = Alignment.Center
            ) {
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = slot.label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    ClayIconButton(
                        icon = Icons.Rounded.DeleteOutline,
                        contentDescription = "Clear ${slot.label}",
                        tint = if (colors.isNight) colors.coral else Color(0xFFA44B37),
                        containerColor = colors.chrome,
                        borderColor = colors.chromeBorder,
                        onClick = { confirmClear = !confirmClear },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    )
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("📷", fontSize = 26.sp)
                        Text(
                            text = "${slot.label} — Empty",
                            color = colors.subtext,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            OutlinedTextField(
                value = caption,
                onValueChange = setCaption,
                placeholder = { Text("Caption for ${slot.label}...") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = colors.text,
                    unfocusedTextColor = colors.text,
                    focusedBorderColor = colors.coral,
                    unfocusedBorderColor = colors.border
                ),
                modifier = Modifier.fillMaxWidth()
            )

            if (confirmClear && bmp != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ClayPrimaryButton(
                        text = "Cancel",
                        onClick = { confirmClear = false },
                        containerColor = colors.surfaceAlt,
                        borderColor = colors.border,
                        contentColor = colors.text,
                        modifier = Modifier.weight(1f)
                    )
                    ClayPrimaryButton(
                        text = "Clear photo",
                        onClick = {
                            confirmClear = false
                            onClearPhoto()
                        },
                        containerColor = Color(0xFFA44B37),
                        borderColor = Color(0xFF7D3424),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ClayPrimaryButton(
                    text = "Save",
                    enabled = canSaveCaption,
                    onClick = { onSaveCaption(caption) },
                    containerColor = colors.surfaceAlt,
                    borderColor = colors.border,
                    contentColor = colors.text,
                    modifier = Modifier.weight(1f)
                )
                ClayPrimaryButton(
                    text = if (bmp != null) "Replace" else "Upload",
                    onClick = { onPickPhoto(caption) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
