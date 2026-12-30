package com.closeby.app.data.chat

import android.content.Context
import android.net.Uri
import com.closeby.app.BuildConfig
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
    private var partnerUidCached: String = ""
    private var lastPublishedKeyId: String = ""
    private var isDrawerOpen: Boolean = false
    private var pendingRetryMessageId: String? = null
    private var devKeyGuarded: Boolean = false
    private val myDeviceId: String by lazy { crypto.getOrCreateDeviceId() }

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
            devKeyGuarded = false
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
            evaluateDevGuardAndPublishKey(roomState.coupleId, roomState.me.uid)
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

    suspend fun takeOverChatOnThisDevice() {
        if (activeIsDemo || activeCoupleId.isBlank()) return
        dbHelper.setMeta(devTakeoverMetaKey(activeCoupleId), "approved")
        devKeyGuarded = false
        publishMyPublicKeyIfNeeded(force = true)
        startListeners(activeCoupleId)
        refreshCurrentState()
    }

    private fun devTakeoverMetaKey(coupleId: String): String = "dev_chat_takeover_$coupleId"

    private fun partnerRingMetaKey(coupleId: String): String = "partner_keys_ring_$coupleId"

    private fun photoRelayMetaKey(msgId: String): String = "photo_relay_meta_$msgId"

    private fun isRemoteKeyOwnedByAnotherDevice(remoteKeyId: String, remoteDeviceId: String, myKeyId: String): Boolean {
        if (!BuildConfig.ENABLE_DEMO_MODE) return false
        if (activeCoupleId.isBlank()) return false
        if (dbHelper.getMeta(devTakeoverMetaKey(activeCoupleId)) == "approved") return false
        if (remoteKeyId.isBlank()) return false
        return if (remoteDeviceId.isBlank()) {
            remoteKeyId != myKeyId
        } else {
            remoteDeviceId != myDeviceId
        }
    }

    private suspend fun evaluateDevGuardAndPublishKey(coupleId: String, myUid: String) {
        val fs = firestore ?: return
        if (coupleId.isBlank() || myUid.isBlank()) return
        val myPubInfo = runCatching { crypto.getOrCreatePublicKeyInfo() }.getOrElse { return }
        if (BuildConfig.ENABLE_DEMO_MODE) {
            val myDoc = runCatching {
                fs.collection("couples").document(coupleId)
                    .collection("members").document(myUid).get().await()
            }.getOrNull()
            val remoteKeyId = myDoc?.getString("chatKeyId").orEmpty()
            val remoteDeviceId = myDoc?.getString("chatDeviceId").orEmpty()
            if (isRemoteKeyOwnedByAnotherDevice(remoteKeyId, remoteDeviceId, myPubInfo.keyId)) {
                devKeyGuarded = true
                refreshCurrentState()
                return
            }
        }
        devKeyGuarded = false
        publishMyPublicKeyIfNeeded()
    }

    private fun loadPartnerKeyRing(coupleId: String): LinkedHashMap<String, String> {
        val map = LinkedHashMap<String, String>()
        val raw = dbHelper.getMeta(partnerRingMetaKey(coupleId)).orEmpty()
        if (raw.isBlank()) return map
        runCatching {
            val obj = JSONObject(raw)
            obj.keys().forEach { key ->
                val value = obj.optString(key)
                if (key.isNotBlank() && value.isNotBlank()) map[key] = value
            }
        }
        return map
    }

    private fun upsertPartnerKeyInRing(coupleId: String, keyId: String, pubKeyB64: String) {
        if (coupleId.isBlank() || keyId.isBlank() || pubKeyB64.isBlank()) return
        val ring = loadPartnerKeyRing(coupleId)
        ring.remove(keyId)
        ring[keyId] = pubKeyB64
        while (ring.size > MAX_PARTNER_KEY_RING_SIZE) {
            val oldest = ring.keys.firstOrNull() ?: break
            ring.remove(oldest)
        }
        val obj = JSONObject()
        ring.forEach { (k, v) -> obj.put(k, v) }
        dbHelper.setMeta(partnerRingMetaKey(coupleId), obj.toString())
    }

    private fun startListeners(coupleId: String) {
        stopListeners()
        val fs = firestore ?: return

        partnerKeyListener = fs.collection("couples").document(coupleId)
            .collection("members")
            .addSnapshotListener { snapshot, _ ->
                if (snapshot == null) return@addSnapshotListener
                val myDoc = snapshot.documents.firstOrNull { it.id == activeMyUid }
                val myPubInfo = runCatching { crypto.getOrCreatePublicKeyInfo() }.getOrNull()
                if (myDoc != null && myPubInfo != null) {
                    val remoteMyKeyId = myDoc.getString("chatKeyId").orEmpty()
                    val remoteMyDeviceId = myDoc.getString("chatDeviceId").orEmpty()
                    val guarded = isRemoteKeyOwnedByAnotherDevice(remoteMyKeyId, remoteMyDeviceId, myPubInfo.keyId)
                    val guardChanged = guarded != devKeyGuarded
                    devKeyGuarded = guarded
                    if (!guarded && (remoteMyKeyId != myPubInfo.keyId || remoteMyDeviceId != myDeviceId)) {
                        scope.launch { publishMyPublicKeyIfNeeded(force = true) }
                    } else if (guardChanged) {
                        refreshCurrentState()
                    }
                }

                val partnerDoc = snapshot.documents.firstOrNull { it.id != activeMyUid }
                if (partnerDoc != null) {
                    partnerUidCached = partnerDoc.id
                }
                val newPubKey = partnerDoc?.getString("chatPublicKey").orEmpty()
                val newKeyId = partnerDoc?.getString("chatKeyId").orEmpty()
                if (newPubKey.isNotBlank() && newKeyId.isNotBlank()) {
                    upsertPartnerKeyInRing(coupleId, newKeyId, newPubKey)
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
                    if (devKeyGuarded) return@launch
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
                    if (devKeyGuarded) return@launch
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
                            "RESEND_REQUEST" -> handleResendRequest(coupleId, senderUid, targetMsgId, emoji)
                        }
                        runCatching { doc.reference.delete().await() }
                        refreshCurrentState()
                    }
                }
            }
    }

    private suspend fun publishMyPublicKeyIfNeeded(force: Boolean = false) {
        val fs = firestore ?: return
        if (activeCoupleId.isBlank() || activeMyUid.isBlank()) return
        if (devKeyGuarded) return
        val pubInfo = runCatching { crypto.getOrCreatePublicKeyInfo() }.getOrElse { return }
        if (!force && lastPublishedKeyId == pubInfo.keyId) return
        val payload = mapOf(
            "chatPublicKey" to pubInfo.publicKeyB64,
            "chatKeyId" to pubInfo.keyId,
            "chatDeviceId" to myDeviceId,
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

    private suspend fun fetchFreshPartnerKey(coupleId: String, partnerUidHint: String): Pair<String, String>? {
        val fs = firestore ?: return null
        val doc = if (partnerUidHint.isNotBlank()) {
            runCatching {
                fs.collection("couples").document(coupleId)
                    .collection("members").document(partnerUidHint).get().await()
            }.getOrNull()
        } else {
            runCatching {
                fs.collection("couples").document(coupleId)
                    .collection("members").get().await()
                    .documents.firstOrNull { it.id != activeMyUid }
            }.getOrNull()
        } ?: return null
        if (doc.id != activeMyUid) partnerUidCached = doc.id
        val pub = doc.getString("chatPublicKey").orEmpty()
        val keyId = doc.getString("chatKeyId").orEmpty()
        if (pub.isBlank() || keyId.isBlank()) return null
        upsertPartnerKeyInRing(coupleId, keyId, pub)
        partnerPublicKeyB64 = pub
        partnerKeyId = keyId
        return keyId to pub
    }

    private suspend fun sendResendRequestIfNeeded(coupleId: String, msgId: String, myKeyId: String) {
        val fs = firestore ?: return
        val markerKey = "resend_req_${msgId}_$myKeyId"
        if (dbHelper.getMeta(markerKey) == "sent") return
        val signal = mapOf(
            "senderUid" to activeMyUid,
            "targetMsgId" to msgId,
            "type" to "RESEND_REQUEST",
            "emoji" to myKeyId.take(16),
            "active" to true,
            "createdAtMillis" to System.currentTimeMillis()
        )
        val ok = runCatching {
            fs.collection("couples").document(coupleId)
                .collection("chatSignals")
                .add(signal)
                .await()
        }.isSuccess
        if (ok) {
            dbHelper.setMeta(markerKey, "sent")
        }
    }

    private suspend fun handleResendRequest(
        coupleId: String,
        requesterUid: String,
        targetMsgId: String,
        requestedKeyId: String
    ) {
        val fs = firestore ?: return
        if (targetMsgId.isBlank() || devKeyGuarded) return
        val localMsg = dbHelper.getMessageById(targetMsgId) ?: return
        if (!localMsg.isMine || localMsg.type == ChatMessageType.SYSTEM) return

        val myPubInfo = runCatching { crypto.getOrCreatePublicKeyInfo() }.getOrElse { return }
        val fresh = fetchFreshPartnerKey(coupleId, requesterUid) ?: return
        val targetKeyId = fresh.first
        val targetPubB64 = fresh.second
        if (requestedKeyId.isNotBlank() && targetKeyId != requestedKeyId) {
            // Partner doc not updated to requester's latest key yet; wait for their next publish/signal
            return
        }

        val relayRef = fs.collection("couples").document(coupleId)
            .collection("chatRelay").document(targetMsgId)
        val existingRelay = runCatching { relayRef.get().await() }.getOrNull() ?: return
        if (!existingRelay.exists() || existingRelay.getString("status") != "SENT") return

        val payloadJson = if (localMsg.type == ChatMessageType.PHOTO) {
            val cachedMetaRaw = dbHelper.getMeta(photoRelayMetaKey(targetMsgId))
            val metaObj = if (!cachedMetaRaw.isNullOrBlank()) {
                runCatching { JSONObject(cachedMetaRaw) }.getOrNull()
            } else null
            val driveFileId = metaObj?.optString("driveFileId").orEmpty()
            val photoKeyB64 = metaObj?.optString("photoKeyB64").orEmpty()
            val photoIvB64 = metaObj?.optString("photoIvB64").orEmpty()
            if (driveFileId.isBlank() || photoKeyB64.isBlank() || photoIvB64.isBlank()) {
                // Fallback: re-upload from local photo file if a silent Drive token is available
                val file = File(localMsg.localPhotoPath)
                if (!file.exists()) return
                val auth = DrivePhotoRelay.authorizeDrive(appContext)
                if (auth !is DriveAuthResult.Authorized) return
                val bytes = withContext(Dispatchers.IO) { file.readBytes() }
                val uploaded = runCatching {
                    DrivePhotoRelay.uploadEncryptedPhoto(
                        accessToken = auth.accessToken,
                        messageId = targetMsgId,
                        rawPhotoBytes = bytes
                    )
                }.getOrNull() ?: return
                dbHelper.addPendingDriveRelay(targetMsgId, uploaded.fileId, System.currentTimeMillis())
                dbHelper.setMeta(
                    photoRelayMetaKey(targetMsgId),
                    JSONObject()
                        .put("driveFileId", uploaded.fileId)
                        .put("photoKeyB64", uploaded.photoKeyB64)
                        .put("photoIvB64", uploaded.photoIvB64)
                        .toString()
                )
                JSONObject()
                    .put("text", localMsg.text)
                    .put("driveFileId", uploaded.fileId)
                    .put("photoKeyB64", uploaded.photoKeyB64)
                    .put("photoIvB64", uploaded.photoIvB64)
                    .put("mimeType", localMsg.photoMimeType.ifBlank { "image/jpeg" })
                    .put("byteSize", uploaded.byteSize)
                    .put("replyToId", localMsg.replyToId)
                    .put("replyToAuthor", localMsg.replyToAuthor)
                    .put("replyToPreview", localMsg.replyToPreview)
            } else {
                JSONObject()
                    .put("text", localMsg.text)
                    .put("driveFileId", driveFileId)
                    .put("photoKeyB64", photoKeyB64)
                    .put("photoIvB64", photoIvB64)
                    .put("mimeType", localMsg.photoMimeType.ifBlank { "image/jpeg" })
                    .put("byteSize", localMsg.photoByteSize)
                    .put("replyToId", localMsg.replyToId)
                    .put("replyToAuthor", localMsg.replyToAuthor)
                    .put("replyToPreview", localMsg.replyToPreview)
            }
        } else {
            JSONObject()
                .put("text", localMsg.text)
                .put("replyToId", localMsg.replyToId)
                .put("replyToAuthor", localMsg.replyToAuthor)
                .put("replyToPreview", localMsg.replyToPreview)
        }

        runCatching {
            val sharedKey = crypto.deriveSharedKey(targetPubB64, coupleId)
            val encrypted = ChatCryptoCore.encryptAesGcm(sharedKey, payloadJson.toString().toByteArray(Charsets.UTF_8))
            val now = maxOf(
                System.currentTimeMillis(),
                (existingRelay.getLong("updatedAtMillis") ?: 0L) + 1L
            )
            relayRef.update(
                mapOf(
                    "ciphertextB64" to Base64.getEncoder().encodeToString(encrypted.ciphertext),
                    "ivB64" to Base64.getEncoder().encodeToString(encrypted.iv),
                    "senderKeyId" to myPubInfo.keyId,
                    "recipientKeyId" to targetKeyId,
                    "updatedAtMillis" to now
                )
            ).await()
        }
    }

    private suspend fun handleIncomingRelayDoc(
        coupleId: String,
        msgId: String,
        data: Map<String, Any>,
        isForeground: Boolean
    ) {
        if (devKeyGuarded) return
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
        val docSenderKeyId = data["senderKeyId"] as? String ?: ""
        val docRecipientKeyId = data["recipientKeyId"] as? String ?: ""
        val createdAt = (data["createdAtMillis"] as? Number)?.toLong() ?: System.currentTimeMillis()

        // If Keystore is transiently unavailable (e.g., locked screen), defer cleanly without ACKing
        val myPubInfo = runCatching { crypto.getOrCreatePublicKeyInfo() }.getOrElse { return }
        val myKeyPair = runCatching { crypto.getOrCreateKeyPair() }.getOrElse { return }

        val existing = dbHelper.getMessageById(msgId)
        if (existing != null && !existing.decryptFailed) {
            val ackStatus = if (isForeground && isDrawerOpen) "READ" else "DELIVERED"
            runCatching {
                ref.update(
                    mapOf(
                        "status" to ackStatus,
                        "updatedAtMillis" to System.currentTimeMillis()
                    )
                ).await()
            }
            return
        }

        // Key-ID mismatch on recipient side -> publish our current key & request automatic resend (do NOT ACK)
        if (docRecipientKeyId.isNotBlank() && docRecipientKeyId != myPubInfo.keyId) {
            publishMyPublicKeyIfNeeded(force = true)
            sendResendRequestIfNeeded(coupleId, msgId, myPubInfo.keyId)
            return
        }

        val cipherBytes = runCatching { Base64.getDecoder().decode(ciphertextB64) }.getOrNull() ?: return
        val ivBytes = runCatching { Base64.getDecoder().decode(ivB64) }.getOrNull() ?: return

        // Build ordered candidate partner public keys from ring (and force-fetch if senderKeyId unseen)
        var ring = loadPartnerKeyRing(coupleId)
        if ((docSenderKeyId.isNotBlank() && docSenderKeyId !in ring) || partnerPublicKeyB64.isBlank()) {
            fetchFreshPartnerKey(coupleId, senderUid)
            ring = loadPartnerKeyRing(coupleId)
        }
        val orderedPubKeys = buildList {
            if (docSenderKeyId.isNotBlank()) ring[docSenderKeyId]?.let { add(it) }
            if (partnerPublicKeyB64.isNotBlank()) add(partnerPublicKeyB64)
            ring.values.forEach { add(it) }
        }.distinct().mapNotNull { b64 ->
            runCatching { Base64.getDecoder().decode(b64) }.getOrNull()
        }

        var decryptedBytes = ChatCryptoCore.tryDecryptWithKeys(
            myPrivateKey = myKeyPair.private,
            candidatePartnerPubKeys = orderedPubKeys,
            coupleId = coupleId,
            myKeyId = myPubInfo.keyId,
            ciphertext = cipherBytes,
            iv = ivBytes
        )
        if (decryptedBytes == null) {
            // One more fresh Firestore fetch of sender's member doc before giving up and requesting resend
            val fresh = fetchFreshPartnerKey(coupleId, senderUid)
            if (fresh != null) {
                val freshBytes = runCatching { Base64.getDecoder().decode(fresh.second) }.getOrNull()
                if (freshBytes != null) {
                    decryptedBytes = ChatCryptoCore.tryDecryptWithKeys(
                        myPrivateKey = myKeyPair.private,
                        candidatePartnerPubKeys = listOf(freshBytes),
                        coupleId = coupleId,
                        myKeyId = myPubInfo.keyId,
                        ciphertext = cipherBytes,
                        iv = ivBytes
                    )
                }
            }
        }
        if (decryptedBytes == null) {
            // Do NOT save a failed bubble and do NOT ACK DELIVERED — request automatic E2EE resend instead
            sendResendRequestIfNeeded(coupleId, msgId, myPubInfo.keyId)
            return
        }

        val json = runCatching { JSONObject(String(decryptedBytes, Charsets.UTF_8)) }.getOrNull() ?: return
        val localPhotoPath = if (type == ChatMessageType.PHOTO) {
            val downloaded = runCatching {
                val fileId = json.getString("driveFileId")
                val photoKeyB64 = json.getString("photoKeyB64")
                val photoIvB64 = json.getString("photoIvB64")
                val mimeType = json.optString("mimeType", "image/jpeg")
                DrivePhotoRelay.downloadAndDecryptPhoto(
                    appContext,
                    fileId,
                    photoKeyB64,
                    photoIvB64,
                    msgId,
                    mimeType
                ).absolutePath
            }.getOrNull()
            // Transient photo download failure: do NOT ACK or overwrite as decryptFailed; retry next sync
            if (downloaded.isNullOrBlank()) return
            downloaded
        } else ""

        val message = ChatMessage(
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

        dbHelper.insertOrReplace(coupleId, message)
        if (!isForeground || !isDrawerOpen) {
            CloseByNotifications.showChatAlert(appContext, activePartnerName)
        }
        refreshCurrentState()

        // Acknowledge delivery ONLY after decrypt (+ Drive download) succeeded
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
        dbHelper.deleteMeta(photoRelayMetaKey(msgId))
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
        if (devKeyGuarded) {
            _state.value = _state.value.copy(
                errorMessage = "Tap 'Use here' above to enable live chat on this dev build."
            )
            return
        }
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
        if (devKeyGuarded) {
            _state.value = _state.value.copy(
                errorMessage = "Tap 'Use here' above to enable live chat on this dev build."
            )
            return
        }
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
        dbHelper.setMeta(
            photoRelayMetaKey(msgId),
            JSONObject()
                .put("driveFileId", upload.fileId)
                .put("photoKeyB64", upload.photoKeyB64)
                .put("photoIvB64", upload.photoIvB64)
                .toString()
        )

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
        if (devKeyGuarded) {
            _state.value = _state.value.copy(
                errorMessage = "Tap 'Use here' above to enable live chat on this dev build."
            )
            return
        }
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
        val myDoc = memberSnap.documents.firstOrNull { it.id == myUid }
        val myPubInfo = runCatching { crypto.getOrCreatePublicKeyInfo() }.getOrElse { return }
        if (myDoc != null) {
            val remoteMyKeyId = myDoc.getString("chatKeyId").orEmpty()
            val remoteMyDeviceId = myDoc.getString("chatDeviceId").orEmpty()
            if (isRemoteKeyOwnedByAnotherDevice(remoteMyKeyId, remoteMyDeviceId, myPubInfo.keyId)) {
                devKeyGuarded = true
                return
            }
        }
        devKeyGuarded = false

        val partnerDoc = memberSnap.documents.firstOrNull { it.id != myUid }
        if (partnerDoc != null) {
            partnerUidCached = partnerDoc.id
        }
        partnerPublicKeyB64 = partnerDoc?.getString("chatPublicKey").orEmpty()
        partnerKeyId = partnerDoc?.getString("chatKeyId").orEmpty()
        if (partnerPublicKeyB64.isNotBlank() && partnerKeyId.isNotBlank()) {
            upsertPartnerKeyInRing(coupleId, partnerKeyId, partnerPublicKeyB64)
        }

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

        val signalSnap = runCatching {
            fs.collection("couples").document(coupleId).collection("chatSignals").get().await()
        }.getOrNull() ?: return
        for (doc in signalSnap.documents) {
            val senderUid = doc.getString("senderUid").orEmpty()
            if (senderUid == myUid) continue
            val targetMsgId = doc.getString("targetMsgId").orEmpty()
            val type = doc.getString("type").orEmpty()
            val emoji = doc.getString("emoji").orEmpty()
            val active = doc.getBoolean("active") ?: false
            when (type) {
                "READ" -> dbHelper.updateStatus(targetMsgId, ChatDeliveryStatus.READ)
                "REACTION" -> if (emoji.isNotBlank()) {
                    dbHelper.applyReaction(targetMsgId, emoji, active = active, isMine = false)
                }
                "RESEND_REQUEST" -> handleResendRequest(coupleId, senderUid, targetMsgId, emoji)
            }
            runCatching { doc.reference.delete().await() }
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
            isDevKeyGuarded = devKeyGuarded,
            isDemoMode = isDemo
        )
    }

    companion object {
        private const val DEMO_THREAD_KEY = "demo"
        private const val MAX_PARTNER_KEY_RING_SIZE = 4
        private const val SEVEN_DAYS_MILLIS = 7L * 24L * 60L * 60L * 1000L
        private const val DEMO_SAFETY_CODE = "4821 • 9034 • 1765\n6208 • 3391 • 7540"
    }
}
