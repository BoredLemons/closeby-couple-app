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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.closeby.app.data.model.CoupleRoomState
import com.closeby.app.data.model.PartnerRole
import com.closeby.app.ui.theme.ClayAvatarBadge
import com.closeby.app.ui.theme.ClayCard
import com.closeby.app.ui.theme.ClayPrimaryButton
import com.closeby.app.ui.theme.CloseByTheme
import com.closeby.app.util.DateUtils

/**
 * Window 1: Dedicated Latte Art showcase & upload dialog triggered by tapping
 * the ceramic latte art mug on the café side-table.
 */
@Composable
fun LatteArtPhotoDialog(
    state: CoupleRoomState,
    onDismiss: () -> Unit,
    onUploadLatteArt: (Uri, String) -> Unit,
    onSaveCaption: (String) -> Unit
) {
    val colors = CloseByTheme.colors
    val post = state.latteArt
    val isGirl = state.myRole == PartnerRole.GIRL
    var captionDraft by remember(post.caption) { mutableStateOf(post.caption) }

    val decodedBitmap = remember(post.imageBase64) {
        if (post.imageBase64.isBlank()) null
        else runCatching {
            val bytes = Base64.decode(post.imageBase64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUploadLatteArt(uri, captionDraft)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        ClayCard(
            stitched = true,
            modifier = Modifier.fillMaxWidth()
        ) {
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = colors.coral.copy(alpha = 0.16f),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalCafe,
                                    contentDescription = null,
                                    tint = colors.coral,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "Café Latte Art",
                                color = colors.text,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = if (post.updatedAtMillis > 0L) {
                                    "By ${post.authorName.ifBlank { "Partner" }} • ${DateUtils.formatRelativeTime(post.updatedAtMillis)}"
                                } else {
                                    "Tap below to share a fresh pour!"
                                },
                                color = colors.subtext,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = colors.text)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.surfaceAlt),
                    contentAlignment = Alignment.Center
                ) {
                    if (decodedBitmap != null) {
                        Image(
                            bitmap = decodedBitmap,
                            contentDescription = "Uploaded latte art",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text("☕", fontSize = 36.sp)
                            Text(
                                text = "No latte art photo yet",
                                color = colors.text,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = if (isGirl) "Upload your latest café pour!" else "Waiting for her next coffee pour!",
                                color = colors.subtext,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (post.caption.isNotBlank() && !isGirl) {
                    Text(
                        text = "\"${post.caption}\"",
                        color = colors.text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (isGirl) {
                    val canSaveCaption = captionDraft.trim() != post.caption.trim() && captionDraft.isNotBlank()
                    OutlinedTextField(
                        value = captionDraft,
                        onValueChange = { captionDraft = it.take(160) },
                        label = { Text("Caption") },
                        placeholder = { Text("Morning rosetta pour!") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = colors.text,
                            unfocusedTextColor = colors.text,
                            focusedLabelColor = colors.coral,
                            unfocusedLabelColor = colors.subtext,
                            focusedBorderColor = colors.coral,
                            unfocusedBorderColor = colors.border
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ClayPrimaryButton(
                            text = "Save Caption",
                            onClick = { onSaveCaption(captionDraft) },
                            enabled = canSaveCaption,
                            containerColor = colors.surfaceAlt,
                            borderColor = colors.border,
                            contentColor = colors.text,
                            modifier = Modifier.weight(1f)
                        )
                        ClayPrimaryButton(
                            text = if (decodedBitmap != null) "Replace Photo" else "Upload Photo",
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    ClayPrimaryButton(
                        text = "Add Photo from Device",
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        containerColor = colors.surfaceAlt,
                        borderColor = colors.border,
                        contentColor = colors.text,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

/**
 * Window 2: Dedicated 3D matte clay butter-yellow sticky note dialog for
 * leaving feedback comments beside the café latte art cup.
 */
@Composable
fun LatteArtCommentDialog(
    state: CoupleRoomState,
    onDismiss: () -> Unit,
    onSaveComment: (String) -> Unit
) {
    val colors = CloseByTheme.colors
    val post = state.latteArt
    var editing by remember { mutableStateOf(post.commentText.isBlank()) }
    var draft by remember(post.commentText) { mutableStateOf(post.commentText) }

    Dialog(onDismissRequest = onDismiss) {
        Box(contentAlignment = Alignment.TopCenter) {
            ClayCard(
                containerColor = colors.butter,
                borderColor = colors.butterDeep,
                stitched = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (post.commentText.isNotBlank()) {
                                ClayAvatarBadge(role = post.commentAuthorRole, size = 34.dp)
                            }
                            Column {
                                Text(
                                    text = if (post.commentAuthorName.isNotBlank() && post.commentText.isNotBlank()) {
                                        "${post.commentAuthorName}'s Café Note"
                                    } else {
                                        "Café Feedback Note"
                                    },
                                    color = Color(0xFF46372E),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = if (post.commentUpdatedAtMillis > 0L) {
                                        DateUtils.formatRelativeTime(post.commentUpdatedAtMillis)
                                    } else {
                                        "Leave a sweet note about the pour!"
                                    },
                                    color = Color(0xFF7B6345),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = Color(0xFF46372E)
                            )
                        }
                    }

                    if (editing) {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it.take(300) },
                            placeholder = { Text("Ooh that heart looks amazing! ☕") },
                            minLines = 3,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color(0xFFFFF8E6),
                                unfocusedContainerColor = Color(0xFFFFF8E6),
                                focusedTextColor = Color(0xFF46372E),
                                unfocusedTextColor = Color(0xFF46372E),
                                focusedBorderColor = colors.coral,
                                unfocusedBorderColor = colors.butterDeep
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(
                            text = post.commentText,
                            color = Color(0xFF46372E),
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        if (editing) {
                            ClayPrimaryButton(
                                text = "Pin Note",
                                onClick = {
                                    onSaveComment(draft)
                                    onDismiss()
                                }
                            )
                        } else {
                            ClayPrimaryButton(
                                text = "Edit Note",
                                onClick = { editing = true },
                                containerColor = Color(0xFF46372E),
                                borderColor = Color(0xFF332720)
                            )
                        }
                    }
                }
            }

            Surface(
                shape = CircleShape,
                color = colors.coral,
                border = BorderStroke(2.5.dp, Color(0xFFFFFBF5)),
                shadowElevation = 6.dp,
                modifier = Modifier.size(28.dp)
            ) {}
        }
    }
}
