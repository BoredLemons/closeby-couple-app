package com.closeby.app.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.closeby.app.R
import com.closeby.app.data.model.PartnerRole

@Composable
fun ClayCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    containerColor: Color = CloseByTheme.colors.surface,
    borderColor: Color = CloseByTheme.colors.border,
    stitched: Boolean = false,
    showLip: Boolean = false,
    lipColor: Color = CloseByTheme.colors.lip,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val stitchColor = if (CloseByTheme.colors.isNight) Color(0x47E6D5C3) else Color(0x4D857266)
    val lipHeight = if (showLip) 3.5.dp else 0.dp

    val outerModifier = modifier
        .shadow(
            elevation = if (CloseByTheme.colors.isNight) 10.dp else 7.dp,
            shape = shape,
            ambientColor = Color(0x283A291D),
            spotColor = Color(0x283A291D)
        )
        .clip(shape)
        .background(if (showLip) lipColor else containerColor)
        .then(
            if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
        )

    val faceModifier = Modifier
        .then(if (showLip) Modifier.padding(bottom = lipHeight) else Modifier)
        .clip(shape)
        .background(containerColor)
        .border(BorderStroke(if (showLip) 1.5.dp else 2.dp, borderColor), shape)
        .then(
            if (stitched) {
                Modifier.drawWithContent {
                    drawContent()
                    val inset = 6.dp.toPx()
                    val radius = (cornerRadius - 5.dp).coerceAtLeast(4.dp).toPx()
                    drawRoundRect(
                        color = stitchColor,
                        topLeft = Offset(inset, inset),
                        size = Size(
                            size.width - inset * 2,
                            size.height - inset * 2
                        ),
                        cornerRadius = CornerRadius(radius, radius),
                        style = Stroke(
                            width = 1.3.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        )
                    )
                }
            } else {
                Modifier
            }
        )

    if (showLip) {
        Box(modifier = outerModifier, propagateMinConstraints = true) {
            Box(
                modifier = faceModifier,
                propagateMinConstraints = true,
                content = content
            )
        }
    } else {
        Box(
            modifier = outerModifier
                .border(BorderStroke(2.dp, borderColor), shape)
                .then(
                    if (stitched) {
                        Modifier.drawWithContent {
                            drawContent()
                            val inset = 6.dp.toPx()
                            val radius = (cornerRadius - 5.dp).coerceAtLeast(4.dp).toPx()
                            drawRoundRect(
                                color = stitchColor,
                                topLeft = Offset(inset, inset),
                                size = Size(
                                    size.width - inset * 2,
                                    size.height - inset * 2
                                ),
                                cornerRadius = CornerRadius(radius, radius),
                                style = Stroke(
                                    width = 1.3.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                                )
                            )
                        }
                    } else {
                        Modifier
                    }
                ),
            content = content
        )
    }
}

@Composable
fun ClayPill(
    modifier: Modifier = Modifier,
    containerColor: Color = CloseByTheme.colors.chrome,
    borderColor: Color = CloseByTheme.colors.chromeBorder,
    lipColor: Color = CloseByTheme.colors.lip,
    stitched: Boolean = false,
    showLip: Boolean = true,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    ClayCard(
        modifier = modifier,
        cornerRadius = 999.dp,
        containerColor = containerColor,
        borderColor = borderColor,
        lipColor = lipColor,
        stitched = stitched,
        showLip = showLip,
        onClick = onClick,
        content = content
    )
}

@Composable
fun ClayPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = CloseByTheme.colors.coral,
    borderColor: Color = CloseByTheme.colors.coralDeep,
    contentColor: Color = Color(0xFFFFFBF5),
    leadingIcon: ImageVector? = null
) {
    val colors = CloseByTheme.colors
    val shape = RoundedCornerShape(16.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val lipHeight by animateDpAsState(
        targetValue = if (pressed && enabled) 1.dp else 3.5.dp,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "clayBtnLip"
    )
    val bg = if (enabled) containerColor else colors.surfaceAlt
    val rim = if (enabled) borderColor else colors.border
    val fg = if (enabled) contentColor else colors.subtext

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .shadow(
                elevation = if (enabled && !pressed) 5.dp else 1.dp,
                shape = shape,
                ambientColor = Color(0x283A291D),
                spotColor = Color(0x283A291D)
            )
            .clip(shape)
            .background(rim)
            .then(
                if (enabled) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    )
                } else Modifier
            ),
        propagateMinConstraints = true
    ) {
        Row(
            modifier = Modifier
                .padding(bottom = lipHeight)
                .defaultMinSize(minHeight = 44.5.dp)
                .clip(shape)
                .background(bg)
                .border(BorderStroke(1.5.dp, rim), shape)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = text,
                color = fg,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ClayIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = CloseByTheme.colors.text,
    containerColor: Color = CloseByTheme.colors.surfaceAlt,
    borderColor: Color = CloseByTheme.colors.border
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "clayIconScale"
    )

    Box(
        modifier = modifier
            .size(44.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .alpha(if (enabled) 1f else 0.45f)
            .clip(CircleShape)
            .background(containerColor)
            .border(BorderStroke(1.2.dp, borderColor), CircleShape)
            .then(
                if (enabled) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    )
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun ClayAvatarBadge(
    role: PartnerRole,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier,
    borderWidth: Dp = 2.dp,
    imagePadding: Dp = 1.dp,
    shadowElevation: Dp = 3.dp,
    contentDescription: String? = if (role == PartnerRole.BOY) "Boy avatar" else "Girl avatar"
) {
    val bgColor = if (role == PartnerRole.BOY) CloseByTheme.colors.denim else CloseByTheme.colors.blush
    val drawable = if (role == PartnerRole.BOY) R.drawable.avatar_boy else R.drawable.avatar_girl
    Surface(
        modifier = modifier.size(size),
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(borderWidth, CloseByTheme.colors.surface),
        shadowElevation = shadowElevation
    ) {
        Image(
            painter = painterResource(drawable),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().padding(imagePadding)
        )
    }
}

@Composable
fun HeartbeatLine(
    modifier: Modifier = Modifier.width(44.dp).height(12.dp),
    color: Color = CloseByTheme.colors.coral
) {
    val transition = rememberInfiniteTransition(label = "heartbeat")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val midY = h * 0.52f
        val path = Path().apply {
            moveTo(0f, midY)
            lineTo(w * 0.28f, midY)
            lineTo(w * 0.37f, h * 0.14f)
            lineTo(w * 0.46f, h * 0.88f)
            lineTo(w * 0.55f, h * 0.24f)
            lineTo(w * 0.62f, midY)
            lineTo(w, midY)
        }
        drawPath(
            path = path,
            color = color.copy(alpha = 0.26f),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        val sweepStart = (progress - 0.38f).coerceAtLeast(0f) * w
        val sweepEnd = (progress * 1.25f).coerceAtMost(1f) * w
        clipRect(left = sweepStart, right = sweepEnd) {
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

/**
 * Handcrafted 3D matte felt-and-clay floating sticky note with a chunky
 * underside clay thickness lip, dashed stitched inner seam, and a sculpted
 * terracotta pushpin tacked at top center.
 */
@Composable
fun ClayFloatingNote(
    text: String,
    modifier: Modifier = Modifier,
    tiltDegrees: Float = -2.5f,
    pinColor: Color = CloseByTheme.colors.coral,
    pinLipColor: Color = CloseByTheme.colors.coralDeep,
    onClick: (() -> Unit)? = null
) {
    val colors = CloseByTheme.colors
    val shape = RoundedCornerShape(10.dp)
    val noteFace = if (colors.isNight) Color(0xFFE5CD8B) else Color(0xFFF9E6AA)
    val noteLip = if (colors.isNight) Color(0xFFA68C4E) else Color(0xFFCFA95B)
    val noteBorder = if (colors.isNight) Color(0xFFBFA15F) else Color(0xFFDFBE74)
    val stitchColor = Color(0x4D7B5E2E)
    val textColor = Color(0xFF473624)

    Box(
        modifier = modifier
            .graphicsLayer { rotationZ = tiltDegrees }
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick
                    )
                } else Modifier
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        // Thick 3D clay slab body (underside lip + matte top face)
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .shadow(
                    elevation = 7.dp,
                    shape = shape,
                    ambientColor = Color(0x453A291D),
                    spotColor = Color(0x523A291D)
                )
                .clip(shape)
                .background(noteLip)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 3.5.dp, end = 1.dp)
                    .clip(shape)
                    .background(noteFace)
                    .border(BorderStroke(1.2.dp, noteBorder), shape)
                    .drawWithContent {
                        drawContent()
                        val inset = 3.5.dp.toPx()
                        drawRoundRect(
                            color = stitchColor,
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - inset * 2, size.height - inset * 2),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                            style = Stroke(
                                width = 0.9.dp.toPx(),
                                cap = StrokeCap.Round,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f), 0f)
                            )
                        )
                    }
                    .padding(horizontal = 8.dp, vertical = 7.dp)
            ) {
                Text(
                    text = text,
                    color = textColor,
                    fontSize = 8.5.sp,
                    lineHeight = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Sculpted 3D matte clay pushpin at top center
        Box(
            modifier = Modifier
                .size(13.dp)
                .shadow(3.dp, CircleShape, ambientColor = Color(0x453A291D), spotColor = Color(0x453A291D))
                .clip(CircleShape)
                .background(pinLipColor)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 2.dp)
                    .clip(CircleShape)
                    .background(pinColor)
                    .border(BorderStroke(1.dp, Color(0x66FFFBF5)), CircleShape)
            )
        }
    }
}
