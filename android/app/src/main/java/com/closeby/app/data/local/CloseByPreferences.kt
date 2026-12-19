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
import com.closeby.app.data.model.PartnerProfile
import com.closeby.app.data.model.PartnerRole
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
    val lastMilestoneAlertKey: String = ""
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
            lastMilestoneAlertKey = p[Keys.LAST_MILESTONE_ALERT] ?: ""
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
