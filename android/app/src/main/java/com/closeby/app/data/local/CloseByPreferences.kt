package com.closeby.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.closeby.app.data.model.BusyActivity
import com.closeby.app.data.model.FridgeNote
import com.closeby.app.data.model.LatteArtPost
import com.closeby.app.data.model.LightingMode
import com.closeby.app.data.model.Milestone
import com.closeby.app.data.model.MoodEntry
import com.closeby.app.data.model.MoodType
import com.closeby.app.data.model.PartnerProfile
import com.closeby.app.data.model.PartnerRole
import com.closeby.app.data.model.RoomPhoto
import com.closeby.app.util.DateUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.closeByDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "closeby_preferences"
)

data class WidgetSnapshot(
    val myRole: PartnerRole = PartnerRole.GIRL,
    val myName: String = "You",
    val partnerName: String = "Partner",
    val distanceKm: Double = 4.2,
    val hasBothLocations: Boolean = true,
    val partnerBattery: Int = 78,
    val partnerCharging: Boolean = true,
    val partnerUpdatedAtMillis: Long = System.currentTimeMillis(),
    val nextMilestoneTitle: String = "3rd Anniversary",
    val nextMilestoneTargetEpochDay: Long = DateUtils.todayEpochDay() + 41L,
    val nextMilestoneIcon: String = "💍",
    val relationshipStartEpochDay: Long = DateUtils.todayEpochDay() - 216L
)

data class PersistedSettings(
    val coupleId: String = "",
    val activePairingCode: String = "",
    val myRole: PartnerRole = PartnerRole.GIRL,
    val myName: String = "You",
    val partnerName: String = "Partner",
    val lightingMode: LightingMode = LightingMode.DAY,
    val demoModeForced: Boolean = true,
    val permissionsPrompted: Boolean = false,
    val relationshipStartEpochDay: Long = DateUtils.todayEpochDay() - 216L,
    val lastLowBatteryAlertMillis: Long = 0L,
    val lastSeenEventId: String = "",
    val lastMilestoneAlertKey: String = "",
    val actionBaselineSeeded: Boolean = false,
    val lastSeenFridgeAt: Long = 0L,
    val lastSeenLattePhotoAt: Long = 0L,
    val lastSeenLatteCommentAt: Long = 0L,
    val lastSeenPartnerFree: Int = -1,
    val lastSeenLighting: String = "",
    val lastSeenMilestoneIds: Set<String> = emptySet(),
    val lastSeenMoodAt: Long = 0L,
    val lastSeenPhotoAt: Long = 0L
)

data class DemoSnapshot(
    val myFree: Boolean = true,
    val myBusyActivity: BusyActivity = BusyActivity.NONE,
    val partnerFree: Boolean = true,
    val partnerBusyActivity: BusyActivity = BusyActivity.NONE,
    val myLat: Double = 37.7749,
    val myLon: Double = -122.4194,
    val myBattery: Int = 86,
    val myCharging: Boolean = false,
    val myUpdatedAt: Long = System.currentTimeMillis(),
    val partnerLat: Double = 37.8044,
    val partnerLon: Double = -122.4484,
    val partnerBattery: Int = 78,
    val partnerCharging: Boolean = true,
    val partnerUpdatedAt: Long = System.currentTimeMillis() - 180_000L,
    val fridgeNote: FridgeNote = FridgeNote(),
    val latteArt: LatteArtPost = LatteArtPost(),
    val moods: List<MoodEntry> = emptyList(),
    val roomPhotos: Map<String, RoomPhoto> = emptyMap(),
    val milestones: List<Milestone> = defaultMilestones()
)

fun defaultMilestones(): List<Milestone> {
    val today = DateUtils.todayEpochDay()
    return listOf(
        Milestone(
            id = "ms_anniversary",
            title = "3rd Anniversary",
            targetEpochDay = today + 41L,
            icon = "💍"
        ),
        Milestone(
            id = "ms_birthday",
            title = "Partner's Birthday",
            targetEpochDay = today + 77L,
            icon = "🎂"
        ),
        Milestone(
            id = "ms_cabin",
            title = "Weekend Cabin Trip",
            targetEpochDay = today + 112L,
            icon = "🏕️"
        )
    )
}

class CloseByPreferences(private val context: Context) {

    private object Keys {
        val COUPLE_ID = stringPreferencesKey("couple_id")
        val PAIRING_CODE = stringPreferencesKey("pairing_code")
        val MY_ROLE = stringPreferencesKey("my_role")
        val MY_NAME = stringPreferencesKey("my_name")
        val PARTNER_NAME = stringPreferencesKey("partner_name")
        val LIGHTING_MODE = stringPreferencesKey("lighting_mode")
        val DEMO_MODE = booleanPreferencesKey("demo_mode_forced")
        val PERMISSIONS_PROMPTED = booleanPreferencesKey("permissions_prompted")
        val START_EPOCH_DAY = longPreferencesKey("start_epoch_day")
        val LAST_LOW_BAT_ALERT = longPreferencesKey("last_low_bat_alert")
        val LAST_EVENT_ID = stringPreferencesKey("last_event_id")
        val LAST_MILESTONE_ALERT = stringPreferencesKey("last_milestone_alert")
        val ACTION_BASELINE_SEEDED = booleanPreferencesKey("action_baseline_seeded")
        val LAST_SEEN_FRIDGE_AT = longPreferencesKey("last_seen_fridge_at")
        val LAST_SEEN_LATTE_PHOTO_AT = longPreferencesKey("last_seen_latte_photo_at")
        val LAST_SEEN_LATTE_COMMENT_AT = longPreferencesKey("last_seen_latte_comment_at")
        val LAST_SEEN_PARTNER_FREE = intPreferencesKey("last_seen_partner_free")
        val LAST_SEEN_LIGHTING = stringPreferencesKey("last_seen_lighting")
        val LAST_SEEN_MILESTONE_IDS = stringPreferencesKey("last_seen_milestone_ids")
        val LAST_SEEN_MOOD_AT = longPreferencesKey("last_seen_mood_at")
        val LAST_SEEN_PHOTO_AT = longPreferencesKey("last_seen_photo_at")

        // Demo state
        val DEMO_MY_FREE = booleanPreferencesKey("demo_my_free")
        val DEMO_MY_BUSY_ACTIVITY = stringPreferencesKey("demo_my_busy_activity")
        val DEMO_PARTNER_FREE = booleanPreferencesKey("demo_partner_free")
        val DEMO_PARTNER_BUSY_ACTIVITY = stringPreferencesKey("demo_partner_busy_activity")
        val DEMO_MY_LAT = doublePreferencesKey("demo_my_lat")
        val DEMO_MY_LON = doublePreferencesKey("demo_my_lon")
        val DEMO_MY_BAT = intPreferencesKey("demo_my_bat")
        val DEMO_MY_CHG = booleanPreferencesKey("demo_my_chg")
        val DEMO_MY_UPDATED = longPreferencesKey("demo_my_updated")
        val DEMO_PARTNER_LAT = doublePreferencesKey("demo_partner_lat")
        val DEMO_PARTNER_LON = doublePreferencesKey("demo_partner_lon")
        val DEMO_PARTNER_BAT = intPreferencesKey("demo_partner_bat")
        val DEMO_PARTNER_CHG = booleanPreferencesKey("demo_partner_chg")
        val DEMO_PARTNER_UPDATED = longPreferencesKey("demo_partner_updated")
        val DEMO_FRIDGE_TEXT = stringPreferencesKey("demo_fridge_text")
        val DEMO_FRIDGE_AUTHOR = stringPreferencesKey("demo_fridge_author")
        val DEMO_FRIDGE_ROLE = stringPreferencesKey("demo_fridge_role")
        val DEMO_FRIDGE_UPDATED = longPreferencesKey("demo_fridge_updated")
        val DEMO_LATTE_IMAGE_B64 = stringPreferencesKey("demo_latte_image_b64")
        val DEMO_LATTE_CAPTION = stringPreferencesKey("demo_latte_caption")
        val DEMO_LATTE_AUTHOR = stringPreferencesKey("demo_latte_author")
        val DEMO_LATTE_ROLE = stringPreferencesKey("demo_latte_role")
        val DEMO_LATTE_UPDATED = longPreferencesKey("demo_latte_updated")
        val DEMO_LATTE_COMMENT = stringPreferencesKey("demo_latte_comment")
        val DEMO_LATTE_COMMENT_AUTHOR = stringPreferencesKey("demo_latte_comment_author")
        val DEMO_LATTE_COMMENT_ROLE = stringPreferencesKey("demo_latte_comment_role")
        val DEMO_LATTE_COMMENT_UPDATED = longPreferencesKey("demo_latte_comment_updated")
        val DEMO_MOODS_JSON = stringPreferencesKey("demo_moods_json")
        val DEMO_PHOTOS_JSON = stringPreferencesKey("demo_photos_json")
        val DEMO_MILESTONES_JSON = stringPreferencesKey("demo_milestones_json")

        // Widget snapshot (shared between Demo & Firebase live sync)
        val W_DISTANCE_KM = doublePreferencesKey("widget_distance_km")
        val W_HAS_BOTH_LOC = booleanPreferencesKey("widget_has_both_loc")
        val W_PARTNER_BAT = intPreferencesKey("widget_partner_bat")
        val W_PARTNER_CHG = booleanPreferencesKey("widget_partner_chg")
        val W_PARTNER_UPDATED = longPreferencesKey("widget_partner_updated")
        val W_MS_TITLE = stringPreferencesKey("widget_ms_title")
        val W_MS_EPOCH = longPreferencesKey("widget_ms_epoch")
        val W_MS_ICON = stringPreferencesKey("widget_ms_icon")
    }

    val settingsFlow: Flow<PersistedSettings> = context.closeByDataStore.data.map { p ->
        val defaultStart = DateUtils.todayEpochDay() - 216L
        PersistedSettings(
            coupleId = p[Keys.COUPLE_ID] ?: "",
            activePairingCode = p[Keys.PAIRING_CODE] ?: "",
            myRole = parseRole(p[Keys.MY_ROLE], PartnerRole.GIRL),
            myName = p[Keys.MY_NAME] ?: "You",
            partnerName = p[Keys.PARTNER_NAME] ?: "Partner",
            lightingMode = if (p[Keys.LIGHTING_MODE] == LightingMode.NIGHT.name) {
                LightingMode.NIGHT
            } else {
                LightingMode.DAY
            },
            demoModeForced = p[Keys.DEMO_MODE] ?: true,
            permissionsPrompted = p[Keys.PERMISSIONS_PROMPTED] ?: false,
            relationshipStartEpochDay = p[Keys.START_EPOCH_DAY] ?: defaultStart,
            lastLowBatteryAlertMillis = p[Keys.LAST_LOW_BAT_ALERT] ?: 0L,
            lastSeenEventId = p[Keys.LAST_EVENT_ID] ?: "",
            lastMilestoneAlertKey = p[Keys.LAST_MILESTONE_ALERT] ?: "",
            actionBaselineSeeded = p[Keys.ACTION_BASELINE_SEEDED] ?: false,
            lastSeenFridgeAt = p[Keys.LAST_SEEN_FRIDGE_AT] ?: 0L,
            lastSeenLattePhotoAt = p[Keys.LAST_SEEN_LATTE_PHOTO_AT] ?: 0L,
            lastSeenLatteCommentAt = p[Keys.LAST_SEEN_LATTE_COMMENT_AT] ?: 0L,
            lastSeenPartnerFree = p[Keys.LAST_SEEN_PARTNER_FREE] ?: -1,
            lastSeenLighting = p[Keys.LAST_SEEN_LIGHTING] ?: "",
            lastSeenMilestoneIds = (p[Keys.LAST_SEEN_MILESTONE_IDS] ?: "")
                .split(",").filter { it.isNotBlank() }.toSet(),
            lastSeenMoodAt = p[Keys.LAST_SEEN_MOOD_AT] ?: 0L,
            lastSeenPhotoAt = p[Keys.LAST_SEEN_PHOTO_AT] ?: 0L
        )
    }

    val demoFlow: Flow<DemoSnapshot> = context.closeByDataStore.data.map { p ->
        val now = System.currentTimeMillis()
        DemoSnapshot(
            myFree = p[Keys.DEMO_MY_FREE] ?: true,
            myBusyActivity = parseBusy(p[Keys.DEMO_MY_BUSY_ACTIVITY]),
            partnerFree = p[Keys.DEMO_PARTNER_FREE] ?: true,
            partnerBusyActivity = parseBusy(p[Keys.DEMO_PARTNER_BUSY_ACTIVITY]),
            myLat = p[Keys.DEMO_MY_LAT] ?: 37.7749,
            myLon = p[Keys.DEMO_MY_LON] ?: -122.4194,
            myBattery = p[Keys.DEMO_MY_BAT] ?: 86,
            myCharging = p[Keys.DEMO_MY_CHG] ?: false,
            myUpdatedAt = p[Keys.DEMO_MY_UPDATED] ?: now,
            partnerLat = p[Keys.DEMO_PARTNER_LAT] ?: 37.8044,
            partnerLon = p[Keys.DEMO_PARTNER_LON] ?: -122.4484,
            partnerBattery = p[Keys.DEMO_PARTNER_BAT] ?: 78,
            partnerCharging = p[Keys.DEMO_PARTNER_CHG] ?: true,
            partnerUpdatedAt = p[Keys.DEMO_PARTNER_UPDATED] ?: (now - 180_000L),
            fridgeNote = FridgeNote(
                text = p[Keys.DEMO_FRIDGE_TEXT]
                    ?: "Don't forget our movie night tonight! I'll grab the caramel popcorn on my way over.",
                authorName = p[Keys.DEMO_FRIDGE_AUTHOR] ?: (p[Keys.PARTNER_NAME] ?: "Partner"),
                authorRole = parseRole(p[Keys.DEMO_FRIDGE_ROLE], PartnerRole.BOY),
                updatedAtMillis = p[Keys.DEMO_FRIDGE_UPDATED] ?: (now - 3_600_000L)
            ),
            latteArt = LatteArtPost(
                imageBase64 = p[Keys.DEMO_LATTE_IMAGE_B64] ?: "",
                caption = p[Keys.DEMO_LATTE_CAPTION] ?: "Morning rosetta pour for you!",
                authorName = p[Keys.DEMO_LATTE_AUTHOR] ?: (p[Keys.PARTNER_NAME] ?: "Partner"),
                authorRole = parseRole(p[Keys.DEMO_LATTE_ROLE], PartnerRole.GIRL),
                updatedAtMillis = p[Keys.DEMO_LATTE_UPDATED] ?: 0L,
                commentText = p[Keys.DEMO_LATTE_COMMENT] ?: "",
                commentAuthorName = p[Keys.DEMO_LATTE_COMMENT_AUTHOR] ?: "",
                commentAuthorRole = parseRole(p[Keys.DEMO_LATTE_COMMENT_ROLE], PartnerRole.BOY),
                commentUpdatedAtMillis = p[Keys.DEMO_LATTE_COMMENT_UPDATED] ?: 0L
            ),
            moods = decodeMoods(p[Keys.DEMO_MOODS_JSON]),
            roomPhotos = decodeRoomPhotos(p[Keys.DEMO_PHOTOS_JSON]),
            milestones = decodeMilestones(p[Keys.DEMO_MILESTONES_JSON])
        )
    }

    suspend fun getWidgetSnapshot(): WidgetSnapshot {
        val p = context.closeByDataStore.data.first()
        val today = DateUtils.todayEpochDay()
        val defaultStart = today - 216L
        return WidgetSnapshot(
            myRole = parseRole(p[Keys.MY_ROLE], PartnerRole.GIRL),
            myName = p[Keys.MY_NAME] ?: "You",
            partnerName = p[Keys.PARTNER_NAME] ?: "Partner",
            distanceKm = p[Keys.W_DISTANCE_KM] ?: 4.2,
            hasBothLocations = p[Keys.W_HAS_BOTH_LOC] ?: true,
            partnerBattery = p[Keys.W_PARTNER_BAT] ?: (p[Keys.DEMO_PARTNER_BAT] ?: 78),
            partnerCharging = p[Keys.W_PARTNER_CHG] ?: (p[Keys.DEMO_PARTNER_CHG] ?: true),
            partnerUpdatedAtMillis = p[Keys.W_PARTNER_UPDATED] ?: System.currentTimeMillis(),
            nextMilestoneTitle = p[Keys.W_MS_TITLE] ?: "3rd Anniversary",
            nextMilestoneTargetEpochDay = p[Keys.W_MS_EPOCH] ?: (today + 41L),
            nextMilestoneIcon = p[Keys.W_MS_ICON] ?: "💍",
            relationshipStartEpochDay = p[Keys.START_EPOCH_DAY] ?: defaultStart
        )
    }

    suspend fun saveWidgetSnapshot(
        distanceKm: Double,
        hasBothLocations: Boolean,
        partner: PartnerProfile,
        nextMilestone: Milestone?,
        startEpochDay: Long
    ) {
        context.closeByDataStore.edit { p ->
            p[Keys.W_DISTANCE_KM] = distanceKm
            p[Keys.W_HAS_BOTH_LOC] = hasBothLocations
            p[Keys.W_PARTNER_BAT] = partner.batteryLevel
            p[Keys.W_PARTNER_CHG] = partner.isCharging
            p[Keys.W_PARTNER_UPDATED] = partner.lastUpdatedMillis
            p[Keys.PARTNER_NAME] = partner.name
            p[Keys.START_EPOCH_DAY] = startEpochDay
            if (nextMilestone != null) {
                p[Keys.W_MS_TITLE] = nextMilestone.title
                p[Keys.W_MS_EPOCH] = nextMilestone.targetEpochDay
                p[Keys.W_MS_ICON] = nextMilestone.icon
            }
        }
    }

    suspend fun setLightingMode(mode: LightingMode) {
        context.closeByDataStore.edit { it[Keys.LIGHTING_MODE] = mode.name }
    }

    suspend fun setMyIdentity(myRole: PartnerRole, myName: String) {
        context.closeByDataStore.edit { p ->
            p[Keys.MY_ROLE] = myRole.name
            p[Keys.MY_NAME] = myName.trim().ifBlank { "You" }.take(60)
        }
    }

    suspend fun setSyncedPartnerName(partnerName: String) {
        if (partnerName.isBlank()) return
        context.closeByDataStore.edit { it[Keys.PARTNER_NAME] = partnerName.trim().take(60) }
    }

    suspend fun setPermissionsPrompted(prompted: Boolean) {
        context.closeByDataStore.edit { it[Keys.PERMISSIONS_PROMPTED] = prompted }
    }

    suspend fun setRelationshipStartEpochDay(epochDay: Long) {
        context.closeByDataStore.edit { it[Keys.START_EPOCH_DAY] = epochDay }
    }

    suspend fun setPairing(coupleId: String, code: String, demoModeForced: Boolean) {
        context.closeByDataStore.edit { p ->
            p[Keys.COUPLE_ID] = coupleId
            p[Keys.PAIRING_CODE] = code
            p[Keys.DEMO_MODE] = demoModeForced
        }
    }

    suspend fun clearPairing() {
        context.closeByDataStore.edit { p ->
            p[Keys.COUPLE_ID] = ""
            p[Keys.PAIRING_CODE] = ""
            p[Keys.DEMO_MODE] = true
            p[Keys.ACTION_BASELINE_SEEDED] = false
        }
    }

    suspend fun setDemoModeForced(forced: Boolean) {
        context.closeByDataStore.edit { it[Keys.DEMO_MODE] = forced }
    }

    suspend fun markLowBatteryAlertSent(timestampMillis: Long) {
        context.closeByDataStore.edit { it[Keys.LAST_LOW_BAT_ALERT] = timestampMillis }
    }

    suspend fun markEventSeen(eventId: String) {
        context.closeByDataStore.edit { it[Keys.LAST_EVENT_ID] = eventId }
    }

    suspend fun markMilestoneAlertSent(key: String) {
        context.closeByDataStore.edit { it[Keys.LAST_MILESTONE_ALERT] = key }
    }

    suspend fun saveActionBaseline(
        eventId: String,
        fridgeAt: Long,
        lattePhotoAt: Long,
        latteCommentAt: Long,
        partnerFree: Int,
        lighting: String,
        milestoneIds: Set<String>,
        moodAt: Long,
        photoAt: Long
    ) {
        context.closeByDataStore.edit { p ->
            p[Keys.ACTION_BASELINE_SEEDED] = true
            p[Keys.LAST_EVENT_ID] = eventId
            p[Keys.LAST_SEEN_FRIDGE_AT] = fridgeAt
            p[Keys.LAST_SEEN_LATTE_PHOTO_AT] = lattePhotoAt
            p[Keys.LAST_SEEN_LATTE_COMMENT_AT] = latteCommentAt
            p[Keys.LAST_SEEN_PARTNER_FREE] = partnerFree
            p[Keys.LAST_SEEN_LIGHTING] = lighting
            p[Keys.LAST_SEEN_MILESTONE_IDS] = milestoneIds.joinToString(",")
            p[Keys.LAST_SEEN_MOOD_AT] = moodAt
            p[Keys.LAST_SEEN_PHOTO_AT] = photoAt
        }
    }

    suspend fun markMoodSeen(ts: Long) {
        context.closeByDataStore.edit { it[Keys.LAST_SEEN_MOOD_AT] = ts }
    }

    suspend fun markPhotoSeen(ts: Long) {
        context.closeByDataStore.edit { it[Keys.LAST_SEEN_PHOTO_AT] = ts }
    }

    suspend fun markFridgeSeen(ts: Long) {
        context.closeByDataStore.edit { it[Keys.LAST_SEEN_FRIDGE_AT] = ts }
    }

    suspend fun markLattePhotoSeen(ts: Long) {
        context.closeByDataStore.edit { it[Keys.LAST_SEEN_LATTE_PHOTO_AT] = ts }
    }

    suspend fun markLatteCommentSeen(ts: Long) {
        context.closeByDataStore.edit { it[Keys.LAST_SEEN_LATTE_COMMENT_AT] = ts }
    }

    suspend fun markPartnerFreeSeen(stateInt: Int) {
        context.closeByDataStore.edit { it[Keys.LAST_SEEN_PARTNER_FREE] = stateInt }
    }

    suspend fun markLightingSeen(mode: String) {
        context.closeByDataStore.edit { it[Keys.LAST_SEEN_LIGHTING] = mode }
    }

    suspend fun markMilestoneIdsSeen(ids: Set<String>) {
        context.closeByDataStore.edit { it[Keys.LAST_SEEN_MILESTONE_IDS] = ids.joinToString(",") }
    }

    suspend fun updateDemoMyStatus(isFree: Boolean, busyActivity: BusyActivity) {
        context.closeByDataStore.edit { p ->
            p[Keys.DEMO_MY_FREE] = isFree
            p[Keys.DEMO_MY_BUSY_ACTIVITY] = if (isFree) BusyActivity.NONE.name else busyActivity.name
        }
    }

    suspend fun updateDemoPartnerStatus(isFree: Boolean, busyActivity: BusyActivity) {
        context.closeByDataStore.edit { p ->
            p[Keys.DEMO_PARTNER_FREE] = isFree
            p[Keys.DEMO_PARTNER_BUSY_ACTIVITY] = if (isFree) BusyActivity.NONE.name else busyActivity.name
        }
    }

    suspend fun updateDemoMyTelemetry(lat: Double?, lon: Double?, battery: Int, isCharging: Boolean) {
        context.closeByDataStore.edit { p ->
            if (lat != null && lon != null) {
                p[Keys.DEMO_MY_LAT] = lat
                p[Keys.DEMO_MY_LON] = lon
            }
            p[Keys.DEMO_MY_BAT] = battery
            p[Keys.DEMO_MY_CHG] = isCharging
            p[Keys.DEMO_MY_UPDATED] = System.currentTimeMillis()
        }
    }

    suspend fun updateDemoPartnerTelemetry(battery: Int, isCharging: Boolean) {
        context.closeByDataStore.edit { p ->
            p[Keys.DEMO_PARTNER_BAT] = battery
            p[Keys.DEMO_PARTNER_CHG] = isCharging
            p[Keys.DEMO_PARTNER_UPDATED] = System.currentTimeMillis()
        }
    }

    suspend fun updateDemoFridgeNote(note: FridgeNote) {
        context.closeByDataStore.edit { p ->
            p[Keys.DEMO_FRIDGE_TEXT] = note.text
            p[Keys.DEMO_FRIDGE_AUTHOR] = note.authorName
            p[Keys.DEMO_FRIDGE_ROLE] = note.authorRole.name
            p[Keys.DEMO_FRIDGE_UPDATED] = note.updatedAtMillis
        }
    }

    suspend fun updateDemoLatteArt(post: LatteArtPost) {
        context.closeByDataStore.edit { p ->
            p[Keys.DEMO_LATTE_IMAGE_B64] = post.imageBase64
            p[Keys.DEMO_LATTE_CAPTION] = post.caption
            p[Keys.DEMO_LATTE_AUTHOR] = post.authorName
            p[Keys.DEMO_LATTE_ROLE] = post.authorRole.name
            p[Keys.DEMO_LATTE_UPDATED] = post.updatedAtMillis
            p[Keys.DEMO_LATTE_COMMENT] = post.commentText
            p[Keys.DEMO_LATTE_COMMENT_AUTHOR] = post.commentAuthorName
            p[Keys.DEMO_LATTE_COMMENT_ROLE] = post.commentAuthorRole.name
            p[Keys.DEMO_LATTE_COMMENT_UPDATED] = post.commentUpdatedAtMillis
        }
    }

    suspend fun updateDemoMilestones(milestones: List<Milestone>) {
        context.closeByDataStore.edit { p ->
            p[Keys.DEMO_MILESTONES_JSON] = encodeMilestones(milestones)
        }
    }

    suspend fun upsertDemoMood(entry: MoodEntry) {
        val current = demoFlow.first().moods.toMutableList()
        current.removeAll { it.dateKey == entry.dateKey && it.uid == entry.uid }
        current.add(entry)
        context.closeByDataStore.edit { p ->
            p[Keys.DEMO_MOODS_JSON] = encodeMoods(current)
        }
    }

    suspend fun upsertDemoRoomPhoto(photo: RoomPhoto) {
        val current = demoFlow.first().roomPhotos.toMutableMap()
        current[photo.slotId] = photo
        context.closeByDataStore.edit { p ->
            p[Keys.DEMO_PHOTOS_JSON] = encodeRoomPhotos(current)
        }
    }

    private fun encodeMoods(moods: List<MoodEntry>): String {
        val arr = JSONArray()
        moods.forEach { m ->
            arr.put(
                JSONObject()
                    .put("dateKey", m.dateKey)
                    .put("uid", m.uid)
                    .put("authorName", m.authorName)
                    .put("authorRole", m.authorRole.name)
                    .put("mood", m.mood.name)
                    .put("reason", m.reason)
                    .put("updatedAtMillis", m.updatedAtMillis)
                    .put("imageBase64", m.allImages.firstOrNull() ?: "")
                    .put("imagesBase64", JSONArray().apply { m.allImages.take(4).forEach { put(it) } })
            )
        }
        return arr.toString()
    }

    private fun decodeMoods(raw: String?): List<MoodEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val moodName = o.optString("mood")
                    val legacyImg = o.optString("imageBase64", "")
                    val imgsArr = o.optJSONArray("imagesBase64")
                    val imgsList = if (imgsArr != null && imgsArr.length() > 0) {
                        buildList {
                            for (j in 0 until imgsArr.length()) {
                                val s = imgsArr.optString(j, "")
                                if (s.isNotBlank()) add(s)
                            }
                        }
                    } else if (legacyImg.isNotBlank()) {
                        listOf(legacyImg)
                    } else {
                        emptyList()
                    }
                    add(
                        MoodEntry(
                            dateKey = o.optString("dateKey"),
                            uid = o.optString("uid"),
                            authorName = o.optString("authorName"),
                            authorRole = parseRole(o.optString("authorRole"), PartnerRole.GIRL),
                            mood = MoodType.entries.firstOrNull { it.name == moodName } ?: MoodType.COZY,
                            reason = o.optString("reason"),
                            updatedAtMillis = o.optLong("updatedAtMillis", 0L),
                            imageBase64 = legacyImg,
                            imagesBase64 = imgsList
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeRoomPhotos(photos: Map<String, RoomPhoto>): String {
        val root = JSONObject()
        photos.forEach { (slotId, p) ->
            root.put(
                slotId,
                JSONObject()
                    .put("slotId", p.slotId)
                    .put("imageBase64", p.imageBase64)
                    .put("caption", p.caption)
                    .put("authorName", p.authorName)
                    .put("authorRole", p.authorRole.name)
                    .put("updatedAtMillis", p.updatedAtMillis)
            )
        }
        return root.toString()
    }

    private fun decodeRoomPhotos(raw: String?): Map<String, RoomPhoto> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            val map = mutableMapOf<String, RoomPhoto>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val o = root.getJSONObject(k)
                map[k] = RoomPhoto(
                    slotId = o.optString("slotId", k),
                    imageBase64 = o.optString("imageBase64"),
                    caption = o.optString("caption"),
                    authorName = o.optString("authorName"),
                    authorRole = parseRole(o.optString("authorRole"), PartnerRole.GIRL),
                    updatedAtMillis = o.optLong("updatedAtMillis", 0L)
                )
            }
            map
        }.getOrDefault(emptyMap())
    }

    private fun parseRole(raw: String?, fallback: PartnerRole): PartnerRole {
        return PartnerRole.entries.firstOrNull { it.name == raw } ?: fallback
    }

    private fun parseBusy(raw: String?): BusyActivity {
        return BusyActivity.entries.firstOrNull { it.name == raw } ?: BusyActivity.NONE
    }

    private fun encodeMilestones(milestones: List<Milestone>): String {
        val array = JSONArray()
        milestones.forEach { m ->
            array.put(
                JSONObject()
                    .put("id", m.id)
                    .put("title", m.title)
                    .put("targetEpochDay", m.targetEpochDay)
                    .put("icon", m.icon)
            )
        }
        return array.toString()
    }

    private fun decodeMilestones(raw: String?): List<Milestone> {
        if (raw.isNullOrBlank()) return defaultMilestones()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        Milestone(
                            id = obj.optString("id"),
                            title = obj.optString("title"),
                            targetEpochDay = obj.optLong("targetEpochDay"),
                            icon = obj.optString("icon", "💖")
                        )
                    )
                }
            }.ifEmpty { defaultMilestones() }
        }.getOrDefault(defaultMilestones())
    }
}
