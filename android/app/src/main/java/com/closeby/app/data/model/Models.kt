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

enum class PicDropType {
    PHOTO,
    SKETCH,
    NOTE
}

enum class PicDropCardColor(val label: String, val bgHex: Long, val textHex: Long) {
    BUTTER_CREAM("Butter Cream", 0xFFFDF0C8, 0xFF46372E),
    BLUSH_CORAL("Blush Coral", 0xFFF9D8CE, 0xFF46372E),
    SAGE_MIST("Sage Mist", 0xFFDCEBE2, 0xFF2F4238),
    WARM_COCOA("Warm Cocoa", 0xFF6B5344, 0xFFFFFBF5);

    companion object {
        fun fromName(name: String?): PicDropCardColor {
            return entries.firstOrNull { it.name == name } ?: BUTTER_CREAM
        }
    }
}

data class PicDrop(
    val id: String = "",
    val type: PicDropType = PicDropType.NOTE,
    val imageBase64: String = "",
    val text: String = "",
    val cardColor: String = PicDropCardColor.BUTTER_CREAM.name,
    val authorUid: String = "",
    val authorName: String = "",
    val authorRole: PartnerRole = PartnerRole.GIRL,
    val createdAtMillis: Long = 0L
)

enum class DrawGuessCategory(val label: String, val emoji: String) {
    FOOD("Food", "🍜"),
    ANIMAL("Animal", "🐾"),
    MEMORY("Memory", "💛"),
    PLACE("Place", "📍"),
    MOVIE("Movie", "🎬"),
    OTHER("Other", "✨");

    companion object {
        fun fromName(name: String?): DrawGuessCategory {
            return entries.firstOrNull { it.name == name } ?: OTHER
        }
    }
}

enum class DrawGuessStatus {
    ACTIVE,
    WON,
    LOST
}

enum class QuizCategory(val label: String, val emoji: String) {
    THIS_OR_THAT("This or That", "⚡"),
    WHOS_MORE_LIKELY("Who's More Likely", "👀"),
    DAILY_FUN("Daily & Fun", "☀️"),
    DEEP_SWEET("Deep & Sweet", "💛");

    companion object {
        fun fromName(name: String?): QuizCategory {
            return entries.firstOrNull { it.name == name } ?: THIS_OR_THAT
        }
    }
}

enum class QuizRoundStatus {
    WAITING_FOR_PARTNER,
    REVEALED
}

data class CoupleQuizRound(
    val id: String = "",
    val questionId: String = "",
    val category: String = QuizCategory.THIS_OR_THAT.name,
    val questionText: String = "",
    val options: List<String> = emptyList(),
    val starterUid: String = "",
    val starterRole: PartnerRole = PartnerRole.GIRL,
    val starterName: String = "",
    val boyUid: String = "",
    val boyAnswer: String = "",
    val girlUid: String = "",
    val girlAnswer: String = "",
    val status: QuizRoundStatus = QuizRoundStatus.WAITING_FOR_PARTNER,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
) {
    val isMatch: Boolean
        get() = status == QuizRoundStatus.REVEALED &&
            boyAnswer.isNotBlank() &&
            girlAnswer.isNotBlank() &&
            boyAnswer.trim().equals(girlAnswer.trim(), ignoreCase = true)

    fun answerFor(role: PartnerRole): String = if (role == PartnerRole.BOY) boyAnswer else girlAnswer

    fun displayAnswer(role: PartnerRole, boyName: String, girlName: String): String {
        val raw = answerFor(role).trim()
        if (category == QuizCategory.WHOS_MORE_LIKELY.name) {
            return when (raw.uppercase()) {
                PartnerRole.BOY.name -> boyName.ifBlank { "Boy" }
                PartnerRole.GIRL.name -> girlName.ifBlank { "Girl" }
                else -> raw
            }
        }
        return raw
    }
}

data class DrawGuessRound(
    val id: String = "",
    val drawerUid: String = "",
    val drawerName: String = "",
    val drawerRole: PartnerRole = PartnerRole.GIRL,
    val category: String = DrawGuessCategory.OTHER.name,
    val answer: String = "",
    val hints: List<String> = emptyList(),
    val imageBase64: String = "",
    val guesses: List<String> = emptyList(),
    val status: DrawGuessStatus = DrawGuessStatus.ACTIVE,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)

enum class AlbumReactionType(val emoji: String, val label: String) {
    HEART("❤️", "Love"),
    LAUGH("😂", "Haha")
}

data class AlbumReaction(
    val itemId: String = "",
    val uid: String = "",
    val authorName: String = "",
    val authorRole: PartnerRole = PartnerRole.GIRL,
    val heart: Boolean = false,
    val laugh: Boolean = false,
    val updatedAtMillis: Long = 0L
)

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
    val isLoaded: Boolean = false,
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
    val picDrops: List<PicDrop> = emptyList(),
    val currentPicDropId: String = "",
    val drawGuessRounds: List<DrawGuessRound> = emptyList(),
    val quizRounds: List<CoupleQuizRound> = emptyList(),
    val answeredQuizIds: Set<String> = emptySet(),
    val albumReactions: List<AlbumReaction> = emptyList(),
    val milestones: List<Milestone> = emptyList(),
    val latestEvent: RoomEvent? = null,
    val distanceKm: Double = 4.2,
    val hasBothLocations: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null
) {
    val currentPicDrop: PicDrop?
        get() = picDrops.firstOrNull { it.id == currentPicDropId }
            ?: picDrops.maxByOrNull { it.createdAtMillis }
}
