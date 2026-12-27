package com.closeby.app.data.chat

import android.content.Context
import android.net.Uri
import com.closeby.app.data.model.CoupleRoomState
import com.closeby.app.data.model.PartnerRole
import com.closeby.app.notifications.CloseByNotifications
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.Base64
import java.util.UUID

/**
 * Coordinates local SQLite history, Keystore-backed ECDH + AES-256-GCM E2EE,
 * ephemeral Firestore `chatRelay`/`chatSignals` docs, Google Drive `drive.file`
 * uncompressed photo relay, and Demo Mode POV-aware offline chat.
 */
class ChatRepository(private val context: Context) {
    private val appContext = context.applicationContext
    private val dbHelper = ChatDatabaseHelper(appContext)
    private val crypto = ChatCryptoManager(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(ChatUiState())
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    private var activeCoupleId: String = ""
    private var activeMyUid: String = ""
    private var activeMyRole: PartnerRole = PartnerRole.BOY
    private var activePartnerName: String = "Partner"
    private var activeIsDemo: Boolean = false
    private var partnerPublicKeyB64: String = ""
    private var partnerKeyId: String = ""
    private var lastPublishedKeyId: String = ""
    private var isDrawerOpen: Boolean = false
    private var pendingRetryMessageId: String? = null

    private var relayListener: ListenerRegistration? = null
    private var signalListener: ListenerRegistration? = null
    private var partnerKeyListener: ListenerRegistration? = null

    private val firestore: FirebaseFirestore?
        get() = runCatching {
            if (FirebaseApp.getApps(appContext).isNotEmpty()) FirebaseFirestore.getInstance() else null
        }.getOrNull()

    fun setDrawerOpen(open: Boolean) {
        isDrawerOpen = open
        if (open) {
            scope.launch { markThreadRead() }
        }
    }

    fun bindSession(roomState: CoupleRoomState) {
        val isDemo = roomState.isDemoMode
        val threadKey = if (isDemo) DEMO_THREAD_KEY else roomState.coupleId
        if (threadKey.isBlank()) return

        val sessionChanged = activeIsDemo != isDemo ||
            activeCoupleId != roomState.coupleId ||
            activeMyUid != roomState.me.uid ||
            activeMyRole != roomState.myRole

        activeIsDemo = isDemo
        activeCoupleId = roomState.coupleId
        activeMyUid = roomState.me.uid
        activeMyRole = roomState.myRole
        activePartnerName = roomState.partner.name.ifBlank { "Partner" }

        if (isDemo) {
            stopListeners()
            scope.launch {
                seedDemoMessagesIfNeeded()
                refreshLocalState(DEMO_THREAD_KEY, isDemo = true, isE2eeReady = true, safetyCode = DEMO_SAFETY_CODE)
            }
            return
        }

        if (!sessionChanged && relayListener != null) {
            return
        }

        scope.launch {
            publishMyPublicKeyIfNeeded()
            cleanupExpiredDriveRelays()
            refreshLocalState(
                threadKey = activeCoupleId,
                isDemo = false,
                isE2eeReady = partnerPublicKeyB64.isNotBlank(),
                safetyCode = currentSafetyCode()
            )
        }
        startListeners(roomState.coupleId)
    }

    fun stopListeners() {
        relayListener?.remove()
        relayListener = null
        signalListener?.remove()
        signalListener = null
        partnerKeyListener?.remove()
        partnerKeyListener = null
    }

    fun clearError() {
        _state.value = _state.value.copy(errorMessage = null)
    }

    fun setPendingPhotoUri(uri: Uri?) {
        _state.value = _state.value.copy(pendingPhotoUri = uri, errorMessage = null)
    }

    fun clearDriveConsentIntent() {
        _state.value = _state.value.copy(driveConsentIntent = null)
    }

    fun consumePendingRetryMessageId(): String? {
        val id = pendingRetryMessageId
        pendingRetryMessageId = null
        return id
    }

    private fun setUploadProgress(msgId: String, progress: Float?) {
        val current = _state.value.uploadProgressByMsgId.toMutableMap()
        if (progress == null) {
            current.remove(msgId)
        } else {
            current[msgId] = progress.coerceIn(0f, 1f)
        }
        _state.value = _state.value.copy(uploadProgressByMsgId = current)
    }

    private fun startListeners(coupleId: String) {
        stopListeners()
        val fs = firestore ?: return

        partnerKeyListener = fs.collection("couples").document(coupleId)
            .collection("members")
            .addSnapshotListener { snapshot, _ ->
                if (snapshot == null) return@addSnapshotListener
                val partnerDoc = snapshot.documents.firstOrNull { it.id != activeMyUid }
                val newPubKey = partnerDoc?.getString("chatPublicKey").orEmpty()
                val newKeyId = partnerDoc?.getString("chatKeyId").orEmpty()
                if (newPubKey.isNotBlank() && newKeyId.isNotBlank()) {
                    val prevKeyId = dbHelper.getMeta("partner_key_id_$coupleId").orEmpty()
                    if (prevKeyId.isNotBlank() && prevKeyId != newKeyId) {
                        insertSystemNotice(coupleId, "Security key updated")
                    }
                    if (prevKeyId != newKeyId) {
                        dbHelper.setMeta("partner_key_id_$coupleId", newKeyId)
                    }
                    partnerPublicKeyB64 = newPubKey
                    partnerKeyId = newKeyId
                    refreshLocalState(
                        threadKey = coupleId,
                        isDemo = false,
                        isE2eeReady = true,
                        safetyCode = currentSafetyCode()
                    )
                }
            }

        relayListener = fs.collection("couples").document(coupleId)
            .collection("chatRelay")
            .addSnapshotListener { snapshot, _ ->
                if (snapshot == null) return@addSnapshotListener
                scope.launch {
                    for (doc in snapshot.documents) {
                        val msgId = doc.id
                        val senderUid = doc.getString("senderUid").orEmpty()
                        val statusStr = doc.getString("status").orEmpty()
                        if (senderUid == activeMyUid) {
                            // Sender ACK cleanup: purge Drive blob & Firestore relay once delivered/read
                            if (statusStr == "DELIVERED" || statusStr == "READ") {
                                val nextStatus = if (statusStr == "READ") ChatDeliveryStatus.READ else ChatDeliveryStatus.DELIVERED
                                dbHelper.updateStatus(msgId, nextStatus)
                                cleanupDriveAndRelay(coupleId, msgId)
                                refreshCurrentState()
                            }
                        } else if (statusStr == "SENT") {
                            handleIncomingRelayDoc(coupleId, doc.id, doc.data ?: continue, isForeground = true)
                        }
                    }
                }
            }

        signalListener = fs.collection("couples").document(coupleId)
            .collection("chatSignals")
            .addSnapshotListener { snapshot, _ ->
                if (snapshot == null) return@addSnapshotListener
                scope.launch {
                    for (doc in snapshot.documents) {
                        val senderUid = doc.getString("senderUid").orEmpty()
                        if (senderUid == activeMyUid) continue
                        val targetMsgId = doc.getString("targetMsgId").orEmpty()
                        val type = doc.getString("type").orEmpty()
                        val emoji = doc.getString("emoji").orEmpty()
                        val active = doc.getBoolean("active") ?: false
                        when (type) {
                            "READ" -> dbHelper.updateStatus(targetMsgId, ChatDeliveryStatus.READ)
                            "REACTION" -> if (emoji.isNotBlank()) {
                                dbHelper.applyReaction(targetMsgId, emoji, active = active, isMine = false)
                            }
                        }
                        runCatching { doc.reference.delete().await() }
                        refreshCurrentState()
                    }
                }
            }
    }

    private suspend fun publishMyPublicKeyIfNeeded() {
        val fs = firestore ?: return
        if (activeCoupleId.isBlank() || activeMyUid.isBlank()) return
        val pubInfo = crypto.getOrCreatePublicKeyInfo()
        if (lastPublishedKeyId == pubInfo.keyId) return
        val payload = mapOf(
            "chatPublicKey" to pubInfo.publicKeyB64,
            "chatKeyId" to pubInfo.keyId,
            "chatKeyUpdatedAtMillis" to System.currentTimeMillis()
        )
        runCatching {
            fs.collection("couples").document(activeCoupleId)
                .collection("members").document(activeMyUid)
                .set(payload, SetOptions.merge())
                .await()
            lastPublishedKeyId = pubInfo.keyId
        }
    }

    private suspend fun handleIncomingRelayDoc(
        coupleId: String,
        msgId: String,
        data: Map<String, Any>,
        isForeground: Boolean
    ) {
        val fs = firestore ?: return
        val ref = fs.collection("couples").document(coupleId).collection("chatRelay").document(msgId)
        val senderUid = data["senderUid"] as? String ?: return
        val senderRole = runCatching {
            PartnerRole.valueOf((data["senderRole"] as? String).orEmpty())
        }.getOrDefault(activeMyRole.opposite)
        val type = runCatching {
            ChatMessageType.valueOf((data["type"] as? String).orEmpty())
        }.getOrDefault(ChatMessageType.TEXT)
        val ciphertextB64 = data["ciphertextB64"] as? String ?: return
        val ivB64 = data["ivB64"] as? String ?: return
        val createdAt = (data["createdAtMillis"] as? Number)?.toLong() ?: System.currentTimeMillis()

        if (!dbHelper.hasMessage(msgId)) {
            if (partnerPublicKeyB64.isBlank()) {
                val memberSnap = runCatching {
                    fs.collection("couples").document(coupleId).collection("members").document(senderUid).get().await()
                }.getOrNull()
                partnerPublicKeyB64 = memberSnap?.getString("chatPublicKey").orEmpty()
                partnerKeyId = memberSnap?.getString("chatKeyId").orEmpty()
            }

            val message = runCatching {
                val sharedKey = crypto.deriveSharedKey(partnerPublicKeyB64, coupleId)
                val decrypted = ChatCryptoCore.decryptAesGcm(
                    sharedKey,
                    Base64.getDecoder().decode(ciphertextB64),
                    Base64.getDecoder().decode(ivB64)
                )
                val json = JSONObject(String(decrypted, Charsets.UTF_8))
                val localPhotoPath = if (type == ChatMessageType.PHOTO) {
                    val fileId = json.getString("driveFileId")
                    val photoKeyB64 = json.getString("photoKeyB64")
                    val photoIvB64 = json.getString("photoIvB64")
                    val mimeType = json.optString("mimeType", "image/jpeg")
                    val file = DrivePhotoRelay.downloadAndDecryptPhoto(
                        appContext,
                        fileId,
                        photoKeyB64,
                        photoIvB64,
                        msgId,
                        mimeType
                    )
                    file.absolutePath
                } else ""

                ChatMessage(
                    id = msgId,
                    senderUid = senderUid,
                    senderRole = senderRole,
                    isMine = false,
                    type = type,
                    text = json.optString("text", ""),
                    replyToId = json.optString("replyToId", ""),
                    replyToAuthor = json.optString("replyToAuthor", ""),
                    replyToPreview = json.optString("replyToPreview", ""),
                    localPhotoPath = localPhotoPath,
                    photoMimeType = json.optString("mimeType", ""),
                    photoByteSize = json.optLong("byteSize", 0L),
                    status = if (isForeground && isDrawerOpen) ChatDeliveryStatus.READ else ChatDeliveryStatus.DELIVERED,
                    createdAtMillis = createdAt,
                    isUnread = !(isForeground && isDrawerOpen),
                    decryptFailed = false
                )
            }.getOrElse {
                ChatMessage(
                    id = msgId,
                    senderUid = senderUid,
                    senderRole = senderRole,
                    isMine = false,
                    type = type,
                    text = "Unable to decrypt message (key changed)",
                    status = ChatDeliveryStatus.DELIVERED,
                    createdAtMillis = createdAt,
                    isUnread = !(isForeground && isDrawerOpen),
                    decryptFailed = true
                )
            }

            dbHelper.insertOrReplace(coupleId, message)
            if (!isForeground || !isDrawerOpen) {
                CloseByNotifications.showChatAlert(appContext, activePartnerName)
            }
            refreshCurrentState()
        }

        // Acknowledge delivery so sender permanently deletes Drive .enc blob + Firestore relay doc
        val ackStatus = if (isForeground && isDrawerOpen) "READ" else "DELIVERED"
        runCatching {
            ref.update(
                mapOf(
                    "status" to ackStatus,
                    "updatedAtMillis" to System.currentTimeMillis()
                )
            ).await()
        }
    }

    private suspend fun cleanupDriveAndRelay(coupleId: String, msgId: String) {
        val pending = dbHelper.getPendingDriveRelay(msgId)
        if (pending != null) {
            val auth = DrivePhotoRelay.authorizeDrive(appContext)
            if (auth is DriveAuthResult.Authorized) {
                val deleted = DrivePhotoRelay.deleteDriveFile(auth.accessToken, pending.driveFileId)
                if (deleted) {
                    dbHelper.removePendingDriveRelay(msgId)
                }
            }
        }
        runCatching {
            firestore?.collection("couples")?.document(coupleId)
                ?.collection("chatRelay")?.document(msgId)
                ?.delete()?.await()
        }
    }

    private suspend fun cleanupExpiredDriveRelays() {
        val sevenDaysAgo = System.currentTimeMillis() - SEVEN_DAYS_MILLIS
        val old = dbHelper.getOldPendingDriveRelays(sevenDaysAgo)
        if (old.isEmpty()) return
        val auth = DrivePhotoRelay.authorizeDrive(appContext)
        if (auth !is DriveAuthResult.Authorized) return
        old.forEach { entry ->
            if (DrivePhotoRelay.deleteDriveFile(auth.accessToken, entry.driveFileId)) {
                dbHelper.removePendingDriveRelay(entry.messageId)
            }
        }
    }

    suspend fun retryPendingDriveCleanups() {
        if (activeIsDemo || activeCoupleId.isBlank()) return
        cleanupExpiredDriveRelays()
    }

    suspend fun sendTextMessage(text: String, replyTarget: ChatReplyTarget?) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val msgId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()

        if (activeIsDemo) {
            val msg = ChatMessage(
                id = msgId,
                senderUid = activeMyUid,
                senderRole = activeMyRole,
                isMine = true,
                type = ChatMessageType.TEXT,
                text = trimmed,
                replyToId = replyTarget?.messageId.orEmpty(),
                replyToAuthor = replyTarget?.authorLabel.orEmpty(),
                replyToPreview = replyTarget?.preview.orEmpty(),
                status = ChatDeliveryStatus.DELIVERED,
                createdAtMillis = now,
                isUnread = true
            )
            dbHelper.insertOrReplace(DEMO_THREAD_KEY, msg)
            refreshCurrentState()
            return
        }

        val fs = firestore ?: return
        if (partnerPublicKeyB64.isBlank()) {
            _state.value = _state.value.copy(
                errorMessage = "Waiting for $activePartnerName to open CloseBy once to exchange encryption keys."
            )
            return
        }

        val localMsg = ChatMessage(
            id = msgId,
            senderUid = activeMyUid,
            senderRole = activeMyRole,
            isMine = true,
            type = ChatMessageType.TEXT,
            text = trimmed,
            replyToId = replyTarget?.messageId.orEmpty(),
            replyToAuthor = replyTarget?.authorLabel.orEmpty(),
            replyToPreview = replyTarget?.preview.orEmpty(),
            status = ChatDeliveryStatus.SENDING,
            createdAtMillis = now
        )
        dbHelper.insertOrReplace(activeCoupleId, localMsg)
        refreshCurrentState()

        val result = runCatching {
            val payloadJson = JSONObject()
                .put("text", trimmed)
                .put("replyToId", replyTarget?.messageId.orEmpty())
                .put("replyToAuthor", replyTarget?.authorLabel.orEmpty())
                .put("replyToPreview", replyTarget?.preview.orEmpty())
                .toString()
            val sharedKey = crypto.deriveSharedKey(partnerPublicKeyB64, activeCoupleId)
            val encrypted = ChatCryptoCore.encryptAesGcm(sharedKey, payloadJson.toByteArray(Charsets.UTF_8))
            val myKeyId = crypto.getOrCreatePublicKeyInfo().keyId
            val doc = mapOf(
                "senderUid" to activeMyUid,
                "senderRole" to activeMyRole.name,
                "type" to ChatMessageType.TEXT.name,
                "ciphertextB64" to Base64.getEncoder().encodeToString(encrypted.ciphertext),
                "ivB64" to Base64.getEncoder().encodeToString(encrypted.iv),
                "senderKeyId" to myKeyId,
                "recipientKeyId" to partnerKeyId,
                "status" to "SENT",
                "createdAtMillis" to now,
                "updatedAtMillis" to now
            )
            fs.collection("couples").document(activeCoupleId)
                .collection("chatRelay").document(msgId)
                .set(doc)
                .await()
        }

        dbHelper.updateStatus(
            msgId,
            if (result.isSuccess) ChatDeliveryStatus.SENT else ChatDeliveryStatus.FAILED
        )
        if (result.isFailure) {
            _state.value = _state.value.copy(errorMessage = "Could not send message.")
        }
        refreshCurrentState()
    }

    suspend fun sendPhotoMessage(
        uri: Uri,
        caption: String,
        replyTarget: ChatReplyTarget?,
        providedDriveToken: String? = null
    ) {
        val rawBytes = withContext(Dispatchers.IO) {
            appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        } ?: run {
            _state.value = _state.value.copy(errorMessage = "Could not read selected photo.")
            return
        }

        if (!ChatCryptoCore.isWithinPhotoLimit(rawBytes.size.toLong())) {
            _state.value = _state.value.copy(errorMessage = "Photo exceeds the 25 MB limit.")
            return
        }

        val mimeType = appContext.contentResolver.getType(uri) ?: "image/jpeg"
        val msgId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val trimmedCaption = caption.trim()

        if (activeIsDemo) {
            val localFile = withContext(Dispatchers.IO) {
                DrivePhotoRelay.copyOriginalToAppMedia(appContext, msgId, rawBytes, mimeType)
            }
            val msg = ChatMessage(
                id = msgId,
                senderUid = activeMyUid,
                senderRole = activeMyRole,
                isMine = true,
                type = ChatMessageType.PHOTO,
                text = trimmedCaption,
                replyToId = replyTarget?.messageId.orEmpty(),
                replyToAuthor = replyTarget?.authorLabel.orEmpty(),
                replyToPreview = replyTarget?.preview.orEmpty(),
                localPhotoPath = localFile.absolutePath,
                photoMimeType = mimeType,
                photoByteSize = rawBytes.size.toLong(),
                status = ChatDeliveryStatus.SENDING,
                createdAtMillis = now,
                isUnread = true
            )
            dbHelper.insertOrReplace(DEMO_THREAD_KEY, msg)
            _state.value = _state.value.copy(pendingPhotoUri = null, isSendingPhoto = false)
            setUploadProgress(msgId, 0f)
            refreshCurrentState()
            // Demo upload progress preview (~1.1s) so user can inspect the live overlay
            delay(250)
            setUploadProgress(msgId, 0.25f)
            delay(300)
            setUploadProgress(msgId, 0.65f)
            delay(300)
            setUploadProgress(msgId, 0.96f)
            delay(250)
            setUploadProgress(msgId, null)
            dbHelper.updateStatus(msgId, ChatDeliveryStatus.DELIVERED)
            refreshCurrentState()
            return
        }

        val fs = firestore ?: return
        if (partnerPublicKeyB64.isBlank()) {
            _state.value = _state.value.copy(
                errorMessage = "Waiting for $activePartnerName to open CloseBy once to exchange encryption keys."
            )
            return
        }

        // Authorize Google Drive `drive.file` once
        val token = providedDriveToken ?: when (val auth = DrivePhotoRelay.authorizeDrive(appContext)) {
            is DriveAuthResult.Authorized -> auth.accessToken
            is DriveAuthResult.NeedsConsent -> {
                _state.value = _state.value.copy(driveConsentIntent = auth.pendingIntent)
                return
            }
            is DriveAuthResult.Error -> {
                _state.value = _state.value.copy(errorMessage = auth.message)
                return
            }
        }

        val localFile = withContext(Dispatchers.IO) {
            DrivePhotoRelay.copyOriginalToAppMedia(appContext, msgId, rawBytes, mimeType)
        }
        val localMsg = ChatMessage(
            id = msgId,
            senderUid = activeMyUid,
            senderRole = activeMyRole,
            isMine = true,
            type = ChatMessageType.PHOTO,
            text = trimmedCaption,
            replyToId = replyTarget?.messageId.orEmpty(),
            replyToAuthor = replyTarget?.authorLabel.orEmpty(),
            replyToPreview = replyTarget?.preview.orEmpty(),
            localPhotoPath = localFile.absolutePath,
            photoMimeType = mimeType,
            photoByteSize = rawBytes.size.toLong(),
            status = ChatDeliveryStatus.SENDING,
            createdAtMillis = now
        )
        dbHelper.insertOrReplace(activeCoupleId, localMsg)
        _state.value = _state.value.copy(
            pendingPhotoUri = null,
            isSendingPhoto = true,
            errorMessage = null
        )
        setUploadProgress(msgId, 0f)
        refreshCurrentState()

        val result = uploadAndRelayPhoto(
            fs = fs,
            token = token,
            msgId = msgId,
            rawBytes = rawBytes,
            mimeType = mimeType,
            caption = trimmedCaption,
            replyToId = replyTarget?.messageId.orEmpty(),
            replyToAuthor = replyTarget?.authorLabel.orEmpty(),
            replyToPreview = replyTarget?.preview.orEmpty(),
            createdAtMillis = now
        )

        setUploadProgress(msgId, null)
        dbHelper.updateStatus(
            msgId,
            if (result.isSuccess) ChatDeliveryStatus.SENT else ChatDeliveryStatus.FAILED
        )
        _state.value = _state.value.copy(
            isSendingPhoto = false,
            errorMessage = if (result.isFailure) result.exceptionOrNull()?.localizedMessage ?: "Photo upload failed. Tap Retry on the photo." else null
        )
        refreshCurrentState()
    }

    private suspend fun uploadAndRelayPhoto(
        fs: FirebaseFirestore,
        token: String,
        msgId: String,
        rawBytes: ByteArray,
        mimeType: String,
        caption: String,
        replyToId: String,
        replyToAuthor: String,
        replyToPreview: String,
        createdAtMillis: Long
    ): Result<Unit> = runCatching {
        val upload = DrivePhotoRelay.uploadEncryptedPhoto(
            accessToken = token,
            messageId = msgId,
            rawPhotoBytes = rawBytes,
            onProgress = { progress -> setUploadProgress(msgId, progress) }
        )
        dbHelper.addPendingDriveRelay(msgId, upload.fileId, System.currentTimeMillis())

        val payloadJson = JSONObject()
            .put("text", caption)
            .put("driveFileId", upload.fileId)
            .put("photoKeyB64", upload.photoKeyB64)
            .put("photoIvB64", upload.photoIvB64)
            .put("mimeType", mimeType)
            .put("byteSize", upload.byteSize)
            .put("replyToId", replyToId)
            .put("replyToAuthor", replyToAuthor)
            .put("replyToPreview", replyToPreview)
            .toString()

        val sharedKey = crypto.deriveSharedKey(partnerPublicKeyB64, activeCoupleId)
        val encrypted = ChatCryptoCore.encryptAesGcm(sharedKey, payloadJson.toByteArray(Charsets.UTF_8))
        val myKeyId = crypto.getOrCreatePublicKeyInfo().keyId
        val doc = mapOf(
            "senderUid" to activeMyUid,
            "senderRole" to activeMyRole.name,
            "type" to ChatMessageType.PHOTO.name,
            "ciphertextB64" to Base64.getEncoder().encodeToString(encrypted.ciphertext),
            "ivB64" to Base64.getEncoder().encodeToString(encrypted.iv),
            "senderKeyId" to myKeyId,
            "recipientKeyId" to partnerKeyId,
            "status" to "SENT",
            "createdAtMillis" to createdAtMillis,
            "updatedAtMillis" to System.currentTimeMillis()
        )
        fs.collection("couples").document(activeCoupleId)
            .collection("chatRelay").document(msgId)
            .set(doc)
            .await()
    }

    suspend fun retryFailedMessage(messageId: String, providedDriveToken: String? = null) {
        val existing = dbHelper.getMessageById(messageId) ?: return
        if (existing.status != ChatDeliveryStatus.FAILED) return
        if (activeIsDemo) {
            dbHelper.updateStatus(messageId, ChatDeliveryStatus.DELIVERED)
            refreshCurrentState()
            return
        }
        val fs = firestore ?: return
        if (partnerPublicKeyB64.isBlank()) {
            _state.value = _state.value.copy(
                errorMessage = "Waiting for $activePartnerName to open CloseBy once to exchange encryption keys."
            )
            return
        }

        if (existing.type == ChatMessageType.TEXT) {
            dbHelper.updateStatus(messageId, ChatDeliveryStatus.SENDING)
            refreshCurrentState()
            val result = runCatching {
                val payloadJson = JSONObject()
                    .put("text", existing.text)
                    .put("replyToId", existing.replyToId)
                    .put("replyToAuthor", existing.replyToAuthor)
                    .put("replyToPreview", existing.replyToPreview)
                    .toString()
                val sharedKey = crypto.deriveSharedKey(partnerPublicKeyB64, activeCoupleId)
                val encrypted = ChatCryptoCore.encryptAesGcm(sharedKey, payloadJson.toByteArray(Charsets.UTF_8))
                val myKeyId = crypto.getOrCreatePublicKeyInfo().keyId
                val doc = mapOf(
                    "senderUid" to activeMyUid,
                    "senderRole" to activeMyRole.name,
                    "type" to ChatMessageType.TEXT.name,
                    "ciphertextB64" to Base64.getEncoder().encodeToString(encrypted.ciphertext),
                    "ivB64" to Base64.getEncoder().encodeToString(encrypted.iv),
                    "senderKeyId" to myKeyId,
                    "recipientKeyId" to partnerKeyId,
                    "status" to "SENT",
                    "createdAtMillis" to existing.createdAtMillis,
                    "updatedAtMillis" to System.currentTimeMillis()
                )
                fs.collection("couples").document(activeCoupleId)
                    .collection("chatRelay").document(messageId)
                    .set(doc)
                    .await()
            }
            dbHelper.updateStatus(
                messageId,
                if (result.isSuccess) ChatDeliveryStatus.SENT else ChatDeliveryStatus.FAILED
            )
            if (result.isFailure) {
                _state.value = _state.value.copy(errorMessage = "Could not resend message.")
            }
            refreshCurrentState()
            return
        }

        if (existing.type == ChatMessageType.PHOTO) {
            val file = File(existing.localPhotoPath)
            val rawBytes = withContext(Dispatchers.IO) {
                if (file.exists()) file.readBytes() else null
            }
            if (rawBytes == null) {
                _state.value = _state.value.copy(errorMessage = "Local photo file is missing.")
                return
            }
            val token = providedDriveToken ?: when (val auth = DrivePhotoRelay.authorizeDrive(appContext)) {
                is DriveAuthResult.Authorized -> auth.accessToken
                is DriveAuthResult.NeedsConsent -> {
                    pendingRetryMessageId = messageId
                    _state.value = _state.value.copy(driveConsentIntent = auth.pendingIntent)
                    return
                }
                is DriveAuthResult.Error -> {
                    _state.value = _state.value.copy(errorMessage = auth.message)
                    return
                }
            }
            dbHelper.updateStatus(messageId, ChatDeliveryStatus.SENDING)
            setUploadProgress(messageId, 0f)
            _state.value = _state.value.copy(isSendingPhoto = true, errorMessage = null)
            refreshCurrentState()

            val result = uploadAndRelayPhoto(
                fs = fs,
                token = token,
                msgId = messageId,
                rawBytes = rawBytes,
                mimeType = existing.photoMimeType.ifBlank { "image/jpeg" },
                caption = existing.text,
                replyToId = existing.replyToId,
                replyToAuthor = existing.replyToAuthor,
                replyToPreview = existing.replyToPreview,
                createdAtMillis = existing.createdAtMillis
            )
            setUploadProgress(messageId, null)
            dbHelper.updateStatus(
                messageId,
                if (result.isSuccess) ChatDeliveryStatus.SENT else ChatDeliveryStatus.FAILED
            )
            _state.value = _state.value.copy(
                isSendingPhoto = false,
                errorMessage = if (result.isFailure) result.exceptionOrNull()?.localizedMessage ?: "Retry failed." else null
            )
            refreshCurrentState()
        }
    }

    suspend fun toggleReaction(messageId: String, emoji: String) {
        val current = dbHelper.getMessageById(messageId) ?: return
        val nextActive = emoji !in current.myReactions
        dbHelper.applyReaction(messageId, emoji, active = nextActive, isMine = true)
        refreshCurrentState()

        if (!activeIsDemo && activeCoupleId.isNotBlank()) {
            val signal = mapOf(
                "senderUid" to activeMyUid,
                "targetMsgId" to messageId,
                "type" to "REACTION",
                "emoji" to emoji,
                "active" to nextActive,
                "createdAtMillis" to System.currentTimeMillis()
            )
            runCatching {
                firestore?.collection("couples")?.document(activeCoupleId)
                    ?.collection("chatSignals")
                    ?.add(signal)
                    ?.await()
            }
        }
    }

    suspend fun markThreadRead() {
        val threadKey = if (activeIsDemo) DEMO_THREAD_KEY else activeCoupleId
        if (threadKey.isBlank()) return
        if (activeIsDemo) {
            dbHelper.markMessagesReadByRole(DEMO_THREAD_KEY, activeMyRole)
            refreshCurrentState()
            return
        }
        val unread = dbHelper.getUnreadPartnerMessages(threadKey)
        if (unread.isEmpty()) return
        dbHelper.markAllRead(threadKey)
        refreshCurrentState()

        if (activeCoupleId.isNotBlank()) {
            val fs = firestore ?: return
            for (msg in unread) {
                val signal = mapOf(
                    "senderUid" to activeMyUid,
                    "targetMsgId" to msg.id,
                    "type" to "READ",
                    "emoji" to "",
                    "active" to true,
                    "createdAtMillis" to System.currentTimeMillis()
                )
                runCatching {
                    fs.collection("couples").document(activeCoupleId)
                        .collection("chatSignals")
                        .add(signal)
                        .await()
                }
            }
        }
    }

    /**
     * Strictly local Delete for me (NO Unsend feature).
     * Also deletes any local photo file from app-private storage.
     */
    suspend fun deleteMessageForMe(messageId: String) {
        dbHelper.deleteLocalMessage(messageId)
        refreshCurrentState()
    }

    suspend fun savePhotoToGallery(message: ChatMessage): Boolean {
        if (message.localPhotoPath.isBlank()) return false
        return DrivePhotoRelay.savePhotoToGallery(
            appContext,
            File(message.localPhotoPath),
            message.photoMimeType
        )
    }

    /**
     * Lightweight background sync hook called by SyncWorker.
     * Pulls pending SENT messages, decrypts/saves locally, sends DELIVERED ACK,
     * and fires the preview-free alerts_chat notification.
     */
    suspend fun syncIncomingInBackground(coupleId: String, myUid: String, partnerName: String) {
        val fs = firestore ?: return
        activeCoupleId = coupleId
        activeMyUid = myUid
        activePartnerName = partnerName.ifBlank { "Partner" }
        activeIsDemo = false

        val memberSnap = runCatching {
            fs.collection("couples").document(coupleId).collection("members").get().await()
        }.getOrNull() ?: return
        val partnerDoc = memberSnap.documents.firstOrNull { it.id != myUid }
        partnerPublicKeyB64 = partnerDoc?.getString("chatPublicKey").orEmpty()
        partnerKeyId = partnerDoc?.getString("chatKeyId").orEmpty()

        val relaySnap = runCatching {
            fs.collection("couples").document(coupleId).collection("chatRelay").get().await()
        }.getOrNull() ?: return

        for (doc in relaySnap.documents) {
            val data = doc.data ?: continue
            val senderUid = data["senderUid"] as? String ?: continue
            val statusStr = data["status"] as? String ?: continue
            if (senderUid != myUid && statusStr == "SENT") {
                handleIncomingRelayDoc(coupleId, doc.id, data, isForeground = false)
            } else if (senderUid == myUid && (statusStr == "DELIVERED" || statusStr == "READ")) {
                dbHelper.updateStatus(
                    doc.id,
                    if (statusStr == "READ") ChatDeliveryStatus.READ else ChatDeliveryStatus.DELIVERED
                )
                cleanupDriveAndRelay(coupleId, doc.id)
            }
        }
    }

    private fun insertSystemNotice(threadKey: String, text: String) {
        val notice = ChatMessage(
            id = "sys_${System.currentTimeMillis()}",
            senderUid = "system",
            senderRole = activeMyRole,
            isMine = false,
            type = ChatMessageType.SYSTEM,
            text = text,
            status = ChatDeliveryStatus.READ,
            createdAtMillis = System.currentTimeMillis()
        )
        dbHelper.insertOrReplace(threadKey, notice)
    }

    private fun seedDemoMessagesIfNeeded() {
        if (dbHelper.getMeta("demo_seeded_v1") == "true") return
        val now = System.currentTimeMillis()
        val partnerRole = PartnerRole.GIRL
        val myRole = PartnerRole.BOY
        dbHelper.insertOrReplace(
            DEMO_THREAD_KEY,
            ChatMessage(
                id = "demo_sys_1",
                senderUid = "system",
                senderRole = myRole,
                isMine = false,
                type = ChatMessageType.SYSTEM,
                text = "End-to-end encrypted • Device-only storage",
                createdAtMillis = now - 3_600_000L
            )
        )
        dbHelper.insertOrReplace(
            DEMO_THREAD_KEY,
            ChatMessage(
                id = "demo_msg_1",
                senderUid = "demo_partner",
                senderRole = partnerRole,
                isMine = false,
                type = ChatMessageType.TEXT,
                text = "Just left the station! Walking over now ☕",
                status = ChatDeliveryStatus.READ,
                createdAtMillis = now - 900_000L,
                reactions = mapOf("❤️" to 1),
                myReactions = setOf("❤️")
            )
        )
        dbHelper.insertOrReplace(
            DEMO_THREAD_KEY,
            ChatMessage(
                id = "demo_msg_2",
                senderUid = "demo_me",
                senderRole = myRole,
                isMine = true,
                type = ChatMessageType.TEXT,
                text = "Saved our usual corner table by the window!",
                replyToId = "demo_msg_1",
                replyToAuthor = "Partner",
                replyToPreview = "Just left the station! Walking over now ☕",
                status = ChatDeliveryStatus.READ,
                createdAtMillis = now - 600_000L
            )
        )
        dbHelper.insertOrReplace(
            DEMO_THREAD_KEY,
            ChatMessage(
                id = "demo_msg_3",
                senderUid = "demo_partner",
                senderRole = partnerRole,
                isMine = false,
                type = ChatMessageType.TEXT,
                text = "Yay! Don't finish the pastry yet 😄",
                status = ChatDeliveryStatus.DELIVERED,
                createdAtMillis = now - 180_000L,
                isUnread = true
            )
        )
        dbHelper.setMeta("demo_seeded_v1", "true")
    }

    private fun currentSafetyCode(): String {
        if (partnerPublicKeyB64.isBlank() || activeCoupleId.isBlank()) return ""
        return runCatching { crypto.computeSafetyCode(partnerPublicKeyB64, activeCoupleId) }.getOrDefault("")
    }

    private fun refreshCurrentState() {
        val threadKey = if (activeIsDemo) DEMO_THREAD_KEY else activeCoupleId
        if (threadKey.isBlank()) return
        refreshLocalState(
            threadKey = threadKey,
            isDemo = activeIsDemo,
            isE2eeReady = activeIsDemo || partnerPublicKeyB64.isNotBlank(),
            safetyCode = if (activeIsDemo) DEMO_SAFETY_CODE else currentSafetyCode()
        )
    }

    private fun refreshLocalState(
        threadKey: String,
        isDemo: Boolean,
        isE2eeReady: Boolean,
        safetyCode: String
    ) {
        val rawMessages = dbHelper.getMessages(threadKey)
        val displayMessages = if (isDemo) {
            rawMessages.map { msg ->
                if (msg.type == ChatMessageType.SYSTEM) msg
                else msg.copy(isMine = msg.senderRole == activeMyRole)
            }
        } else rawMessages

        val unreadCount = displayMessages.count { !it.isMine && it.isUnread }
        _state.value = _state.value.copy(
            messages = displayMessages,
            unreadCount = unreadCount,
            safetyCode = safetyCode,
            isE2eeReady = isE2eeReady,
            isDemoMode = isDemo
        )
    }

    companion object {
        private const val DEMO_THREAD_KEY = "demo"
        private const val SEVEN_DAYS_MILLIS = 7L * 24L * 60L * 60L * 1000L
        private const val DEMO_SAFETY_CODE = "4821 • 9034 • 1765\n6208 • 3391 • 7540"
    }
}
