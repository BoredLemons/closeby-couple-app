package com.closeby.app.ui

import android.app.DatePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.material3.LinearProgressIndicator
import com.closeby.app.BuildConfig
import com.closeby.app.data.update.AppUpdateInfo
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.closeby.app.data.model.AppTab
import com.closeby.app.data.model.CoupleRoomState
import com.closeby.app.data.model.DrawGuessStatus
import com.closeby.app.data.model.PartnerRole
import com.closeby.app.data.model.QuizRoundStatus
import com.closeby.app.ui.auth.FrontDoorLoginScreen
import com.closeby.app.ui.chat.ChatDrawerOverlay
import com.closeby.app.ui.chat.ChatPullTab
import com.closeby.app.ui.location.LocationScreen
import com.closeby.app.ui.permissions.PermissionsSetupDialog
import com.closeby.app.ui.room.LatteArtCommentDialog
import com.closeby.app.ui.room.LatteArtPhotoDialog
import com.closeby.app.ui.room.MoodCalendarDialog
import com.closeby.app.ui.room.PicDropDialog
import com.closeby.app.ui.room.PolaroidsGalleryDialog
import com.closeby.app.ui.room.RoomScreen
import com.closeby.app.ui.room.ShelfFrameDialog
import com.closeby.app.ui.theme.ClayAvatarBadge
import com.closeby.app.ui.theme.ClayCard
import com.closeby.app.ui.theme.ClayIconButton
import com.closeby.app.ui.theme.ClayPill
import com.closeby.app.ui.theme.ClayPrimaryButton
import com.closeby.app.ui.theme.CloseByTheme
import com.closeby.app.ui.theme.CloseByThemeProvider
import com.closeby.app.ui.theme.CloseByType
import com.closeby.app.ui.theme.FloatingClayNavBar
import com.closeby.app.ui.us.AlbumsDialog
import com.closeby.app.ui.us.CoupleQuizDialog
import com.closeby.app.ui.us.DrawGuessDialog
import com.closeby.app.ui.us.PlayGamesHubDialog
import com.closeby.app.ui.us.UsScreen
import com.closeby.app.util.DateUtils
import com.closeby.app.util.PairingCodeUtils
import java.time.LocalDate

@Composable
fun MainScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val state by viewModel.roomState.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val boyBubble by viewModel.boyBubble.collectAsStateWithLifecycle()
    val girlBubble by viewModel.girlBubble.collectAsStateWithLifecycle()
    val activePoke by viewModel.activePoke.collectAsStateWithLifecycle()
    val catAwake by viewModel.catAwake.collectAsStateWithLifecycle()
    val catBurstId by viewModel.catBurstId.collectAsStateWithLifecycle()
    val toast by viewModel.toastMessage.collectAsStateWithLifecycle()
    val pairingFeedback by viewModel.pairingFeedback.collectAsStateWithLifecycle()
    val showPermissions by viewModel.showPermissionsDialog.collectAsStateWithLifecycle()
    val availableUpdate by viewModel.availableUpdate.collectAsStateWithLifecycle()
    val updateProgress by viewModel.updateDownloadProgress.collectAsStateWithLifecycle()
    val isDownloadingUpdate by viewModel.isDownloadingUpdate.collectAsStateWithLifecycle()
    val updateStatusText by viewModel.updateStatusText.collectAsStateWithLifecycle()
    val openPicDropModal by viewModel.openPicDropModal.collectAsStateWithLifecycle()
    val openDrawGuessModal by viewModel.openDrawGuessModal.collectAsStateWithLifecycle()
    val openGamesHubModal by viewModel.openGamesHubModal.collectAsStateWithLifecycle()
    val openCoupleQuizModal by viewModel.openCoupleQuizModal.collectAsStateWithLifecycle()
    val hasUnreadPicDrop by viewModel.hasUnreadPicDrop.collectAsStateWithLifecycle()
    val hasPendingGameTurn = state.drawGuessRounds.any {
        it.status == DrawGuessStatus.ACTIVE && it.drawerRole != state.myRole
    } || state.quizRounds.any {
        it.status == QuizRoundStatus.WAITING_FOR_PARTNER && it.starterRole != state.myRole
    }
    val olderMoods by viewModel.olderMoods.collectAsStateWithLifecycle()
    val isLoadingOlderMoods by viewModel.isLoadingOlderMoods.collectAsStateWithLifecycle()
    val hasMoreOlderMoods by viewModel.hasMoreOlderMoods.collectAsStateWithLifecycle()
    val chatState by viewModel.chatState.collectAsStateWithLifecycle()
    val isChatDrawerOpen by viewModel.isChatDrawerOpen.collectAsStateWithLifecycle()

    LaunchedEffect(state) {
        viewModel.onForegroundRoomState(state)
    }

    var showFridgeModal by remember { mutableStateOf(false) }
    var showCalendarModal by remember { mutableStateOf(false) }
    var showPolaroidsModal by remember { mutableStateOf(false) }
    var showShelfFrameModal by remember { mutableStateOf(false) }
    var showLatteArtPhotoModal by remember { mutableStateOf(false) }
    var showLatteArtNoteModal by remember { mutableStateOf(false) }
    var showAddMilestoneModal by remember { mutableStateOf(false) }
    var showAlbumsModal by remember { mutableStateOf(false) }
    var showSettingsModal by remember { mutableStateOf(false) }

    // Strict Startup Front Door Gate: require Google Sign-In AND pairing before entering the room
    val needsFrontDoorGate = state.hasFirebaseConfig &&
        (!state.isSignedInWithGoogle || !state.isPaired)

    CloseByThemeProvider(lightingMode = state.lightingMode) {
        val colors = CloseByTheme.colors

        if (needsFrontDoorGate) {
            FrontDoorLoginScreen(
                state = state,
                feedback = pairingFeedback,
                onToggleLighting = viewModel::toggleLightingMode,
                onSignInGoogle = { viewModel.signInWithGoogle(context) },
                onSaveProfile = viewModel::updateMyIdentity,
                onCreateCode = viewModel::createPairingCode,
                onJoinCode = viewModel::joinPairingCode,
                onSignOutGoogle = { viewModel.signOutGoogle(context) }
            )
            return@CloseByThemeProvider
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bg)
        ) {
            // Full-bleed tab content behind the unified floating 3D clay nav capsule & status bar
            Box(modifier = Modifier.fillMaxSize()) {
                when (selectedTab) {
                    AppTab.ROOM -> RoomScreen(
                        state = state,
                        boyBubble = boyBubble,
                        girlBubble = girlBubble,
                        activePoke = activePoke,
                        catAwake = catAwake,
                        catBurstId = catBurstId,
                        onOpenMilestones = { viewModel.selectTab(AppTab.US) },
                        onOpenMap = { viewModel.selectTab(AppTab.LOCATION) },
                        onOpenFridge = { showFridgeModal = true },
                        onOpenCalendar = { showCalendarModal = true },
                        onOpenPolaroids = { showPolaroidsModal = true },
                        onOpenShelfFrame = { showShelfFrameModal = true },
                        onOpenPicDrop = viewModel::openPicDrop,
                        hasUnreadPicDrop = hasUnreadPicDrop,
                        onOpenGamesHub = viewModel::openGamesHub,
                        hasPendingGameTurn = hasPendingGameTurn,
                        onOpenLatteArtPhoto = { showLatteArtPhotoModal = true },
                        onOpenLatteArtNote = { showLatteArtNoteModal = true },
                        onOpenSettings = { showSettingsModal = true },
                        onToggleLighting = { viewModel.toggleLightingMode() },
                        onReaction = viewModel::sendReaction,
                        onSetMyStatus = viewModel::setMyStatus,
                        onTapCat = viewModel::tapCat,
                        onSwitchDemoPov = viewModel::switchDemoPov,
                        onComingSoon = viewModel::showToast
                    )

                    AppTab.LOCATION -> LocationScreen(
                        state = state,
                        onRefresh = viewModel::refreshLocationAndBattery
                    )

                    AppTab.US -> UsScreen(
                        state = state,
                        onOpenAlbums = { showAlbumsModal = true },
                        onOpenGamesHub = viewModel::openGamesHub,
                        onOpenDrawGuess = viewModel::openDrawGuess,
                        onOpenCoupleQuiz = viewModel::openCoupleQuiz,
                        onOpenAddMilestone = { showAddMilestoneModal = true },
                        onDeleteMilestone = viewModel::deleteMilestone,
                        onUpdateStartDate = viewModel::updateRelationshipStart,
                        onOpenPairingSettings = { showSettingsModal = true },
                        onSimulatePoke = viewModel::simulatePartnerPoke,
                        onSimulateHeart = viewModel::simulatePartnerHeart,
                        onSimulateFridgeNote = viewModel::simulatePartnerFridgeNote,
                        onSimulateLattePhoto = viewModel::simulatePartnerLattePhoto,
                        onSimulateLatteComment = viewModel::simulatePartnerLatteComment,
                        onSimulateLighting = viewModel::simulatePartnerLighting,
                        onSimulateMood = viewModel::simulatePartnerMood,
                        onSimulateLowBattery = viewModel::simulateLowBattery,
                        onResetDemoBattery = viewModel::resetDemoBattery,
                        onTogglePartnerStatus = viewModel::toggleDemoPartnerStatus,
                        onSwitchDemoPov = viewModel::switchDemoPov
                    )
                }
            }

            // Unified single-theme 3D sculpted clay floating bottom nav bar
            FloatingClayNavBar(
                selectedTab = selectedTab,
                onSelectTab = viewModel::selectTab,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 14.dp)
            )

            // Tap-only right-edge pull-tab for Private E2EE Chat across all 3 tabs
            if (!isChatDrawerOpen) {
                ChatPullTab(
                    unreadCount = chatState.unreadCount,
                    onClick = viewModel::openChatDrawer,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }

            // Cozy Toast Pill positioned near top so it never overlaps Location card or nav bar
            AnimatedVisibility(
                visible = toast != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 68.dp)
            ) {
                ClayPill(
                    containerColor = colors.text,
                    borderColor = colors.text,
                    lipColor = colors.text
                ) {
                    Text(
                        text = toast ?: "",
                        color = colors.surface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                    )
                }
            }

            if (showPermissions && !needsFrontDoorGate) {
                PermissionsSetupDialog(
                    onDismiss = viewModel::dismissPermissionsDialog,
                    onLocationGranted = viewModel::refreshLocationAndBattery
                )
            }

            if (showFridgeModal) {
                FridgeNoteDialog(
                    state = state,
                    onDismiss = { showFridgeModal = false },
                    onSave = { text ->
                        viewModel.saveFridgeNote(text)
                        showFridgeModal = false
                    }
                )
            }

            if (showCalendarModal) {
                MoodCalendarDialog(
                    state = state,
                    onDismiss = { showCalendarModal = false },
                    onSaveMood = viewModel::saveMyMood
                )
            }

            if (showPolaroidsModal) {
                PolaroidsGalleryDialog(
                    state = state,
                    onDismiss = { showPolaroidsModal = false },
                    onUploadPhoto = viewModel::uploadRoomPhoto,
                    onSaveCaption = viewModel::saveRoomPhotoCaption,
                    onClearPhoto = viewModel::clearRoomPhoto
                )
            }

            if (showShelfFrameModal) {
                ShelfFrameDialog(
                    state = state,
                    onDismiss = { showShelfFrameModal = false },
                    onUploadPhoto = viewModel::uploadRoomPhoto,
                    onSaveCaption = viewModel::saveRoomPhotoCaption,
                    onClearPhoto = viewModel::clearRoomPhoto
                )
            }

            if (openPicDropModal) {
                PicDropDialog(
                    state = state,
                    onDismiss = viewModel::closePicDrop,
                    onPostPhoto = viewModel::postPicDropPhoto,
                    onPostSketch = viewModel::postPicDropSketch,
                    onPostNote = viewModel::postPicDropNote,
                    onDeleteDrop = viewModel::deletePicDrop,
                    onSetCurrentDrop = viewModel::setCurrentPicDrop
                )
            }

            if (showLatteArtPhotoModal) {
                LatteArtPhotoDialog(
                    state = state,
                    onDismiss = { showLatteArtPhotoModal = false },
                    onUploadLatteArtBytes = viewModel::uploadCroppedLatteArt,
                    onSaveCaption = viewModel::saveLatteArtCaption,
                    onClearPhoto = viewModel::clearLatteArtPhoto
                )
            }

            if (showLatteArtNoteModal) {
                LatteArtCommentDialog(
                    state = state,
                    onDismiss = { showLatteArtNoteModal = false },
                    onSaveComment = viewModel::saveLatteArtComment
                )
            }

            if (availableUpdate != null) {
                UpdateAvailableDialog(
                    update = availableUpdate!!,
                    progress = updateProgress,
                    isDownloading = isDownloadingUpdate,
                    statusText = updateStatusText,
                    onUpdateNow = { viewModel.startDownloadAndInstall(context) },
                    onDismiss = viewModel::dismissUpdateDialog
                )
            }

            if (showAlbumsModal) {
                AlbumsDialog(
                    state = state,
                    olderMoods = olderMoods,
                    isLoadingOlderMoods = isLoadingOlderMoods,
                    hasMoreOlderMoods = hasMoreOlderMoods,
                    onDismiss = { showAlbumsModal = false },
                    onLoadOlderMoods = viewModel::loadMoreAlbumMoods,
                    onClearRoomPhoto = viewModel::clearRoomPhoto,
                    onClearLatteArt = viewModel::clearLatteArtPhoto,
                    onRemoveMoodPhoto = viewModel::removeMoodPhoto,
                    onDeletePicDrop = viewModel::deletePicDrop,
                    onDeleteDrawGuess = viewModel::deleteDrawGuessRound,
                    onToggleReaction = viewModel::toggleAlbumReaction
                )
            }

            if (openGamesHubModal) {
                PlayGamesHubDialog(
                    state = state,
                    onDismiss = viewModel::closeGamesHub,
                    onOpenDrawGuess = viewModel::openDrawGuess,
                    onOpenCoupleQuiz = viewModel::openCoupleQuiz
                )
            }

            if (openDrawGuessModal) {
                DrawGuessDialog(
                    state = state,
                    onDismiss = viewModel::closeDrawGuess,
                    onCreateRound = viewModel::createDrawGuessRound,
                    onSubmitGuess = viewModel::submitDrawGuess,
                    onDeleteRound = viewModel::deleteDrawGuessRound
                )
            }

            if (openCoupleQuizModal) {
                CoupleQuizDialog(
                    state = state,
                    onDismiss = viewModel::closeCoupleQuiz,
                    onStartRound = viewModel::startCoupleQuizRound,
                    onSubmitAnswer = viewModel::submitCoupleQuizAnswer,
                    onDeleteRound = viewModel::deleteCoupleQuizRound,
                    onResetCategory = viewModel::resetCoupleQuizCategory
                )
            }

            if (showAddMilestoneModal) {
                AddMilestoneDialog(
                    onDismiss = { showAddMilestoneModal = false },
                    onSave = { title, epochDay, icon ->
                        viewModel.addMilestone(title, epochDay, icon)
                        showAddMilestoneModal = false
                    }
                )
            }

            if (showSettingsModal) {
                SettingsPairingDialog(
                    state = state,
                    feedback = pairingFeedback,
                    onDismiss = {
                        viewModel.clearPairingFeedback()
                        showSettingsModal = false
                    },
                    onSignInGoogle = { viewModel.signInWithGoogle(context) },
                    onSignOutGoogle = { viewModel.signOutGoogle(context) },
                    onSaveProfile = viewModel::updateMyIdentity,
                    onCreateCode = viewModel::createPairingCode,
                    onJoinCode = viewModel::joinPairingCode,
                    onToggleDemo = viewModel::toggleDemoMode,
                    onUnpairRoom = {
                        showSettingsModal = false
                        viewModel.unpairRoom()
                    },
                    onOpenPermissions = {
                        showSettingsModal = false
                        viewModel.openPermissionsDialog()
                    },
                    onCheckForUpdate = {
                        showSettingsModal = false
                        viewModel.checkForAppUpdate(silent = false)
                    }
                )
            }

            // Full-width slide-in Private E2EE Chat Drawer
            ChatDrawerOverlay(
                visible = isChatDrawerOpen,
                roomState = state,
                chatState = chatState,
                onDismiss = viewModel::closeChatDrawer,
                onSendText = viewModel::sendChatText,
                onSelectPendingPhoto = viewModel::setChatPendingPhoto,
                onSendPhoto = viewModel::sendChatPhoto,
                onDriveAuthResult = viewModel::onChatDriveAuthResult,
                onClearDriveConsentIntent = viewModel::clearChatDriveConsentIntent,
                onClearError = viewModel::clearChatError,
                onToggleReaction = viewModel::toggleChatReaction,
                onDeleteForMe = viewModel::deleteChatMessageForMe,
                onRetryMessage = viewModel::retryChatMessage,
                onSavePhotoToGallery = viewModel::saveChatPhotoToGallery,
                onTakeOverChatDevice = viewModel::takeOverChatOnThisDevice
            )
        }
    }
}

@Composable
private fun FridgeNoteDialog(
    state: CoupleRoomState,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var editing by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf(state.fridgeNote.text) }
    val colors = CloseByTheme.colors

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
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ClayAvatarBadge(role = state.fridgeNote.authorRole, size = 34.dp)
                            Column {
                                Text(
                                    text = "${state.fridgeNote.authorName}'s Fridge Note",
                                    color = Color(0xFF46372E),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = DateUtils.formatRelativeTime(state.fridgeNote.updatedAtMillis),
                                    color = Color(0xFF7B6345),
                                    style = CloseByType.caption
                                )
                            }
                        }
                        ClayIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = Color(0xFF46372E),
                            containerColor = Color(0x337B6345),
                            borderColor = colors.butterDeep,
                            onClick = onDismiss
                        )
                    }

                    if (editing) {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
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
                            text = state.fridgeNote.text,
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
                                onClick = { onSave(draft) }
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

@Composable
private fun AddMilestoneDialog(
    onDismiss: () -> Unit,
    onSave: (String, Long, String) -> Unit
) {
    val colors = CloseByTheme.colors
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var selectedDate by remember { mutableStateOf(LocalDate.now().plusDays(14)) }
    val icons = listOf("💖", "💍", "🎂", "✈️", "🏕️", "🍿", "✨", "🎉")
    var selectedIcon by remember { mutableStateOf("💖") }

    Dialog(onDismissRequest = onDismiss) {
        ClayCard(stitched = true, showLip = true, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Add Milestone",
                        color = colors.text,
                        style = CloseByType.title
                    )
                    ClayIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close",
                        onClick = onDismiss
                    )
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text("e.g., Japan Trip") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = colors.text,
                        unfocusedTextColor = colors.text,
                        focusedBorderColor = colors.coral,
                        unfocusedBorderColor = colors.border
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    icons.chunked(4).forEach { rowIcons ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowIcons.forEach { emoji ->
                                val active = emoji == selectedIcon
                                Surface(
                                    onClick = { selectedIcon = emoji },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (active) colors.coral.copy(alpha = 0.2f) else colors.surfaceAlt,
                                    border = BorderStroke(
                                        width = 2.dp,
                                        color = if (active) colors.coral else Color.Transparent
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(emoji, fontSize = 20.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                ClayPrimaryButton(
                    text = "Date: ${DateUtils.formatDate(selectedDate.toEpochDay())}",
                    onClick = {
                        DatePickerDialog(
                            context,
                            { _, y, m, d -> selectedDate = LocalDate.of(y, m + 1, d) },
                            selectedDate.year,
                            selectedDate.monthValue - 1,
                            selectedDate.dayOfMonth
                        ).show()
                    },
                    containerColor = colors.surfaceAlt,
                    borderColor = colors.border,
                    contentColor = colors.text,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ClayPrimaryButton(
                        text = "Cancel",
                        onClick = onDismiss,
                        containerColor = colors.surfaceAlt,
                        borderColor = colors.border,
                        contentColor = colors.text,
                        modifier = Modifier.weight(1f)
                    )
                    ClayPrimaryButton(
                        text = "Save",
                        onClick = { onSave(title, selectedDate.toEpochDay(), selectedIcon) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsPairingDialog(
    state: CoupleRoomState,
    feedback: String?,
    onDismiss: () -> Unit,
    onSignInGoogle: () -> Unit,
    onSignOutGoogle: () -> Unit,
    onSaveProfile: (PartnerRole, String) -> Unit,
    onCreateCode: () -> Unit,
    onJoinCode: (String) -> Unit,
    onToggleDemo: (Boolean) -> Unit,
    onUnpairRoom: () -> Unit,
    onOpenPermissions: () -> Unit,
    onCheckForUpdate: () -> Unit
) {
    val context = LocalContext.current
    val colors = CloseByTheme.colors
    var myRole by remember { mutableStateOf(state.myRole) }
    var myName by remember { mutableStateOf(state.me.name) }
    var codeInput by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        ClayCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Settings",
                        color = colors.text,
                        style = CloseByType.title
                    )
                    ClayIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close",
                        onClick = onDismiss
                    )
                }

                // SECTION 1: PROFILE & ACCOUNT
                Text(
                    text = "PROFILE & ACCOUNT",
                    color = colors.subtext,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp
                )
                if (state.isSignedInWithGoogle) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.surfaceAlt)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.userDisplayName ?: "Signed In",
                                color = colors.text,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = state.userEmail ?: "",
                                color = colors.subtext,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        ClayPrimaryButton(
                            text = "Sign Out",
                            onClick = onSignOutGoogle,
                            containerColor = colors.surface,
                            borderColor = colors.border,
                            contentColor = colors.text
                        )
                    }
                } else {
                    ClayPrimaryButton(
                        text = "Sign in with Google",
                        onClick = onSignInGoogle,
                        containerColor = colors.surface,
                        borderColor = colors.coral,
                        contentColor = colors.coral,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = "YOUR PROFILE",
                    color = colors.subtext,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PartnerRole.entries.forEach { role ->
                        val active = role == myRole
                        Surface(
                            onClick = { myRole = role },
                            shape = RoundedCornerShape(18.dp),
                            color = if (active) colors.coral.copy(alpha = 0.16f) else colors.surfaceAlt,
                            border = BorderStroke(
                                2.dp,
                                if (active) colors.coral else colors.border
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ClayAvatarBadge(role = role, size = 34.dp)
                                Text(
                                    text = if (role == PartnerRole.BOY) "Boy" else "Girl",
                                    color = colors.text,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = myName,
                    onValueChange = { myName = it },
                    label = { Text("Your Display Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = colors.text,
                        unfocusedTextColor = colors.text,
                        focusedLabelColor = colors.coral,
                        unfocusedLabelColor = colors.subtext,
                        cursorColor = colors.coral,
                        focusedBorderColor = colors.coral,
                        unfocusedBorderColor = colors.border
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                if (state.isPaired) {
                    Text(
                        text = "Partner: ${state.partner.name} (synced from their account)",
                        color = colors.subtext,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                ClayPrimaryButton(
                    text = "Save My Profile",
                    onClick = { onSaveProfile(myRole, myName) },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "COUPLE PAIRING",
                    color = colors.subtext,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp
                )
                if (state.activePairingCode.isNotBlank()) {
                    Text(
                        text = "Active code: ${state.activePairingCode}",
                        color = colors.coral,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                ClayPrimaryButton(
                    text = "Generate 6-Digit Code",
                    onClick = onCreateCode,
                    enabled = !state.hasFirebaseConfig || state.isSignedInWithGoogle,
                    containerColor = colors.sage,
                    borderColor = colors.sageDeep,
                    contentColor = if (colors.isNight) Color(0xFFFFFBF5) else Color(0xFF23362C),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = { codeInput = PairingCodeUtils.normalize(it) },
                        placeholder = { Text("123456") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = colors.text,
                            unfocusedTextColor = colors.text,
                            focusedPlaceholderColor = colors.subtext,
                            unfocusedPlaceholderColor = colors.subtext,
                            cursorColor = colors.coral,
                            focusedBorderColor = colors.coral,
                            unfocusedBorderColor = colors.border
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    ClayPrimaryButton(
                        text = "Join",
                        onClick = { onJoinCode(codeInput) },
                        enabled = !state.hasFirebaseConfig || state.isSignedInWithGoogle
                    )
                }

                if (feedback != null) {
                    Text(
                        text = feedback,
                        color = colors.coral,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (state.isPaired && !state.isDemoMode) {
                    ClayPrimaryButton(
                        text = "Unpair / Leave Room",
                        onClick = onUnpairRoom,
                        containerColor = colors.surface,
                        borderColor = colors.coral,
                        contentColor = colors.coral,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                // SECTION 3: APP & DEVICE (grouped compact chevron rows)
                Text(
                    text = "APP & DEVICE",
                    color = colors.subtext,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.surfaceAlt)
                        .border(BorderStroke(1.2.dp, colors.border), RoundedCornerShape(18.dp))
                ) {
                    SettingsChevronRow(
                        label = "Review Permissions",
                        onClick = onOpenPermissions
                    )
                    HorizontalDivider(color = colors.border, thickness = 1.dp, modifier = Modifier.padding(horizontal = 14.dp))
                    SettingsChevronRow(
                        label = "Battery Optimization",
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                runCatching { context.startActivity(intent) }
                            }
                        }
                    )
                    HorizontalDivider(color = colors.border, thickness = 1.dp, modifier = Modifier.padding(horizontal = 14.dp))
                    SettingsChevronRow(
                        label = "Check for Updates",
                        trailing = "v${BuildConfig.VERSION_NAME}",
                        onClick = onCheckForUpdate
                    )
                }

                if (state.hasFirebaseConfig && BuildConfig.ENABLE_DEMO_MODE) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Use Demo Mode",
                                color = colors.text,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Switch(
                                checked = state.isDemoMode,
                                onCheckedChange = onToggleDemo
                            )
                        }
                        Text(
                            text = "Test locally without syncing (switch role to Girl to test Latte Art).",
                            color = colors.subtext,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdateAvailableDialog(
    update: AppUpdateInfo,
    progress: Float,
    isDownloading: Boolean,
    statusText: String?,
    onUpdateNow: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = CloseByTheme.colors
    Dialog(onDismissRequest = onDismiss) {
        ClayCard(stitched = true, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Update Ready! ✨",
                    color = colors.text,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = "CloseBy v${update.versionName} is ready to install (you're on v${BuildConfig.VERSION_NAME}).",
                    color = colors.subtext,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                if (update.notes.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surfaceAlt,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = update.notes,
                            color = colors.text,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                if (isDownloading || progress > 0f) {
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        color = colors.coral,
                        trackColor = colors.border,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                }
                if (statusText != null) {
                    Text(
                        text = statusText,
                        color = colors.coral,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ClayPrimaryButton(
                        text = "Later",
                        onClick = onDismiss,
                        enabled = !isDownloading,
                        containerColor = colors.surfaceAlt,
                        borderColor = colors.border,
                        contentColor = colors.text,
                        modifier = Modifier.weight(1f)
                    )
                    ClayPrimaryButton(
                        text = if (isDownloading) "${(progress * 100).toInt()}%" else "Update Now",
                        onClick = onUpdateNow,
                        enabled = !isDownloading,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsChevronRow(
    label: String,
    trailing: String? = null,
    onClick: () -> Unit
) {
    val colors = CloseByTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = colors.text,
            style = CloseByType.captionBold.copy(fontSize = 13.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (!trailing.isNullOrBlank()) {
                Text(
                    text = trailing,
                    color = colors.subtext,
                    style = CloseByType.caption.copy(fontFeatureSettings = "tnum")
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.subtext,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
