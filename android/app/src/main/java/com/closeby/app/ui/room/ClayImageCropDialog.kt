package com.closeby.app.ui.room

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Rotate90DegreesCw
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.ui.draw.shadow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.closeby.app.ui.theme.ClayCard
import com.closeby.app.ui.theme.ClayPrimaryButton
import com.closeby.app.ui.theme.CloseByTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

/**
 * Reusable tactile 3D matte felt-and-clay 4:3 image crop & adjust dialog.
 * Supports drag-to-pan, pinch-to-zoom, slider zoom, 90° rotation, and reset.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClayImageCropDialog(
    imageUri: Uri,
    title: String = "Adjust & Crop Photo",
    confirmLabel: String = "Crop & Upload",
    outputWidth: Int = 720,
    outputHeight: Int = 540,
    maxBytes: Int = 270_000,
    onDismiss: () -> Unit,
    onConfirmCroppedJpeg: (ByteArray) -> Unit
) {
    val context = LocalContext.current
    val colors = CloseByTheme.colors
    val density = LocalDensity.current

    var sourceBitmap by remember(imageUri) { mutableStateOf<Bitmap?>(null) }
    var loadFailed by remember(imageUri) { mutableStateOf(false) }

    var zoom by remember(imageUri) { mutableFloatStateOf(1f) }
    var offsetX by remember(imageUri) { mutableFloatStateOf(0f) }
    var offsetY by remember(imageUri) { mutableFloatStateOf(0f) }
    var rotationDeg by remember(imageUri) { mutableIntStateOf(0) }

    LaunchedEffect(imageUri) {
        val loaded = withContext(Dispatchers.IO) { loadOrientedBitmap(context, imageUri, 1440) }
        if (loaded != null) {
            sourceBitmap = loaded
        } else {
            loadFailed = true
        }
    }

    val activeBitmap = remember(sourceBitmap, rotationDeg) {
        val base = sourceBitmap ?: return@remember null
        if (rotationDeg % 360 == 0) base
        else {
            val m = Matrix().apply { postRotate(rotationDeg.toFloat()) }
            Bitmap.createBitmap(base, 0, 0, base.width, base.height, m, true)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ClayCard(
            stitched = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = title,
                            color = colors.text,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = "Drag to pan • Pinch or slide to zoom",
                            color = colors.subtext,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = colors.text)
                    }
                }

                // 4:3 tactile clay crop frame
                val frameShape = RoundedCornerShape(20.dp)
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(outputWidth.toFloat() / outputHeight.toFloat())
                        .clip(frameShape)
                        .background(if (colors.isNight) Color(0xFF231C17) else Color(0xFFE7DACB))
                        .border(BorderStroke(2.5.dp, colors.border), frameShape),
                    contentAlignment = Alignment.Center
                ) {
                    val frameW = with(density) { maxWidth.toPx() }
                    val frameH = with(density) { maxHeight.toPx() }

                    when {
                        loadFailed -> Text(
                            text = "Could not load photo",
                            color = colors.coral,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        activeBitmap == null -> Text(
                            text = "Loading photo...",
                            color = colors.subtext,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        else -> {
                            val bmp = activeBitmap
                            val baseScale = max(frameW / bmp.width.toFloat(), frameH / bmp.height.toFloat())
                            val baseW = with(density) { (bmp.width * baseScale).toDp() }
                            val baseH = with(density) { (bmp.height * baseScale).toDp() }
                            val maxPanX = ((bmp.width * baseScale * zoom - frameW) / 2f).coerceAtLeast(0f)
                            val maxPanY = ((bmp.height * baseScale * zoom - frameH) / 2f).coerceAtLeast(0f)
                            val clampedX = offsetX.coerceIn(-maxPanX, maxPanX)
                            val clampedY = offsetY.coerceIn(-maxPanY, maxPanY)

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(bmp, frameW, frameH) {
                                        detectTransformGestures { _, pan, gestureZoom, _ ->
                                            val nextZoom = (zoom * gestureZoom).coerceIn(1f, 4f)
                                            val nMaxX = ((bmp.width * baseScale * nextZoom - frameW) / 2f).coerceAtLeast(0f)
                                            val nMaxY = ((bmp.height * baseScale * nextZoom - frameH) / 2f).coerceAtLeast(0f)
                                            zoom = nextZoom
                                            offsetX = (offsetX + pan.x).coerceIn(-nMaxX, nMaxX)
                                            offsetY = (offsetY + pan.y).coerceIn(-nMaxY, nMaxY)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                // Unclipped full bitmap scaled to cover 4:3 frame before translation
                                // so dragging reveals the entire portrait/landscape photo with zero gaps!
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Crop preview",
                                    contentScale = ContentScale.FillBounds,
                                    modifier = Modifier
                                        .requiredSize(baseW, baseH)
                                        .graphicsLayer {
                                            scaleX = zoom
                                            scaleY = zoom
                                            translationX = clampedX
                                            translationY = clampedY
                                        }
                                )

                                // Subtle stitched rule-of-thirds guides
                                ComposeCanvas(modifier = Modifier.fillMaxSize()) {
                                    val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                                    val guideColor = Color(0x88FFFBF5)
                                    val stroke = 1.dp.toPx()
                                    drawLine(guideColor, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), stroke, pathEffect = dash)
                                    drawLine(guideColor, Offset(size.width * 2f / 3f, 0f), Offset(size.width * 2f / 3f, size.height), stroke, pathEffect = dash)
                                    drawLine(guideColor, Offset(0f, size.height / 3f), Offset(size.width, size.height / 3f), stroke, pathEffect = dash)
                                    drawLine(guideColor, Offset(0f, size.height * 2f / 3f), Offset(size.width, size.height * 2f / 3f), stroke, pathEffect = dash)
                                }
                            }
                        }
                    }

                    // Keep current frame metrics available for the Confirm action below
                    val capturedBmp = activeBitmap
                    val capturedZoom = zoom
                    val capturedOffsetX = offsetX
                    val capturedOffsetY = offsetY
                    CropHolder.update(capturedBmp, frameW, frameH, capturedZoom, capturedOffsetX, capturedOffsetY)
                }

                // Matte clay Zoom slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Zoom",
                        color = colors.subtext,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Slider(
                        value = zoom,
                        onValueChange = { next ->
                            zoom = next
                            val bmp = activeBitmap
                            if (bmp != null && CropHolder.frameW > 0f && CropHolder.frameH > 0f) {
                                val baseScale = max(CropHolder.frameW / bmp.width, CropHolder.frameH / bmp.height)
                                val maxX = ((bmp.width * baseScale * next - CropHolder.frameW) / 2f).coerceAtLeast(0f)
                                val maxY = ((bmp.height * baseScale * next - CropHolder.frameH) / 2f).coerceAtLeast(0f)
                                offsetX = offsetX.coerceIn(-maxX, maxX)
                                offsetY = offsetY.coerceIn(-maxY, maxY)
                            }
                        },
                        valueRange = 1f..4f,
                        thumb = {
                            // Sculpted 3D matte clay terracotta circle knob
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .shadow(4.dp, CircleShape, ambientColor = Color(0x453A291D), spotColor = Color(0x453A291D))
                                    .clip(CircleShape)
                                    .background(colors.coralDeep)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(bottom = 2.5.dp)
                                        .clip(CircleShape)
                                        .background(colors.coral)
                                        .border(BorderStroke(2.dp, colors.surface), CircleShape)
                                )
                            }
                        },
                        track = { sliderState ->
                            val frac = ((sliderState.value - 1f) / 3f).coerceIn(0f, 1f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(colors.border)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(frac)
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(colors.coral)
                                )
                            }
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = colors.coral,
                            activeTrackColor = colors.coral,
                            inactiveTrackColor = colors.border
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${"%.1f".format(zoom)}×",
                        color = colors.text,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black
                    )
                }

                // Tactile Rotate 90° + Reset matte clay chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MatteToolChip(
                        label = "Rotate 90°",
                        icon = Icons.Rounded.Rotate90DegreesCw,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            rotationDeg = (rotationDeg + 90) % 360
                            offsetX = 0f
                            offsetY = 0f
                        }
                    )
                    MatteToolChip(
                        label = "Reset",
                        icon = Icons.Rounded.Refresh,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            zoom = 1f
                            offsetX = 0f
                            offsetY = 0f
                            rotationDeg = 0
                        }
                    )
                }

                // Cancel / Crop & Upload buttons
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
                        text = confirmLabel,
                        enabled = activeBitmap != null,
                        onClick = {
                            val bmp = activeBitmap ?: return@ClayPrimaryButton
                            val bytes = renderCroppedJpeg(
                                source = bmp,
                                frameW = CropHolder.frameW,
                                frameH = CropHolder.frameH,
                                zoom = zoom,
                                offsetX = offsetX,
                                offsetY = offsetY,
                                outW = outputWidth,
                                outH = outputHeight,
                                maxBytes = maxBytes
                            )
                            onConfirmCroppedJpeg(bytes)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

private object CropHolder {
    var frameW: Float = 0f
    var frameH: Float = 0f
    fun update(bmp: Bitmap?, fw: Float, fh: Float, z: Float, ox: Float, oy: Float) {
        if (fw > 0f && fh > 0f) {
            frameW = fw
            frameH = fh
        }
    }
}

@Composable
private fun MatteToolChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = CloseByTheme.colors
    val shape = RoundedCornerShape(14.dp)
    val base = if (colors.isNight) Color(0xFF42362E) else Color(0xFFF3E9DE)
    val lip = if (colors.isNight) Color(0xFF28201A) else Color(0xFFCDB9A3)
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(shape)
            .background(lip)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 3.dp)
                .clip(shape)
                .background(base)
                .border(BorderStroke(1.2.dp, colors.border), shape),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = label, tint = colors.text, modifier = Modifier.size(16.dp))
            Text(
                text = " $label",
                color = colors.text,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

private fun loadOrientedBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
    val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / sample > maxDim) {
        sample *= 2
    }
    val decoded = BitmapFactory.decodeByteArray(
        rawBytes,
        0,
        rawBytes.size,
        BitmapFactory.Options().apply { inSampleSize = sample }
    ) ?: return null

    val rotation = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f
    }.getOrDefault(0f)

    return if (rotation != 0f) {
        val m = Matrix().apply { postRotate(rotation) }
        val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, m, true)
        decoded.recycle()
        rotated
    } else {
        decoded
    }
}

private fun renderCroppedJpeg(
    source: Bitmap,
    frameW: Float,
    frameH: Float,
    zoom: Float,
    offsetX: Float,
    offsetY: Float,
    outW: Int,
    outH: Int,
    maxBytes: Int = 270_000
): ByteArray {
    val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    val safeFW = frameW.coerceAtLeast(1f)
    val safeFH = frameH.coerceAtLeast(1f)
    val baseScale = max(safeFW / source.width.toFloat(), safeFH / source.height.toFloat())
    val totalScale = baseScale * zoom
    val maxPanX = ((source.width * totalScale - safeFW) / 2f).coerceAtLeast(0f)
    val maxPanY = ((source.height * totalScale - safeFH) / 2f).coerceAtLeast(0f)
    val clampedX = offsetX.coerceIn(-maxPanX, maxPanX)
    val clampedY = offsetY.coerceIn(-maxPanY, maxPanY)

    val outFactorX = outW.toFloat() / safeFW
    val outFactorY = outH.toFloat() / safeFH

    val matrix = Matrix().apply {
        postTranslate(-source.width / 2f, -source.height / 2f)
        postScale(totalScale * outFactorX, totalScale * outFactorY)
        postTranslate(outW / 2f + clampedX * outFactorX, outH / 2f + clampedY * outFactorY)
    }
    canvas.drawBitmap(source, matrix, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))

    val baos = ByteArrayOutputStream()
    var quality = 82
    var bytes: ByteArray
    do {
        baos.reset()
        out.compress(Bitmap.CompressFormat.JPEG, quality, baos)
        bytes = baos.toByteArray()
        quality -= 10
    } while (bytes.size > maxBytes && quality >= 30)
    out.recycle()
    return bytes
}
