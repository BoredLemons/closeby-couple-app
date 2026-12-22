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
import com.closeby.app.data.local.CloseByPreferences
import com.closeby.app.data.model.AppTab
import com.closeby.app.data.model.BusyActivity
import com.closeby.app.data.model.CoupleRoomState
import com.closeby.app.data.model.LightingMode
import com.closeby.app.data.model.MoodType
import com.closeby.app.data.model.PartnerRole
import com.closeby.app.data.model.PhotoSlot
import com.closeby.app.data.model.ReactionType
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
    private var lastHandledEventId: String = ""

    val roomState: StateFlow<CoupleRoomState> = repo.roomStateFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = CoupleRoomState(hasFirebaseConfig = repo.hasFirebaseConfig)
        )

    private val _selectedTab = MutableStateFlow(AppTab.ROOM)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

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
            repo.syncWidgetSnapshot()
            val perms = checkAllPermissions(getApplication())
            if (!perms.allGranted && !repo.wasPermissionsPrompted()) {
                _showPermissionsDialog.value = true
            }
            checkForAppUpdate(silent = true)
        }
        viewModelScope.launch {
            roomState.collect { state ->
                if (state.isPaired || state.isDemoMode) {
                    PartnerActionNotifier.processStateChanges(
                        getApplication(),
                        prefs,
                        state,
                        isAppInForeground = true
                    )
                }
                val event = state.latestEvent ?: return@collect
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
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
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
