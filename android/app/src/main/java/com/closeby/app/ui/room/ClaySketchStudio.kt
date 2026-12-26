package com.closeby.app.ui.room

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.closeby.app.ui.theme.ClayCard
import com.closeby.app.ui.theme.ClayIconButton
import com.closeby.app.ui.theme.ClayPrimaryButton
import com.closeby.app.ui.theme.CloseByTheme
import com.closeby.app.ui.theme.CloseByType
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

val CLAY_CANVAS_BG = Color(0xFFFFFBF5)

val CLAY_SKETCH_PRESETS: List<Color> = listOf(
    Color(0xFF46372E), // Espresso
    Color(0xFF231F1E), // Charcoal
    Color(0xFFD97A64), // Terracotta Coral
    Color(0xFFC94A4A), // Berry Red
    Color(0xFFE89A9C), // Blush Rose
    Color(0xFFF29E6B), // Peach Sunset
    Color(0xFFE8B84B), // Marigold Butter
    Color(0xFFC88A3B), // Warm Honey
    Color(0xFF728C7E), // Sage Leaf
    Color(0xFF3F6B54), // Pine Green
    Color(0xFF5F8BB5), // Dusty Blue
    Color(0xFF8E74A8)  // Lavender Plum
)

val CLAY_SKETCH_BRUSH_SIZES: List<Float> = listOf(6f, 12f, 22f)

data class ClaySketchStroke(
    val color: Color,
    val widthPx: Float,
    val points: List<Offset>
)

@Composable
fun ClaySketchStudio(
    strokes: SnapshotStateList<ClaySketchStroke>,
    selectedColor: Color,
    onSelectColor: (Color) -> Unit,
    brushIndex: Int,
    onSelectBrushIndex: (Int) -> Unit,
    canvasSize: IntSize,
    onCanvasSizeChanged: (IntSize) -> Unit,
    placeholder: String,
    enabled: Boolean = true
) {
    val colors = CloseByTheme.colors
    var activePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var isEyedropperActive by remember { mutableStateOf(false) }
    var showColorPicker by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val recentCustomColors = remember { mutableStateListOf<Color>() }
    val currentCanvasSize by rememberUpdatedState(canvasSize)

    fun pushCustomColor(color: Color) {
        onSelectColor(color)
        if (color != CLAY_CANVAS_BG && CLAY_SKETCH_PRESETS.none { it.toArgb() == color.toArgb() }) {
            recentCustomColors.removeAll { it.toArgb() == color.toArgb() }
            recentCustomColors.add(0, color)
            while (recentCustomColors.size > 4) {
                recentCustomColors.removeAt(recentCustomColors.lastIndex)
            }
        }
    }

    if (showColorPicker) {
        ClayColorPickerDialog(
            initialColor = if (selectedColor == CLAY_CANVAS_BG) Color(0xFFD97A64) else selectedColor,
            onDismiss = { showColorPicker = false },
            onPickColor = { picked ->
                pushCustomColor(picked)
                isEyedropperActive = false
                showColorPicker = false
            }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Eyedropper hint banner sits ABOVE the canvas so top strokes stay unobstructed
        if (isEyedropperActive) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = colors.butter,
                border = BorderStroke(1.2.dp, colors.butterDeep),
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(
                    text = "Tap or drag on canvas to sample a color",
                    color = Color(0xFF4A3928),
                    style = CloseByType.captionBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        // 1:1 warm-cream sketch canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(22.dp))
                .background(CLAY_CANVAS_BG)
                .border(
                    BorderStroke(
                        width = if (isEyedropperActive) 2.5.dp else 2.dp,
                        color = if (isEyedropperActive) colors.coral else colors.border
                    ),
                    RoundedCornerShape(22.dp)
                )
                .onSizeChanged(onCanvasSizeChanged)
                .pointerInput(selectedColor, brushIndex, isEyedropperActive, enabled) {
                    if (!enabled) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        if (isEyedropperActive) {
                            // Rasterize once per gesture to avoid per-move bitmap allocation jank
                            val sampleBmp = renderSampleBitmap(
                                strokes = strokes.toList(),
                                canvasW = currentCanvasSize.width,
                                canvasH = currentCanvasSize.height
                            )
                            try {
                                pushCustomColor(samplePixelFromBitmap(sampleBmp, currentCanvasSize.width, currentCanvasSize.height, down.position))
                                drag(down.id) { change ->
                                    change.consume()
                                    pushCustomColor(samplePixelFromBitmap(sampleBmp, currentCanvasSize.width, currentCanvasSize.height, change.position))
                                }
                            } finally {
                                sampleBmp.recycle()
                            }
                            isEyedropperActive = false
                        } else {
                            confirmClear = false
                            activePoints = listOf(down.position)
                            drag(down.id) { change ->
                                change.consume()
                                activePoints = activePoints + change.position
                            }
                            if (activePoints.isNotEmpty()) {
                                strokes.add(
                                    ClaySketchStroke(
                                        color = selectedColor,
                                        widthPx = CLAY_SKETCH_BRUSH_SIZES[brushIndex],
                                        points = activePoints
                                    )
                                )
                            }
                            activePoints = emptyList()
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                fun drawOne(s: ClaySketchStroke) {
                    if (s.points.size == 1) {
                        drawCircle(s.color, s.widthPx / 2f, s.points.first())
                    } else if (s.points.size > 1) {
                        val path = Path().apply {
                            moveTo(s.points[0].x, s.points[0].y)
                            for (i in 1 until s.points.size) lineTo(s.points[i].x, s.points[i].y)
                        }
                        drawPath(
                            path = path,
                            color = s.color,
                            style = Stroke(s.widthPx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                }
                strokes.forEach { drawOne(it) }
                if (activePoints.isNotEmpty()) {
                    drawOne(
                        ClaySketchStroke(
                            color = selectedColor,
                            widthPx = CLAY_SKETCH_BRUSH_SIZES[brushIndex],
                            points = activePoints
                        )
                    )
                }
            }

            if (strokes.isEmpty() && activePoints.isEmpty() && !isEyedropperActive) {
                Text(
                    text = placeholder,
                    color = Color(0xFF8F7C6C),
                    style = CloseByType.bodyBold,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }

        // Scrollable multi-color swatch strip (Color Picker + Eraser + recent custom + 12 presets)
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            contentPadding = PaddingValues(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Custom Color Picker button
            item(key = "color_picker") {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clickable(
                            enabled = enabled,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { showColorPicker = true },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.sweepGradient(
                                    listOf(
                                        Color(0xFFD97A64),
                                        Color(0xFFE8B84B),
                                        Color(0xFF728C7E),
                                        Color(0xFF5F8BB5),
                                        Color(0xFF8E74A8),
                                        Color(0xFFD97A64)
                                    )
                                )
                            )
                            .border(1.5.dp, colors.border, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(colors.surface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = "Custom color picker",
                                tint = colors.text,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            // Eraser (cream canvas color)
            item(key = "eraser") {
                val active = selectedColor.toArgb() == CLAY_CANVAS_BG.toArgb()
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clickable(
                            enabled = enabled,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            isEyedropperActive = false
                            onSelectColor(CLAY_CANVAS_BG)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(CLAY_CANVAS_BG)
                            .border(
                                width = if (active) 3.dp else 1.5.dp,
                                color = if (active) colors.coral else colors.border,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "E",
                            color = Color(0xFF46372E),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            // Recently picked custom colors
            items(recentCustomColors, key = { "custom_${it.toArgb()}" }) { swatch ->
                SwatchDot(
                    color = swatch,
                    active = swatch.toArgb() == selectedColor.toArgb(),
                    enabled = enabled,
                    borderColor = colors.border,
                    activeRingColor = colors.coral,
                    onClick = {
                        isEyedropperActive = false
                        onSelectColor(swatch)
                    }
                )
            }

            // 12 curated cozy matte preset colors
            items(CLAY_SKETCH_PRESETS, key = { "preset_${it.toArgb()}" }) { swatch ->
                SwatchDot(
                    color = swatch,
                    active = swatch.toArgb() == selectedColor.toArgb(),
                    enabled = enabled,
                    borderColor = colors.border,
                    activeRingColor = colors.coral,
                    onClick = {
                        isEyedropperActive = false
                        onSelectColor(swatch)
                    }
                )
            }
        }

        // Brush sizes + Eyedropper / Undo / Clear toolbar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                CLAY_SKETCH_BRUSH_SIZES.forEachIndexed { idx, sz ->
                    val active = idx == brushIndex
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(
                                enabled = enabled,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                isEyedropperActive = false
                                confirmClear = false
                                onSelectBrushIndex(idx)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                // Always use warm-cream backing so dark Espresso/Charcoal dots stay visible in Night Mode
                                .background(CLAY_CANVAS_BG)
                                .border(
                                    width = if (active) 2.5.dp else 1.5.dp,
                                    color = if (active) colors.coral else colors.border,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size((sz * 0.65f + 4f).dp)
                                    .clip(CircleShape)
                                    .background(if (selectedColor == CLAY_CANVAS_BG) Color(0xFF46372E) else selectedColor)
                                    .border(0.8.dp, Color(0x80DFD0BE), CircleShape)
                            )
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ClayIconButton(
                    icon = Icons.Rounded.Colorize,
                    contentDescription = "Eyedropper",
                    enabled = enabled,
                    tint = if (isEyedropperActive) Color(0xFFFFFBF5) else colors.text,
                    containerColor = if (isEyedropperActive) colors.coralDeep else colors.chrome,
                    borderColor = if (isEyedropperActive) colors.coralDeep else colors.chromeBorder,
                    onClick = {
                        confirmClear = false
                        isEyedropperActive = !isEyedropperActive
                    }
                )
                ClayIconButton(
                    icon = Icons.AutoMirrored.Rounded.Undo,
                    contentDescription = "Undo",
                    enabled = enabled && strokes.isNotEmpty(),
                    containerColor = colors.chrome,
                    borderColor = colors.chromeBorder,
                    onClick = {
                        confirmClear = false
                        if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex)
                    }
                )
                ClayIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Clear",
                    enabled = enabled && strokes.isNotEmpty(),
                    tint = if (colors.isNight) colors.coral else Color(0xFFA44B37),
                    containerColor = colors.chrome,
                    borderColor = if (confirmClear) colors.coral else colors.chromeBorder,
                    onClick = { confirmClear = !confirmClear }
                )
            }
        }

        if (confirmClear && strokes.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ClayPrimaryButton(
                    text = "Keep",
                    onClick = { confirmClear = false },
                    containerColor = colors.surfaceAlt,
                    borderColor = colors.border,
                    contentColor = colors.text,
                    modifier = Modifier.weight(1f)
                )
                ClayPrimaryButton(
                    text = "Clear canvas",
                    onClick = {
                        strokes.clear()
                        confirmClear = false
                    },
                    containerColor = Color(0xFFA44B37),
                    borderColor = Color(0xFF7D3424),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SwatchDot(
    color: Color,
    active: Boolean,
    enabled: Boolean,
    borderColor: Color,
    activeRingColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(if (active) 38.dp else 34.dp)
                .clip(CircleShape)
                .then(
                    if (active) {
                        Modifier
                            .border(2.5.dp, activeRingColor, CircleShape)
                            .padding(3.dp)
                            .clip(CircleShape)
                            .background(CLAY_CANVAS_BG)
                            .padding(1.5.dp)
                            .clip(CircleShape)
                    } else {
                        Modifier.border(1.5.dp, borderColor, CircleShape)
                    }
                )
                .background(color)
        )
    }
}

@Composable
fun ClayColorPickerDialog(
    initialColor: Color,
    onDismiss: () -> Unit,
    onPickColor: (Color) -> Unit
) {
    val colors = CloseByTheme.colors
    val initialHsv = remember(initialColor) {
        FloatArray(3).also { AndroidColor.colorToHSV(initialColor.toArgb(), it) }
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember { mutableFloatStateOf(initialHsv[1].coerceIn(0f, 1f)) }
    var value by remember { mutableFloatStateOf(initialHsv[2].coerceIn(0f, 1f)) }

    val pickedColor = Color(AndroidColor.HSVToColor(floatArrayOf(hue, sat, value)))
    val pureHueColor = Color(AndroidColor.HSVToColor(floatArrayOf(hue, 1f, 1f)))
    val hexLabel = remember(pickedColor) {
        String.format("#%06X", 0xFFFFFF and pickedColor.toArgb())
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ClayCard(
            stitched = true,
            showLip = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Pick a Color",
                        color = colors.text,
                        style = CloseByType.title
                    )
                    ClayIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close color picker",
                        onClick = onDismiss
                    )
                }

                // 2D Saturation-Value square
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.35f)
                        .clip(RoundedCornerShape(16.dp))
                        .border(BorderStroke(1.5.dp, colors.border), RoundedCornerShape(16.dp))
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                down.consume()
                                sat = (down.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                value = (1f - down.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                drag(down.id) { change ->
                                    change.consume()
                                    sat = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    value = (1f - change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                }
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(brush = Brush.horizontalGradient(listOf(Color.White, pureHueColor)))
                        drawRect(brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                        val cx = sat * size.width
                        val cy = (1f - value) * size.height
                        drawCircle(Color(0xFF46372E), radius = 11.dp.toPx(), center = Offset(cx, cy), style = Stroke(3.dp.toPx()))
                        drawCircle(Color.White, radius = 9.dp.toPx(), center = Offset(cx, cy), style = Stroke(2.5.dp.toPx()))
                    }
                }

                // Hue Rainbow Bar (44dp touch container around crisp 28dp track)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                down.consume()
                                hue = ((down.position.x / size.width.coerceAtLeast(1)) * 360f).coerceIn(0f, 360f)
                                drag(down.id) { change ->
                                    change.consume()
                                    hue = ((change.position.x / size.width.coerceAtLeast(1)) * 360f).coerceIn(0f, 360f)
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .border(BorderStroke(1.5.dp, colors.border), RoundedCornerShape(999.dp))
                    ) {
                        val rainbow = listOf(
                            Color.Red,
                            Color.Yellow,
                            Color.Green,
                            Color.Cyan,
                            Color.Blue,
                            Color.Magenta,
                            Color.Red
                        )
                        drawRect(brush = Brush.horizontalGradient(rainbow))
                        val tx = ((hue / 360f) * size.width).coerceIn(14.dp.toPx(), size.width - 14.dp.toPx())
                        drawCircle(Color(0xFF46372E), radius = 12.dp.toPx(), center = Offset(tx, size.height / 2f), style = Stroke(3.dp.toPx()))
                        drawCircle(Color.White, radius = 10.dp.toPx(), center = Offset(tx, size.height / 2f), style = Stroke(2.5.dp.toPx()))
                    }
                }

                // Live preview swatch + hex readout
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(pickedColor)
                            .border(BorderStroke(1.5.dp, colors.border), RoundedCornerShape(14.dp))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Selected Color",
                            color = colors.subtext,
                            style = CloseByType.caption
                        )
                        Text(
                            text = hexLabel,
                            color = colors.text,
                            style = CloseByType.bodyBold.copy(fontFeatureSettings = "tnum")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ClayPrimaryButton(
                        text = "Cancel",
                        onClick = onDismiss,
                        containerColor = colors.surfaceAlt,
                        borderColor = colors.border,
                        contentColor = colors.text,
                        modifier = Modifier.weight(1f)
                    )
                    ClayPrimaryButton(
                        text = "Use Color",
                        onClick = { onPickColor(pickedColor) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

private const val SAMPLE_SIZE = 300

private fun renderSampleBitmap(
    strokes: List<ClaySketchStroke>,
    canvasW: Int,
    canvasH: Int
): Bitmap {
    val safeW = canvasW.coerceAtLeast(1)
    val safeH = canvasH.coerceAtLeast(1)
    val bmp = Bitmap.createBitmap(SAMPLE_SIZE, SAMPLE_SIZE, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    canvas.drawColor(CLAY_CANVAS_BG.toArgb())
    drawStrokesOnAndroidCanvas(canvas, strokes, SAMPLE_SIZE.toFloat() / safeW, SAMPLE_SIZE.toFloat() / safeH)
    return bmp
}

private fun samplePixelFromBitmap(
    bmp: Bitmap,
    canvasW: Int,
    canvasH: Int,
    tap: Offset
): Color {
    val px = (tap.x * SAMPLE_SIZE / canvasW.coerceAtLeast(1)).roundToInt().coerceIn(0, SAMPLE_SIZE - 1)
    val py = (tap.y * SAMPLE_SIZE / canvasH.coerceAtLeast(1)).roundToInt().coerceIn(0, SAMPLE_SIZE - 1)
    return Color(bmp.getPixel(px, py))
}

fun renderClaySketchToJpeg(
    strokes: List<ClaySketchStroke>,
    canvasW: Int,
    canvasH: Int
): ByteArray {
    val outSize = 600
    val bitmap = Bitmap.createBitmap(outSize, outSize, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    canvas.drawColor(CLAY_CANVAS_BG.toArgb())
    val sx = outSize.toFloat() / canvasW.coerceAtLeast(1)
    val sy = outSize.toFloat() / canvasH.coerceAtLeast(1)
    drawStrokesOnAndroidCanvas(canvas, strokes, sx, sy)

    val baos = ByteArrayOutputStream()
    var quality = 85
    var bytes: ByteArray
    do {
        baos.reset()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
        bytes = baos.toByteArray()
        quality -= 10
    } while (bytes.size > 180_000 && quality >= 30)
    bitmap.recycle()
    return bytes
}

private fun drawStrokesOnAndroidCanvas(
    canvas: AndroidCanvas,
    strokes: List<ClaySketchStroke>,
    sx: Float,
    sy: Float
) {
    strokes.forEach { stroke ->
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = stroke.color.toArgb()
            style = if (stroke.points.size == 1) Paint.Style.FILL else Paint.Style.STROKE
            strokeWidth = stroke.widthPx * ((sx + sy) / 2f)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        if (stroke.points.size == 1) {
            val pt = stroke.points.first()
            canvas.drawCircle(pt.x * sx, pt.y * sy, paint.strokeWidth / 2f, paint)
        } else if (stroke.points.size > 1) {
            val path = AndroidPath().apply {
                moveTo(stroke.points[0].x * sx, stroke.points[0].y * sy)
                for (i in 1 until stroke.points.size) {
                    lineTo(stroke.points[i].x * sx, stroke.points[i].y * sy)
                }
            }
            canvas.drawPath(path, paint)
        }
    }
}
