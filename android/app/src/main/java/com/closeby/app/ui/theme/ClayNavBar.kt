package com.closeby.app.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.closeby.app.data.model.AppTab

/**
 * Handcrafted matte felt-and-clay 3D floating bottom navigation bar.
 *
 * Keeps the warm cream capsule + sliding terracotta active pill palette with
 * zero glossy/specular highlights: physical clay underside thickness rim plus
 * stitched felt dashed seams to match the room diorama.
 */
@Composable
fun FloatingClayNavBar(
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CloseByTheme.colors
    val capsuleShape = RoundedCornerShape(999.dp)

    // Matte polymer clay tones — solid flat colors with physical underside lip (no shiny gradients)
    val outerBase = if (colors.isNight) Color(0xFF42362E) else Color(0xFFF3E9DE)
    val outerLip = if (colors.isNight) Color(0xFF28201A) else Color(0xFFCDB9A3)
    val outerBorder = if (colors.isNight) Color(0xFF5A4A3F) else Color(0xFFD5C1AB)
    val outerStitch = if (colors.isNight) Color(0x47E6D5C3) else Color(0x4A85705E)

    val activeBase = if (colors.isNight) Color(0xFFCF7660) else Color(0xFFD97A64)
    val activeLip = if (colors.isNight) Color(0xFF8F4938) else Color(0xFFB35B46)
    val activeStitch = if (colors.isNight) Color(0x66FFF4EC) else Color(0x6BFFF7F0)

    val inactiveFg = if (colors.isNight) Color(0xFFC3B0A1) else Color(0xFF7B6558)
    val activeFg = Color(0xFFFFFBF5)

    val activeIndex = when (selectedTab) {
        AppTab.LOCATION -> 0
        AppTab.ROOM -> 1
        AppTab.US -> 2
    }

    // Physical 3D stacked slab: soft drop shadow -> thick matte clay underside lip -> matte felt top face
    Box(
        modifier = modifier
            .width(276.dp)
            .height(70.dp)
            .shadow(
                elevation = if (colors.isNight) 14.dp else 12.dp,
                shape = capsuleShape,
                ambientColor = Color(0x3D2E1F14),
                spotColor = Color(0x472E1F14)
            )
            .clip(capsuleShape)
            .background(outerLip)
    ) {
        // Raised matte top face leaving a 4.dp tactile clay thickness rim at the bottom
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 4.dp)
                .clip(capsuleShape)
                .background(outerBase)
                .border(BorderStroke(1.5.dp, outerBorder), capsuleShape)
                .drawWithContent {
                    drawContent()
                    // Stitched felt seam around the inner perimeter
                    val inset = 4.5.dp.toPx()
                    val strokeW = 1.3.dp.toPx()
                    val h = size.height - inset * 2
                    drawRoundRect(
                        color = outerStitch,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - inset * 2, h),
                        cornerRadius = CornerRadius(h / 2f, h / 2f),
                        style = Stroke(
                            width = strokeW,
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f), 0f)
                        )
                    )
                }
                .padding(horizontal = 7.dp, vertical = 6.dp)
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val slotWidth = maxWidth / 3f
                val pillOffsetX by animateDpAsState(
                    targetValue = slotWidth * activeIndex,
                    animationSpec = spring(
                        dampingRatio = 0.74f,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "activeNavSlide"
                )

                // Single matte sculpted terracotta felt-and-clay active pillow (no gloss)
                Box(
                    modifier = Modifier
                        .offset(x = pillOffsetX)
                        .width(slotWidth)
                        .fillMaxHeight()
                        .clip(capsuleShape)
                        .background(activeLip)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 3.dp)
                            .clip(capsuleShape)
                            .background(activeBase)
                            .drawWithContent {
                                drawContent()
                                val inset = 3.5.dp.toPx()
                                val h = size.height - inset * 2
                                drawRoundRect(
                                    color = activeStitch,
                                    topLeft = Offset(inset, inset),
                                    size = Size(size.width - inset * 2, h),
                                    cornerRadius = CornerRadius(h / 2f, h / 2f),
                                    style = Stroke(
                                        width = 1.1.dp.toPx(),
                                        cap = StrokeCap.Round,
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                                    )
                                )
                            }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ClayNavSlot(
                        label = "Location",
                        icon = Icons.Rounded.LocationOn,
                        selected = selectedTab == AppTab.LOCATION,
                        activeColor = activeFg,
                        inactiveColor = inactiveFg,
                        modifier = Modifier.width(slotWidth).fillMaxHeight().padding(bottom = 2.dp),
                        onClick = { onSelectTab(AppTab.LOCATION) }
                    )
                    ClayNavSlot(
                        label = "Room",
                        icon = Icons.Rounded.Home,
                        selected = selectedTab == AppTab.ROOM,
                        activeColor = activeFg,
                        inactiveColor = inactiveFg,
                        modifier = Modifier.width(slotWidth).fillMaxHeight().padding(bottom = 2.dp),
                        onClick = { onSelectTab(AppTab.ROOM) }
                    )
                    ClayNavSlot(
                        label = "Us",
                        icon = Icons.Rounded.Favorite,
                        selected = selectedTab == AppTab.US,
                        activeColor = activeFg,
                        inactiveColor = inactiveFg,
                        modifier = Modifier.width(slotWidth).fillMaxHeight().padding(bottom = 2.dp),
                        onClick = { onSelectTab(AppTab.US) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ClayNavSlot(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium),
        label = "navSlotScale"
    )
    val tint by animateColorAsState(
        targetValue = if (selected) activeColor else inactiveColor,
        animationSpec = tween(durationMillis = 180),
        label = "navSlotTint"
    )

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(if (selected) 21.dp else 20.dp)
        )
        Text(
            text = label,
            color = tint,
            fontSize = 9.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold,
            letterSpacing = 0.3.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
