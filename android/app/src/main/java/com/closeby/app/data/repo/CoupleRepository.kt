package com.closeby.app.data.repo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.closeby.app.BuildConfig
import com.closeby.app.R
import com.closeby.app.data.auth.GoogleAuthHelper
import com.closeby.app.data.local.CloseByPreferences
import com.closeby.app.data.local.DemoSnapshot
import com.closeby.app.data.local.PersistedSettings
import com.closeby.app.data.local.defaultMilestones
import com.closeby.app.data.location.TelemetryCollector
import com.closeby.app.data.model.BusyActivity
import com.closeby.app.data.model.CoupleRoomState
import com.closeby.app.data.model.FridgeNote
import com.closeby.app.data.model.LatteArtPost
import com.closeby.app.data.model.LightingMode
import java.io.ByteArrayOutputStream
import com.closeby.app.data.model.Milestone
import com.closeby.app.data.model.MoodEntry
import com.closeby.app.data.model.MoodType
import com.closeby.app.data.model.PartnerProfile
import com.closeby.app.data.model.PartnerRole
import com.closeby.app.data.model.PhotoSlot
import com.closeby.app.data.model.ReactionType
import com.closeby.app.data.model.RoomEvent
import com.closeby.app.data.model.RoomPhoto
import com.closeby.app.util.DateUtils
import com.closeby.app.util.GeoUtils
import com.closeby.app.util.PairingCodeUtils
import com.closeby.app.widget.WidgetUpdater
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.util.UUID

sealed class PairingResult {
    data class Success(val coupleId: String, val code: String) : PairingResult()
    data class Error(val message: String) : PairingResult()
}

class CloseByRepository(private val context: Context) {
    private val prefs = CloseByPreferences(context)
    private val _demoLatestEvent = MutableStateFlow<RoomEvent?>(null)
    private val _refreshing = MutableStateFlow(false)
    private val _error = MutableStateFlow<String?>(null)
    private val _authVersion = MutableStateFlow(0)

    val hasFirebaseConfig: Boolean
        get() = BuildConfig.HAS_FIREBASE_CONFIG && FirebaseApp.getApps(context).isNotEmpty()

    private fun currentGoogleUser(): FirebaseUser? {
        if (!hasFirebaseConfig) return null
        return runCatching { FirebaseAuth.getInstance().currentUser }
            .getOrNull()
            ?.takeIf { !it.isAnonymous }
    }

    private data class RoomConnectionKey(
        val coupleId: String,
        val activePairingCode: String,
        val demoModeForced: Boolean,
        val myRole: PartnerRole,
        val myName: String,
        val relationshipStartEpochDay: Long,
        val partnerName: String,
        val authVersion: Int
    )

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val roomStateFlow: Flow<CoupleRoomState> = combine(prefs.settingsFlow, _authVersion) { settings, av ->
        RoomConnectionKey(
            coupleId = settings.coupleId,
            activePairingCode = settings.activePairingCode,
            demoModeForced = if (BuildConfig.ENABLE_DEMO_MODE) settings.demoModeForced else false,
            myRole = settings.myRole,
            myName = settings.myName,
            relationshipStartEpochDay = settings.relationshipStartEpochDay,
            partnerName = settings.partnerName,
            authVersion = av
        )
    }.distinctUntilChanged().flatMapLatest { key ->
        val useFirebase = hasFirebaseConfig && !key.demoModeForced && key.coupleId.isNotBlank()
        if (useFirebase) {
            observeFirebaseRoom(key)
        } else {
            observeDemoRoom(key)
        }
    }

    private fun observeDemoRoom(key: RoomConnectionKey): Flow<CoupleRoomState> {
        val localLightingFlow = prefs.settingsFlow.map { it.lightingMode }.distinctUntilChanged()
        return combine(
            prefs.demoFlow,
            localLightingFlow,
            _demoLatestEvent,
            _refreshing,
            _error
        ) { demo, lightingMode, event, refreshing, err ->
            buildDemoState(key, lightingMode, demo, event, refreshing, err)
        }
    }

    private val demoPartnerSamplePhotoB64: String by lazy {
        runCatching {
            val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
            val raw = BitmapFactory.decodeResource(context.resources, R.drawable.scene_bonding_couch_day, opts)
                ?: return@runCatching ""
            val targetW = 320
            val targetH = 240
            val cropW = minOf(raw.width, (raw.height * 4) / 3)
            val cropH = (cropW * 3) / 4
            val startX = ((raw.width - cropW) / 2).coerceAtLeast(0)
            val startY = ((raw.height - cropH) / 2).coerceAtLeast(0)
            val cropped = Bitmap.createBitmap(raw, startX, startY, cropW, cropH)
            val scaled = Bitmap.createScaledBitmap(cropped, targetW, targetH, true)
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 76, out)
            if (scaled !== cropped) scaled.recycle()
            if (cropped !== raw) cropped.recycle()
            raw.recycle()
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        }.getOrDefault("")
    }

    private fun buildDemoState(
        key: RoomConnectionKey,
        lightingMode: LightingMode,
        demo: DemoSnapshot,
        event: RoomEvent?,
        refreshing: Boolean,
        err: String?
    ): CoupleRoomState {
        val gUser = currentGoogleUser()
        val me = PartnerProfile(
            uid = gUser?.uid ?: "demo_me",
            role = key.myRole,
            name = key.myName,
            isFree = demo.myFree,
            busyActivity = if (demo.myFree) BusyActivity.NONE else demo.myBusyActivity,
            latitude = demo.myLat,
            longitude = demo.myLon,
            hasValidLocation = true,
            batteryLevel = demo.myBattery,
            isCharging = demo.myCharging,
            lastUpdatedMillis = demo.myUpdatedAt
        )
        val partner = PartnerProfile(
            uid = "demo_partner",
            role = key.myRole.opposite,
            name = key.partnerName,
            isFree = demo.partnerFree,
            busyActivity = if (demo.partnerFree) BusyActivity.NONE else demo.partnerBusyActivity,
            latitude = demo.partnerLat,
            longitude = demo.partnerLon,
            hasValidLocation = true,
            batteryLevel = demo.partnerBattery,
            isCharging = demo.partnerCharging,
            lastUpdatedMillis = demo.partnerUpdatedAt
        )
        val distanceKm = GeoUtils.haversineKm(me.latitude, me.longitude, partner.latitude, partner.longitude)
        val todayKey = LocalDate.now().toString()
        val demoMoods = if (demo.moods.none { it.dateKey == todayKey && it.authorRole == partner.role }) {
            demo.moods + MoodEntry(
                dateKey = todayKey,
                uid = "demo_partner",
                authorName = partner.name,
                authorRole = partner.role,
                mood = MoodType.LOVED,
                reason = "Made a warm oat latte and kept thinking about our next coffee date! ☕💛",
                updatedAtMillis = 1L,
                imageBase64 = demoPartnerSamplePhotoB64,
                imagesBase64 = if (demoPartnerSamplePhotoB64.isNotBlank()) listOf(demoPartnerSamplePhotoB64) else emptyList()
            )
        } else {
            demo.moods
        }
        return CoupleRoomState(
            isDemoMode = true,
            hasFirebaseConfig = hasFirebaseConfig,
            isSignedInWithGoogle = gUser != null,
            userEmail = gUser?.email,
            userDisplayName = gUser?.displayName,
            isPaired = key.coupleId.isNotBlank(),
            coupleId = key.coupleId,
            activePairingCode = key.activePairingCode,
            myRole = key.myRole,
            lightingMode = lightingMode,
            relationshipStartEpochDay = key.relationshipStartEpochDay,
            me = me,
            partner = partner,
            fridgeNote = demo.fridgeNote,
            latteArt = demo.latteArt,
            moods = demoMoods,
            roomPhotos = demo.roomPhotos,
            milestones = DateUtils.sortMilestones(demo.milestones),
            latestEvent = event,
            distanceKm = distanceKm,
            hasBothLocations = true,
            isRefreshing = refreshing,
            errorMessage = err
        )
    }

    private fun observeFirebaseRoom(key: RoomConnectionKey): Flow<CoupleRoomState> = callbackFlow {
        val db = FirebaseFirestore.getInstance()
        val auth = FirebaseAuth.getInstance()
        val coupleRef = db.collection("couples").document(key.coupleId)
        val gUser = currentGoogleUser()
        val myUid = auth.currentUser?.uid ?: ""

        var coupleLoaded = false
        var fridgeNote = FridgeNote(updatedAtMillis = 0L)
        var latteArt = LatteArtPost()
        var moods: List<MoodEntry> = emptyList()
        var roomPhotos: Map<String, RoomPhoto> = emptyMap()
        var milestones: List<Milestone> = emptyList()
        var startEpochDay = key.relationshipStartEpochDay
        var syncedLightingMode = LightingMode.DAY
        var me = PartnerProfile(uid = myUid, role = key.myRole, name = key.myName, hasValidLocation = false)
        var partner = PartnerProfile(role = key.myRole.opposite, name = key.partnerName, hasValidLocation = false)
        var latestEvent: RoomEvent? = null

        fun buildState(): CoupleRoomState {
            val bothValid = me.hasValidLocation && partner.hasValidLocation
            val distanceKm = if (bothValid) {
                GeoUtils.haversineKm(me.latitude, me.longitude, partner.latitude, partner.longitude)
            } else {
                0.0
            }
            return CoupleRoomState(
                isDemoMode = false,
                hasFirebaseConfig = true,
                isSignedInWithGoogle = gUser != null,
                userEmail = gUser?.email,
                userDisplayName = gUser?.displayName,
                isPaired = true,
                coupleId = key.coupleId,
                activePairingCode = key.activePairingCode,
                myRole = key.myRole,
                lightingMode = syncedLightingMode,
                relationshipStartEpochDay = startEpochDay,
                me = me,
                partner = partner,
                fridgeNote = fridgeNote,
                latteArt = latteArt,
                moods = moods,
                roomPhotos = roomPhotos,
                milestones = DateUtils.sortMilestones(milestones),
                latestEvent = latestEvent,
                distanceKm = distanceKm,
                hasBothLocations = bothValid,
                isRefreshing = _refreshing.value,
                errorMessage = _error.value
            )
        }

        val regs = mutableListOf<ListenerRegistration>()

        regs += coupleRef.addSnapshotListener { snap, e ->
            if (e != null) {
                _error.value = e.message
                return@addSnapshotListener
            }
            if (snap != null && snap.exists()) {
                val noteMap = snap.get("fridgeNote") as? Map<*, *>
                if (noteMap != null) {
                    val roleName = noteMap["authorRole"] as? String
                    fridgeNote = FridgeNote(
                        text = noteMap["text"] as? String ?: fridgeNote.text,
                        authorName = noteMap["authorName"] as? String ?: fridgeNote.authorName,
                        authorRole = PartnerRole.entries.firstOrNull { it.name == roleName } ?: PartnerRole.BOY,
                        updatedAtMillis = (noteMap["updatedAtMillis"] as? Number)?.toLong() ?: 0L
                    )
                }
                startEpochDay = (snap.get("relationshipStartEpochDay") as? Number)?.toLong()
                    ?: key.relationshipStartEpochDay
                val lightRaw = snap.getString("lightingMode")
                if (lightRaw == LightingMode.NIGHT.name) {
                    syncedLightingMode = LightingMode.NIGHT
                } else if (lightRaw == LightingMode.DAY.name) {
                    syncedLightingMode = LightingMode.DAY
                }
                coupleLoaded = true
                trySend(buildState())
            }
        }

        regs += coupleRef.collection("members").addSnapshotListener { snap, _ ->
            if (snap != null) {
                snap.documents.forEach { doc ->
                    val uid = doc.id
                    val roleRaw = doc.getString("role")
                    val role = PartnerRole.entries.firstOrNull { it.name == roleRaw }
                        ?: if (uid == myUid) key.myRole else key.myRole.opposite
                    val busyRaw = doc.getString("busyActivity")
                    val isFree = doc.getBoolean("isFree") ?: true
                    val busyActivity = if (isFree) {
                        BusyActivity.NONE
                    } else {
                        BusyActivity.entries.firstOrNull { it.name == busyRaw } ?: BusyActivity.LAPTOP
                    }
                    val lat = doc.getDouble("latitude")
                    val lon = doc.getDouble("longitude")
                    // Ignore legacy hard-coded San Francisco placeholder coords on live accounts
                    val isLegacyPlaceholder = lat != null && lon != null &&
                        kotlin.math.abs(lat - 37.7749) < 0.0001 &&
                        kotlin.math.abs(lon - (-122.4194)) < 0.0001
                    val hasValidLoc = lat != null && lon != null && !isLegacyPlaceholder
                    val profile = PartnerProfile(
                        uid = uid,
                        role = role,
                        name = doc.getString("name") ?: if (uid == myUid) key.myName else key.partnerName,
                        isFree = isFree,
                        busyActivity = busyActivity,
                        statusText = doc.getString("statusText") ?: "",
                        latitude = lat ?: 0.0,
                        longitude = lon ?: 0.0,
                        hasValidLocation = hasValidLoc,
                        batteryLevel = (doc.getLong("batteryLevel") ?: 80L).toInt(),
                        isCharging = doc.getBoolean("isCharging") ?: false,
                        lastUpdatedMillis = doc.getLong("lastUpdatedMillis") ?: 0L
                    )
                    if (uid == myUid) me = profile else partner = profile
                }
                if (coupleLoaded) trySend(buildState())
            }
        }

        regs += coupleRef.collection("milestones").addSnapshotListener { snap, _ ->
            if (snap != null) {
                milestones = snap.documents.mapNotNull { doc ->
                    val title = doc.getString("title") ?: return@mapNotNull null
                    Milestone(
                        id = doc.id,
                        title = title,
                        targetEpochDay = doc.getLong("targetEpochDay") ?: DateUtils.todayEpochDay(),
                        icon = doc.getString("icon") ?: "💖"
                    )
                }
                if (coupleLoaded) trySend(buildState())
            }
        }

        regs += coupleRef.collection("latteArt").document("latest").addSnapshotListener { snap, _ ->
            if (snap != null && snap.exists()) {
                val authorRoleRaw = snap.getString("authorRole")
                val commentRoleRaw = snap.getString("commentAuthorRole")
                latteArt = LatteArtPost(
                    imageBase64 = snap.getString("imageBase64") ?: "",
                    caption = snap.getString("caption") ?: "Fresh morning pour!",
                    authorName = snap.getString("authorName") ?: "",
                    authorRole = PartnerRole.entries.firstOrNull { it.name == authorRoleRaw } ?: PartnerRole.GIRL,
                    updatedAtMillis = snap.getLong("updatedAtMillis") ?: 0L,
                    commentText = snap.getString("commentText") ?: "",
                    commentAuthorName = snap.getString("commentAuthorName") ?: "",
                    commentAuthorRole = PartnerRole.entries.firstOrNull { it.name == commentRoleRaw } ?: PartnerRole.BOY,
                    commentUpdatedAtMillis = snap.getLong("commentUpdatedAtMillis") ?: 0L
                )
                if (coupleLoaded) trySend(buildState())
            }
        }

        regs += coupleRef.collection("moods").addSnapshotListener { snap, _ ->
            if (snap != null) {
                moods = snap.documents.mapNotNull { doc ->
                    val dateKey = doc.getString("dateKey") ?: return@mapNotNull null
                    val moodRaw = doc.getString("mood")
                    val roleRaw = doc.getString("authorRole")
                    val legacyImg = doc.getString("imageBase64") ?: ""
                    val rawList = (doc.get("imagesBase64") as? List<*>)
                        ?.mapNotNull { it as? String }
                        ?.filter { it.isNotBlank() }
                        .orEmpty()
                    val resolvedImgs = if (rawList.isNotEmpty()) rawList
                    else if (legacyImg.isNotBlank()) listOf(legacyImg)
                    else emptyList()
                    MoodEntry(
                        dateKey = dateKey,
                        uid = doc.getString("uid") ?: "",
                        authorName = doc.getString("authorName") ?: "",
                        authorRole = PartnerRole.entries.firstOrNull { it.name == roleRaw } ?: PartnerRole.GIRL,
                        mood = MoodType.entries.firstOrNull { it.name == moodRaw } ?: MoodType.COZY,
                        reason = doc.getString("reason") ?: "",
                        updatedAtMillis = doc.getLong("updatedAtMillis") ?: 0L,
                        imageBase64 = resolvedImgs.firstOrNull() ?: "",
                        imagesBase64 = resolvedImgs
                    )
                }
                if (coupleLoaded) trySend(buildState())
            }
        }

        regs += coupleRef.collection("photos").addSnapshotListener { snap, _ ->
            if (snap != null) {
                roomPhotos = snap.documents.mapNotNull { doc ->
                    val slotId = doc.getString("slotId") ?: doc.id
                    val roleRaw = doc.getString("authorRole")
                    slotId to RoomPhoto(
                        slotId = slotId,
                        imageBase64 = doc.getString("imageBase64") ?: "",
                        caption = doc.getString("caption") ?: "",
                        authorName = doc.getString("authorName") ?: "",
                        authorRole = PartnerRole.entries.firstOrNull { it.name == roleRaw } ?: PartnerRole.GIRL,
                        updatedAtMillis = doc.getLong("updatedAtMillis") ?: 0L
                    )
                }.toMap()
                if (coupleLoaded) trySend(buildState())
            }
        }

        regs += coupleRef.collection("events")
            .orderBy("createdAtMillis", Query.Direction.DESCENDING)
            .limit(1)
            .addSnapshotListener { snap, _ ->
                val doc = snap?.documents?.firstOrNull()
                if (doc != null) {
                    val typeRaw = doc.getString("type")
                    val fromRoleRaw = doc.getString("fromRole")
                    val toRoleRaw = doc.getString("toRole")
                    latestEvent = RoomEvent(
                        id = doc.id,
                        type = ReactionType.entries.firstOrNull { it.name == typeRaw } ?: ReactionType.HEART,
                        fromUid = doc.getString("fromUid") ?: "",
                        fromName = doc.getString("fromName") ?: "",
                        fromRole = PartnerRole.entries.firstOrNull { it.name == fromRoleRaw } ?: PartnerRole.BOY,
                        toRole = PartnerRole.entries.firstOrNull { it.name == toRoleRaw } ?: PartnerRole.GIRL,
                        message = doc.getString("message") ?: "",
                        createdAtMillis = doc.getLong("createdAtMillis") ?: 0L
                    )
                    if (coupleLoaded) trySend(buildState())
                }
            }

        awaitClose { regs.forEach { it.remove() } }
    }

    suspend fun getCurrentSnapshot(): CoupleRoomState = roomStateFlow.first()

    suspend fun onGoogleSignedIn(user: FirebaseUser) {
        val settings = prefs.settingsFlow.first()
        val displayName = user.displayName?.trim()?.take(60)
        if (!displayName.isNullOrBlank() && settings.myName == "You") {
            prefs.setMyIdentity(settings.myRole, displayName)
        }
        if (hasFirebaseConfig) {
            runCatching {
                val userDoc = FirebaseFirestore.getInstance()
                    .collection("users").document(user.uid)
                    .get()
                    .await()
                val existingCoupleId = userDoc.getString("coupleId")
                if (!existingCoupleId.isNullOrBlank()) {
                    val code = userDoc.getString("activePairingCode") ?: ""
                    val roleRaw = userDoc.getString("role")
                    val role = PartnerRole.entries.firstOrNull { it.name == roleRaw } ?: settings.myRole
                    prefs.setMyIdentity(role, if (!displayName.isNullOrBlank() && settings.myName == "You") displayName else settings.myName)
                    prefs.setPairing(existingCoupleId, code, demoModeForced = false)
                }
            }
        }
        _authVersion.value++
        syncWidgetSnapshot()
    }

    suspend fun signOutGoogle() {
        GoogleAuthHelper.signOut(context)
        prefs.clearPairing()
        _authVersion.value++
    }

    suspend fun unpairRoom() {
        prefs.clearPairing()
        _authVersion.value++
    }

    suspend fun setPermissionsPrompted(prompted: Boolean) {
        prefs.setPermissionsPrompted(prompted)
    }

    suspend fun wasPermissionsPrompted(): Boolean {
        return prefs.settingsFlow.first().permissionsPrompted
    }

    suspend fun setLightingMode(mode: LightingMode) {
        prefs.setLightingMode(mode)
        val settings = prefs.settingsFlow.first()
        if (isLiveFirebase(settings)) {
            runCatching {
                FirebaseFirestore.getInstance()
                    .collection("couples").document(settings.coupleId)
                    .set(mapOf("lightingMode" to mode.name), SetOptions.merge())
                    .await()
            }
        }
    }

    suspend fun setMyIdentity(myRole: PartnerRole, myName: String) {
        val safeMyName = myName.trim().ifBlank { "You" }.take(60)
        prefs.setMyIdentity(myRole, safeMyName)
        val settings = prefs.settingsFlow.first()
        if (isLiveFirebase(settings)) {
            val uid = ensureSignedInUid() ?: return
            FirebaseFirestore.getInstance()
                .collection("couples").document(settings.coupleId)
                .collection("members").document(uid)
                .set(
                    mapOf("role" to myRole.name, "name" to safeMyName),
                    SetOptions.merge()
                ).await()
            saveUserLink(uid, settings.coupleId, settings.activePairingCode, myRole)
        }
        syncWidgetSnapshot()
    }

    suspend fun setRelationshipStartEpochDay(epochDay: Long) {
        prefs.setRelationshipStartEpochDay(epochDay)
        val settings = prefs.settingsFlow.first()
        if (isLiveFirebase(settings)) {
            FirebaseFirestore.getInstance()
                .collection("couples").document(settings.coupleId)
                .set(mapOf("relationshipStartEpochDay" to epochDay), SetOptions.merge())
                .await()
        }
        syncWidgetSnapshot()
    }

    suspend fun setDemoModeForced(forced: Boolean) {
        if (!BuildConfig.ENABLE_DEMO_MODE && forced) return
        prefs.setDemoModeForced(forced)
        syncWidgetSnapshot()
    }

    suspend fun updateFridgeNote(text: String) {
        val clean = text.trim().ifEmpty { "Thinking of you!" }.take(500)
        val settings = prefs.settingsFlow.first()
        val note = FridgeNote(
            text = clean,
            authorName = settings.myName,
            authorRole = settings.myRole,
            updatedAtMillis = System.currentTimeMillis()
        )
        if (isLiveFirebase(settings)) {
            FirebaseFirestore.getInstance()
                .collection("couples").document(settings.coupleId)
                .set(
                    mapOf(
                        "fridgeNote" to mapOf(
                            "text" to note.text,
                            "authorName" to note.authorName,
                            "authorRole" to note.authorRole.name,
                            "updatedAtMillis" to note.updatedAtMillis
                        )
                    ),
                    SetOptions.merge()
                ).await()
        } else {
            prefs.updateDemoFridgeNote(note)
        }
    }

    suspend fun uploadLatteArt(imageUri: Uri, caption: String): Result<Unit> = runCatching {
        val b64 = encodeImageUriToBase64(imageUri)
            ?: error("Could not read that image. Try another photo!")
        saveLatteArtBase64(b64, caption)
    }

    suspend fun uploadLatteArtBytes(jpegBytes: ByteArray, caption: String): Result<Unit> = runCatching {
        if (jpegBytes.size > 290_000) error("Cropped image is too large. Try zooming/cropping slightly.")
        val b64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        saveLatteArtBase64(b64, caption)
    }

    private suspend fun saveLatteArtBase64(b64: String, caption: String) {
        val settings = prefs.settingsFlow.first()
        val existing = fetchExistingLatteArt(settings)
        val now = System.currentTimeMillis()
        val safeCaption = caption.trim().ifBlank { "Fresh morning pour!" }.take(160)
        val post = LatteArtPost(
            imageBase64 = b64,
            caption = safeCaption,
            authorName = settings.myName.trim().ifBlank { "Partner" }.take(60),
            authorRole = settings.myRole,
            updatedAtMillis = now,
            commentText = existing.commentText.take(300),
            commentAuthorName = existing.commentAuthorName.take(60),
            commentAuthorRole = existing.commentAuthorRole,
            commentUpdatedAtMillis = existing.commentUpdatedAtMillis
        )
        writeLatteArtPost(settings, post)
    }

    suspend fun updateLatteArtCaption(caption: String): Result<Unit> = runCatching {
        val settings = prefs.settingsFlow.first()
        val existing = fetchExistingLatteArt(settings)
        val safeCaption = caption.trim().ifBlank { "Fresh morning pour!" }.take(160)
        val post = existing.copy(
            caption = safeCaption,
            authorName = existing.authorName.ifBlank { settings.myName }.take(60),
            updatedAtMillis = if (existing.updatedAtMillis > 0L) existing.updatedAtMillis else System.currentTimeMillis()
        )
        writeLatteArtPost(settings, post)
    }

    suspend fun updateLatteArtComment(commentText: String): Result<Unit> = runCatching {
        val settings = prefs.settingsFlow.first()
        val existing = fetchExistingLatteArt(settings)
        val now = System.currentTimeMillis()
        val post = LatteArtPost(
            imageBase64 = existing.imageBase64,
            caption = existing.caption.ifBlank { "Fresh morning pour!" }.take(160),
            authorName = existing.authorName.ifBlank { settings.partnerName }.take(60),
            authorRole = existing.authorRole,
            updatedAtMillis = existing.updatedAtMillis,
            commentText = commentText.trim().take(300),
            commentAuthorName = settings.myName.trim().ifBlank { "You" }.take(60),
            commentAuthorRole = settings.myRole,
            commentUpdatedAtMillis = now
        )
        writeLatteArtPost(settings, post)
    }

    /**
     * Reads the latest persisted latte art post directly from Firestore (or Demo DataStore)
     * instead of cold-subscribing to `roomStateFlow.first()`, preventing comment saves from
     * accidentally overwriting an uploaded `imageBase64` with an empty string.
     */
    private suspend fun fetchExistingLatteArt(settings: PersistedSettings): LatteArtPost {
        if (!isLiveFirebase(settings)) {
            return prefs.demoFlow.first().latteArt
        }
        val snap = runCatching {
            FirebaseFirestore.getInstance()
                .collection("couples").document(settings.coupleId)
                .collection("latteArt").document("latest")
                .get()
                .await()
        }.getOrNull()
        if (snap == null || !snap.exists()) return LatteArtPost()
        val authorRoleRaw = snap.getString("authorRole")
        val commentRoleRaw = snap.getString("commentAuthorRole")
        return LatteArtPost(
            imageBase64 = snap.getString("imageBase64") ?: "",
            caption = snap.getString("caption") ?: "Fresh morning pour!",
            authorName = snap.getString("authorName") ?: "",
            authorRole = PartnerRole.entries.firstOrNull { it.name == authorRoleRaw } ?: PartnerRole.GIRL,
            updatedAtMillis = snap.getLong("updatedAtMillis") ?: 0L,
            commentText = snap.getString("commentText") ?: "",
            commentAuthorName = snap.getString("commentAuthorName") ?: "",
            commentAuthorRole = PartnerRole.entries.firstOrNull { it.name == commentRoleRaw } ?: PartnerRole.BOY,
            commentUpdatedAtMillis = snap.getLong("commentUpdatedAtMillis") ?: 0L
        )
    }

    private suspend fun writeLatteArtPost(settings: PersistedSettings, post: LatteArtPost) {
        if (isLiveFirebase(settings)) {
            FirebaseFirestore.getInstance()
                .collection("couples").document(settings.coupleId)
                .collection("latteArt").document("latest")
                .set(
                    mapOf(
                        "imageBase64" to post.imageBase64,
                        "caption" to post.caption,
                        "authorName" to post.authorName,
                        "authorRole" to post.authorRole.name,
                        "updatedAtMillis" to post.updatedAtMillis,
                        "commentText" to post.commentText,
                        "commentAuthorName" to post.commentAuthorName,
                        "commentAuthorRole" to post.commentAuthorRole.name,
                        "commentUpdatedAtMillis" to post.commentUpdatedAtMillis
                    )
                ).await()
        } else {
            prefs.updateDemoLatteArt(post)
        }
    }

    private fun encodeImageUriToBase64(uri: Uri): String? {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
        var sample = 1
        while (maxOf(boundsOpts.outWidth, boundsOpts.outHeight) / sample > 1440) {
            sample *= 2
        }
        val decoded = BitmapFactory.decodeByteArray(
            rawBytes,
            0,
            rawBytes.size,
            BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: return null

        val maxSide = 720
        val scale = minOf(1f, maxSide.toFloat() / maxOf(decoded.width, decoded.height).coerceAtLeast(1))
        val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
        val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
        val resized = if (scale < 1f) {
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
        } else {
            decoded
        }

        val baos = ByteArrayOutputStream()
        var quality = 78
        var jpegBytes: ByteArray
        do {
            baos.reset()
            resized.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            jpegBytes = baos.toByteArray()
            quality -= 10
        } while (jpegBytes.size > 270_000 && quality >= 30)

        if (resized !== decoded) resized.recycle()
        decoded.recycle()

        if (jpegBytes.size > 290_000) return null
        return Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
    }

    suspend fun setMyStatus(isFree: Boolean, busyActivity: BusyActivity) {
        val finalActivity = if (isFree) BusyActivity.NONE else busyActivity
        val settings = prefs.settingsFlow.first()
        if (isLiveFirebase(settings)) {
            val uid = ensureSignedInUid() ?: return
            FirebaseFirestore.getInstance()
                .collection("couples").document(settings.coupleId)
                .collection("members").document(uid)
                .set(
                    mapOf(
                        "isFree" to isFree,
                        "busyActivity" to finalActivity.name
                    ),
                    SetOptions.merge()
                ).await()
        } else {
            prefs.updateDemoMyStatus(isFree, finalActivity)
        }
    }

    suspend fun toggleDemoPartnerStatus() {
        val demo = prefs.demoFlow.first()
        val nextFree = !demo.partnerFree
        prefs.updateDemoPartnerStatus(
            isFree = nextFree,
            busyActivity = if (nextFree) BusyActivity.NONE else BusyActivity.LAPTOP
        )
    }

    suspend fun sendReaction(type: ReactionType, targetRole: PartnerRole) {
        val settings = prefs.settingsFlow.first()
        // Never allow reacting to yourself
        if (targetRole == settings.myRole) return
        val message = when (type) {
            ReactionType.POKE -> "${settings.myName} poked you!"
            ReactionType.HEART -> "Love you! 💖"
        }
        val uid = if (isLiveFirebase(settings)) (ensureSignedInUid() ?: return) else "demo_me"
        val event = RoomEvent(
            id = UUID.randomUUID().toString(),
            type = type,
            fromUid = uid,
            fromName = settings.myName,
            fromRole = settings.myRole,
            toRole = targetRole,
            message = message,
            createdAtMillis = System.currentTimeMillis()
        )
        if (isLiveFirebase(settings)) {
            FirebaseFirestore.getInstance()
                .collection("couples").document(settings.coupleId)
                .collection("events").document(event.id)
                .set(
                    mapOf(
                        "type" to event.type.name,
                        "fromUid" to event.fromUid,
                        "fromName" to event.fromName,
                        "fromRole" to event.fromRole.name,
                        "toRole" to event.toRole.name,
                        "message" to event.message,
                        "createdAtMillis" to event.createdAtMillis
                    )
                ).await()
        } else {
            _demoLatestEvent.value = event
        }
    }

    suspend fun simulatePartnerPoke() {
        val settings = prefs.settingsFlow.first()
        _demoLatestEvent.value = RoomEvent(
            id = UUID.randomUUID().toString(),
            type = ReactionType.POKE,
            fromUid = "demo_partner",
            fromName = settings.partnerName,
            fromRole = settings.myRole.opposite,
            toRole = settings.myRole,
            message = "${settings.partnerName} poked you!",
            createdAtMillis = System.currentTimeMillis()
        )
    }

    suspend fun simulateLowBattery() {
        prefs.updateDemoPartnerTelemetry(battery = 15, isCharging = false)
        syncWidgetSnapshot()
    }

    suspend fun saveMyMood(
        dateKey: String,
        mood: MoodType,
        reason: String,
        imagesBase64: List<String> = emptyList()
    ): Result<Unit> = runCatching {
        val settings = prefs.settingsFlow.first()
        val now = System.currentTimeMillis()
        val cleanReason = reason.trim().take(240)
        val safeName = settings.myName.trim().ifBlank { "You" }.take(60)
        val safeList = imagesBase64.filter { it.isNotBlank() && it.length <= 215_000 }.take(4)
        val primaryB64 = safeList.firstOrNull() ?: ""
        if (isLiveFirebase(settings)) {
            val uid = ensureSignedInUid() ?: error("Please sign in first.")
            val docId = "${dateKey}_${uid}"
            FirebaseFirestore.getInstance()
                .collection("couples").document(settings.coupleId)
                .collection("moods").document(docId)
                .set(
                    mapOf(
                        "dateKey" to dateKey,
                        "uid" to uid,
                        "authorName" to safeName,
                        "authorRole" to settings.myRole.name,
                        "mood" to mood.name,
                        "reason" to cleanReason,
                        "updatedAtMillis" to now,
                        "imageBase64" to primaryB64,
                        "imagesBase64" to safeList
                    )
                ).await()
        } else {
            prefs.upsertDemoMood(
                MoodEntry(
                    dateKey = dateKey,
                    uid = "demo_me",
                    authorName = safeName,
                    authorRole = settings.myRole,
                    mood = mood,
                    reason = cleanReason,
                    updatedAtMillis = now,
                    imageBase64 = primaryB64,
                    imagesBase64 = safeList
                )
            )
        }
    }

    suspend fun saveRoomPhotoBytes(slot: PhotoSlot, jpegBytes: ByteArray, caption: String): Result<Unit> = runCatching {
        if (jpegBytes.size > 290_000) error("Cropped image is too large. Try zooming in slightly.")
        val b64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        val settings = prefs.settingsFlow.first()
        val now = System.currentTimeMillis()
        val safeCaption = caption.trim().take(120)
        val safeName = settings.myName.trim().ifBlank { "You" }.take(60)
        val photo = RoomPhoto(
            slotId = slot.id,
            imageBase64 = b64,
            caption = safeCaption,
            authorName = safeName,
            authorRole = settings.myRole,
            updatedAtMillis = now
        )
        writeRoomPhoto(settings, photo)
    }

    suspend fun updateRoomPhotoCaption(slot: PhotoSlot, caption: String): Result<Unit> = runCatching {
        val settings = prefs.settingsFlow.first()
        val existing = fetchExistingRoomPhoto(settings, slot)
        val safeCaption = caption.trim().take(120)
        val updated = existing.copy(
            slotId = slot.id,
            caption = safeCaption,
            authorName = existing.authorName.ifBlank { settings.myName }.take(60),
            updatedAtMillis = if (existing.updatedAtMillis > 0L) existing.updatedAtMillis else System.currentTimeMillis()
        )
        writeRoomPhoto(settings, updated)
    }

    private suspend fun fetchExistingRoomPhoto(settings: PersistedSettings, slot: PhotoSlot): RoomPhoto {
        if (!isLiveFirebase(settings)) {
            return prefs.demoFlow.first().roomPhotos[slot.id] ?: RoomPhoto(slotId = slot.id)
        }
        val snap = runCatching {
            FirebaseFirestore.getInstance()
                .collection("couples").document(settings.coupleId)
                .collection("photos").document(slot.id)
                .get().await()
        }.getOrNull()
        if (snap == null || !snap.exists()) return RoomPhoto(slotId = slot.id)
        val roleRaw = snap.getString("authorRole")
        return RoomPhoto(
            slotId = snap.getString("slotId") ?: slot.id,
            imageBase64 = snap.getString("imageBase64") ?: "",
            caption = snap.getString("caption") ?: "",
            authorName = snap.getString("authorName") ?: "",
            authorRole = PartnerRole.entries.firstOrNull { it.name == roleRaw } ?: PartnerRole.GIRL,
            updatedAtMillis = snap.getLong("updatedAtMillis") ?: 0L
        )
    }

    private suspend fun writeRoomPhoto(settings: PersistedSettings, photo: RoomPhoto) {
        if (isLiveFirebase(settings)) {
            FirebaseFirestore.getInstance()
                .collection("couples").document(settings.coupleId)
                .collection("photos").document(photo.slotId)
                .set(
                    mapOf(
                        "slotId" to photo.slotId,
                        "imageBase64" to photo.imageBase64,
                        "caption" to photo.caption,
                        "authorName" to photo.authorName,
                        "authorRole" to photo.authorRole.name,
                        "updatedAtMillis" to photo.updatedAtMillis
                    )
                ).await()
        } else {
            prefs.upsertDemoRoomPhoto(photo)
        }
    }

    suspend fun resetDemoBattery() {
        prefs.updateDemoPartnerTelemetry(battery = 78, isCharging = true)
        syncWidgetSnapshot()
    }

    suspend fun addMilestone(title: String, targetEpochDay: Long, icon: String) {
        val id = "ms_${System.currentTimeMillis()}"
        val milestone = Milestone(
            id = id,
            title = title.trim().ifEmpty { "Special Day" }.take(100),
            targetEpochDay = targetEpochDay,
            icon = icon.ifBlank { "✨" }.take(16)
        )
        val settings = prefs.settingsFlow.first()
        if (isLiveFirebase(settings)) {
            FirebaseFirestore.getInstance()
                .collection("couples").document(settings.coupleId)
                .collection("milestones").document(id)
                .set(
                    mapOf(
                        "title" to milestone.title,
                        "targetEpochDay" to milestone.targetEpochDay,
                        "icon" to milestone.icon
                    )
                ).await()
        } else {
            val demo = prefs.demoFlow.first()
            prefs.updateDemoMilestones(DateUtils.sortMilestones(demo.milestones + milestone))
        }
        syncWidgetSnapshot()
    }

    suspend fun deleteMilestone(id: String) {
        val settings = prefs.settingsFlow.first()
        if (isLiveFirebase(settings)) {
            FirebaseFirestore.getInstance()
                .collection("couples").document(settings.coupleId)
                .collection("milestones").document(id)
                .delete()
                .await()
        } else {
            val demo = prefs.demoFlow.first()
            prefs.updateDemoMilestones(demo.milestones.filterNot { it.id == id })
        }
        syncWidgetSnapshot()
    }

    suspend fun refreshMyTelemetry(): CoupleRoomState {
        _refreshing.value = true
        return try {
            val telemetry = TelemetryCollector.collect(context)
            val settings = prefs.settingsFlow.first()
            val now = System.currentTimeMillis()
            if (isLiveFirebase(settings)) {
                val uid = ensureSignedInUid()
                if (uid != null) {
                    val data = mutableMapOf<String, Any>(
                        "role" to settings.myRole.name,
                        "name" to settings.myName.trim().ifBlank { "You" }.take(60),
                        "batteryLevel" to telemetry.batteryLevel,
                        "isCharging" to telemetry.isCharging,
                        "lastUpdatedMillis" to now
                    )
                    if (telemetry.latitude != null && telemetry.longitude != null) {
                        data["latitude"] = telemetry.latitude
                        data["longitude"] = telemetry.longitude
                    }
                    FirebaseFirestore.getInstance()
                        .collection("couples").document(settings.coupleId)
                        .collection("members").document(uid)
                        .set(data, SetOptions.merge())
                        .await()
                }
            } else {
                prefs.updateDemoMyTelemetry(
                    lat = telemetry.latitude,
                    lon = telemetry.longitude,
                    battery = telemetry.batteryLevel,
                    isCharging = telemetry.isCharging
                )
            }
            syncWidgetSnapshot()
            getCurrentSnapshot()
        } catch (e: Exception) {
            _error.value = e.message
            getCurrentSnapshot()
        } finally {
            _refreshing.value = false
        }
    }

    suspend fun syncWidgetSnapshot() {
        val state = getCurrentSnapshot()
        val next = DateUtils.nextUpcomingMilestone(state.milestones)
        if (!state.isDemoMode && state.partner.name.isNotBlank()) {
            prefs.setSyncedPartnerName(state.partner.name)
        }
        prefs.saveWidgetSnapshot(
            distanceKm = state.distanceKm,
            hasBothLocations = state.hasBothLocations,
            partner = state.partner,
            nextMilestone = next,
            startEpochDay = state.relationshipStartEpochDay
        )
        WidgetUpdater.updateAllWidgets(context)
    }

    suspend fun createPairingCode(): PairingResult {
        val settings = prefs.settingsFlow.first()
        val code = PairingCodeUtils.generateCode()
        val coupleId = "couple_${UUID.randomUUID().toString().take(8)}"

        if (!hasFirebaseConfig) {
            prefs.setPairing(coupleId, code, demoModeForced = true)
            return PairingResult.Success(coupleId, code)
        }

        val googleUser = currentGoogleUser()
            ?: return PairingResult.Error("Please sign in with your Google account first.")

        return runCatching {
            val uid = googleUser.uid
            val db = FirebaseFirestore.getInstance()
            val now = System.currentTimeMillis()
            val safeName = settings.myName.trim().ifBlank {
                googleUser.displayName?.trim().orEmpty().ifBlank { "You" }
            }.take(60)
            val coupleRef = db.collection("couples").document(coupleId)
            coupleRef.set(
                mapOf(
                    "memberUids" to listOf(uid),
                    "relationshipStartEpochDay" to settings.relationshipStartEpochDay,
                    "lightingMode" to settings.lightingMode.name,
                    "createdAtMillis" to now,
                    "fridgeNote" to mapOf(
                        "text" to "We're paired! Tap to write our first note.",
                        "authorName" to safeName,
                        "authorRole" to settings.myRole.name,
                        "updatedAtMillis" to now
                    )
                )
            ).await()
            val telemetry = TelemetryCollector.collect(context)
            val memberData = mutableMapOf<String, Any>(
                "role" to settings.myRole.name,
                "name" to safeName,
                "isFree" to true,
                "busyActivity" to BusyActivity.NONE.name,
                "batteryLevel" to telemetry.batteryLevel,
                "isCharging" to telemetry.isCharging,
                "lastUpdatedMillis" to now
            )
            if (telemetry.latitude != null && telemetry.longitude != null) {
                memberData["latitude"] = telemetry.latitude
                memberData["longitude"] = telemetry.longitude
            }
            coupleRef.collection("members").document(uid).set(memberData).await()
            db.collection("pairings").document(code).set(
                mapOf(
                    "coupleId" to coupleId,
                    "hostUid" to uid,
                    "createdAtMillis" to now
                )
            ).await()
            saveUserLink(uid, coupleId, code, settings.myRole)
            prefs.setMyIdentity(settings.myRole, safeName)
            prefs.setPairing(coupleId, code, demoModeForced = false)
            syncWidgetSnapshot()
            PairingResult.Success(coupleId, code)
        }.getOrElse { e ->
            PairingResult.Error(e.message ?: "Failed to create pairing code.")
        }
    }

    suspend fun joinPairingCode(rawCode: String): PairingResult {
        val code = PairingCodeUtils.normalize(rawCode)
        if (!PairingCodeUtils.isValidCode(code)) {
            return PairingResult.Error("Enter a valid 6-digit pairing code.")
        }

        if (!hasFirebaseConfig) {
            prefs.setPairing("demo_paired_$code", code, demoModeForced = true)
            return PairingResult.Success("demo_paired_$code", code)
        }

        val googleUser = currentGoogleUser()
            ?: return PairingResult.Error("Please sign in with your Google account first.")

        return runCatching {
            val uid = googleUser.uid
            val db = FirebaseFirestore.getInstance()
            val pairingDoc = db.collection("pairings").document(code).get().await()
            val coupleId = pairingDoc.getString("coupleId")
                ?: return PairingResult.Error("Pairing code not found.")
            val settings = prefs.settingsFlow.first()
            val safeName = settings.myName.trim().ifBlank {
                googleUser.displayName?.trim().orEmpty().ifBlank { "You" }
            }.take(60)
            val telemetry = TelemetryCollector.collect(context)
            val now = System.currentTimeMillis()
            db.collection("couples").document(coupleId)
                .update("memberUids", FieldValue.arrayUnion(uid))
                .await()
            val memberData = mutableMapOf<String, Any>(
                "role" to settings.myRole.name,
                "name" to safeName,
                "isFree" to true,
                "busyActivity" to BusyActivity.NONE.name,
                "batteryLevel" to telemetry.batteryLevel,
                "isCharging" to telemetry.isCharging,
                "lastUpdatedMillis" to now
            )
            if (telemetry.latitude != null && telemetry.longitude != null) {
                memberData["latitude"] = telemetry.latitude
                memberData["longitude"] = telemetry.longitude
            }
            db.collection("couples").document(coupleId)
                .collection("members").document(uid)
                .set(memberData, SetOptions.merge())
                .await()
            saveUserLink(uid, coupleId, code, settings.myRole)
            prefs.setMyIdentity(settings.myRole, safeName)
            prefs.setPairing(coupleId, code, demoModeForced = false)
            syncWidgetSnapshot()
            PairingResult.Success(coupleId, code)
        }.getOrElse { e ->
            PairingResult.Error(e.message ?: "Failed to join pairing code.")
        }
    }

    private suspend fun saveUserLink(uid: String, coupleId: String, code: String, role: PartnerRole) {
        runCatching {
            FirebaseFirestore.getInstance()
                .collection("users").document(uid)
                .set(
                    mapOf(
                        "coupleId" to coupleId,
                        "activePairingCode" to code,
                        "role" to role.name,
                        "updatedAtMillis" to System.currentTimeMillis()
                    )
                ).await()
        }
    }

    private fun isLiveFirebase(settings: PersistedSettings): Boolean {
        val demoForced = BuildConfig.ENABLE_DEMO_MODE && settings.demoModeForced
        return hasFirebaseConfig && !demoForced && settings.coupleId.isNotBlank()
    }

    private suspend fun ensureSignedInUid(): String? {
        if (!hasFirebaseConfig) return null
        val auth = FirebaseAuth.getInstance()
        return auth.currentUser?.uid
    }

    fun clearError() {
        _error.value = null
    }
}
