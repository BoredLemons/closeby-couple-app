package com.closeby.app.ui.us

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.closeby.app.data.model.CoupleRoomState
import com.closeby.app.data.model.MoodEntry
import com.closeby.app.data.model.PartnerRole
import com.closeby.app.data.model.PhotoSlot
import com.closeby.app.data.model.PicDropType
import com.closeby.app.ui.room.rememberDecodedBase64Bitmap
import com.closeby.app.ui.theme.ClayAvatarBadge
import com.closeby.app.ui.theme.ClayCard
import com.closeby.app.ui.theme.ClayIconButton
import com.closeby.app.ui.theme.ClayPrimaryButton
import com.closeby.app.ui.theme.CloseByTheme
import com.closeby.app.ui.theme.CloseByType
import com.closeby.app.util.DateUtils

enum class AlbumFilter(val label: String, val emptyEmoji: String) {
    ALL("All Memories", "🖼️"),
    POLAROIDS("Polaroids", "📌"),
    SHELF_FRAME("Shelf Frame", "🖼️"),
    LATTE_ART("Today's Pour", "☕"),
    MOODS("Moods", "📅"),
    PIC_DROP("Pic Drop", "📷")
}

private val COLLECTION_FOLDERS = listOf(
    AlbumFilter.ALL,
    AlbumFilter.POLAROIDS,
    AlbumFilter.SHELF_FRAME,
    AlbumFilter.LATTE_ART,
    AlbumFilter.MOODS,
    AlbumFilter.PIC_DROP
)

sealed interface AlbumDeleteAction {
    data class ClearRoomPhoto(val slot: PhotoSlot) : AlbumDeleteAction
    data object ClearLatteArt : AlbumDeleteAction
    data class RemoveMoodPhoto(val entry: MoodEntry, val imageIndex: Int) : AlbumDeleteAction
    data class DeletePicDrop(val dropId: String) : AlbumDeleteAction
}

data class AlbumItem(
    val id: String,
    val filter: AlbumFilter,
    val areaLabel: String,
    val imageBase64: String,
    val isSketch: Boolean,
    val caption: String,
    val authorName: String,
    val authorRole: PartnerRole,
    val timestampMillis: Long,
    val dateLabel: String,
    val canDelete: Boolean,
    val isSharedClear: Boolean,
    val deleteAction: AlbumDeleteAction
)

fun buildAlbumItems(
    state: CoupleRoomState,
    olderMoods: List<MoodEntry> = emptyList()
): List<AlbumItem> {
    val items = mutableListOf<AlbumItem>()

    // 1. Polaroids & Shelf Frame (current photos)
    PhotoSlot.entries.forEach { slot ->
        val photo = state.roomPhotos[slot.id]
        if (photo != null && photo.imageBase64.isNotBlank()) {
            val filter = if (slot == PhotoSlot.SHELF_FRAME) AlbumFilter.SHELF_FRAME else AlbumFilter.POLAROIDS
            items += AlbumItem(
                id = "photo_${slot.id}",
                filter = filter,
                areaLabel = slot.label,
                imageBase64 = photo.imageBase64,
                isSketch = false,
                caption = photo.caption,
                authorName = photo.authorName.ifBlank { "Partner" },
                authorRole = photo.authorRole,
                timestampMillis = photo.updatedAtMillis,
                dateLabel = formatAlbumTime(photo.updatedAtMillis),
                canDelete = true,
                isSharedClear = true,
                deleteAction = AlbumDeleteAction.ClearRoomPhoto(slot)
            )
        }
    }

    // 2. Today's Pour latte art photo
    if (state.latteArt.imageBase64.isNotBlank()) {
        items += AlbumItem(
            id = "latte_latest",
            filter = AlbumFilter.LATTE_ART,
            areaLabel = "Today's Pour",
            imageBase64 = state.latteArt.imageBase64,
            isSketch = false,
            caption = state.latteArt.caption,
            authorName = state.latteArt.authorName.ifBlank { "Partner" },
            authorRole = state.latteArt.authorRole,
            timestampMillis = state.latteArt.updatedAtMillis,
            dateLabel = formatAlbumTime(state.latteArt.updatedAtMillis),
            canDelete = true,
            isSharedClear = true,
            deleteAction = AlbumDeleteAction.ClearLatteArt
        )
    }

    // 3. Mood Calendar photos (recent 90 + paginated older moods)
    val mergedMoods = (state.moods + olderMoods).distinctBy { "${it.dateKey}_${it.uid}" }
    mergedMoods.forEach { entry ->
        val isOwner = if (state.isDemoMode) {
            entry.authorRole == state.myRole
        } else {
            entry.uid == state.me.uid
        }
        entry.allImages.forEachIndexed { idx, b64 ->
            if (b64.isNotBlank()) {
                items += AlbumItem(
                    id = "mood_${entry.dateKey}_${entry.uid}_$idx",
                    filter = AlbumFilter.MOODS,
                    areaLabel = "${entry.mood.emoji} Mood",
                    imageBase64 = b64,
                    isSketch = false,
                    caption = entry.reason,
                    authorName = entry.authorName.ifBlank { "Partner" },
                    authorRole = entry.authorRole,
                    timestampMillis = entry.updatedAtMillis + idx,
                    dateLabel = entry.dateKey,
                    canDelete = isOwner,
                    isSharedClear = false,
                    deleteAction = AlbumDeleteAction.RemoveMoodPhoto(entry, idx)
                )
            }
        }
    }

    // 4. Pic Drop photos & sketches
    state.picDrops.forEach { drop ->
        if ((drop.type == PicDropType.PHOTO || drop.type == PicDropType.SKETCH) && drop.imageBase64.isNotBlank()) {
            val isOwner = if (state.isDemoMode) {
                drop.authorRole == state.myRole
            } else {
                drop.authorUid == state.me.uid
            }
            items += AlbumItem(
                id = "picdrop_${drop.id}",
                filter = AlbumFilter.PIC_DROP,
                areaLabel = if (drop.type == PicDropType.SKETCH) "Sketch" else "Pic Drop",
                imageBase64 = drop.imageBase64,
                isSketch = drop.type == PicDropType.SKETCH,
                caption = drop.text,
                authorName = drop.authorName.ifBlank { "Partner" },
                authorRole = drop.authorRole,
                timestampMillis = drop.createdAtMillis,
                dateLabel = formatAlbumTime(drop.createdAtMillis),
                canDelete = isOwner,
                isSharedClear = false,
                deleteAction = AlbumDeleteAction.DeletePicDrop(drop.id)
            )
        }
    }

    return items.sortedByDescending { it.timestampMillis }
}

@Composable
fun AlbumsDialog(
    state: CoupleRoomState,
    olderMoods: List<MoodEntry>,
    isLoadingOlderMoods: Boolean,
    hasMoreOlderMoods: Boolean,
    onDismiss: () -> Unit,
    onLoadOlderMoods: () -> Unit,
    onClearRoomPhoto: (PhotoSlot) -> Unit,
    onClearLatteArt: () -> Unit,
    onRemoveMoodPhoto: (MoodEntry, Int) -> Unit,
    onDeletePicDrop: (String) -> Unit
) {
    val colors = CloseByTheme.colors
    // null = Collections folder overview; non-null = opened album detail grid
    var activeCollection by remember { mutableStateOf<AlbumFilter?>(null) }
    var selectedItem by remember { mutableStateOf<AlbumItem?>(null) }

    val allItems = remember(
        state.roomPhotos,
        state.latteArt,
        state.moods,
        state.picDrops,
        olderMoods,
        state.me.uid,
        state.myRole,
        state.isDemoMode
    ) {
        buildAlbumItems(state, olderMoods)
    }

    val groupedByFilter = remember(allItems) {
        COLLECTION_FOLDERS.associateWith { folder -> allItems.filter { it.filter == folder } }
    }

    Dialog(
        onDismissRequest = {
            if (activeCollection != null) activeCollection = null else onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ClayCard(
            stitched = true,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .padding(horizontal = 14.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val currentFolder = activeCollection
                if (currentFolder == null) {
                    // LEVEL 1: Google Photos "Collections"-style folder overview
                    val categoryFolders = remember { COLLECTION_FOLDERS.filter { it != AlbumFilter.ALL } }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Collections",
                                color = colors.text,
                                style = CloseByType.title
                            )
                            Text(
                                text = "${allItems.size} shared ${if (allItems.size == 1) "item" else "items"}",
                                color = colors.subtext,
                                style = CloseByType.caption
                            )
                        }
                        ClayIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Close Collections",
                            onClick = onDismiss
                        )
                    }

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                    ) {
                        // Featured full-width All Memories banner with 2×2 mini-collage
                        item(span = { GridItemSpan(2) }) {
                            ClayCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 20.dp,
                                containerColor = colors.surfaceAlt,
                                borderColor = colors.border,
                                showLip = true,
                                onClick = { activeCollection = AlbumFilter.ALL }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CollageThumbnailBox(
                                        items = allItems.take(4),
                                        emptyEmoji = AlbumFilter.ALL.emptyEmoji,
                                        modifier = Modifier.size(64.dp),
                                        cornerRadius = 14.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = AlbumFilter.ALL.label,
                                            color = colors.text,
                                            style = CloseByType.bodyBold
                                        )
                                        Text(
                                            text = "${allItems.size} ${if (allItems.size == 1) "item" else "items"} across your room",
                                            color = colors.subtext,
                                            style = CloseByType.caption
                                        )
                                    }
                                    Text(
                                        text = "→",
                                        color = colors.coral,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(end = 6.dp)
                                    )
                                }
                            }
                        }

                        items(categoryFolders, key = { it.name }) { folder ->
                            val folderItems = groupedByFilter[folder].orEmpty()
                            AlbumCollectionCard(
                                folder = folder,
                                count = folderItems.size,
                                previewItems = folderItems.take(4),
                                onClick = { activeCollection = folder }
                            )
                        }
                    }
                } else {
                    // LEVEL 2: Opened album detail 3-column grid
                    val folderItems = remember(allItems, currentFolder) {
                        if (currentFolder == AlbumFilter.ALL) allItems
                        else allItems.filter { it.filter == currentFolder }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ClayIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to Collections",
                            onClick = { activeCollection = null }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentFolder.label,
                                color = colors.text,
                                style = CloseByType.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${folderItems.size} ${if (folderItems.size == 1) "item" else "items"}",
                                color = colors.subtext,
                                style = CloseByType.caption
                            )
                        }
                        ClayIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Close Collections",
                            onClick = onDismiss
                        )
                    }

                    if (folderItems.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(RoundedCornerShape(20.dp))
                                .background(colors.surfaceAlt)
                                .border(BorderStroke(1.5.dp, colors.border), RoundedCornerShape(20.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Text(currentFolder.emptyEmoji, fontSize = 36.sp)
                                val emptyTitle = when (currentFolder) {
                                    AlbumFilter.ALL -> "No memories yet"
                                    AlbumFilter.PIC_DROP -> "No photos or sketches in Pic Drop"
                                    else -> "No items in ${currentFolder.label}"
                                }
                                Text(
                                    text = emptyTitle,
                                    color = colors.text,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Photos and sketches you share will appear in this collection.",
                                    color = colors.subtext,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                                if (!state.isDemoMode && hasMoreOlderMoods &&
                                    (currentFolder == AlbumFilter.ALL || currentFolder == AlbumFilter.MOODS)
                                ) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    ClayPrimaryButton(
                                        text = if (isLoadingOlderMoods) "Loading..." else "Load older moods",
                                        enabled = !isLoadingOlderMoods,
                                        onClick = onLoadOlderMoods,
                                        containerColor = colors.surface,
                                        borderColor = colors.border,
                                        contentColor = colors.text
                                    )
                                }
                            }
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 8.dp)
                        ) {
                            items(folderItems, key = { it.id }) { item ->
                                AlbumGridTile(
                                    item = item,
                                    showAreaBadge = currentFolder == AlbumFilter.ALL,
                                    onClick = { selectedItem = item }
                                )
                            }

                            if (!state.isDemoMode && hasMoreOlderMoods &&
                                (currentFolder == AlbumFilter.ALL || currentFolder == AlbumFilter.MOODS)
                            ) {
                                item(span = { GridItemSpan(3) }) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        ClayPrimaryButton(
                                            text = if (isLoadingOlderMoods) "Loading..." else "Load older moods",
                                            enabled = !isLoadingOlderMoods,
                                            onClick = onLoadOlderMoods,
                                            containerColor = colors.surfaceAlt,
                                            borderColor = colors.border,
                                            contentColor = colors.text
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val activeItem = selectedItem
    if (activeItem != null) {
        AlbumLightboxDialog(
            item = activeItem,
            onDismiss = { selectedItem = null },
            onConfirmDelete = {
                when (val action = activeItem.deleteAction) {
                    is AlbumDeleteAction.ClearRoomPhoto -> onClearRoomPhoto(action.slot)
                    is AlbumDeleteAction.ClearLatteArt -> onClearLatteArt()
                    is AlbumDeleteAction.RemoveMoodPhoto -> onRemoveMoodPhoto(action.entry, action.imageIndex)
                    is AlbumDeleteAction.DeletePicDrop -> onDeletePicDrop(action.dropId)
                }
                selectedItem = null
            }
        )
    }
}

@Composable
private fun CollageThumbnailBox(
    items: List<AlbumItem>,
    emptyEmoji: String,
    modifier: Modifier = Modifier,
    cornerRadius: androidx.compose.ui.unit.Dp = 14.dp
) {
    val colors = CloseByTheme.colors
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (items.size == 1 && items.first().isSketch) Color(0xFFFFFBF5) else colors.surface)
            .border(BorderStroke(1.dp, colors.border), shape),
        contentAlignment = Alignment.Center
    ) {
        when {
            items.isEmpty() -> Text(text = emptyEmoji, fontSize = 30.sp)
            items.size == 1 -> {
                val item = items.first()
                val bmp = rememberDecodedBase64Bitmap(item.imageBase64, targetSizePx = 280)
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = item.areaLabel,
                        contentScale = if (item.isSketch) ContentScale.Fit else ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            else -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        CollageCell(items.getOrNull(0), Modifier.weight(1f).fillMaxHeight())
                        CollageCell(items.getOrNull(1), Modifier.weight(1f).fillMaxHeight())
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        CollageCell(items.getOrNull(2), Modifier.weight(1f).fillMaxHeight())
                        CollageCell(items.getOrNull(3), Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }
    }
}

@Composable
private fun CollageCell(item: AlbumItem?, modifier: Modifier = Modifier) {
    val colors = CloseByTheme.colors
    Box(
        modifier = modifier.background(
            when {
                item == null -> colors.surfaceAlt
                item.isSketch -> Color(0xFFFFFBF5)
                else -> colors.surface
            }
        ),
        contentAlignment = Alignment.Center
    ) {
        if (item != null) {
            val bmp = rememberDecodedBase64Bitmap(item.imageBase64, targetSizePx = 140)
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = item.areaLabel,
                    contentScale = if (item.isSketch) ContentScale.Fit else ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun AlbumCollectionCard(
    folder: AlbumFilter,
    count: Int,
    previewItems: List<AlbumItem>,
    onClick: () -> Unit
) {
    val colors = CloseByTheme.colors

    ClayCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        containerColor = colors.surfaceAlt,
        borderColor = colors.border,
        showLip = true,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CollageThumbnailBox(
                items = previewItems,
                emptyEmoji = folder.emptyEmoji,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                cornerRadius = 14.dp
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp),
                modifier = Modifier.padding(bottom = 2.dp)
            ) {
                Text(
                    text = folder.label,
                    color = colors.text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$count ${if (count == 1) "item" else "items"}",
                    color = colors.subtext,
                    style = CloseByType.caption,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun AlbumGridTile(
    item: AlbumItem,
    showAreaBadge: Boolean,
    onClick: () -> Unit
) {
    val colors = CloseByTheme.colors
    val bmp = rememberDecodedBase64Bitmap(item.imageBase64, targetSizePx = 220)
    val shape = RoundedCornerShape(14.dp)

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(if (item.isSketch) Color(0xFFFFFBF5) else colors.surfaceAlt)
            .border(BorderStroke(1.5.dp, colors.border), shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = item.areaLabel,
                contentScale = if (item.isSketch) ContentScale.Fit else ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (showAreaBadge) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color(0xB82B221C),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(4.dp)
            ) {
                Text(
                    text = item.areaLabel,
                    color = Color(0xFFFFFBF5),
                    fontSize = 9.sp,
                    lineHeight = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun AlbumLightboxDialog(
    item: AlbumItem,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    val colors = CloseByTheme.colors
    val bmp = rememberDecodedBase64Bitmap(item.imageBase64, targetSizePx = 800)
    var confirmDelete by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ClayCard(
            stitched = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header: author + area + close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        ClayAvatarBadge(role = item.authorRole, size = 34.dp)
                        Column {
                            Text(
                                text = "${item.authorName} • ${item.areaLabel}",
                                color = colors.text,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.dateLabel,
                                color = colors.subtext,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    ClayIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close",
                        onClick = onDismiss
                    )
                }

                // Image canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (item.isSketch) Color(0xFFFFFBF5) else colors.surfaceAlt)
                        .border(BorderStroke(1.5.dp, colors.border), RoundedCornerShape(20.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = item.areaLabel,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = "Loading...",
                            color = colors.subtext,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (item.caption.isNotBlank()) {
                    Text(
                        text = item.caption,
                        color = colors.text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (item.canDelete) {
                    val actionWord = if (item.isSharedClear) "Clear" else "Delete"
                    if (confirmDelete) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (item.isSharedClear) {
                                Text(
                                    text = "Removes this photo from your shared ${item.areaLabel}.",
                                    color = colors.subtext,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ClayPrimaryButton(
                                    text = "Cancel",
                                    onClick = { confirmDelete = false },
                                    containerColor = colors.surfaceAlt,
                                    borderColor = colors.border,
                                    contentColor = colors.text,
                                    modifier = Modifier.weight(1f)
                                )
                                ClayPrimaryButton(
                                    text = if (item.isSharedClear) "Clear photo" else "Yes, delete",
                                    onClick = onConfirmDelete,
                                    containerColor = colors.coralDeep,
                                    borderColor = colors.coralDeep,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Surface(
                                onClick = { confirmDelete = true },
                                shape = RoundedCornerShape(14.dp),
                                color = colors.surfaceAlt,
                                border = BorderStroke(1.5.dp, colors.coralDeep),
                                modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = actionWord,
                                        tint = colors.coralDeep,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (item.isSharedClear) "Clear photo" else "Delete",
                                        color = colors.coralDeep,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatAlbumTime(millis: Long): String {
    return if (millis > 10L) DateUtils.formatRelativeTime(millis) else "Sample"
}
