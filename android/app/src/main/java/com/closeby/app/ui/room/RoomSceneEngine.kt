package com.closeby.app.ui.room

import android.content.Context
import com.closeby.app.data.model.PartnerProfile
import com.closeby.app.data.model.PartnerRole
import com.closeby.app.ui.PokeActionState

/**
 * Unified 8-scenario Barista Coffee Shop Wing matrix (2x2 status grid + 4 contextual pokes).
 *
 * Every single scene shares the exact same Living Room + Coffee Shop Wing layout
 * (never reverts to the legacy living-room-only room), keeping the espresso counter,
 * round café table, heart latte art mug, and butter-yellow feedback note consistently in place.
 */
enum class RoomSceneKey(val baseResName: String) {
    // 2x2 Status Matrix (Boy: Free/Working | Girl: Free/Barista)
    BONDING_COUCH("scene_bonding_couch"),                    // Boy Free + Girl Free
    BOY_WORKING("scene_boy_working"),                        // Boy Working (laptop desk) + Girl Free
    GIRL_BARISTA("scene_girl_barista"),                      // Boy Free + Girl Barista (espresso counter)
    BOTH_WORKING("scene_both_working"),                      // Boy Working (desk) + Girl Barista (counter)

    // 4 Contextual Poke Scenarios (real finger-to-cheek contact!)
    POKE_BOY_TO_GIRL_COUCH("scene_poke_boy_to_girl_couch"),      // Boy pokes Girl (couch)
    POKE_GIRL_TO_BOY_COUCH("scene_poke_girl_to_boy_couch"),      // Girl pokes Boy (couch)
    POKE_GIRL_TO_BOY_DESK("scene_poke_girl_to_boy_desk"),        // Girl pokes Boy working at laptop desk
    POKE_BOY_TO_GIRL_BARISTA("scene_poke_boy_to_girl_barista")   // Boy pokes Girl working as Barista
}

data class SceneHotspots(
    val boyCenterX: Float,
    val boyCenterY: Float,
    val girlCenterX: Float,
    val girlCenterY: Float,
    val catCenterX: Float,
    val catCenterY: Float
)

object RoomSceneResolver {
    fun resolve(
        boy: PartnerProfile,
        girl: PartnerProfile,
        activePoke: PokeActionState?
    ): RoomSceneKey {
        // Any non-free status maps to Working (Boy laptop desk) / Barista (Girl espresso counter),
        // keeping legacy Firestore docs with BusyActivity.READING working cleanly.
        val boyWorking = !boy.isFree
        val girlBarista = !girl.isFree

        if (activePoke != null) {
            return if (activePoke.pokerRole == PartnerRole.BOY) {
                if (girlBarista) RoomSceneKey.POKE_BOY_TO_GIRL_BARISTA
                else RoomSceneKey.POKE_BOY_TO_GIRL_COUCH
            } else {
                if (boyWorking) RoomSceneKey.POKE_GIRL_TO_BOY_DESK
                else RoomSceneKey.POKE_GIRL_TO_BOY_COUCH
            }
        }

        return when {
            boyWorking && girlBarista -> RoomSceneKey.BOTH_WORKING
            boyWorking -> RoomSceneKey.BOY_WORKING
            girlBarista -> RoomSceneKey.GIRL_BARISTA
            else -> RoomSceneKey.BONDING_COUCH
        }
    }

    fun resolveOptionalSceneDrawable(context: Context, key: RoomSceneKey, isNight: Boolean): Int {
        val suffix = if (isNight) "_night" else "_day"
        val candidates = listOf(key.baseResName, "scene_bonding_couch", "room_bg")
        for (base in candidates) {
            val id = context.resources.getIdentifier(base + suffix, "drawable", context.packageName)
            if (id != 0) return id
            val dayId = context.resources.getIdentifier(base + "_day", "drawable", context.packageName)
            if (dayId != 0) return dayId
        }
        return 0
    }

    /**
     * Normalized (x, y) center points measured directly from the 8 unified
     * 16:9 Living Room + Barista Coffee Shop Wing dioramas.
     */
    fun hotspotsFor(key: RoomSceneKey): SceneHotspots {
        return when (key) {
            RoomSceneKey.BONDING_COUCH -> SceneHotspots(
                boyCenterX = 0.285f, boyCenterY = 0.655f,
                girlCenterX = 0.425f, girlCenterY = 0.705f,
                catCenterX = 0.578f, catCenterY = 0.770f
            )
            RoomSceneKey.BOY_WORKING -> SceneHotspots(
                boyCenterX = 0.312f, boyCenterY = 0.655f,
                girlCenterX = 0.482f, girlCenterY = 0.520f,
                catCenterX = 0.578f, catCenterY = 0.770f
            )
            RoomSceneKey.GIRL_BARISTA -> SceneHotspots(
                boyCenterX = 0.340f, boyCenterY = 0.555f,
                girlCenterX = 0.768f, girlCenterY = 0.560f,
                catCenterX = 0.578f, catCenterY = 0.770f
            )
            RoomSceneKey.BOTH_WORKING -> SceneHotspots(
                boyCenterX = 0.338f, boyCenterY = 0.655f,
                girlCenterX = 0.902f, girlCenterY = 0.545f,
                catCenterX = 0.578f, catCenterY = 0.770f
            )
            RoomSceneKey.POKE_BOY_TO_GIRL_COUCH -> SceneHotspots(
                boyCenterX = 0.365f, boyCenterY = 0.560f,
                girlCenterX = 0.460f, girlCenterY = 0.560f,
                catCenterX = 0.578f, catCenterY = 0.770f
            )
            RoomSceneKey.POKE_GIRL_TO_BOY_COUCH -> SceneHotspots(
                boyCenterX = 0.350f, boyCenterY = 0.560f,
                girlCenterX = 0.448f, girlCenterY = 0.560f,
                catCenterX = 0.578f, catCenterY = 0.770f
            )
            RoomSceneKey.POKE_GIRL_TO_BOY_DESK -> SceneHotspots(
                boyCenterX = 0.335f, boyCenterY = 0.650f,
                girlCenterX = 0.440f, girlCenterY = 0.610f,
                catCenterX = 0.578f, catCenterY = 0.770f
            )
            RoomSceneKey.POKE_BOY_TO_GIRL_BARISTA -> SceneHotspots(
                boyCenterX = 0.765f, boyCenterY = 0.560f,
                girlCenterX = 0.875f, girlCenterY = 0.575f,
                catCenterX = 0.578f, catCenterY = 0.770f
            )
        }
    }
}
