package com.closeby.app.data.chat

import android.app.PendingIntent
import android.net.Uri
import com.closeby.app.data.model.PartnerRole

enum class ChatMessageType {
    TEXT,
    PHOTO,
    SYSTEM
}

enum class ChatDeliveryStatus {
    SENDING,
    SENT,
    DELIVERED,
    READ,
    FAILED
}

data class ChatMessage(
    val id: String,
    val senderUid: String,
    val senderRole: PartnerRole,
    val isMine: Boolean,
    val type: ChatMessageType,
    val text: String = "",
    val replyToId: String = "",
    val replyToAuthor: String = "",
    val replyToPreview: String = "",
    val localPhotoPath: String = "",
    val photoMimeType: String = "",
    val photoByteSize: Long = 0L,
    val status: ChatDeliveryStatus = ChatDeliveryStatus.SENT,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val reactions: Map<String, Int> = emptyMap(),
    val myReactions: Set<String> = emptySet(),
    val isUnread: Boolean = false,
    val decryptFailed: Boolean = false
)

data class ChatReplyTarget(
    val messageId: String,
    val authorLabel: String,
    val preview: String
)

data class PendingDriveRelay(
    val messageId: String,
    val driveFileId: String,
    val uploadedAtMillis: Long
)

data class ChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val unreadCount: Int = 0,
    val safetyCode: String = "",
    val isE2eeReady: Boolean = false,
    val isDevKeyGuarded: Boolean = false,
    val isDemoMode: Boolean = false,
    val isSendingPhoto: Boolean = false,
    val uploadProgressByMsgId: Map<String, Float> = emptyMap(),
    val pendingPhotoUri: Uri? = null,
    val driveConsentIntent: PendingIntent? = null,
    val errorMessage: String? = null
) {
    companion object {
        const val MAX_PHOTO_BYTES = 25L * 1024L * 1024L
        val QUICK_REACTIONS = listOf("❤️", "😂", "👍", "😢")
    }
}
