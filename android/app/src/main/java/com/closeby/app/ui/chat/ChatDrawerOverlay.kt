package com.closeby.app.ui.chat

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.closeby.app.data.chat.ChatDeliveryStatus
import com.closeby.app.data.chat.ChatMessage
import com.closeby.app.data.chat.ChatMessageType
import com.closeby.app.data.chat.ChatReplyTarget
import com.closeby.app.data.chat.ChatUiState
import com.closeby.app.data.model.CoupleRoomState
import com.closeby.app.data.model.PartnerRole
import com.closeby.app.ui.theme.ClayAvatarBadge
import com.closeby.app.ui.theme.ClayCard
import com.closeby.app.ui.theme.ClayIconButton
import com.closeby.app.ui.theme.ClayPrimaryButton
import com.closeby.app.ui.theme.CloseByTheme
import com.closeby.app.ui.theme.CloseByType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val chatBitmapCache = object : LruCache<String, ImageBitmap>(12 * 1024) {
    override fun sizeOf(key: String, value: ImageBitmap): Int {
        return maxOf(1, (value.width * value.height * 4) / 1024)
    }
}

private fun applyExifRotation(bitmap: Bitmap, orientation: Int): Bitmap {
    val degrees = when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> return bitmap
    }
    val matrix = Matrix().apply { postRotate(degrees) }
    val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    if (rotated != bitmap) bitmap.recycle()
    return rotated
}

@Composable
private fun rememberLocalPhotoBitmap(path: String, maxDimPx: Int): ImageBitmap? {
    val shouldCache = maxDimPx <= 900
    val cacheKey = "$path|$maxDimPx"
    return produceState<ImageBitmap?>(
        initialValue = if (shouldCache) chatBitmapCache.get(cacheKey) else null,
        key1 = cacheKey
    ) {
        if (path.isBlank()) {
            value = null
            return@produceState
        }
        if (shouldCache) {
            chatBitmapCache.get(cacheKey)?.let {
                value = it
                return@produceState
            }
        }
        val decoded = withContext(Dispatchers.Default) {
            runCatching {
                val file = File(path)
                if (!file.exists()) return@runCatching null
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                var sampleSize = 1
                while (
                    bounds.outWidth / sampleSize > maxDimPx ||
                    bounds.outHeight / sampleSize > maxDimPx
                ) {
                    sampleSize *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val raw = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return@runCatching null
                val orientation = runCatching {
                    ExifInterface(file.absolutePath).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
                applyExifRotation(raw, orientation).asImageBitmap()
            }.getOrNull()
        }
        if (shouldCache && decoded != null) {
            chatBitmapCache.put(cacheKey, decoded)
        }
        value = decoded
    }.value
}

@Composable
private fun rememberUriPhotoPreview(uri: Uri?, maxDimPx: Int = 900): ImageBitmap? {
    val context = LocalContext.current
    return produceState<ImageBitmap?>(initialValue = null, key1 = uri) {
        if (uri == null) {
            value = null
            return@produceState
        }
        value = withContext(Dispatchers.Default) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                var sampleSize = 1
                while (
                    bounds.outWidth / sampleSize > maxDimPx ||
                    bounds.outHeight / sampleSize > maxDimPx
                ) {
                    sampleSize *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val raw = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                } ?: return@runCatching null
                val orientation = runCatching {
                    context.contentResolver.openInputStream(uri)?.use {
                        ExifInterface(it).getAttributeInt(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL
                        )
                    } ?: ExifInterface.ORIENTATION_NORMAL
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
                applyExifRotation(raw, orientation).asImageBitmap()
            }.getOrNull()
        }
    }.value
}

/**
 * Tap-only right-edge matte clay pull-tab visible across all 3 tabs.
 * Intentionally has zero drag/swipe handlers so Android's right-edge Back gesture is never intercepted.
 */
@Composable
fun ChatPullTab(
    unreadCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CloseByTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "pullTabScale"
    )
    val lipHeight by animateDpAsState(
        targetValue = if (isPressed) 1.dp else 3.dp,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "pullTabLip"
    )
    val tabShape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp)
    val desc = if (unreadCount > 0) "Open private chat, $unreadCount unread" else "Open private chat"

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (isPressed) 2.dp else 6.dp,
                shape = tabShape,
                ambientColor = Color(0x283A291D),
                spotColor = Color(0x283A291D)
            )
            .clip(tabShape)
            .background(colors.lip)
            .padding(bottom = lipHeight)
            .semantics { contentDescription = desc }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .width(44.dp)
                .defaultMinSize(minHeight = 68.dp)
                .clip(tabShape)
                .background(colors.chrome)
                .border(BorderStroke(1.5.dp, colors.chromeBorder), tabShape)
                .padding(horizontal = 6.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChatBubbleOutline,
                    contentDescription = null,
                    tint = colors.text,
                    modifier = Modifier.size(20.dp)
                )
                if (unreadCount > 0) {
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 20.dp, minHeight = 20.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(colors.coral)
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                            color = Color(0xFFFFFBF5),
                            style = CloseByType.captionBold.copy(fontFeatureSettings = "tnum"),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ChatDrawerOverlay(
    visible: Boolean,
    roomState: CoupleRoomState,
    chatState: ChatUiState,
    onDismiss: () -> Unit,
    onSendText: (String, ChatReplyTarget?) -> Unit,
    onSelectPendingPhoto: (Uri?) -> Unit,
    onSendPhoto: (Uri, String, ChatReplyTarget?) -> Unit,
    onDriveAuthResult: (android.content.Intent?) -> Unit,
    onClearDriveConsentIntent: () -> Unit,
    onClearError: () -> Unit,
    onToggleReaction: (String, String) -> Unit,
    onDeleteForMe: (String) -> Unit,
    onRetryMessage: (String) -> Unit,
    onSavePhotoToGallery: (ChatMessage) -> Unit,
    onTakeOverChatDevice: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally(initialOffsetX = { it }),
        exit = slideOutHorizontally(targetOffsetX = { it }),
        modifier = Modifier.fillMaxSize()
    ) {
        ChatDrawerContent(
            roomState = roomState,
            chatState = chatState,
            onDismiss = onDismiss,
            onSendText = onSendText,
            onSelectPendingPhoto = onSelectPendingPhoto,
            onSendPhoto = onSendPhoto,
            onDriveAuthResult = onDriveAuthResult,
            onClearDriveConsentIntent = onClearDriveConsentIntent,
            onClearError = onClearError,
            onToggleReaction = onToggleReaction,
            onDeleteForMe = onDeleteForMe,
            onRetryMessage = onRetryMessage,
            onSavePhotoToGallery = onSavePhotoToGallery,
            onTakeOverChatDevice = onTakeOverChatDevice
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChatDrawerContent(
    roomState: CoupleRoomState,
    chatState: ChatUiState,
    onDismiss: () -> Unit,
    onSendText: (String, ChatReplyTarget?) -> Unit,
    onSelectPendingPhoto: (Uri?) -> Unit,
    onSendPhoto: (Uri, String, ChatReplyTarget?) -> Unit,
    onDriveAuthResult: (android.content.Intent?) -> Unit,
    onClearDriveConsentIntent: () -> Unit,
    onClearError: () -> Unit,
    onToggleReaction: (String, String) -> Unit,
    onDeleteForMe: (String) -> Unit,
    onRetryMessage: (String) -> Unit,
    onSavePhotoToGallery: (ChatMessage) -> Unit,
    onTakeOverChatDevice: () -> Unit
) {
    val colors = CloseByTheme.colors
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val listState = rememberLazyListState()

    var draft by remember { mutableStateOf("") }
    var selectedMessageId by remember { mutableStateOf<String?>(null) }
    var replyTarget by remember { mutableStateOf<ChatReplyTarget?>(null) }
    var showSafetyDialog by remember { mutableStateOf(false) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var lightboxMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val selectedMessage = chatState.messages.firstOrNull { it.id == selectedMessageId }
    val partnerName = roomState.partner.name.ifBlank { "Partner" }

    BackHandler(onBack = {
        when {
            lightboxMessage != null -> lightboxMessage = null
            showSafetyDialog -> showSafetyDialog = false
            showAttachSheet -> showAttachSheet = false
            chatState.pendingPhotoUri != null -> onSelectPendingPhoto(null)
            selectedMessageId != null -> selectedMessageId = null
            else -> onDismiss()
        }
    })

    // Scroll to newest message when count grows
    LaunchedEffect(chatState.messages.size) {
        if (chatState.messages.isNotEmpty()) {
            listState.animateScrollToItem(chatState.messages.lastIndex)
        }
    }

    // One-time Google Drive `drive.file` consent launcher
    val driveConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            onDriveAuthResult(result.data)
        } else {
            onClearDriveConsentIntent()
        }
    }
    LaunchedEffect(chatState.driveConsentIntent) {
        val pendingIntent = chatState.driveConsentIntent ?: return@LaunchedEffect
        val req = IntentSenderRequest.Builder(pendingIntent.intentSender).build()
        driveConsentLauncher.launch(req)
    }

    // Gallery picker (uncompressed original URI)
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            showAttachSheet = false
            onSelectPendingPhoto(uri)
        }
    }

    // Camera capture via FileProvider
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { ok ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (ok && uri != null) {
            showAttachSheet = false
            onSelectPendingPhoto(uri)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        // Pinned Header (statusBarsPadding inside surface background for seamless top bar)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                ClayAvatarBadge(role = roomState.partner.role, size = 40.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = partnerName,
                        color = colors.text,
                        style = CloseByType.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(colors.chrome)
                            .border(
                                BorderStroke(1.2.dp, colors.chromeBorder),
                                RoundedCornerShape(999.dp)
                            )
                            .clickable(role = Role.Button) { showSafetyDialog = true }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = colors.text,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (chatState.isE2eeReady) "E2EE • Verify" else "Waiting for key",
                            color = colors.text,
                            style = CloseByType.captionBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            ClayIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = "Close chat",
                onClick = onDismiss
            )
        }
        HorizontalDivider(color = colors.border, thickness = 1.dp)

        // Debug-only device guard banner (protects prod phone's E2EE keys when sharing a Google account)
        if (chatState.isDevKeyGuarded) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.butter)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = Color(0xFF4A3928),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Dev build paused live chat so your main phone's E2EE keys stay safe.",
                    color = Color(0xFF4A3928),
                    style = CloseByType.captionBold,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    onClick = onTakeOverChatDevice,
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFF46372E),
                    border = BorderStroke(1.dp, Color(0xFF332720)),
                    modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "Use here",
                            color = Color(0xFFFFFBF5),
                            style = CloseByType.captionBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            HorizontalDivider(color = colors.butterDeep, thickness = 1.dp)
        }

        // Inline Error Banner (if any)
        if (!chatState.errorMessage.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (colors.isNight) Color(0xFF5A3730) else Color(0xFFF9D8CE))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = chatState.errorMessage,
                    color = colors.text,
                    style = CloseByType.captionBold,
                    modifier = Modifier.weight(1f)
                )
                ClayIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Dismiss error",
                    onClick = onClearError
                )
            }
        }

        // Message Thread
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (chatState.messages.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp, horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(text = "🔒", fontSize = 32.sp)
                        Text(
                            text = "Private space for just you two",
                            color = colors.text,
                            style = CloseByType.bodyBold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Messages are end-to-end encrypted and stored only on your devices.",
                            color = colors.subtext,
                            style = CloseByType.caption,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            val latestOutgoingId = chatState.messages.lastOrNull {
                it.isMine && it.type != ChatMessageType.SYSTEM
            }?.id

            items(chatState.messages, key = { it.id }) { msg ->
                if (msg.type == ChatMessageType.SYSTEM) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(colors.chrome)
                                .border(
                                    BorderStroke(1.2.dp, colors.chromeBorder),
                                    RoundedCornerShape(999.dp)
                                )
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = colors.subtext,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = msg.text,
                                color = colors.subtext,
                                style = CloseByType.captionBold
                            )
                        }
                    }
                } else {
                    ChatMessageBubbleRow(
                        message = msg,
                        partnerRole = roomState.partner.role,
                        showStatusPill = msg.isMine && (msg.id == latestOutgoingId || selectedMessageId == msg.id || msg.status == ChatDeliveryStatus.FAILED || msg.status == ChatDeliveryStatus.SENDING),
                        uploadProgress = chatState.uploadProgressByMsgId[msg.id],
                        isSelected = selectedMessageId == msg.id,
                        onSelectMessage = {
                            selectedMessageId = if (selectedMessageId == msg.id) null else msg.id
                        },
                        onOpenPhoto = {
                            if (selectedMessageId == msg.id) {
                                selectedMessageId = null
                            } else {
                                lightboxMessage = msg
                            }
                        },
                        onRetry = { onRetryMessage(msg.id) },
                        onToggleReaction = { emoji -> onToggleReaction(msg.id, emoji) }
                    )
                }
            }
        }

        // Contextual Action Bar (Quick Reactions + Reply + Copy + Delete for me ONLY — NO Unsend!)
        if (selectedMessage != null && selectedMessage.type != ChatMessageType.SYSTEM) {
            HorizontalDivider(color = colors.chromeBorder, thickness = 1.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.chrome)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ChatUiState.QUICK_REACTIONS.forEach { emoji ->
                            val isActive = emoji in selectedMessage.myReactions
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(if (isActive) colors.butter else colors.surface)
                                    .border(
                                        BorderStroke(1.2.dp, if (isActive) colors.butterDeep else colors.border),
                                        CircleShape
                                    )
                                    .semantics {
                                        selected = isActive
                                        contentDescription = "React with $emoji"
                                    }
                                    .clickable {
                                        onToggleReaction(selectedMessage.id, emoji)
                                        selectedMessageId = null
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(text = emoji, fontSize = 18.sp)
                            }
                        }
                    }
                    Surface(
                        onClick = { selectedMessageId = null },
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Transparent,
                        modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Done",
                                color = colors.subtext,
                                style = CloseByType.captionBold
                            )
                        }
                    }
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ActionChip(
                        icon = Icons.AutoMirrored.Rounded.Reply,
                        label = "Reply",
                        onClick = {
                            replyTarget = ChatReplyTarget(
                                messageId = selectedMessage.id,
                                authorLabel = if (selectedMessage.isMine) "You" else partnerName,
                                preview = if (selectedMessage.type == ChatMessageType.PHOTO) {
                                    "📷 ${selectedMessage.text.ifBlank { "Photo" }}"
                                } else selectedMessage.text
                            )
                            selectedMessageId = null
                        }
                    )
                    if (selectedMessage.text.isNotBlank()) {
                        ActionChip(
                            icon = Icons.Rounded.ContentCopy,
                            label = "Copy",
                            onClick = {
                                clipboardManager.setText(AnnotatedString(selectedMessage.text))
                                selectedMessageId = null
                            }
                        )
                    }
                    ActionChip(
                        icon = Icons.Rounded.DeleteOutline,
                        label = "Delete for me",
                        onClick = {
                            onDeleteForMe(selectedMessage.id)
                            selectedMessageId = null
                        }
                    )
                }
            }
        }

        // Pinned Bottom Composer (union avoids double-padding on pre-R / OEM devices)
        HorizontalDivider(color = colors.border, thickness = 1.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (replyTarget != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surfaceAlt)
                        .padding(start = 0.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(44.dp)
                            .background(colors.coral)
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Replying to ${replyTarget!!.authorLabel}",
                            color = colors.coral,
                            style = CloseByType.captionBold,
                            maxLines = 1
                        )
                        Text(
                            text = replyTarget!!.preview,
                            color = colors.subtext,
                            style = CloseByType.caption,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    ClayIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Cancel reply",
                        onClick = { replyTarget = null }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ClayIconButton(
                    icon = Icons.Rounded.Image,
                    contentDescription = "Attach original photo",
                    onClick = { showAttachSheet = true }
                )
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = {
                        Text(
                            text = "Message $partnerName...",
                            color = colors.subtext,
                            style = CloseByType.body
                        )
                    },
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.surfaceAlt,
                        unfocusedContainerColor = colors.surfaceAlt,
                        focusedBorderColor = colors.coral,
                        unfocusedBorderColor = colors.border,
                        focusedTextColor = colors.text,
                        unfocusedTextColor = colors.text,
                        cursorColor = colors.coral
                    ),
                    textStyle = CloseByType.body,
                    modifier = Modifier.weight(1f)
                )
                val canSend = draft.trim().isNotEmpty()
                Surface(
                    onClick = {
                        if (canSend) {
                            onSendText(draft, replyTarget)
                            draft = ""
                            replyTarget = null
                        }
                    },
                    enabled = canSend,
                    shape = RoundedCornerShape(16.dp),
                    color = if (canSend) colors.coral else colors.surfaceAlt,
                    border = BorderStroke(1.5.dp, if (canSend) colors.coralDeep else colors.border),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send message",
                            tint = if (canSend) Color(0xFFFFFBF5) else colors.subtext,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }

    // Attach Photo Source Dialog
    if (showAttachSheet) {
        Dialog(onDismissRequest = { showAttachSheet = false }) {
            ClayCard(
                containerColor = colors.surface,
                borderColor = colors.border,
                showLip = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Send Original Photo",
                            color = colors.text,
                            style = CloseByType.title
                        )
                        ClayIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Close",
                            onClick = { showAttachSheet = false }
                        )
                    }
                    Text(
                        text = "Uncompressed up to 25 MB. Encrypted locally, relayed via Google Drive, and permanently deleted once delivered.",
                        color = colors.subtext,
                        style = CloseByType.caption
                    )
                    ClayPrimaryButton(
                        text = "Choose from Gallery",
                        leadingIcon = Icons.Rounded.PhotoLibrary,
                        onClick = {
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    ClayPrimaryButton(
                        text = "Take a Photo",
                        leadingIcon = Icons.Rounded.CameraAlt,
                        containerColor = colors.surfaceAlt,
                        borderColor = colors.border,
                        contentColor = colors.text,
                        onClick = {
                            val dir = File(context.cacheDir, "camera_capture").apply { mkdirs() }
                            val file = File(dir, "chat_${System.currentTimeMillis()}.jpg")
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                file
                            )
                            pendingCameraUri = uri
                            cameraLauncher.launch(uri)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    // Photo Send Preview Confirmation Dialog
    val pendingUri = chatState.pendingPhotoUri
    if (pendingUri != null) {
        PhotoSendPreviewDialog(
            uri = pendingUri,
            isSending = chatState.isSendingPhoto,
            partnerName = partnerName,
            onDismiss = { if (!chatState.isSendingPhoto) onSelectPendingPhoto(null) },
            onConfirmSend = { caption ->
                onSendPhoto(pendingUri, caption, replyTarget)
                replyTarget = null
            }
        )
    }

    // Full-Screen Device-Only Photo Lightbox
    val activeLightbox = lightboxMessage
    if (activeLightbox != null) {
        ChatPhotoLightboxDialog(
            message = activeLightbox,
            partnerName = partnerName,
            onDismiss = { lightboxMessage = null },
            onSaveToGallery = { onSavePhotoToGallery(activeLightbox) }
        )
    }

    // E2EE Safety Code Verification Dialog
    if (showSafetyDialog) {
        Dialog(onDismissRequest = { showSafetyDialog = false }) {
            ClayCard(
                containerColor = colors.surface,
                borderColor = colors.border,
                showLip = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "🔒 Encryption Details",
                            color = colors.text,
                            style = CloseByType.title
                        )
                        ClayIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Close",
                            onClick = { showSafetyDialog = false }
                        )
                    }
                    Text(
                        text = "Keys are created automatically inside Android Keystore (ECDH P-256 + AES-256-GCM). Only public keys touch Firestore. Compare this code with $partnerName's phone to verify:",
                        color = colors.subtext,
                        style = CloseByType.caption
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.surfaceAlt)
                            .border(BorderStroke(1.2.dp, colors.border), RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = chatState.safetyCode.ifBlank { "Waiting for $partnerName's key..." },
                            color = colors.text,
                            style = CloseByType.bodyBold.copy(
                                fontFamily = FontFamily.Monospace,
                                fontFeatureSettings = "tnum"
                            ),
                            textAlign = TextAlign.Center
                        )
                    }
                    Text(
                        text = "• Chat DB & photos are excluded from Android Cloud Backup.\n• Delivered messages & Drive blobs are auto-deleted.\n• Notifications never show message previews.",
                        color = colors.subtext,
                        style = CloseByType.caption
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubbleRow(
    message: ChatMessage,
    partnerRole: PartnerRole,
    showStatusPill: Boolean,
    uploadProgress: Float?,
    isSelected: Boolean,
    onSelectMessage: () -> Unit,
    onOpenPhoto: () -> Unit,
    onRetry: () -> Unit,
    onToggleReaction: (String) -> Unit
) {
    val colors = CloseByTheme.colors
    val isMine = message.isMine
    val bubbleShape = RoundedCornerShape(20.dp)
    val myBg = if (colors.isNight) Color(0xFF5A3730) else Color(0xFFF9D8CE)
    val myBorder = if (colors.isNight) Color(0xFF8A5448) else Color(0xFFE0A494)
    val myLip = if (colors.isNight) Color(0xFF3E231D) else Color(0xFFD99A89)

    val bubbleBg = if (isMine) myBg else colors.surface
    val bubbleBorder = when {
        isSelected -> colors.coral
        isMine -> myBorder
        else -> colors.border
    }
    val bubbleLip = if (isMine) myLip else colors.lip

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 290.dp)
                .clip(bubbleShape)
                .background(bubbleLip)
                .padding(bottom = 2.dp)
                .clickable(onClick = onSelectMessage)
        ) {
            Column(
                modifier = Modifier
                    .clip(bubbleShape)
                    .background(bubbleBg)
                    .border(BorderStroke(if (isSelected) 2.dp else 1.5.dp, bubbleBorder), bubbleShape)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (message.replyToPreview.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surfaceAlt)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.5.dp)
                                .height(36.dp)
                                .background(colors.coral)
                        )
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = message.replyToAuthor.ifBlank { "Reply" },
                                color = if (isMine && !colors.isNight) colors.coralDeep else colors.coral,
                                style = CloseByType.captionBold,
                                maxLines = 1
                            )
                            Text(
                                text = message.replyToPreview,
                                color = colors.subtext,
                                style = CloseByType.caption,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (message.type == ChatMessageType.PHOTO && message.localPhotoPath.isNotBlank()) {
                    val thumb = rememberLocalPhotoBitmap(message.localPhotoPath, maxDimPx = 640)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 140.dp, max = 240.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surfaceAlt)
                            .border(BorderStroke(1.dp, colors.border), RoundedCornerShape(14.dp))
                            .clickable(
                                enabled = !isMine || message.status != ChatDeliveryStatus.SENDING
                            ) {
                                if (isMine && message.status == ChatDeliveryStatus.FAILED) {
                                    onRetry()
                                } else {
                                    onOpenPhoto()
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (thumb != null) {
                            Image(
                                bitmap = thumb,
                                contentDescription = "Encrypted photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            CircularProgressIndicator(
                                color = colors.coral,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        // HD badge (top-left)
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(colors.chrome)
                                .border(
                                    BorderStroke(1.dp, colors.chromeBorder),
                                    RoundedCornerShape(999.dp)
                                )
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            val sizeMb = if (message.photoByteSize > 0L) {
                                String.format(Locale.US, " • %.1f MB", message.photoByteSize / 1_048_576.0)
                            } else ""
                            Text(
                                text = "HD$sizeMb",
                                color = colors.text,
                                style = CloseByType.captionBold.copy(fontFeatureSettings = "tnum")
                            )
                        }

                        // Live Upload Progress Overlay
                        if (isMine && message.status == ChatDeliveryStatus.SENDING) {
                            val progress = (uploadProgress ?: 0f).coerceIn(0f, 1f)
                            val label = if (progress < 0.05f) {
                                "Encrypting..."
                            } else {
                                "Uploading ${(progress * 100).toInt()}%"
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0x8A261F1B)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    modifier = Modifier
                                        .widthIn(min = 148.dp, max = 190.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(colors.chrome)
                                        .border(
                                            BorderStroke(1.2.dp, colors.chromeBorder),
                                            RoundedCornerShape(16.dp)
                                        )
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (progress < 0.05f) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            CircularProgressIndicator(
                                                color = if (colors.isNight) colors.coral else colors.coralDeep,
                                                strokeWidth = 2.2.dp,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = label,
                                                color = colors.text,
                                                style = CloseByType.captionBold.copy(fontFeatureSettings = "tnum"),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = label,
                                            color = colors.text,
                                            style = CloseByType.captionBold.copy(fontFeatureSettings = "tnum"),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        LinearProgressIndicator(
                                            progress = { progress },
                                            color = if (colors.isNight) colors.coral else colors.coralDeep,
                                            trackColor = colors.surfaceAlt,
                                            gapSize = 0.dp,
                                            drawStopIndicator = {},
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                        )
                                    }
                                }
                            }
                        }

                        // Failed Upload Overlay with 1-Tap Retry
                        if (isMine && message.status == ChatDeliveryStatus.FAILED) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0x99261F1B)),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 44.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Color(0xFFA44B37))
                                        .border(
                                            BorderStroke(1.5.dp, Color(0xFF7D3424)),
                                            RoundedCornerShape(999.dp)
                                        )
                                        .clickable(role = Role.Button, onClick = onRetry)
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        tint = Color(0xFFFFFBF5),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Upload failed • Retry",
                                        color = Color(0xFFFFFBF5),
                                        style = CloseByType.captionBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                if (message.text.isNotBlank()) {
                    Text(
                        text = message.text,
                        color = if (message.decryptFailed) colors.subtext else colors.text,
                        style = CloseByType.body
                    )
                }

                val metaInk = if (isMine && !colors.isNight) Color(0xFF6B584E) else colors.subtext
                val deliveredInk = if (colors.isNight) Color(0xFFA8C9B7) else Color(0xFF3E5B4C)
                val readInk = if (colors.isNight) Color(0xFFF2A08D) else Color(0xFF9E4532)
                val failedInk = if (colors.isNight) Color(0xFFFFB4A2) else Color(0xFF9E3B28)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.align(if (isMine) Alignment.End else Alignment.Start)
                ) {
                    Text(
                        text = formatChatTime(message.createdAtMillis),
                        color = metaInk,
                        style = CloseByType.caption.copy(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        softWrap = false
                    )
                    if (isMine) {
                        if (showStatusPill) {
                            InlineMessageStatusBadge(
                                status = message.status,
                                partnerRole = partnerRole,
                                onRetry = if (message.status == ChatDeliveryStatus.FAILED) onRetry else null
                            )
                        } else {
                            val (statusIcon, statusTint, statusDesc) = when (message.status) {
                                ChatDeliveryStatus.SENDING -> Triple(Icons.Rounded.Schedule, metaInk, "Sending")
                                ChatDeliveryStatus.SENT -> Triple(Icons.Rounded.Done, metaInk, "Sent")
                                ChatDeliveryStatus.DELIVERED -> Triple(Icons.Rounded.DoneAll, deliveredInk, "Delivered")
                                ChatDeliveryStatus.READ -> Triple(Icons.Rounded.DoneAll, readInk, "Seen")
                                ChatDeliveryStatus.FAILED -> Triple(Icons.Rounded.ErrorOutline, failedInk, "Not sent")
                            }
                            Icon(
                                imageVector = statusIcon,
                                contentDescription = statusDesc,
                                tint = statusTint,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }

        // Tight Slack-style reaction chips tucked below bubble edge (4dp gap)
        val activeReactions = message.reactions.entries.filter { it.value > 0 }
        if (activeReactions.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .offset(y = (-4).dp)
                    .padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                activeReactions.forEach { (emoji, count) ->
                    val mine = emoji in message.myReactions
                    val chipInteraction = remember { MutableInteractionSource() }
                    val chipPressed by chipInteraction.collectIsPressedAsState()
                    val chipScale by animateFloatAsState(
                        targetValue = if (chipPressed) 0.92f else 1f,
                        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
                        label = "chatReactionScale"
                    )
                    Box(
                        modifier = Modifier
                            .graphicsLayer {
                                scaleX = chipScale
                                scaleY = chipScale
                            }
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (mine) colors.butterDeep else colors.lip)
                            .padding(bottom = 2.dp)
                            .clickable(
                                interactionSource = chipInteraction,
                                indication = null,
                                role = Role.Button
                            ) { onToggleReaction(emoji) }
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (mine) colors.butter else colors.chrome)
                                .border(
                                    BorderStroke(1.2.dp, if (mine) colors.butterDeep else colors.chromeBorder),
                                    RoundedCornerShape(999.dp)
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (count > 1) "$emoji $count" else emoji,
                                color = if (mine) Color(0xFF4A3928) else colors.text,
                                style = CloseByType.captionBold.copy(fontFeatureSettings = "tnum"),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InlineMessageStatusBadge(
    status: ChatDeliveryStatus,
    partnerRole: PartnerRole,
    onRetry: (() -> Unit)? = null
) {
    val colors = CloseByTheme.colors
    val (bg, border, ink, icon, label) = when (status) {
        ChatDeliveryStatus.SENDING -> StatusStyle(
            bg = colors.surfaceAlt,
            border = colors.border,
            ink = if (colors.isNight) colors.subtext else Color(0xFF6B584E),
            icon = Icons.Rounded.Schedule,
            label = "Sending..."
        )
        ChatDeliveryStatus.SENT -> StatusStyle(
            bg = colors.chrome,
            border = colors.chromeBorder,
            ink = colors.text,
            icon = Icons.Rounded.Done,
            label = "Sent"
        )
        ChatDeliveryStatus.DELIVERED -> StatusStyle(
            bg = if (colors.isNight) Color(0xFF31423A) else Color(0xFFE3ECE6),
            border = colors.sage,
            ink = if (colors.isNight) Color(0xFFDCECE2) else Color(0xFF23362C),
            icon = Icons.Rounded.DoneAll,
            label = "Delivered"
        )
        ChatDeliveryStatus.READ -> StatusStyle(
            bg = colors.surface,
            border = colors.coral,
            ink = if (colors.isNight) Color(0xFFFFD8CC) else Color(0xFF8A3724),
            icon = Icons.Rounded.DoneAll,
            label = "Seen"
        )
        ChatDeliveryStatus.FAILED -> StatusStyle(
            bg = if (colors.isNight) Color(0xFF5C2B22) else Color(0xFFFBE0D9),
            border = if (colors.isNight) Color(0xFFE0856F) else Color(0xFFA44B37),
            ink = if (colors.isNight) Color(0xFFFFD3C7) else Color(0xFF8C2D1B),
            icon = Icons.Rounded.ErrorOutline,
            label = if (onRetry != null) "Not sent • Retry" else "Not sent"
        )
    }

    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(bg)
            .border(BorderStroke(1.dp, border), shape)
            .then(
                if (onRetry != null) {
                    Modifier.clickable(role = Role.Button, onClick = onRetry)
                } else Modifier
            )
            .padding(
                start = if (status == ChatDeliveryStatus.READ) 3.dp else 6.dp,
                end = 7.dp,
                top = if (onRetry != null) 5.dp else 2.dp,
                bottom = if (onRetry != null) 5.dp else 2.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (status == ChatDeliveryStatus.READ) {
            ClayAvatarBadge(
                role = partnerRole,
                size = 16.dp,
                borderWidth = 1.dp,
                imagePadding = 0.dp,
                shadowElevation = 0.dp,
                contentDescription = null
            )
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = ink,
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = label,
            color = ink,
            style = CloseByType.captionBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private data class StatusStyle(
    val bg: Color,
    val border: Color,
    val ink: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val label: String
)

@Composable
private fun ActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val colors = CloseByTheme.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = colors.surface,
        border = BorderStroke(1.2.dp, colors.border),
        modifier = Modifier.defaultMinSize(minHeight = 44.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.text,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                color = colors.text,
                style = CloseByType.captionBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PhotoSendPreviewDialog(
    uri: Uri,
    isSending: Boolean,
    partnerName: String,
    onDismiss: () -> Unit,
    onConfirmSend: (String) -> Unit
) {
    val colors = CloseByTheme.colors
    val context = LocalContext.current
    val previewBitmap = rememberUriPhotoPreview(uri)
    val byteSize by produceState(initialValue = 0L, key1 = uri) {
        value = withContext(Dispatchers.IO) { queryUriFileSize(context, uri) }
    }
    var caption by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        ClayCard(
            containerColor = colors.surface,
            borderColor = colors.border,
            showLip = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Send Original Photo",
                        color = colors.text,
                        style = CloseByType.title
                    )
                    ClayIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Cancel",
                        onClick = onDismiss
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surfaceAlt)
                        .border(BorderStroke(1.2.dp, colors.border), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (previewBitmap != null) {
                        Image(
                            bitmap = previewBitmap,
                            contentDescription = "Selected photo preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        CircularProgressIndicator(color = colors.coral)
                    }
                }
                val sizeLabel = if (byteSize > 0L) {
                    String.format(Locale.US, "%.1f MB", byteSize / 1_048_576.0)
                } else "Original"
                Text(
                    text = "🔒 $sizeLabel • Encrypted locally, relayed via Drive, and permanently deleted from Drive once $partnerName receives it.",
                    color = colors.subtext,
                    style = CloseByType.caption
                )
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    placeholder = {
                        Text(
                            text = "Add a caption (optional)",
                            color = colors.subtext,
                            style = CloseByType.body
                        )
                    },
                    textStyle = CloseByType.body,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.surfaceAlt,
                        unfocusedContainerColor = colors.surfaceAlt,
                        focusedBorderColor = colors.coral,
                        unfocusedBorderColor = colors.border,
                        focusedTextColor = colors.text,
                        unfocusedTextColor = colors.text
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                ClayPrimaryButton(
                    text = if (isSending) "Encrypting & Uploading..." else "Encrypt & Send Original",
                    enabled = !isSending,
                    onClick = { onConfirmSend(caption) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun ChatPhotoLightboxDialog(
    message: ChatMessage,
    partnerName: String,
    onDismiss: () -> Unit,
    onSaveToGallery: () -> Unit
) {
    val colors = CloseByTheme.colors
    val fullBmp = rememberLocalPhotoBitmap(message.localPhotoPath, maxDimPx = 1600)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ClayCard(
            containerColor = colors.surface,
            borderColor = colors.border,
            showLip = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (message.isMine) "Your Photo" else "Photo from $partnerName",
                            color = colors.text,
                            style = CloseByType.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Stored only on your device • Deleted from Drive",
                            color = colors.subtext,
                            style = CloseByType.caption
                        )
                    }
                    ClayIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close lightbox",
                        onClick = onDismiss
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp, max = 420.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.surfaceAlt)
                        .border(BorderStroke(1.5.dp, colors.border), RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (fullBmp != null) {
                        Image(
                            bitmap = fullBmp,
                            contentDescription = "Full photo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        CircularProgressIndicator(color = colors.coral)
                    }
                }
                if (message.text.isNotBlank()) {
                    Text(
                        text = message.text,
                        color = colors.text,
                        style = CloseByType.bodyBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                ClayPrimaryButton(
                    text = "Save to Gallery",
                    onClick = onSaveToGallery,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

private fun formatChatTime(millis: Long): String {
    val formatter = SimpleDateFormat("h:mm a", Locale.getDefault())
    return formatter.format(Date(millis))
}

private fun queryUriFileSize(context: Context, uri: Uri): Long {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        } ?: 0L
    }.getOrDefault(0L)
}
