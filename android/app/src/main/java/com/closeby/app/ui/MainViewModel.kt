package com.closeby.app.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.closeby.app.BuildConfig
import com.closeby.app.data.auth.GoogleAuthHelper
import com.closeby.app.data.auth.GoogleSignInResult
import com.closeby.app.data.chat.ChatMessage
import com.closeby.app.data.chat.ChatReplyTarget
import com.closeby.app.data.chat.ChatRepository
import com.closeby.app.data.chat.ChatUiState
import com.closeby.app.data.chat.DrivePhotoRelay
import com.closeby.app.data.local.CloseByPreferences
import com.closeby.app.data.model.AlbumReactionType
import com.closeby.app.data.model.AppTab
import com.closeby.app.data.model.BusyActivity
import com.closeby.app.data.model.CoupleRoomState
import com.closeby.app.data.model.DrawGuessCategory
import com.closeby.app.data.model.DrawGuessRound
import com.closeby.app.data.model.DrawGuessStatus
import com.closeby.app.data.model.LightingMode
import com.closeby.app.data.model.MoodEntry
import com.closeby.app.data.model.MoodType
import com.closeby.app.MainActivity
import com.closeby.app.data.model.PartnerRole
import com.closeby.app.data.model.PhotoSlot
import com.closeby.app.data.model.PicDrop
import com.closeby.app.data.model.PicDropCardColor
import com.closeby.app.data.model.CoupleQuizRound
import com.closeby.app.data.model.QuizCategory
import com.closeby.app.data.model.ReactionType
import com.closeby.app.data.quiz.CoupleQuizQuestion
import com.closeby.app.data.repo.CloseByRepository
import com.closeby.app.data.repo.PairingResult
import com.closeby.app.data.update.AppUpdateInfo
import com.closeby.app.data.update.AppUpdater
import com.closeby.app.notifications.CloseByNotifications
import com.closeby.app.notifications.PartnerActionNotifier
import com.closeby.app.ui.permissions.checkAllPermissions
import com.closeby.app.util.DateUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BubbleFeedback(
    val text: String,
    val isPoked: Boolean = false,
    val isHeart: Boolean = false,
    val burstId: Long = System.currentTimeMillis()
)

data class PokeActionState(
    val pokerRole: PartnerRole,
    val targetRole: PartnerRole,
    val burstId: Long = System.currentTimeMillis()
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = CloseByRepository(application)
    private val prefs = CloseByPreferences(application)
    private val chatRepo = ChatRepository(application)
    private var lastHandledEventId: String = ""
    private var lastWidgetSyncSignature: String = ""
    private var pendingPhotoCaption: String = ""
    private var pendingPhotoReply: ChatReplyTarget? = null

    val roomState: StateFlow<CoupleRoomState> = repo.roomStateFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = CoupleRoomState(hasFirebaseConfig = repo.hasFirebaseConfig)
        )

    val chatState: StateFlow<ChatUiState> = chatRepo.state

    private val _isChatDrawerOpen = MutableStateFlow(false)
    val isChatDrawerOpen: StateFlow<Boolean> = _isChatDrawerOpen.asStateFlow()

    private val _selectedTab = MutableStateFlow(AppTab.ROOM)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _openPicDropModal = MutableStateFlow(false)
    val openPicDropModal: StateFlow<Boolean> = _openPicDropModal.asStateFlow()

    private val _openDrawGuessModal = MutableStateFlow(false)
    val openDrawGuessModal: StateFlow<Boolean> = _openDrawGuessModal.asStateFlow()

    private val _openGamesHubModal = MutableStateFlow(false)
    val openGamesHubModal: StateFlow<Boolean> = _openGamesHubModal.asStateFlow()

    private val _openCoupleQuizModal = MutableStateFlow(false)
    val openCoupleQuizModal: StateFlow<Boolean> = _openCoupleQuizModal.asStateFlow()

    private val _hasUnreadPicDrop = MutableStateFlow(false)
    val hasUnreadPicDrop: StateFlow<Boolean> = _hasUnreadPicDrop.asStateFlow()

    private val _olderMoods = MutableStateFlow<List<MoodEntry>>(emptyList())
    val olderMoods: StateFlow<List<MoodEntry>> = _olderMoods.asStateFlow()

    private val _isLoadingOlderMoods = MutableStateFlow(false)
    val isLoadingOlderMoods: StateFlow<Boolean> = _isLoadingOlderMoods.asStateFlow()

    private val _hasMoreOlderMoods = MutableStateFlow(true)
    val hasMoreOlderMoods: StateFlow<Boolean> = _hasMoreOlderMoods.asStateFlow()

    private val _boyBubble = MutableStateFlow<BubbleFeedback?>(null)
    val boyBubble: StateFlow<BubbleFeedback?> = _boyBubble.asStateFlow()

    private val _girlBubble = MutableStateFlow<BubbleFeedback?>(null)
    val girlBubble: StateFlow<BubbleFeedback?> = _girlBubble.asStateFlow()

    private val _activePoke = MutableStateFlow<PokeActionState?>(null)
    val activePoke: StateFlow<PokeActionState?> = _activePoke.asStateFlow()

    private val _catAwake = MutableStateFlow(false)
    val catAwake: StateFlow<Boolean> = _catAwake.asStateFlow()

    private val _catBurstId = MutableStateFlow(0L)
    val catBurstId: StateFlow<Long> = _catBurstId.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _pairingFeedback = MutableStateFlow<String?>(null)
    val pairingFeedback: StateFlow<String?> = _pairingFeedback.asStateFlow()

    private val _showPermissionsDialog = MutableStateFlow(false)
    val showPermissionsDialog: StateFlow<Boolean> = _showPermissionsDialog.asStateFlow()

    private val _availableUpdate = MutableStateFlow<AppUpdateInfo?>(null)
    val availableUpdate: StateFlow<AppUpdateInfo?> = _availableUpdate.asStateFlow()

    private val _updateDownloadProgress = MutableStateFlow(0f)
    val updateDownloadProgress: StateFlow<Float> = _updateDownloadProgress.asStateFlow()

    private val _isDownloadingUpdate = MutableStateFlow(false)
    val isDownloadingUpdate: StateFlow<Boolean> = _isDownloadingUpdate.asStateFlow()

    private val _updateStatusText = MutableStateFlow<String?>(null)
    val updateStatusText: StateFlow<String?> = _updateStatusText.asStateFlow()

    init {
        viewModelScope.launch {
            val perms = checkAllPermissions(getApplication())
            if (!perms.allGranted && !repo.wasPermissionsPrompted()) {
                _showPermissionsDialog.value = true
            }
            checkForAppUpdate(silent = true)
        }
    }

    /**
     * Driven from MainScreen via lifecycle-aware `LaunchedEffect(state)` so we NEVER
     * defeat `SharingStarted.WhileSubscribed(5_000)` in the background and never fire
     * spam notifications on synthetic initialValue emissions.
     */
    fun onForegroundRoomState(state: CoupleRoomState) {
        if (!state.isLoaded) return
        viewModelScope.launch {
            if (state.isPaired || state.isDemoMode) {
                chatRepo.bindSession(state)
                PartnerActionNotifier.processStateChanges(
                    getApplication(),
                    prefs,
                    state,
                    isAppInForeground = true
                )
                val latestDrop = state.picDrops.maxByOrNull { it.createdAtMillis }
                val lastOpened = prefs.settingsFlow.first().lastOpenedPicDropAt
                _hasUnreadPicDrop.value = latestDrop != null &&
                    latestDrop.authorRole != state.myRole &&
                    latestDrop.createdAtMillis > lastOpened

                // Live widget sync when any widget-visible state changes while app is open
                val nextMsId = DateUtils.nextUpcomingMilestone(state.milestones)?.id ?: ""
                val sig = listOf(
                    state.currentPicDrop?.id ?: "",
                    state.lightingMode.name,
                    state.partner.isFree,
                    state.partner.batteryLevel,
                    state.partner.isCharging,
                    state.hasBothLocations,
                    "%.1f".format(state.distanceKm),
                    state.relationshipStartEpochDay,
                    nextMsId,
                    state.me.name,
                    state.partner.name,
                    state.myRole.name
                ).joinToString("|")
                if (sig != lastWidgetSyncSignature) {
                    lastWidgetSyncSignature = sig
                    repo.syncWidgetSnapshot(preloadedState = state)
                }
            }

            val event = state.latestEvent ?: return@launch
            if (event.id.isNotBlank() && event.id != lastHandledEventId) {
                lastHandledEventId = event.id
                val isIncomingFromPartner = event.fromUid != state.me.uid &&
                    event.fromRole != state.myRole
                if (isIncomingFromPartner) {
                    val targetRole = state.myRole
                    val text = when (event.type) {
                        ReactionType.POKE -> "${event.fromName} poked you! 👉"
                        ReactionType.HEART -> "${event.fromName} sent a heart! 💖"
                    }
                    if (event.type == ReactionType.POKE) {
                        triggerPokeAnim(pokerRole = event.fromRole, targetRole = targetRole)
                    }
                    showBubble(
                        targetRole,
                        text,
                        isPoked = event.type == ReactionType.POKE,
                        isHeart = event.type == ReactionType.HEART
                    )
                    if (_selectedTab.value != AppTab.ROOM) {
                        when (event.type) {
                            ReactionType.POKE -> CloseByNotifications.showPokeAlert(getApplication(), event.fromName)
                            ReactionType.HEART -> CloseByNotifications.showHeartAlert(getApplication(), event.fromName)
                        }
                    }
                }
            }
        }
    }

    fun switchDemoPov() {
        if (!BuildConfig.ENABLE_DEMO_MODE) return
        viewModelScope.launch {
            repo.switchDemoPov()
            val nextRole = roomState.value.myRole.opposite
            val label = if (nextRole == PartnerRole.BOY) "Boy" else "Girl"
            showToast("Switched Demo POV to $label ⇄")
        }
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun handleLaunchIntent(tabKey: String?, modalKey: String?) {
        if (tabKey != null) {
            _selectedTab.value = AppTab.fromRouteKey(tabKey)
        }
        when (modalKey) {
            MainActivity.MODAL_PIC_DROP -> {
                _selectedTab.value = AppTab.ROOM
                openPicDrop()
            }
            MainActivity.MODAL_DRAW_GUESS -> {
                _selectedTab.value = AppTab.US
                openDrawGuess()
            }
            MainActivity.MODAL_COUPLE_QUIZ -> {
                _selectedTab.value = AppTab.US
                openCoupleQuiz()
            }
            MainActivity.MODAL_CHAT -> {
                openChatDrawer()
            }
        }
    }

    fun openChatDrawer() {
        _isChatDrawerOpen.value = true
        chatRepo.setDrawerOpen(true)
    }

    fun closeChatDrawer() {
        _isChatDrawerOpen.value = false
        chatRepo.setDrawerOpen(false)
    }

    fun sendChatText(text: String, replyTarget: ChatReplyTarget?) {
        viewModelScope.launch {
            chatRepo.sendTextMessage(text, replyTarget)
        }
    }

    fun setChatPendingPhoto(uri: Uri?) {
        chatRepo.setPendingPhotoUri(uri)
    }

    fun sendChatPhoto(uri: Uri, caption: String, replyTarget: ChatReplyTarget?) {
        pendingPhotoCaption = caption
        pendingPhotoReply = replyTarget
        viewModelScope.launch {
            chatRepo.sendPhotoMessage(uri, caption, replyTarget)
        }
    }

    fun onChatDriveAuthResult(data: android.content.Intent?) {
        val pendingUri = chatState.value.pendingPhotoUri
        val retryMsgId = chatRepo.consumePendingRetryMessageId()
        chatRepo.clearDriveConsentIntent()
        val token = DrivePhotoRelay.extractTokenFromIntent(getApplication(), data)
        if (token.isNullOrBlank()) {
            showToast("Google Drive permission is needed to send original photos.")
            return
        }
        if (retryMsgId != null) {
            viewModelScope.launch {
                chatRepo.retryFailedMessage(retryMsgId, providedDriveToken = token)
            }
        } else if (pendingUri != null) {
            viewModelScope.launch {
                chatRepo.sendPhotoMessage(
                    uri = pendingUri,
                    caption = pendingPhotoCaption,
                    replyTarget = pendingPhotoReply,
                    providedDriveToken = token
                )
            }
        }
    }

    fun retryChatMessage(messageId: String) {
        viewModelScope.launch {
            chatRepo.retryFailedMessage(messageId)
        }
    }

    fun clearChatDriveConsentIntent() {
        chatRepo.clearDriveConsentIntent()
    }

    fun clearChatError() {
        chatRepo.clearError()
    }

    fun toggleChatReaction(messageId: String, emoji: String) {
        viewModelScope.launch {
            chatRepo.toggleReaction(messageId, emoji)
        }
    }

    fun deleteChatMessageForMe(messageId: String) {
        viewModelScope.launch {
            chatRepo.deleteMessageForMe(messageId)
            showToast("Deleted on this device")
        }
    }

    fun saveChatPhotoToGallery(message: ChatMessage) {
        viewModelScope.launch {
            val ok = chatRepo.savePhotoToGallery(message)
            showToast(if (ok) "Saved original to Gallery" else "Could not save photo")
        }
    }

    fun takeOverChatOnThisDevice() {
        viewModelScope.launch {
            chatRepo.takeOverChatOnThisDevice()
            showToast("Live chat enabled on this device")
        }
    }

    override fun onCleared() {
        chatRepo.stopListeners()
        super.onCleared()
    }

    fun openDrawGuess() {
        _openGamesHubModal.value = false
        _openDrawGuessModal.value = true
    }

    fun closeDrawGuess() {
        _openDrawGuessModal.value = false
    }

    fun openGamesHub() {
        _openGamesHubModal.value = true
    }

    fun closeGamesHub() {
        _openGamesHubModal.value = false
    }

    fun openCoupleQuiz() {
        _openGamesHubModal.value = false
        _openCoupleQuizModal.value = true
    }

    fun closeCoupleQuiz() {
        _openCoupleQuizModal.value = false
    }

    fun startCoupleQuizRound(question: CoupleQuizQuestion, answer: String) {
        viewModelScope.launch {
            repo.startQuizRound(question, answer)
                .onSuccess { showToast("Question sent! Waiting to reveal ✨") }
                .onFailure { e -> showToast(e.message ?: "Failed to send question") }
        }
    }

    fun submitCoupleQuizAnswer(round: CoupleQuizRound, answer: String) {
        viewModelScope.launch {
            repo.submitQuizAnswer(round, answer)
                .onSuccess { isMatch ->
                    showToast(if (isMatch) "It's a match! ✨" else "Answers revealed!")
                }
                .onFailure { e -> showToast(e.message ?: "Failed to submit answer") }
        }
    }

    fun deleteCoupleQuizRound(roundId: String) {
        viewModelScope.launch {
            repo.deleteQuizRound(roundId)
                .onSuccess { showToast("Quiz round deleted") }
                .onFailure { e -> showToast(e.message ?: "Failed to delete round") }
        }
    }

    fun resetCoupleQuizCategory(category: QuizCategory?) {
        viewModelScope.launch {
            repo.resetQuizCategoryProgress(category)
                .onSuccess {
                    val name = category?.label ?: "all quizzes"
                    showToast("Reset progress for $name!")
                }
                .onFailure { e -> showToast(e.message ?: "Failed to reset deck") }
        }
    }

    fun createDrawGuessRound(
        jpegBytes: ByteArray,
        answer: String,
        category: DrawGuessCategory,
        hints: List<String>
    ) {
        viewModelScope.launch {
            repo.createDrawGuessRound(jpegBytes, answer, category, hints)
                .onSuccess { showToast("Drawing sent! Waiting for guess 🎨") }
                .onFailure { e -> showToast(e.message ?: "Failed to send drawing") }
        }
    }

    fun submitDrawGuess(round: DrawGuessRound, guess: String) {
        viewModelScope.launch {
            repo.submitDrawGuess(round, guess)
                .onSuccess { status ->
                    when (status) {
                        DrawGuessStatus.WON -> showToast("Correct! You guessed it! 🎉")
                        DrawGuessStatus.LOST -> showToast("Out of guesses! Answer: ${round.answer}")
                        DrawGuessStatus.ACTIVE -> showToast("Not quite — try again!")
                    }
                }
                .onFailure { e -> showToast(e.message ?: "Failed to submit guess") }
        }
    }

    fun deleteDrawGuessRound(roundId: String) {
        viewModelScope.launch {
            repo.deleteDrawGuessRound(roundId)
                .onSuccess { showToast("Drawing deleted") }
                .onFailure { e -> showToast(e.message ?: "Failed to delete drawing") }
        }
    }

    fun toggleAlbumReaction(itemId: String, type: AlbumReactionType) {
        viewModelScope.launch {
            repo.toggleAlbumReaction(itemId, type)
                .onFailure { e -> showToast(e.message ?: "Failed to react") }
        }
    }

    fun openPicDrop() {
        _openPicDropModal.value = true
        _hasUnreadPicDrop.value = false
        val latestAt = roomState.value.picDrops.maxOfOrNull { it.createdAtMillis } ?: 0L
        if (latestAt > 0L) {
            viewModelScope.launch { prefs.markPicDropOpened(latestAt) }
        }
    }

    fun closePicDrop() {
        _openPicDropModal.value = false
        val latestAt = roomState.value.picDrops.maxOfOrNull { it.createdAtMillis } ?: 0L
        if (latestAt > 0L) {
            viewModelScope.launch { prefs.markPicDropOpened(latestAt) }
        }
        _hasUnreadPicDrop.value = false
    }

    fun postPicDropPhoto(jpegBytes: ByteArray, caption: String) {
        viewModelScope.launch {
            repo.postPicDropPhoto(jpegBytes, caption)
                .onSuccess { showToast("Photo dropped! 📷") }
                .onFailure { e -> showToast(e.message ?: "Failed to drop photo") }
        }
    }

    fun postPicDropSketch(jpegBytes: ByteArray, caption: String) {
        viewModelScope.launch {
            repo.postPicDropSketch(jpegBytes, caption)
                .onSuccess { showToast("Sketch dropped! ✏️") }
                .onFailure { e -> showToast(e.message ?: "Failed to drop sketch") }
        }
    }

    fun postPicDropNote(text: String, cardColor: PicDropCardColor) {
        viewModelScope.launch {
            repo.postPicDropNote(text, cardColor)
                .onSuccess { showToast("Note dropped! 📝") }
                .onFailure { e -> showToast(e.message ?: "Failed to drop note") }
        }
    }

    fun deletePicDrop(dropId: String) {
        viewModelScope.launch {
            repo.deletePicDrop(dropId)
                .onSuccess { showToast("Drop deleted") }
                .onFailure { e -> showToast(e.message ?: "Failed to delete drop") }
        }
    }

    fun clearRoomPhoto(slot: PhotoSlot) {
        viewModelScope.launch {
            repo.clearRoomPhoto(slot)
                .onSuccess { showToast("${slot.label} cleared") }
                .onFailure { e -> showToast(e.message ?: "Failed to clear photo") }
        }
    }

    fun clearLatteArtPhoto() {
        viewModelScope.launch {
            repo.clearLatteArtPhoto()
                .onSuccess { showToast("Today's Pour cleared") }
                .onFailure { e -> showToast(e.message ?: "Failed to clear photo") }
        }
    }

    fun removeMoodPhoto(entry: MoodEntry, imageIndex: Int) {
        viewModelScope.launch {
            repo.removeMoodPhoto(entry, imageIndex)
                .onSuccess {
                    // Keep olderMoods cache in sync if this entry came from pagination
                    _olderMoods.value = _olderMoods.value.map { old ->
                        if (old.dateKey == entry.dateKey && old.uid == entry.uid) {
                            val updated = old.allImages.toMutableList().apply {
                                if (imageIndex in indices) removeAt(imageIndex)
                            }
                            old.copy(
                                imageBase64 = updated.firstOrNull() ?: "",
                                imagesBase64 = updated
                            )
                        } else old
                    }
                    showToast("Mood photo deleted")
                }
                .onFailure { e -> showToast(e.message ?: "Failed to delete mood photo") }
        }
    }

    fun loadMoreAlbumMoods() {
        if (_isLoadingOlderMoods.value || !_hasMoreOlderMoods.value) return
        val combined = (roomState.value.moods + _olderMoods.value)
        val oldestDateKey = combined.minOfOrNull { it.dateKey } ?: return
        viewModelScope.launch {
            _isLoadingOlderMoods.value = true
            val fetched = repo.loadOlderMoods(oldestDateKey)
            if (fetched.isEmpty()) {
                _hasMoreOlderMoods.value = false
            } else {
                val merged = (_olderMoods.value + fetched).distinctBy { "${it.dateKey}_${it.uid}" }
                _olderMoods.value = merged
                if (fetched.size < 90) _hasMoreOlderMoods.value = false
            }
            _isLoadingOlderMoods.value = false
        }
    }

    fun openPermissionsDialog() {
        _showPermissionsDialog.value = true
    }

    fun dismissPermissionsDialog() {
        _showPermissionsDialog.value = false
        viewModelScope.launch { repo.setPermissionsPrompted(true) }
    }

    fun toggleLightingMode() {
        val next = if (roomState.value.lightingMode == LightingMode.DAY) {
            LightingMode.NIGHT
        } else {
            LightingMode.DAY
        }
        PartnerActionNotifier.markLocalLightingToggle()
        viewModelScope.launch { repo.setLightingMode(next) }
    }

    fun saveFridgeNote(text: String) {
        viewModelScope.launch {
            repo.updateFridgeNote(text)
            showToast("Fridge note pinned!")
        }
    }

    fun uploadLatteArt(uri: Uri, caption: String) {
        viewModelScope.launch {
            repo.uploadLatteArt(uri, caption)
                .onSuccess { showToast("Latte art placed on the café counter! ☕") }
                .onFailure { e -> showToast(e.message ?: "Failed to upload latte art") }
        }
    }

    fun uploadCroppedLatteArt(jpegBytes: ByteArray, caption: String) {
        viewModelScope.launch {
            repo.uploadLatteArtBytes(jpegBytes, caption)
                .onSuccess { showToast("Latte art placed on the café counter! ☕") }
                .onFailure { e -> showToast(e.message ?: "Failed to upload latte art") }
        }
    }

    fun saveLatteArtCaption(caption: String) {
        viewModelScope.launch {
            repo.updateLatteArtCaption(caption)
                .onSuccess { showToast("Caption saved! ☕") }
                .onFailure { e -> showToast(e.message ?: "Failed to save caption") }
        }
    }

    fun saveLatteArtComment(comment: String) {
        viewModelScope.launch {
            repo.updateLatteArtComment(comment)
                .onSuccess { showToast("Café note saved! 📝") }
                .onFailure { e -> showToast(e.message ?: "Failed to save note") }
        }
    }

    fun saveMyMood(
        dateKey: String,
        mood: MoodType,
        reason: String,
        imagesBase64: List<String> = emptyList()
    ) {
        viewModelScope.launch {
            repo.saveMyMood(dateKey, mood, reason, imagesBase64)
                .onSuccess { showToast("${mood.emoji} Mood saved!") }
                .onFailure { e -> showToast(e.message ?: "Failed to save mood") }
        }
    }

    fun uploadRoomPhoto(slot: PhotoSlot, jpegBytes: ByteArray, caption: String) {
        viewModelScope.launch {
            repo.saveRoomPhotoBytes(slot, jpegBytes, caption)
                .onSuccess { showToast("${slot.label} updated! 🖼️") }
                .onFailure { e -> showToast(e.message ?: "Failed to save photo") }
        }
    }

    fun saveRoomPhotoCaption(slot: PhotoSlot, caption: String) {
        viewModelScope.launch {
            repo.updateRoomPhotoCaption(slot, caption)
                .onSuccess { showToast("Caption saved! ✨") }
                .onFailure { e -> showToast(e.message ?: "Failed to save caption") }
        }
    }

    fun sendReaction(type: ReactionType, targetRole: PartnerRole) {
        val myRole = roomState.value.myRole
        if (targetRole == myRole) {
            showToast("Tap your partner to send pokes or hearts!")
            return
        }
        when (type) {
            ReactionType.POKE -> {
                triggerPokeAnim(pokerRole = myRole, targetRole = targetRole)
                showBubble(targetRole, "Hey! Stop poking 😆", isPoked = true, isHeart = false)
            }
            ReactionType.HEART -> {
                showBubble(targetRole, "Love you! 💖", isPoked = false, isHeart = true)
            }
        }
        viewModelScope.launch { repo.sendReaction(type, targetRole) }
    }

    fun setMyStatus(isFree: Boolean, busyActivity: BusyActivity) {
        val myRole = roomState.value.myRole
        val finalActivity = if (isFree) BusyActivity.NONE else BusyActivity.LAPTOP
        viewModelScope.launch {
            repo.setMyStatus(isFree, finalActivity)
            val label = when {
                isFree -> "Free to hang! ☕"
                myRole == PartnerRole.GIRL -> "Working at the café ☕"
                else -> "Working on laptop 💻"
            }
            showBubble(myRole, label)
        }
    }

    fun toggleDemoPartnerStatus() {
        viewModelScope.launch {
            repo.toggleDemoPartnerStatus()
            val p = roomState.value.partner
            val busyLabel = if (p.role == PartnerRole.GIRL) "Working at the café ☕" else "Working on laptop 💻"
            showBubble(p.role, if (!p.isFree) "Free to hang! ☕" else busyLabel)
        }
    }

    fun tapCat() {
        _catAwake.value = true
        _catBurstId.value = System.currentTimeMillis()
        viewModelScope.launch {
            delay(3600)
            _catAwake.value = false
        }
    }

    fun refreshLocationAndBattery() {
        viewModelScope.launch {
            repo.refreshMyTelemetry()
            showToast("Location & battery updated")
        }
    }

    fun addMilestone(title: String, targetEpochDay: Long, icon: String) {
        viewModelScope.launch {
            repo.addMilestone(title, targetEpochDay, icon)
            showToast("Milestone saved to widget!")
        }
    }

    fun deleteMilestone(id: String) {
        viewModelScope.launch {
            repo.deleteMilestone(id)
        }
    }

    fun setCurrentPicDrop(drop: PicDrop) {
        viewModelScope.launch {
            repo.setCurrentPicDrop(drop)
                .onSuccess { showToast("Updated Pic Drop widget!") }
                .onFailure { showToast(it.message ?: "Could not update Pic Drop widget") }
        }
    }

    fun updateRelationshipStart(epochDay: Long) {
        viewModelScope.launch {
            repo.setRelationshipStartEpochDay(epochDay)
            showToast("Days together updated (${DateUtils.daysTogether(epochDay)} days)")
        }
    }

    fun updateMyIdentity(myRole: PartnerRole, myName: String) {
        viewModelScope.launch {
            repo.setMyIdentity(myRole, myName)
            showToast("Profile updated!")
        }
    }

    fun signInWithGoogle(activityContext: Context) {
        viewModelScope.launch {
            when (val res = GoogleAuthHelper.signInWithGoogle(activityContext)) {
                is GoogleSignInResult.Success -> {
                    repo.onGoogleSignedIn(res.user)
                    _pairingFeedback.value = "Signed in as ${res.user.email ?: res.user.displayName ?: "Google user"}"
                }
                is GoogleSignInResult.Error -> {
                    _pairingFeedback.value = res.message
                }
            }
        }
    }

    fun signOutGoogle(context: Context) {
        viewModelScope.launch {
            repo.signOutGoogle()
            _pairingFeedback.value = "Signed out of Google account"
        }
    }

    fun unpairRoom() {
        viewModelScope.launch {
            repo.unpairRoom()
            _pairingFeedback.value = "Disconnected from room. Enter or generate a new code."
        }
    }

    fun createPairingCode() {
        viewModelScope.launch {
            when (val res = repo.createPairingCode()) {
                is PairingResult.Success -> _pairingFeedback.value = "Share code ${res.code} with your partner!"
                is PairingResult.Error -> _pairingFeedback.value = res.message
            }
        }
    }

    fun joinPairingCode(code: String) {
        viewModelScope.launch {
            when (val res = repo.joinPairingCode(code)) {
                is PairingResult.Success -> _pairingFeedback.value = "Paired with code ${res.code}!"
                is PairingResult.Error -> _pairingFeedback.value = res.message
            }
        }
    }

    fun toggleDemoMode(forced: Boolean) {
        viewModelScope.launch {
            repo.setDemoModeForced(forced)
        }
    }

    fun simulatePartnerPoke() {
        viewModelScope.launch {
            repo.simulatePartnerPoke()
            val partner = roomState.value.partner
            triggerPokeAnim(pokerRole = partner.role, targetRole = roomState.value.myRole)
            showBubble(
                roomState.value.myRole,
                "${partner.name} poked you! 👉",
                isPoked = true,
                isHeart = false
            )
            CloseByNotifications.showPokeAlert(getApplication(), partner.name)
            showToast("Sent test Poke notification!")
        }
    }

    fun simulatePartnerHeart() {
        val partner = roomState.value.partner
        CloseByNotifications.showHeartAlert(getApplication(), partner.name)
        showBubble(roomState.value.myRole, "${partner.name} sent a heart! 💖", isHeart = true)
        showToast("Sent test Heart notification!")
    }

    fun simulatePartnerFridgeNote() {
        val partner = roomState.value.partner
        CloseByNotifications.showFridgeNoteAlert(getApplication(), partner.name, "Picking up iced lattes on my way home! ☕")
        showToast("Sent test Fridge Note notification!")
    }

    fun simulatePartnerLattePhoto() {
        val partner = roomState.value.partner
        CloseByNotifications.showLatteArtPhotoAlert(getApplication(), partner.name, "Morning rosetta pour just for you!")
        showToast("Sent test Today's Pour notification!")
    }

    fun simulatePartnerLatteComment() {
        val partner = roomState.value.partner
        CloseByNotifications.showLatteArtCommentAlert(getApplication(), partner.name, "That heart foam looks adorable! 💛")
        showToast("Sent test Café Note notification!")
    }

    fun simulatePartnerLighting() {
        val nextIsNight = roomState.value.lightingMode == LightingMode.DAY
        CloseByNotifications.showLightingChangedAlert(getApplication(), nextIsNight)
        showToast("Sent test Day/Night notification!")
    }

    fun simulatePartnerMood() {
        val partner = roomState.value.partner
        CloseByNotifications.showMoodLoggedAlert(getApplication(), partner.name, "💖", "Loved", "Missing you today!")
        showToast("Sent test Mood Log notification!")
    }

    fun simulateLowBattery() {
        viewModelScope.launch {
            repo.simulateLowBattery()
            CloseByNotifications.showLowBatteryAlert(
                getApplication(),
                roomState.value.partner.name,
                15
            )
            showToast("Low battery (15%) alert triggered!")
        }
    }

    fun resetDemoBattery() {
        viewModelScope.launch {
            repo.resetDemoBattery()
            showToast("Partner battery reset to 78%")
        }
    }

    fun showToast(message: String) {
        _toastMessage.value = message
        viewModelScope.launch {
            delay(2500)
            if (_toastMessage.value == message) {
                _toastMessage.value = null
            }
        }
    }

    fun clearPairingFeedback() {
        _pairingFeedback.value = null
    }

    fun checkForAppUpdate(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) showToast("Checking for updates...")
            val info = AppUpdater.checkForUpdate()
            if (info != null) {
                _updateStatusText.value = null
                _updateDownloadProgress.value = 0f
                _availableUpdate.value = info
            } else if (!silent) {
                showToast("You're up to date (v${BuildConfig.VERSION_NAME})!")
            }
        }
    }

    fun dismissUpdateDialog() {
        if (!_isDownloadingUpdate.value) {
            _availableUpdate.value = null
            _updateStatusText.value = null
            _updateDownloadProgress.value = 0f
        }
    }

    fun startDownloadAndInstall(context: Context) {
        val info = _availableUpdate.value ?: return
        if (_isDownloadingUpdate.value) return
        if (!AppUpdater.canInstallPackages(context)) {
            _updateStatusText.value = "Allow 'Install unknown apps' for CloseBy, then tap Update Now again."
            AppUpdater.openUnknownSourcesSettings(context)
            return
        }
        viewModelScope.launch {
            _isDownloadingUpdate.value = true
            _updateDownloadProgress.value = 0f
            _updateStatusText.value = "Downloading v${info.versionName}..."
            runCatching {
                val apkFile = AppUpdater.downloadApk(context, info.apkUrl) { progress ->
                    _updateDownloadProgress.value = progress
                }
                _updateStatusText.value = "Opening installer..."
                AppUpdater.launchApkInstaller(context, apkFile)
            }.onFailure { e ->
                _updateStatusText.value = e.message ?: "Update failed. Try again."
            }
            _isDownloadingUpdate.value = false
        }
    }

    private fun triggerPokeAnim(pokerRole: PartnerRole, targetRole: PartnerRole) {
        val state = PokeActionState(pokerRole = pokerRole, targetRole = targetRole)
        _activePoke.value = state
        viewModelScope.launch {
            delay(1100)
            if (_activePoke.value?.burstId == state.burstId) {
                _activePoke.value = null
            }
        }
    }

    private fun showBubble(
        role: PartnerRole,
        text: String,
        isPoked: Boolean = false,
        isHeart: Boolean = false
    ) {
        val feedback = BubbleFeedback(text = text, isPoked = isPoked, isHeart = isHeart)
        if (role == PartnerRole.BOY) {
            _boyBubble.value = feedback
            viewModelScope.launch {
                delay(2800)
                if (_boyBubble.value?.burstId == feedback.burstId) {
                    _boyBubble.value = null
                }
            }
        } else {
            _girlBubble.value = feedback
            viewModelScope.launch {
                delay(2800)
                if (_girlBubble.value?.burstId == feedback.burstId) {
                    _girlBubble.value = null
                }
            }
        }
    }
}
