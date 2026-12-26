package com.closeby.app.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.closeby.app.data.model.CoupleRoomState
import com.closeby.app.data.model.LightingMode
import com.closeby.app.data.model.PartnerRole
import com.closeby.app.ui.theme.ClayAvatarBadge
import com.closeby.app.ui.theme.ClayCard
import com.closeby.app.ui.theme.ClayPill
import com.closeby.app.ui.theme.ClayPrimaryButton
import com.closeby.app.ui.theme.CloseByTheme
import com.closeby.app.ui.theme.CloseByType
import com.closeby.app.util.PairingCodeUtils

/**
 * Full-screen outside-POV miniature felt-and-clay cottage front door login & pairing gate.
 * Users sign in with Google and pair before stepping inside the living room.
 * Automatically swaps in `res/drawable-nodpi/login_front_door.webp` once generated.
 */
@Composable
fun FrontDoorLoginScreen(
    state: CoupleRoomState,
    feedback: String?,
    onToggleLighting: () -> Unit,
    onSignInGoogle: () -> Unit,
    onSaveProfile: (PartnerRole, String) -> Unit,
    onCreateCode: () -> Unit,
    onJoinCode: (String) -> Unit,
    onSignOutGoogle: () -> Unit
) {
    val context = LocalContext.current
    val colors = CloseByTheme.colors
    val isNight = state.lightingMode == LightingMode.NIGHT

    val optionalBackdropId = remember(context) {
        context.resources.getIdentifier("login_front_door", "drawable", context.packageName)
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = colors.text,
        unfocusedTextColor = colors.text,
        focusedLabelColor = colors.coral,
        unfocusedLabelColor = colors.subtext,
        focusedPlaceholderColor = colors.subtext,
        unfocusedPlaceholderColor = colors.subtext,
        cursorColor = colors.coral,
        focusedBorderColor = colors.coral,
        unfocusedBorderColor = colors.border,
        focusedContainerColor = colors.surfaceAlt.copy(alpha = 0.45f),
        unfocusedContainerColor = colors.surfaceAlt.copy(alpha = 0.3f)
    )

    val sageTextColor = if (colors.isNight) Color(0xFFFFFBF5) else Color(0xFF23362C)

    Box(modifier = Modifier.fillMaxSize()) {
        // Full-bleed outside-POV front door diorama (proportional to screen size!)
        if (optionalBackdropId != 0) {
            Image(
                painter = painterResource(optionalBackdropId),
                contentDescription = "CloseBy cottage front door",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (isNight) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x66211610))
                )
            }
        } else {
            ClayFrontDoorDiorama(
                isNight = isNight,
                compactForPairing = false,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Top subtle Day/Night toggle button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            ClayPill(
                onClick = onToggleLighting,
                modifier = Modifier.size(44.dp).align(Alignment.TopEnd)
            ) {
                Icon(
                    imageVector = if (isNight) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = "Toggle porch light",
                    tint = if (isNight) colors.butter else colors.text,
                    modifier = Modifier.size(20.dp).align(Alignment.Center)
                )
            }
        }

        // Scrollable + IME-safe lower-third floating clay welcome / pairing card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!state.isSignedInWithGoogle) {
                ClayCard(
                    stitched = true,
                    showLip = true,
                    containerColor = colors.surface.copy(alpha = 0.96f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "CloseBy",
                            color = colors.coral,
                            style = CloseByType.display,
                            letterSpacing = (-0.5).sp
                        )
                        Text(
                            text = "Knock on your front door to step inside your cozy shared room.",
                            color = colors.subtext,
                            style = CloseByType.body,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        // Sculpted matte Google Sign-In button with circular "G" emblem
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.lip)
                                .clickable(onClick = onSignInGoogle)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(bottom = 3.5.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.surfaceAlt)
                                    .border(BorderStroke(1.5.dp, colors.border), RoundedCornerShape(16.dp))
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFFFFBF5))
                                        .border(BorderStroke(1.5.dp, colors.border), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "G",
                                        color = colors.coral,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                                Text(
                                    text = "Continue with Google",
                                    color = colors.text,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        if (!feedback.isNullOrBlank()) {
                            Text(
                                text = feedback,
                                color = colors.coral,
                                style = CloseByType.captionBold,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                var myRole by remember { mutableStateOf(state.myRole) }
                var myName by remember(state.userDisplayName) {
                    mutableStateOf(
                        state.me.name.takeIf { it != "You" }
                            ?: state.userDisplayName
                            ?: ""
                    )
                }
                var codeInput by remember { mutableStateOf("") }
                var joinMode by remember { mutableStateOf(false) }

                ClayCard(
                    stitched = true,
                    showLip = true,
                    containerColor = colors.surface.copy(alpha = 0.97f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LockOpen,
                                    contentDescription = null,
                                    tint = colors.coral,
                                    modifier = Modifier.size(19.dp)
                                )
                                Text(
                                    text = "Unlock Your Room",
                                    color = colors.text,
                                    style = CloseByType.title
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(onClick = onSignOutGoogle)
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Sign Out",
                                    color = colors.subtext,
                                    style = CloseByType.captionBold
                                )
                            }
                        }

                        // Compact Avatar + Name Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(colors.surfaceAlt)
                                    .border(BorderStroke(1.dp, colors.border), RoundedCornerShape(999.dp))
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                PartnerRole.entries.forEach { role ->
                                    val active = role == myRole
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .border(
                                                BorderStroke(
                                                    width = if (active) 2.5.dp else 0.dp,
                                                    color = if (active) colors.coral else Color.Transparent
                                                ),
                                                CircleShape
                                            )
                                            .clickable {
                                                myRole = role
                                                onSaveProfile(role, myName.ifBlank { "You" })
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        ClayAvatarBadge(role = role, size = 38.dp)
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = myName,
                                onValueChange = { myName = it },
                                label = { Text("Your Name") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // 2-tab pill toggle: Start a Room | Join with Code
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(colors.surfaceAlt)
                                .border(BorderStroke(1.dp, colors.border), RoundedCornerShape(999.dp))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(false to "Start a Room", true to "Join with Code").forEach { (isJoin, label) ->
                                val active = joinMode == isJoin
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (active) colors.coral else Color.Transparent)
                                        .clickable { joinMode = isJoin },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        color = if (active) Color(0xFFFFFBF5) else colors.subtext,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }

                        if (!joinMode) {
                            ClayPrimaryButton(
                                text = "Generate 6-Digit Code",
                                onClick = {
                                    onSaveProfile(myRole, myName.ifBlank { "You" })
                                    onCreateCode()
                                },
                                containerColor = colors.sage,
                                borderColor = colors.sageDeep,
                                contentColor = sageTextColor,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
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
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors,
                                    modifier = Modifier.weight(1f)
                                )
                                ClayPrimaryButton(
                                    text = "Join",
                                    onClick = {
                                        onSaveProfile(myRole, myName.ifBlank { "You" })
                                        onJoinCode(codeInput)
                                    }
                                )
                            }
                        }

                        if (!feedback.isNullOrBlank()) {
                            Text(
                                text = feedback,
                                color = colors.coral,
                                style = CloseByType.captionBold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Tactile outside-POV miniature cottage front door diorama using proportional clay sizing
 * so hardware, wreath, welcome mat, lantern, and terracotta pots stay chunky on every DPI.
 */
@Composable
private fun ClayFrontDoorDiorama(
    isNight: Boolean,
    compactForPairing: Boolean,
    modifier: Modifier = Modifier
) {
    val wallTop = if (isNight) Color(0xFF42362F) else Color(0xFFF6EFE4)
    val wallBottom = if (isNight) Color(0xFF2F2520) else Color(0xFFE7D9C7)
    val frameColor = if (isNight) Color(0xFF5D4D42) else Color(0xFFFFFBF4)
    val frameShadow = if (isNight) Color(0xFF241C17) else Color(0xFFCBB9A5)
    val doorTop = if (isNight) Color(0xFF7B573C) else Color(0xFFC59369)
    val doorBottom = if (isNight) Color(0xFF5B3F2B) else Color(0xFFA0704A)
    val panelColor = if (isNight) Color(0xFF4C3424) else Color(0xFF936540)
    val porchTop = if (isNight) Color(0xFF3E3028) else Color(0xFFE6D5C0)
    val porchSide = if (isNight) Color(0xFF2B211C) else Color(0xFFBFA990)
    val rugColor = if (isNight) Color(0xFF546B60) else Color(0xFF95B0A1)
    val potColor = if (isNight) Color(0xFF9C523F) else Color(0xFFD97A64)
    val leafColor = if (isNight) Color(0xFF4D6B58) else Color(0xFF7FA08A)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        drawRect(brush = Brush.verticalGradient(listOf(wallTop, wallBottom)), size = size)

        // Subtle roof eave shadow at top
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0x2B3A291D), Color.Transparent),
                startY = 0f,
                endY = h * 0.14f
            ),
            size = Size(w, h * 0.14f)
        )

        // Door sits higher when Stage 2 pairing card is open so door/mat/pots stay visible!
        val doorW = w * (if (compactForPairing) 0.42f else 0.48f)
        val doorH = h * (if (compactForPairing) 0.30f else 0.38f)
        val u = doorW / 180f // Proportional chunky clay unit across all screen DPIs!
        val doorLeft = (w - doorW) / 2f
        val doorTopY = h * (if (compactForPairing) 0.125f else 0.14f)
        val archRadius = doorW * 0.50f
        val floorY = doorTopY + doorH

        // Porch ground
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(porchTop, porchSide),
                startY = floorY,
                endY = h
            ),
            topLeft = Offset(0f, floorY),
            size = Size(w, h - floorY)
        )

        // Threshold step
        drawRoundRect(
            color = frameShadow,
            topLeft = Offset(doorLeft - 14f * u, floorY - 2f * u),
            size = Size(doorW + 28f * u, 16f * u),
            cornerRadius = CornerRadius(9f * u, 9f * u)
        )

        // Molded cream clay doorframe shadow & body
        drawRoundRect(
            color = frameShadow,
            topLeft = Offset(doorLeft - 12f * u, doorTopY - 8f * u),
            size = Size(doorW + 28f * u, doorH + 12f * u),
            cornerRadius = CornerRadius(archRadius + 10f * u, archRadius + 10f * u)
        )
        drawRoundRect(
            color = frameColor,
            topLeft = Offset(doorLeft - 11f * u, doorTopY - 11f * u),
            size = Size(doorW + 22f * u, doorH + 13f * u),
            cornerRadius = CornerRadius(archRadius + 9f * u, archRadius + 9f * u)
        )

        // Wooden arched cottage door
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(doorTop, doorBottom),
                startY = doorTopY,
                endY = floorY
            ),
            topLeft = Offset(doorLeft, doorTopY),
            size = Size(doorW, doorH),
            cornerRadius = CornerRadius(archRadius, archRadius)
        )

        // Warm lit arched window pane
        val winW = doorW * 0.44f
        val winH = doorH * 0.25f
        val winLeft = (w - winW) / 2f
        val winTop = doorTopY + doorH * 0.14f
        drawRoundRect(
            color = Color(0xFFFFDF9B),
            topLeft = Offset(winLeft, winTop),
            size = Size(winW, winH),
            cornerRadius = CornerRadius(winW * 0.46f, winW * 0.46f)
        )
        drawRoundRect(
            color = panelColor,
            topLeft = Offset(winLeft, winTop),
            size = Size(winW, winH),
            cornerRadius = CornerRadius(winW * 0.46f, winW * 0.46f),
            style = Stroke(width = 4.2f * u)
        )
        drawLine(panelColor, Offset(w / 2f, winTop), Offset(w / 2f, winTop + winH), 3.5f * u)
        drawLine(panelColor, Offset(winLeft, winTop + winH * 0.56f), Offset(winLeft + winW, winTop + winH * 0.56f), 3.5f * u)

        // Recessed clay door panels
        val panelInset = 18f * u
        val panelGap = 10f * u
        val panelW = (doorW - panelInset * 2 - panelGap) / 2f
        val panelTop = doorTopY + doorH * 0.48f
        val panelH = doorH * 0.35f
        drawRoundRect(
            color = panelColor.copy(alpha = 0.38f),
            topLeft = Offset(doorLeft + panelInset, panelTop),
            size = Size(panelW, panelH),
            cornerRadius = CornerRadius(9f * u, 9f * u)
        )
        drawRoundRect(
            color = panelColor.copy(alpha = 0.38f),
            topLeft = Offset(doorLeft + panelInset + panelW + panelGap, panelTop),
            size = Size(panelW, panelH),
            cornerRadius = CornerRadius(9f * u, 9f * u)
        )

        // Chunky clay heart wreath below window
        val hx = w / 2f
        val hy = doorTopY + doorH * 0.435f
        val hs = 11f * u
        val heartPath = Path().apply {
            moveTo(hx, hy + hs * 0.9f)
            cubicTo(hx - hs * 1.4f, hy, hx - hs * 1.2f, hy - hs * 1.1f, hx, hy - hs * 0.35f)
            cubicTo(hx + hs * 1.2f, hy - hs * 1.1f, hx + hs * 1.4f, hy, hx, hy + hs * 0.9f)
            close()
        }
        drawPath(heartPath, color = Color(0xFFD97A64))

        // Chunky brass/clay doorknob
        val knobX = doorLeft + doorW - 20f * u
        val knobY = doorTopY + doorH * 0.58f
        drawCircle(Color(0x363A291D), radius = 9.5f * u, center = Offset(knobX + 1.5f * u, knobY + 2f * u))
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFFFBE5A6), Color(0xFFCB9B44)),
                center = Offset(knobX - 2.5f * u, knobY - 2.5f * u),
                radius = 12f * u
            ),
            radius = 8.5f * u,
            center = Offset(knobX, knobY)
        )

        // Glowing porch lantern above doorway
        val lampY = doorTopY - 38f * u
        val glowRadius = if (isNight) w * 0.54f else w * 0.25f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(if (isNight) 0x99FFD488 else 0x48FFE0A3),
                    Color.Transparent
                ),
                center = Offset(w / 2f, lampY),
                radius = glowRadius
            ),
            radius = glowRadius,
            center = Offset(w / 2f, lampY)
        )
        drawRoundRect(
            color = Color(0xFF46372E),
            topLeft = Offset(w / 2f - 18f * u, lampY - 17f * u),
            size = Size(36f * u, 8f * u),
            cornerRadius = CornerRadius(4f * u, 4f * u)
        )
        drawRoundRect(
            color = Color(0xFFFFE19C),
            topLeft = Offset(w / 2f - 12f * u, lampY - 9f * u),
            size = Size(24f * u, 21f * u),
            cornerRadius = CornerRadius(6f * u, 6f * u)
        )

        // Stitched sage welcome mat
        val matW = doorW * 0.78f
        val matH = 26f * u
        val matLeft = (w - matW) / 2f
        val matTop = floorY + 18f * u
        drawRoundRect(
            color = rugColor,
            topLeft = Offset(matLeft, matTop),
            size = Size(matW, matH),
            cornerRadius = CornerRadius(9f * u, 9f * u)
        )
        drawRoundRect(
            color = Color(0x70FFFBF5),
            topLeft = Offset(matLeft + 5f * u, matTop + 4.5f * u),
            size = Size(matW - 10f * u, matH - 9f * u),
            cornerRadius = CornerRadius(6f * u, 6f * u),
            style = Stroke(
                width = 1.6f * u,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f * u, 6f * u), 0f)
            )
        )

        // Flanking chunky terracotta potted succulents
        listOf(doorLeft - 42f * u, doorLeft + doorW + 42f * u).forEach { px ->
            val py = floorY + 10f * u
            drawCircle(leafColor, radius = 15f * u, center = Offset(px - 8f * u, py - 30f * u))
            drawCircle(leafColor, radius = 17f * u, center = Offset(px + 8f * u, py - 34f * u))
            drawCircle(Color(0xFF91B19B), radius = 14f * u, center = Offset(px, py - 41f * u))
            val potPath = Path().apply {
                moveTo(px - 18f * u, py - 20f * u)
                lineTo(px + 18f * u, py - 20f * u)
                lineTo(px + 13f * u, py + 10f * u)
                lineTo(px - 13f * u, py + 10f * u)
                close()
            }
            drawPath(potPath, color = potColor)
            drawRoundRect(
                color = potColor,
                topLeft = Offset(px - 21f * u, py - 25f * u),
                size = Size(42f * u, 8f * u),
                cornerRadius = CornerRadius(4f * u, 4f * u)
            )
        }
    }
}
