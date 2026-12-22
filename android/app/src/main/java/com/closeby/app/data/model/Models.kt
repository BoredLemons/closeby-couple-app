package com.closeby.app.data.model

enum class LightingMode {
    DAY,
    NIGHT
}

enum class PartnerRole {
    BOY,
    GIRL;

    val opposite: PartnerRole
        get() = if (this == BOY) GIRL else BOY
}

enum class BusyActivity {
    NONE,
    READING,
    LAPTOP
}

enum class ReactionType {
    POKE,
    HEART
}

enum class MoodType(val emoji: String, val label: String, val colorHex: Long) {
    HAPPY("😊", "Happy", 0xFFF4C563),
    COZY("☕", "Cozy", 0xFFD99A6C),
    LOVED("💖", "Loved", 0xFFE37D6B),
    CALM("🌿", "Calm", 0xFF8AB09B),
    TIRED("😴", "Tired", 0xFF7E9BB2),
    STRESSED("🌧️", "Stressed", 0xFF9E8A9E)
}

enum class PhotoSlot(val id: String, val label: String) {
    POLAROID_1("polaroid_1", "Polaroid 1"),
    POLAROID_2("polaroid_2", "Polaroid 2"),
    POLAROID_3("polaroid_3", "Polaroid 3"),
    SHELF_FRAME("shelf_frame", "Shelf Frame")
}

enum class AppTab(val routeKey: String) {
    LOCATION("location"),
    ROOM("room"),
    US("us");

    companion object {
        fun fromRouteKey(key: String?): AppTab {
            return entries.firstOrNull { it.routeKey.equals(key, ignoreCase = true) } ?: ROOM
        }
    }
}

data class PartnerProfile(
    val uid: String = "",
    val role: PartnerRole = PartnerRole.GIRL,
    val name: String = "Alex",
    val isFree: Boolean = true,
    val busyActivity: BusyActivity = BusyActivity.NONE,
    val statusText: String = "",
    val latitude: Double = 37.7749,
    val longitude: Double = -122.4194,
    val hasValidLocation: Boolean = false,
    val batteryLevel: Int = 78,
    val isCharging: Boolean = true,
    val lastUpdatedMillis: Long = System.currentTimeMillis()
)

data class FridgeNote(
    val text: String = "Don't forget our movie night tonight! I'll grab the caramel popcorn on my way over.",
    val authorName: String = "Alex",
    val authorRole: PartnerRole = PartnerRole.BOY,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class LatteArtPost(
    val imageBase64: String = "",
    val caption: String = "Fresh morning pour!",
    val authorName: String = "Partner",
    val authorRole: PartnerRole = PartnerRole.GIRL,
    val updatedAtMillis: Long = 0L,
    val commentText: String = "",
    val commentAuthorName: String = "",
    val commentAuthorRole: PartnerRole = PartnerRole.BOY,
    val commentUpdatedAtMillis: Long = 0L
)

data class MoodEntry(
    val dateKey: String = "",
    val uid: String = "",
    val authorName: String = "",
    val authorRole: PartnerRole = PartnerRole.GIRL,
    val mood: MoodType = MoodType.COZY,
    val reason: String = "",
    val updatedAtMillis: Long = 0L,
    val imageBase64: String = "",
    val imagesBase64: List<String> = emptyList()
) {
    val allImages: List<String>
        get() = when {
            imagesBase64.isNotEmpty() -> imagesBase64.filter { it.isNotBlank() }
            imageBase64.isNotBlank() -> listOf(imageBase64)
            else -> emptyList()
        }
}

data class RoomPhoto(
    val slotId: String = "",
    val imageBase64: String = "",
    val caption: String = "",
    val authorName: String = "",
    val authorRole: PartnerRole = PartnerRole.GIRL,
    val updatedAtMillis: Long = 0L
)

data class Milestone(
    val id: String = "",
    val title: String = "",
    val targetEpochDay: Long = 0L,
    val icon: String = "💖"
)

data class RoomEvent(
    val id: String = "",
    val type: ReactionType = ReactionType.HEART,
    val fromUid: String = "",
    val fromName: String = "",
    val fromRole: PartnerRole = PartnerRole.BOY,
    val toRole: PartnerRole = PartnerRole.GIRL,
    val message: String = "",
    val createdAtMillis: Long = 0L
)

data class CoupleRoomState(
    val isDemoMode: Boolean = true,
    val hasFirebaseConfig: Boolean = false,
    val isSignedInWithGoogle: Boolean = false,
    val userEmail: String? = null,
    val userDisplayName: String? = null,
    val isPaired: Boolean = false,
    val coupleId: String = "",
    val activePairingCode: String = "",
    val myRole: PartnerRole = PartnerRole.GIRL,
    val lightingMode: LightingMode = LightingMode.DAY,
    val relationshipStartEpochDay: Long = 0L,
    val me: PartnerProfile = PartnerProfile(role = PartnerRole.GIRL, name = "You"),
    val partner: PartnerProfile = PartnerProfile(role = PartnerRole.BOY, name = "Partner"),
    val fridgeNote: FridgeNote = FridgeNote(),
    val latteArt: LatteArtPost = LatteArtPost(),
    val moods: List<MoodEntry> = emptyList(),
    val roomPhotos: Map<String, RoomPhoto> = emptyMap(),
    val milestones: List<Milestone> = emptyList(),
    val latestEvent: RoomEvent? = null,
    val distanceKm: Double = 4.2,
    val hasBothLocations: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null
)
