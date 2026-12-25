package com.closeby.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import com.closeby.app.data.local.CloseByPreferences
import com.closeby.app.data.model.LightingMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.Style
import org.maplibre.android.snapshotter.MapSnapshotter
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.tan

object WidgetMapTileRenderer {
    const val MAP_FILE_NAME = "widget_map_bg.jpg"
    private const val OPENFREEMAP_STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"
    private const val CANVAS_W = 560
    private const val CANVAS_H = 280
    private const val TILE_SIZE = 256
    private const val USER_AGENT = "CloseBy-Android/2.0"
    private const val TILE_TIMEOUT_MS = 3_500

    fun mapFile(context: Context): File = File(context.filesDir, MAP_FILE_NAME)

    fun loadCachedBitmap(context: Context): Bitmap? {
        val file = mapFile(context)
        if (!file.exists() || file.length() == 0L) return null
        return runCatching {
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        }.getOrNull()
    }

    suspend fun renderAndCacheMapBackground(
        context: Context,
        myLat: Double,
        myLon: Double,
        partnerLat: Double,
        partnerLon: Double,
        lightingMode: LightingMode,
        forceRefresh: Boolean = false
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val prefs = CloseByPreferences(context)
            // Rounded to ~1.1 km so minor GPS jitter doesn't re-fetch map tiles
            val cacheKey = String.format(
                Locale.US,
                "v3|%.2f,%.2f|%.2f,%.2f|%s",
                myLat, myLon, partnerLat, partnerLon, lightingMode.name
            )
            val outFile = mapFile(context)
            if (!forceRefresh && outFile.exists() && outFile.length() > 0L && prefs.getWidgetMapCacheKey() == cacheKey) {
                return@runCatching true
            }

            // 1. Primary: reuse Location tab's exact OpenFreeMap Liberty style via MapSnapshotter (zero API key)
            val rawMap = renderWithOpenFreeMapSnapshotter(context, myLat, myLon, partnerLat, partnerLon)
                // 2. Fallback: stitch free OpenStreetMap raster tiles concurrently (no CartoDB API key!)
                ?: renderWithOsmTiles(myLat, myLon, partnerLat, partnerLon, lightingMode)
                ?: return@runCatching false

            val outBitmap = Bitmap.createBitmap(CANVAS_W, CANVAS_H, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(outBitmap)
            val srcRect = Rect(0, 0, rawMap.width, rawMap.height)
            val dstRect = RectF(0f, 0f, CANVAS_W.toFloat(), CANVAS_H.toFloat())
            canvas.drawBitmap(rawMap, srcRect, dstRect, Paint(Paint.FILTER_BITMAP_FLAG))
            rawMap.recycle()

            // Soft warm Day / Night clay tint scrim so avatars, distance pill, and text pop
            val scrimColor = if (lightingMode == LightingMode.NIGHT) {
                Color.parseColor("#C2231B15")
            } else {
                Color.parseColor("#B8FFFBF5")
            }
            canvas.drawColor(scrimColor)

            // Write atomically via temp file
            val tmpFile = File(context.filesDir, "$MAP_FILE_NAME.tmp")
            FileOutputStream(tmpFile).use { fos ->
                outBitmap.compress(Bitmap.CompressFormat.JPEG, 82, fos)
            }
            outBitmap.recycle()
            if (tmpFile.exists()) {
                if (outFile.exists()) outFile.delete()
                tmpFile.renameTo(outFile)
            }
            prefs.setWidgetMapCacheKey(cacheKey)
            true
        }.getOrDefault(false)
    }

    private suspend fun renderWithOpenFreeMapSnapshotter(
        context: Context,
        myLat: Double,
        myLon: Double,
        partnerLat: Double,
        partnerLon: Double
    ): Bitmap? = withTimeoutOrNull(8_000L) {
        withContext(Dispatchers.Main) {
            runCatching {
                MapLibre.getInstance(context.applicationContext)
                suspendCancellableCoroutine<Bitmap?> { cont ->
                    val options = MapSnapshotter.Options(CANVAS_W, CANVAS_H)
                        .withStyleBuilder(Style.Builder().fromUri(OPENFREEMAP_STYLE_URL))
                        .withLogo(false)
                        .withPixelRatio(1f)

                    val sameSpot = kotlin.math.abs(myLat - partnerLat) < 0.002 &&
                        kotlin.math.abs(myLon - partnerLon) < 0.002
                    if (sameSpot) {
                        options.withCameraPosition(
                            CameraPosition.Builder()
                                .target(LatLng(myLat, myLon))
                                .zoom(13.0)
                                .build()
                        )
                    } else {
                        val latPad = (kotlin.math.abs(myLat - partnerLat) * 0.45).coerceAtLeast(0.01)
                        val lonPad = (kotlin.math.abs(myLon - partnerLon) * 0.45).coerceAtLeast(0.015)
                        val bounds = LatLngBounds.Builder()
                            .include(LatLng((myLat + latPad).coerceIn(-85.0, 85.0), (myLon + lonPad).coerceIn(-180.0, 180.0)))
                            .include(LatLng((myLat - latPad).coerceIn(-85.0, 85.0), (myLon - lonPad).coerceIn(-180.0, 180.0)))
                            .include(LatLng((partnerLat + latPad).coerceIn(-85.0, 85.0), (partnerLon + lonPad).coerceIn(-180.0, 180.0)))
                            .include(LatLng((partnerLat - latPad).coerceIn(-85.0, 85.0), (partnerLon - lonPad).coerceIn(-180.0, 180.0)))
                            .build()
                        options.withRegion(bounds)
                    }

                    val snapshotter = MapSnapshotter(context.applicationContext, options)
                    cont.invokeOnCancellation {
                        runCatching { snapshotter.cancel() }
                    }
                    snapshotter.start(
                        object : MapSnapshotter.SnapshotReadyCallback {
                            override fun onSnapshotReady(snapshot: org.maplibre.android.snapshotter.MapSnapshot) {
                                if (cont.isActive) {
                                    cont.resume(snapshot.bitmap.copy(Bitmap.Config.ARGB_8888, false))
                                }
                            }
                        },
                        object : MapSnapshotter.ErrorHandler {
                            override fun onError(error: String) {
                                if (cont.isActive) cont.resume(null)
                            }
                        }
                    )
                }
            }.getOrNull()
        }
    }

    private suspend fun renderWithOsmTiles(
        myLat: Double,
        myLon: Double,
        partnerLat: Double,
        partnerLon: Double,
        lightingMode: LightingMode
    ): Bitmap? = withTimeoutOrNull(8_000L) {
        val midLat = ((myLat + partnerLat) / 2.0).coerceIn(-85.0, 85.0)
        val midLon = ((myLon + partnerLon) / 2.0).coerceIn(-180.0, 180.0)
        val zoom = chooseZoom(myLat, myLon, partnerLat, partnerLon)

        val centerPxX = lonToWorldX(midLon, zoom)
        val centerPxY = latToWorldY(midLat, zoom)
        val leftWorldX = centerPxX - CANVAS_W / 2.0
        val topWorldY = centerPxY - CANVAS_H / 2.0

        val startTileX = floor(leftWorldX / TILE_SIZE).toInt()
        val endTileX = floor((leftWorldX + CANVAS_W) / TILE_SIZE).toInt()
        val startTileY = floor(topWorldY / TILE_SIZE).toInt()
        val endTileY = floor((topWorldY + CANVAS_H) / TILE_SIZE).toInt()
        val maxTileIndex = (1 shl zoom) - 1

        val coords = buildList {
            for (ty in startTileY..endTileY) {
                if (ty < 0 || ty > maxTileIndex) continue
                for (tx in startTileX..endTileX) {
                    add(tx to ty)
                }
            }
        }
        val tiles = coroutineScope {
            coords.map { (tx, ty) ->
                async(Dispatchers.IO) {
                    val wrappedX = ((tx % (1 shl zoom)) + (1 shl zoom)) % (1 shl zoom)
                    Triple(tx, ty, downloadBitmap("https://tile.openstreetmap.org/$zoom/$wrappedX/$ty.png"))
                }
            }.awaitAll()
        }
        if (tiles.none { it.third != null }) return@withTimeoutOrNull null

        val outBitmap = Bitmap.createBitmap(CANVAS_W, CANVAS_H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outBitmap)
        canvas.drawColor(
            if (lightingMode == LightingMode.NIGHT) Color.parseColor("#2B221C")
            else Color.parseColor("#F3EAE0")
        )
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        tiles.forEach { (tx, ty, bmp) ->
            if (bmp != null) {
                val drawX = (tx * TILE_SIZE - leftWorldX).toFloat()
                val drawY = (ty * TILE_SIZE - topWorldY).toFloat()
                canvas.drawBitmap(
                    bmp,
                    Rect(0, 0, bmp.width, bmp.height),
                    RectF(drawX, drawY, drawX + TILE_SIZE, drawY + TILE_SIZE),
                    paint
                )
                bmp.recycle()
            }
        }
        outBitmap
    }

    private fun chooseZoom(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Int {
        val usableW = CANVAS_W * 0.56
        val usableH = CANVAS_H * 0.56
        for (z in 15 downTo 2) {
            val dx = kotlin.math.abs(lonToWorldX(lon1.coerceIn(-180.0, 180.0), z) - lonToWorldX(lon2.coerceIn(-180.0, 180.0), z))
            val dy = kotlin.math.abs(latToWorldY(lat1.coerceIn(-85.0, 85.0), z) - latToWorldY(lat2.coerceIn(-85.0, 85.0), z))
            if (dx <= usableW && dy <= usableH) return min(z, 14)
        }
        return 2
    }

    private fun lonToWorldX(lon: Double, zoom: Int): Double =
        (lon + 180.0) / 360.0 * TILE_SIZE * (1 shl zoom)

    private fun latToWorldY(lat: Double, zoom: Int): Double {
        val rad = lat * PI / 180.0
        val n = ln(tan(PI / 4.0 + rad / 2.0))
        return (1.0 - n / PI) / 2.0 * TILE_SIZE * (1 shl zoom)
    }

    private fun downloadBitmap(urlStr: String): Bitmap? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = TILE_TIMEOUT_MS
                readTimeout = TILE_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("User-Agent", USER_AGENT)
                doInput = true
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            conn.inputStream.use { stream -> BitmapFactory.decodeStream(stream) }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
