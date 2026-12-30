package com.closeby.app.ui.room

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.closeby.app.BuildConfig
import com.closeby.app.R
import com.closeby.app.data.model.BusyActivity
import com.closeby.app.data.model.CoupleRoomState
import com.closeby.app.data.model.LightingMode
import com.closeby.app.data.model.PartnerRole
import com.closeby.app.data.model.PhotoSlot
import com.closeby.app.data.model.ReactionType
import com.closeby.app.ui.BubbleFeedback
import com.closeby.app.ui.PokeActionState
import com.closeby.app.ui.theme.ClayAvatarBadge
import com.closeby.app.ui.theme.ClayFloatingNote
import com.closeby.app.ui.theme.ClayPill
import com.closeby.app.ui.theme.CloseByTheme
import com.closeby.app.ui.theme.CloseByType
import com.closeby.app.ui.theme.HeartbeatLine
import com.closeby.app.util.DateUtils
import com.closeby.app.util.GeoUtils
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun RoomScreen(
    state: CoupleRoomState,
    boyBubble: BubbleFeedback?,
    girlBubble: BubbleFeedback?,
    activePoke: PokeActionState?,
    catAwake: Boolean,
    catBurstId: Long,
    onOpenMilestones: () -> Unit,
    onOpenMap: () -> Unit,
    onOpenFridge: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenPolaroids: () -> Unit,
    onOpenShelfFrame: () -> Unit,
    onOpenPicDrop: () -> Unit,
    hasUnreadPicDrop: Boolean,
    onOpenGamesHub: () -> Unit,
    hasPendingGameTurn: Boolean,
    onOpenLatteArtPhoto: () -> Unit,
    onOpenLatteArtNote: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleLighting: () -> Unit,
    onReaction: (ReactionType, PartnerRole) -> Unit,
    onSetMyStatus: (Boolean, BusyActivity) -> Unit,
    onTapCat: () -> Unit,
    onSwitchDemoPov: () -> Unit,
    onComingSoon: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = CloseByTheme.colors
    val isNight = state.lightingMode == LightingMode.NIGHT
    val scrollState = rememberScrollState()
    var activeMenuRole by remember { mutableStateOf<PartnerRole?>(null) }
    var showHint by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        delay(4500)
        showHint = false
    }
    LaunchedEffect(scrollState.isScrollInProgress) {
        if (scrollState.isScrollInProgress) {
            showHint = false
        }
    }

    val boyProfile = if (state.myRole == PartnerRole.BOY) state.me else state.partner
    val girlProfile = if (state.myRole == PartnerRole.GIRL) state.me else state.partner

    val sceneKey = remember(
        boyProfile.isFree,
        boyProfile.busyActivity,
        girlProfile.isFree,
        girlProfile.busyActivity,
        activePoke
    ) {
        RoomSceneResolver.resolve(boyProfile, girlProfile, activePoke)
    }

    val sceneRes = remember(sceneKey, isNight) {
        RoomSceneResolver.resolveOptionalSceneDrawable(context, sceneKey, isNight)
            .takeIf { it != 0 }
            ?: if (isNight) R.drawable.room_bg_night else R.drawable.room_bg_day
    }

    val hotspots = remember(sceneKey) { RoomSceneResolver.hotspotsFor(sceneKey) }
    val daysTogether = DateUtils.daysTogether(state.relationshipStartEpochDay)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val viewportWidth = maxWidth
        val viewportHeight = maxHeight
        val roomHeight: Dp = viewportHeight
        val roomWidth: Dp = (viewportHeight * (16f / 9f)).coerceAtLeast(viewportWidth * 1.65f)
        val density = LocalDensity.current

        LaunchedEffect(roomWidth, viewportWidth) {
            val roomPx = with(density) { roomWidth.toPx() }
            val viewPx = with(density) { viewportWidth.toPx() }
            val centerTarget = ((roomPx - viewPx) * 0.44f).roundToInt().coerceAtLeast(0)
            scrollState.scrollTo(centerTarget)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(scrollState)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { activeMenuRole = null }
        ) {
            Box(
                modifier = Modifier
                    .width(roomWidth)
                    .height(roomHeight)
            ) {
                // Unified Living Room + Barista Coffee Shop Wing 3D Diorama
                Crossfade(
                    targetState = sceneRes,
                    animationSpec = tween(durationMillis = 380),
                    label = "roomDiorama"
                ) { resId ->
                    Image(
                        painter = painterResource(resId),
                        contentDescription = "Living room and café diorama",
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Seamless Pastel Sage Mini-Fridge overlay (matches all 9 Day/Night scenes, laptop corner patched)
                Image(
                    painter = painterResource(
                        if (isNight) R.drawable.prop_mini_fridge_night else R.drawable.prop_mini_fridge_day
                    ),
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .offset(x = roomWidth * 0.000f, y = roomHeight * 0.440f)
                        .size(width = roomWidth * 0.188f, height = roomHeight * 0.340f)
                        .zIndex(0.5f)
                )

                // Fridge hitbox (entire sage mini-fridge) + readable ClayFloatingNote pinned to its orange magnet
                Box(
                    modifier = Modifier
                        .offset(x = roomWidth * 0.032f, y = roomHeight * 0.470f)
                        .size(width = roomWidth * 0.130f, height = roomHeight * 0.295f)
                        .zIndex(2f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onOpenFridge() }
                )
                val fridgeNoteWidth = (roomWidth * 0.068f).coerceIn(86.dp, 98.dp)
                ClayFloatingNote(
                    text = state.fridgeNote.text,
                    tiltDegrees = -2.2f,
                    onClick = onOpenFridge,
                    modifier = Modifier
                        .offset(
                            x = roomWidth * 0.1264f - fridgeNoteWidth / 2f,
                            y = roomHeight * 0.5637f - 6.5.dp
                        )
                        .width(fridgeNoteWidth)
                        .zIndex(3f)
                )

                // Seamless Wooden Game Box prop (foreground wood floor between rug & café chair)
                Image(
                    painter = painterResource(
                        if (isNight) R.drawable.prop_game_box_night else R.drawable.prop_game_box_day
                    ),
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .offset(x = roomWidth * 0.642f, y = roomHeight * 0.780f)
                        .size(width = roomWidth * 0.126f, height = roomHeight * 0.180f)
                        .zIndex(0.5f)
                )
                Box(
                    modifier = Modifier
                        .offset(x = roomWidth * 0.642f, y = roomHeight * 0.780f)
                        .size(width = roomWidth * 0.126f, height = roomHeight * 0.180f)
                        .zIndex(3f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onOpenGamesHub() }
                ) {
                    if (hasPendingGameTurn) {
                        val gamePulse = rememberInfiniteTransition(label = "gameBoxTurn")
                        val gameHaloScale by gamePulse.animateFloat(
                            initialValue = 1f,
                            targetValue = 1.45f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(durationMillis = 1800, easing = LinearEasing),
                                repeatMode = RepeatMode.Restart
                            ),
                            label = "gameBoxHaloScale"
                        )
                        val gameHaloAlpha by gamePulse.animateFloat(
                            initialValue = 0.55f,
                            targetValue = 0.05f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(durationMillis = 1800, easing = LinearEasing),
                                repeatMode = RepeatMode.Restart
                            ),
                            label = "gameBoxHaloAlpha"
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = (-10).dp, y = 6.dp)
                                .size(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .graphicsLayer {
                                        scaleX = gameHaloScale
                                        scaleY = gameHaloScale
                                        alpha = gameHaloAlpha
                                    }
                                    .clip(CircleShape)
                                    .background(colors.coral)
                            )
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(colors.coral)
                                    .border(1.5.dp, Color(0xFFFFFBF5), CircleShape)
                            )
                        }
                    }
                }

                val photoNightFilter = if (isNight) {
                    ColorFilter.tint(Color(0xFF9E866D), BlendMode.Multiply)
                } else null

                // Shelf Picture Frame beside camera — pixel-aligned inner photo window + Night Mode shading
                val shelfPhoto = state.roomPhotos[PhotoSlot.SHELF_FRAME.id]
                val shelfBmp = rememberDecodedBase64Bitmap(shelfPhoto?.imageBase64 ?: "", targetSizePx = 160)
                if (shelfBmp != null) {
                    Box(
                        modifier = Modifier
                            .offset(x = roomWidth * 0.139f, y = roomHeight * 0.228f)
                            .size(width = roomWidth * 0.023f, height = roomHeight * 0.047f)
                            .zIndex(1f)
                            .clip(RoundedCornerShape(1.5.dp))
                    ) {
                        Image(
                            bitmap = shelfBmp,
                            contentDescription = "Shelf frame photo",
                            contentScale = ContentScale.Crop,
                            colorFilter = photoNightFilter,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (isNight) {
                            Box(modifier = Modifier.fillMaxSize().background(Color(0x3820140B)))
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .offset(x = roomWidth * 0.130f, y = roomHeight * 0.208f)
                        .size(width = roomWidth * 0.042f, height = roomHeight * 0.085f)
                        .zIndex(2f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onOpenShelfFrame() }
                )

                // Retro Camera beside Shelf Picture Frame -> Opens Pic Drop!
                Box(
                    modifier = Modifier
                        .offset(x = roomWidth * 0.092f, y = roomHeight * 0.215f)
                        .size(width = roomWidth * 0.040f, height = roomHeight * 0.080f)
                        .zIndex(3f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onOpenPicDrop() }
                ) {
                    if (hasUnreadPicDrop) {
                        val pulse = rememberInfiniteTransition(label = "picDropUnread")
                        val haloScale by pulse.animateFloat(
                            initialValue = 1f,
                            targetValue = 1.45f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(durationMillis = 1800, easing = LinearEasing),
                                repeatMode = RepeatMode.Restart
                            ),
                            label = "picDropHaloScale"
                        )
                        val haloAlpha by pulse.animateFloat(
                            initialValue = 0.55f,
                            targetValue = 0.05f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(durationMillis = 1800, easing = LinearEasing),
                                repeatMode = RepeatMode.Restart
                            ),
                            label = "picDropHaloAlpha"
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = (-2).dp, y = 2.dp)
                                .size(10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .graphicsLayer {
                                        scaleX = haloScale
                                        scaleY = haloScale
                                        alpha = haloAlpha
                                    }
                                    .clip(CircleShape)
                                    .background(colors.coral)
                            )
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(colors.coral)
                                    .border(1.5.dp, Color(0xFFFFFBF5), CircleShape)
                            )
                        }
                    }
                }

                // Wall Calendar (Phase 2 — Mood & Photo Journal!)
                Box(
                    modifier = Modifier
                        .offset(x = roomWidth * 0.205f, y = roomHeight * 0.15f)
                        .size(width = roomWidth * 0.085f, height = roomHeight * 0.22f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onOpenCalendar() }
                )

                // 3 Replaceable Polaroids — pixel-aligned inner photo windows + Night Mode shading
                val p1 = rememberDecodedBase64Bitmap(
                    state.roomPhotos[PhotoSlot.POLAROID_1.id]?.imageBase64 ?: "",
                    targetSizePx = 160
                )
                val p2 = rememberDecodedBase64Bitmap(
                    state.roomPhotos[PhotoSlot.POLAROID_2.id]?.imageBase64 ?: "",
                    targetSizePx = 160
                )
                val p3 = rememberDecodedBase64Bitmap(
                    state.roomPhotos[PhotoSlot.POLAROID_3.id]?.imageBase64 ?: "",
                    targetSizePx = 160
                )
                val polaroidSlots = listOf(
                    Triple(p1, 0.3085f to 0.2635f, (0.0320f to 0.0600f) to -1.8f),
                    Triple(p2, 0.3540f to 0.2715f, (0.0325f to 0.0600f) to 1.6f),
                    Triple(p3, 0.3970f to 0.2630f, (0.0305f to 0.0570f) to -0.8f)
                )
                polaroidSlots.forEach { (bmp, pos, sizeTilt) ->
                    if (bmp != null) {
                        val (xFrac, yFrac) = pos
                        val (sizePair, tilt) = sizeTilt
                        val (wFrac, hFrac) = sizePair
                        Box(
                            modifier = Modifier
                                .offset(x = roomWidth * xFrac, y = roomHeight * yFrac)
                                .size(width = roomWidth * wFrac, height = roomHeight * hFrac)
                                .zIndex(1f)
                                .graphicsLayer { rotationZ = tilt }
                                .clip(RoundedCornerShape(1.dp))
                        ) {
                            Image(
                                bitmap = bmp,
                                contentDescription = "Wall polaroid",
                                contentScale = ContentScale.Crop,
                                colorFilter = photoNightFilter,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (isNight) {
                                Box(modifier = Modifier.fillMaxSize().background(Color(0x3820140B)))
                            }
                            // Wooden clothespin tip resting on top of the photo edge
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .size(width = roomWidth * 0.0046f, height = roomHeight * 0.011f)
                                    .clip(RoundedCornerShape(bottomStart = 2.dp, bottomEnd = 2.dp))
                                    .background(if (isNight) Color(0xFF7B6048) else Color(0xFFC59F7A))
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .offset(x = roomWidth * 0.298f, y = roomHeight * 0.235f)
                        .size(width = roomWidth * 0.138f, height = roomHeight * 0.125f)
                        .zIndex(2f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onOpenPolaroids() }
                )

                // Cozy Window (toggles Day/Night sky!)
                Box(
                    modifier = Modifier
                        .offset(x = roomWidth * 0.455f, y = roomHeight * 0.14f)
                        .size(width = roomWidth * 0.125f, height = roomHeight * 0.25f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onToggleLighting() }
                )

                // Globe -> Opens Couple Map
                Box(
                    modifier = Modifier
                        .offset(x = roomWidth * 0.615f, y = roomHeight * 0.08f)
                        .size(width = roomWidth * 0.115f, height = roomHeight * 0.24f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onOpenMap() }
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = colors.surface.copy(alpha = 0.95f),
                        border = BorderStroke(1.5.dp, colors.coral),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .offset(y = (-6).dp)
                    ) {
                        val badgeLabel = if (state.hasBothLocations) {
                            "${GeoUtils.formatDistance(state.distanceKm)} • Map"
                        } else {
                            "Couple Map"
                        }
                        Text(
                            text = badgeLabel,
                            color = colors.coral,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                // Coffee Shop Wing — Window 1: Ceramic Latte Art Mug (opens LatteArtPhotoDialog!)
                Box(
                    modifier = Modifier
                        .offset(x = roomWidth * 0.862f, y = roomHeight * 0.595f)
                        .size(width = roomWidth * 0.068f, height = roomHeight * 0.135f)
                        .zIndex(3f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onOpenLatteArtPhoto() }
                )

                // Coffee Shop Wing — Window 2: Comment rendered directly on the yellow note card in the clip holder
                if (state.latteArt.commentText.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .offset(x = roomWidth * 0.9352f, y = roomHeight * 0.5900f)
                            .size(width = roomWidth * 0.0344f, height = roomHeight * 0.0509f)
                            .zIndex(2f)
                            .graphicsLayer { rotationZ = 5.7f }
                            .padding(start = 3.dp, end = 3.dp, top = 3.dp, bottom = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = state.latteArt.commentText,
                            color = if (isNight) Color(0xFF42301E) else Color(0xFF533E28),
                            fontSize = 7.sp,
                            lineHeight = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .offset(x = roomWidth * 0.924f, y = roomHeight * 0.570f)
                        .size(width = roomWidth * 0.068f, height = roomHeight * 0.145f)
                        .zIndex(3f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onOpenLatteArtNote() }
                )

                // Invisible tap hotspot + menu/bubble anchor for BOY
                val targetW = roomWidth * 0.118f
                val targetH = roomHeight * 0.255f
                CharacterHotspot(
                    role = PartnerRole.BOY,
                    isSelf = state.myRole == PartnerRole.BOY,
                    displayName = boyProfile.name,
                    isFree = boyProfile.isFree,
                    bubble = boyBubble,
                    showActionMenu = activeMenuRole == PartnerRole.BOY,
                    modifier = Modifier
                        .offset(
                            x = roomWidth * hotspots.boyCenterX - targetW * 0.5f,
                            y = roomHeight * hotspots.boyCenterY - targetH * 0.5f
                        )
                        .size(width = targetW, height = targetH)
                        .zIndex(if (activeMenuRole == PartnerRole.BOY) 4f else 2f),
                    onTap = {
                        activeMenuRole = if (activeMenuRole == PartnerRole.BOY) null else PartnerRole.BOY
                    },
                    onReaction = { type ->
                        activeMenuRole = null
                        onReaction(type, PartnerRole.BOY)
                    },
                    onSetStatus = { isFree ->
                        activeMenuRole = null
                        onSetMyStatus(isFree, if (isFree) BusyActivity.NONE else BusyActivity.LAPTOP)
                    }
                )

                // Invisible tap hotspot + menu/bubble anchor for GIRL (Barista!)
                CharacterHotspot(
                    role = PartnerRole.GIRL,
                    isSelf = state.myRole == PartnerRole.GIRL,
                    displayName = girlProfile.name,
                    isFree = girlProfile.isFree,
                    bubble = girlBubble,
                    showActionMenu = activeMenuRole == PartnerRole.GIRL,
                    modifier = Modifier
                        .offset(
                            x = roomWidth * hotspots.girlCenterX - targetW * 0.5f,
                            y = roomHeight * hotspots.girlCenterY - targetH * 0.5f
                        )
                        .size(width = targetW, height = targetH)
                        .zIndex(if (activeMenuRole == PartnerRole.GIRL) 4f else 2f),
                    onTap = {
                        activeMenuRole = if (activeMenuRole == PartnerRole.GIRL) null else PartnerRole.GIRL
                    },
                    onReaction = { type ->
                        activeMenuRole = null
                        onReaction(type, PartnerRole.GIRL)
                    },
                    onSetStatus = { isFree ->
                        activeMenuRole = null
                        onSetMyStatus(isFree, if (isFree) BusyActivity.NONE else BusyActivity.LAPTOP)
                    }
                )

                // Invisible tap hotspot for Orange Clay Cat (spawns hearts!)
                val catSize = roomHeight * 0.13f
                CatHotspot(
                    burstId = catBurstId,
                    onTap = onTapCat,
                    modifier = Modifier
                        .offset(
                            x = roomWidth * hotspots.catCenterX - catSize * 0.5f,
                            y = roomHeight * hotspots.catCenterY - catSize * 0.5f
                        )
                        .size(catSize)
                        .zIndex(2f)
                )
            }
        }

        // Fixed Top Overlay Bar — strictly the 3 clean controls only (Lighting | Days | Settings)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            ClayPill(
                onClick = onToggleLighting,
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = if (isNight) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = "Toggle lighting mode",
                    tint = if (isNight) colors.butter else colors.text,
                    modifier = Modifier.size(20.dp).align(Alignment.Center)
                )
            }

            ClayPill(
                stitched = true,
                showLip = true,
                onClick = onOpenMilestones
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ClayAvatarBadge(role = PartnerRole.BOY, size = 30.dp)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = daysTogether.toString(),
                                color = colors.coral,
                                style = CloseByType.metric
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "DAYS",
                                color = colors.subtext,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.6.sp,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                        }
                        HeartbeatLine(
                            modifier = Modifier.width(40.dp).height(10.dp),
                            color = colors.coral
                        )
                    }
                    ClayAvatarBadge(role = PartnerRole.GIRL, size = 30.dp)
                }
            }

            Box {
                ClayPill(
                    onClick = onOpenSettings,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings & Pairing",
                        tint = colors.text,
                        modifier = Modifier.size(20.dp).align(Alignment.Center)
                    )
                }
                if (state.isDemoMode) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = (-2).dp, y = 2.dp)
                            .size(10.dp)
                            .background(colors.butter, CircleShape)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showHint,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 68.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = colors.surface.copy(alpha = 0.85f),
                shadowElevation = 2.dp
            ) {
                Text(
                    text = "← Drag room left & right →",
                    color = colors.subtext,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        // Demo-only quick POV switcher pill (stripped completely in prod builds where ENABLE_DEMO_MODE == false)
        if (BuildConfig.ENABLE_DEMO_MODE && state.isDemoMode) {
            val roleLabel = if (state.myRole == PartnerRole.BOY) "Boy" else "Girl"
            ClayPill(
                onClick = onSwitchDemoPov,
                containerColor = colors.butter,
                borderColor = colors.butterDeep,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(start = 14.dp, bottom = 100.dp)
                    .defaultMinSize(minHeight = 44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "POV: $roleLabel ⇄",
                        color = Color(0xFF4A3928),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CharacterHotspot(
    role: PartnerRole,
    isSelf: Boolean,
    displayName: String,
    isFree: Boolean,
    bubble: BubbleFeedback?,
    showActionMenu: Boolean,
    modifier: Modifier = Modifier,
    onTap: () -> Unit,
    onReaction: (ReactionType) -> Unit,
    onSetStatus: (Boolean) -> Unit
) {
    val colors = CloseByTheme.colors
    val heartProgress = remember { Animatable(0f) }

    LaunchedEffect(bubble?.burstId) {
        if (bubble?.isHeart == true) {
            heartProgress.snapTo(0f)
            heartProgress.animateTo(1f, animationSpec = tween(1050))
        }
    }

    Box(
        modifier = modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onTap
        ),
        contentAlignment = Alignment.TopCenter
    ) {
        if (heartProgress.value in 0.01f..0.99f) {
            val alpha = 1f - heartProgress.value
            val dy = -56f * heartProgress.value
            Text(
                text = "💖",
                fontSize = 20.sp,
                modifier = Modifier
                    .offset { IntOffset(-20, dy.roundToInt()) }
                    .alpha(alpha)
            )
            Text(
                text = "✨",
                fontSize = 16.sp,
                modifier = Modifier
                    .offset { IntOffset(22, (dy * 0.85f).roundToInt()) }
                    .alpha(alpha)
            )
        }

        AnimatedVisibility(
            visible = bubble != null && !showActionMenu,
            enter = fadeIn() + scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier.offset(y = (-26).dp)
        ) {
            ClayPill(borderColor = colors.coral) {
                Text(
                    text = bubble?.text ?: "",
                    color = colors.text,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        // Self -> Free / Work (Boy) or Barista (Girl) ONLY | Partner -> Poke / Heart ONLY
        AnimatedVisibility(
            visible = showActionMenu,
            enter = fadeIn() + scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier.offset(y = (-30).dp)
        ) {
            ClayPill {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isSelf) {
                        MiniChip("✨ Free", colors.sage, if (colors.isNight) Color(0xFFFFFBF5) else Color(0xFF24382E)) {
                            onSetStatus(true)
                        }
                        if (role == PartnerRole.GIRL) {
                            MiniChip("☕ Work", colors.butter, Color(0xFF4A3928)) {
                                onSetStatus(false)
                            }
                        } else {
                            MiniChip("💻 Work", colors.denim.copy(alpha = 0.35f), colors.text) {
                                onSetStatus(false)
                            }
                        }
                    } else {
                        MiniChip("👉 Poke", colors.butter, Color(0xFF4A3928)) {
                            onReaction(ReactionType.POKE)
                        }
                        MiniChip("💖 Heart", colors.blush, Color(0xFF5C2E2E)) {
                            onReaction(ReactionType.HEART)
                        }
                    }
                }
            }
        }

        if (!showActionMenu && bubble == null) {
            val statusText = if (isFree) {
                "$displayName • Free"
            } else {
                "$displayName • Working"
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = colors.surface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, colors.border),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isFree && colors.isNight -> colors.sage
                                    isFree -> colors.sageDeep
                                    else -> colors.coral
                                }
                            )
                    )
                    Text(
                        text = statusText,
                        color = colors.text,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun CatHotspot(
    burstId: Long,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CloseByTheme.colors
    val haptics = LocalHapticFeedback.current
    val heart = remember { Animatable(0f) }
    var tapCount by remember { mutableStateOf(0) }
    var showPurr by remember { mutableStateOf(false) }
    val purrLines = remember {
        listOf("Purr~ 🐾", "*head bonk* 🧡", "Mrrrow! 💕", "*happy kneading* ✨")
    }

    LaunchedEffect(burstId) {
        if (burstId > 0L) {
            tapCount++
            showPurr = true
            heart.snapTo(0f)
            heart.animateTo(1f, tween(1100))
            delay(1400)
            showPurr = false
        }
    }

    Box(
        modifier = modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onTap()
            }
        ),
        contentAlignment = Alignment.TopCenter
    ) {
        if (heart.value in 0.01f..0.99f) {
            val alpha = 1f - heart.value
            val dy = -44f * heart.value
            Text(
                text = "💕",
                fontSize = 18.sp,
                modifier = Modifier
                    .offset { IntOffset(-14, dy.roundToInt()) }
                    .alpha(alpha)
            )
            Text(
                text = "✨",
                fontSize = 14.sp,
                modifier = Modifier
                    .offset { IntOffset(16, (dy * 0.8f).roundToInt()) }
                    .alpha(alpha)
            )
        }

        AnimatedVisibility(
            visible = showPurr,
            enter = fadeIn() + scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier.offset(y = (-24).dp)
        ) {
            ClayPill(borderColor = colors.butterDeep, containerColor = colors.butter) {
                Text(
                    text = purrLines[tapCount % purrLines.size],
                    color = Color(0xFF4A3928),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun MiniChip(
    label: String,
    bg: Color,
    fg: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        modifier = Modifier
            .defaultMinSize(minHeight = 44.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = fg,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }
    }
}
