package com.closeby.app.notifications

import android.content.Context
import com.closeby.app.data.local.CloseByPreferences
import com.closeby.app.data.model.CoupleRoomState
import com.closeby.app.data.model.DrawGuessStatus
import com.closeby.app.data.model.LightingMode
import com.closeby.app.data.model.QuizRoundStatus
import com.closeby.app.data.model.ReactionType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Shared state-diff notifier used by both foreground `MainViewModel` and
 * background `SyncWorker` so every unique partner action fires a distinct
 * notification exactly once (zero startup spam, zero duplicates).
 */
object PartnerActionNotifier {
    private val mutex = Mutex()

    @Volatile
    private var lastLocalLightingChangeMillis: Long = 0L

    fun markLocalLightingToggle() {
        lastLocalLightingChangeMillis = System.currentTimeMillis()
    }

    suspend fun processStateChanges(
        context: Context,
        prefs: CloseByPreferences,
        state: CoupleRoomState,
        isAppInForeground: Boolean
    ) = mutex.withLock {
        if (!state.isLoaded) return@withLock
        val settings = prefs.settingsFlow.first()
        val milestoneIdsNow = state.milestones.map { it.id }.filter { it.isNotBlank() }.toSet()
        val latestMood = state.moods.maxByOrNull { it.updatedAtMillis }
        val latestPhoto = state.roomPhotos.values.maxByOrNull { it.updatedAtMillis }
        val latestPicDrop = state.picDrops.maxByOrNull { it.createdAtMillis }
        val latestDrawGuess = state.drawGuessRounds.maxByOrNull { it.updatedAtMillis }
        val latestQuiz = state.quizRounds.maxByOrNull { it.updatedAtMillis }

        // First observation: seed baseline markers silently so we never spam on launch
        if (!settings.actionBaselineSeeded) {
            prefs.saveActionBaseline(
                eventId = state.latestEvent?.id ?: "",
                fridgeAt = state.fridgeNote.updatedAtMillis,
                lattePhotoAt = state.latteArt.updatedAtMillis,
                latteCommentAt = state.latteArt.commentUpdatedAtMillis,
                partnerFree = if (state.partner.isFree) 1 else 0,
                lighting = state.lightingMode.name,
                milestoneIds = milestoneIdsNow,
                moodAt = latestMood?.updatedAtMillis ?: 0L,
                photoAt = latestPhoto?.updatedAtMillis ?: 0L,
                picDropAt = latestPicDrop?.createdAtMillis ?: 0L,
                drawGuessAt = latestDrawGuess?.updatedAtMillis ?: 0L,
                quizAt = latestQuiz?.updatedAtMillis ?: 0L
            )
            return
        }

        // 1. Poke / Heart reaction
        val event = state.latestEvent
        if (event != null && event.id.isNotBlank() && event.id != settings.lastSeenEventId) {
            prefs.markEventSeen(event.id)
            val fromPartner = event.fromUid != state.me.uid && event.fromRole != state.myRole
            if (fromPartner && !isAppInForeground) {
                when (event.type) {
                    ReactionType.POKE -> CloseByNotifications.showPokeAlert(context, event.fromName)
                    ReactionType.HEART -> CloseByNotifications.showHeartAlert(context, event.fromName)
                }
            }
        }

        // 2. Fridge Note updated by partner
        if (state.fridgeNote.updatedAtMillis > settings.lastSeenFridgeAt) {
            prefs.markFridgeSeen(state.fridgeNote.updatedAtMillis)
            if (state.fridgeNote.authorRole != state.myRole) {
                CloseByNotifications.showFridgeNoteAlert(context, state.fridgeNote.authorName, state.fridgeNote.text)
            }
        }

        // 3. Latte Art photo uploaded by partner
        if (state.latteArt.updatedAtMillis > settings.lastSeenLattePhotoAt) {
            prefs.markLattePhotoSeen(state.latteArt.updatedAtMillis)
            if (state.latteArt.authorRole != state.myRole && state.latteArt.imageBase64.isNotBlank()) {
                CloseByNotifications.showLatteArtPhotoAlert(context, state.latteArt.authorName, state.latteArt.caption)
            }
        }

        // 4. Café Feedback Note updated by partner
        if (state.latteArt.commentUpdatedAtMillis > settings.lastSeenLatteCommentAt) {
            prefs.markLatteCommentSeen(state.latteArt.commentUpdatedAtMillis)
            if (state.latteArt.commentAuthorRole != state.myRole && state.latteArt.commentText.isNotBlank()) {
                CloseByNotifications.showLatteArtCommentAlert(context, state.latteArt.commentAuthorName, state.latteArt.commentText)
            }
        }

        // 5. Partner Free / Working status changed (guard against unloaded partner & foreground spam)
        val hasRealPartner = state.isDemoMode || state.partner.uid.isNotBlank()
        if (hasRealPartner) {
            val currentPartnerFreeInt = if (state.partner.isFree) 1 else 0
            if (settings.lastSeenPartnerFree != -1 && settings.lastSeenPartnerFree != currentPartnerFreeInt) {
                if (!isAppInForeground) {
                    CloseByNotifications.showPartnerStatusAlert(context, state.partner.name, state.partner.isFree)
                }
            }
            if (settings.lastSeenPartnerFree != currentPartnerFreeInt) {
                prefs.markPartnerFreeSeen(currentPartnerFreeInt)
            }
        }

        // 6. Shared room Day/Night lighting changed by partner (background only)
        val currentLight = state.lightingMode.name
        val changedLocallyRecently = System.currentTimeMillis() - lastLocalLightingChangeMillis < 5_000L
        if (settings.lastSeenLighting.isNotBlank() && settings.lastSeenLighting != currentLight) {
            if (!changedLocallyRecently && !isAppInForeground) {
                CloseByNotifications.showLightingChangedAlert(context, state.lightingMode == LightingMode.NIGHT)
            }
        }
        if (settings.lastSeenLighting != currentLight) {
            prefs.markLightingSeen(currentLight)
        }

        // 7. New Milestone added
        val added = state.milestones.filter { it.id.isNotBlank() && it.id !in settings.lastSeenMilestoneIds }
        if (added.isNotEmpty()) {
            prefs.markMilestoneIdsSeen(settings.lastSeenMilestoneIds + milestoneIdsNow)
            if (!isAppInForeground) {
                added.forEach { CloseByNotifications.showMilestoneAddedAlert(context, it.title) }
            }
        }

        // 8. Partner Mood logged on Calendar
        if (latestMood != null && latestMood.updatedAtMillis > settings.lastSeenMoodAt) {
            prefs.markMoodSeen(latestMood.updatedAtMillis)
            if (latestMood.authorRole != state.myRole) {
                CloseByNotifications.showMoodLoggedAlert(
                    context,
                    latestMood.authorName,
                    latestMood.mood.emoji,
                    latestMood.mood.label,
                    latestMood.reason
                )
            }
        }

        // 9. Partner updated a Polaroid or Shelf Frame photo
        if (latestPhoto != null && latestPhoto.updatedAtMillis > settings.lastSeenPhotoAt) {
            prefs.markPhotoSeen(latestPhoto.updatedAtMillis)
            if (latestPhoto.authorRole != state.myRole && latestPhoto.imageBase64.isNotBlank()) {
                val slotLabel = when (latestPhoto.slotId) {
                    "polaroid_1" -> "Polaroid 1"
                    "polaroid_2" -> "Polaroid 2"
                    "polaroid_3" -> "Polaroid 3"
                    else -> "Shelf Frame"
                }
                CloseByNotifications.showRoomPhotoAlert(context, latestPhoto.authorName, slotLabel)
            }
        }

        // 10. Partner posted a new Pic Drop
        if (latestPicDrop != null && latestPicDrop.createdAtMillis > settings.lastSeenPicDropAt) {
            prefs.markPicDropSeen(latestPicDrop.createdAtMillis)
            if (latestPicDrop.authorRole != state.myRole) {
                CloseByNotifications.showPicDropAlert(
                    context,
                    latestPicDrop.authorName.ifBlank { state.partner.name },
                    latestPicDrop.type,
                    latestPicDrop.text
                )
            }
        }

        // 11. Draw & Guess new round or result
        if (latestDrawGuess != null && latestDrawGuess.updatedAtMillis > settings.lastSeenDrawGuessAt) {
            prefs.markDrawGuessSeen(latestDrawGuess.updatedAtMillis)
            if (latestDrawGuess.status == DrawGuessStatus.ACTIVE && latestDrawGuess.drawerRole != state.myRole) {
                val drawer = latestDrawGuess.drawerName.ifBlank { state.partner.name }
                CloseByNotifications.showDrawGuessAlert(
                    context,
                    "Draw & Guess • $drawer 🎨",
                    "Can you guess what $drawer drew? You have 3 tries!"
                )
            } else if (latestDrawGuess.status != DrawGuessStatus.ACTIVE && latestDrawGuess.drawerRole == state.myRole) {
                val outcome = if (latestDrawGuess.status == DrawGuessStatus.WON) {
                    "${state.partner.name} guessed \"${latestDrawGuess.answer}\"! 🎉"
                } else {
                    "${state.partner.name} used all 3 guesses for \"${latestDrawGuess.answer}\"!"
                }
                CloseByNotifications.showDrawGuessAlert(
                    context,
                    "Draw & Guess Result!",
                    outcome
                )
            }
        }

        // 12. Couple Quiz new question or revealed answer
        if (latestQuiz != null && latestQuiz.updatedAtMillis > settings.lastSeenQuizAt) {
            prefs.markQuizSeen(latestQuiz.updatedAtMillis)
            if (latestQuiz.status == QuizRoundStatus.WAITING_FOR_PARTNER && latestQuiz.starterRole != state.myRole) {
                val starter = latestQuiz.starterName.ifBlank { state.partner.name }
                CloseByNotifications.showCoupleQuizAlert(
                    context,
                    "Couple Quiz • $starter",
                    "Tap to answer & reveal what you both picked!"
                )
            } else if (latestQuiz.status == QuizRoundStatus.REVEALED && latestQuiz.starterRole == state.myRole) {
                val body = if (latestQuiz.isMatch) {
                    "You and ${state.partner.name} matched! Tap to see."
                } else {
                    "${state.partner.name} answered! Tap to reveal."
                }
                CloseByNotifications.showCoupleQuizAlert(
                    context,
                    "Couple Quiz Revealed!",
                    body
                )
            }
        }
    }
}
