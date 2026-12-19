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
    val milestones: List<Milestone> = emptyList(),
    val latestEvent: RoomEvent? = null,
    val distanceKm: Double = 4.2,
    val hasBothLocations: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null
)
