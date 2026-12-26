package com.closeby.app.ui.us

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.closeby.app.data.model.AlbumReaction
import com.closeby.app.data.model.AlbumReactionType
import com.closeby.app.data.model.CoupleRoomState
import com.closeby.app.data.model.DrawGuessStatus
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
    PIC_DROP("Pic Drop", "📷"),
    DRAW_GUESS("Draw & Guess", "🎨")
}

private val COLLECTION_FOLDERS = listOf(
    AlbumFilter.ALL,
    AlbumFilter.POLAROIDS,
    AlbumFilter.SHELF_FRAME,
    AlbumFilter.LATTE_ART,
    AlbumFilter.MOODS,
    AlbumFilter.PIC_DROP,
    AlbumFilter.DRAW_GUESS
)

sealed interface AlbumDeleteAction {
    data class ClearRoomPhoto(val slot: PhotoSlot) : AlbumDeleteAction
    data object ClearLatteArt : AlbumDeleteAction
    data class RemoveMoodPhoto(val entry: MoodEntry, val imageIndex: Int) : AlbumDeleteAction
    data class DeletePicDrop(val dropId: String) : AlbumDeleteAction
    data class DeleteDrawGuess(val roundId: String) : AlbumDeleteAction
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

    // 5. Finished Draw & Guess drawings (active rounds stay hidden to avoid spoiling the answer)
    state.drawGuessRounds.forEach { round ->
        if (round.status != DrawGuessStatus.ACTIVE && round.imageBase64.isNotBlank()) {
            items += AlbumItem(
                id = "drawguess_${round.id}",
                filter = AlbumFilter.DRAW_GUESS,
                areaLabel = "Draw & Guess",
                imageBase64 = round.imageBase64,
                isSketch = true,
                caption = "Answer: ${round.answer}",
                authorName = round.drawerName.ifBlank { "Partner" },
                authorRole = round.drawerRole,
                timestampMillis = round.createdAtMillis,
                dateLabel = formatAlbumTime(round.createdAtMillis),
                canDelete = true,
                isSharedClear = false,
                deleteAction = AlbumDeleteAction.DeleteDrawGuess(round.id)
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
    onDeletePicDrop: (String) -> Unit,
    onDeleteDrawGuess: (String) -> Unit,
    onToggleReaction: (String, AlbumReactionType) -> Unit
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
        state.drawGuessRounds,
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
    val reactionsByItem = remember(state.albumReactions) {
        state.albumReactions.groupBy { it.itemId }
    }
    val myReactionUid = if (state.isDemoMode) "demo_${state.myRole.name}" else state.me.uid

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
                                    reactions = reactionsByItem[item.id].orEmpty(),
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
            reactions = reactionsByItem[activeItem.id].orEmpty(),
            myReactionUid = myReactionUid,
            onToggleReaction = { type -> onToggleReaction(activeItem.id, type) },
            onDismiss = { selectedItem = null },
            onConfirmDelete = {
                when (val action = activeItem.deleteAction) {
                    is AlbumDeleteAction.ClearRoomPhoto -> onClearRoomPhoto(action.slot)
                    is AlbumDeleteAction.ClearLatteArt -> onClearLatteArt()
                    is AlbumDeleteAction.RemoveMoodPhoto -> onRemoveMoodPhoto(action.entry, action.imageIndex)
                    is AlbumDeleteAction.DeletePicDrop -> onDeletePicDrop(action.dropId)
                    is AlbumDeleteAction.DeleteDrawGuess -> onDeleteDrawGuess(action.roundId)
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
    reactions: List<AlbumReaction>,
    showAreaBadge: Boolean,
    onClick: () -> Unit
) {
    val colors = CloseByTheme.colors
    val bmp = rememberDecodedBase64Bitmap(item.imageBase64, targetSizePx = 220)
    val shape = RoundedCornerShape(14.dp)
    val heartCount = reactions.count { it.heart }
    val laughCount = reactions.count { it.laugh }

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
        if (heartCount > 0 || laughCount > 0) {
            val badgeText = buildString {
                if (heartCount > 0) append("❤️")
                if (laughCount > 0) append("😂")
                val total = heartCount + laughCount
                if (total > 1) append(" $total")
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = colors.chrome,
                border = BorderStroke(1.dp, colors.chromeBorder),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
            ) {
                Text(
                    text = badgeText,
                    color = colors.text,
                    style = CloseByType.captionBold,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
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
    reactions: List<AlbumReaction>,
    myReactionUid: String,
    onToggleReaction: (AlbumReactionType) -> Unit,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    val colors = CloseByTheme.colors
    val bmp = rememberDecodedBase64Bitmap(item.imageBase64, targetSizePx = 800)
    var confirmDelete by remember { mutableStateOf(false) }
    val myReaction = reactions.firstOrNull { it.uid == myReactionUid }
    val partnerReactions = reactions.filter { it.uid != myReactionUid && (it.heart || it.laugh) }
    val heartCount = reactions.count { it.heart }
    val laughCount = reactions.count { it.laugh }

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
                                style = CloseByType.caption
                            )
                        }
                    }
                    ClayIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close",
                        onClick = onDismiss
                    )
                }

                val myHeart = myReaction?.heart == true
                val myLaugh = myReaction?.laugh == true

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

                    // Compact Slack-style reaction chips on bottom-right corner
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 8.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val heartDesc = if (myHeart) "Remove heart reaction" else "Add heart reaction"
                        val laughDesc = if (myLaugh) "Remove laugh reaction" else "Add laugh reaction"
                        CompactReactionChip(
                            emoji = "❤️",
                            count = heartCount,
                            isSelected = myHeart,
                            contentDesc = if (heartCount > 0) "$heartDesc, $heartCount" else heartDesc,
                            activeBg = if (colors.isNight) Color(0xFF5A3730) else Color(0xFFF9D8CE),
                            activeBorder = colors.coral,
                            activeLip = if (colors.isNight) Color(0xFF3E231D) else colors.coralDeep,
                            activeTextColor = colors.text,
                            onClick = { onToggleReaction(AlbumReactionType.HEART) }
                        )
                        CompactReactionChip(
                            emoji = "😂",
                            count = laughCount,
                            isSelected = myLaugh,
                            contentDesc = if (laughCount > 0) "$laughDesc, $laughCount" else laughDesc,
                            activeBg = colors.butter,
                            activeBorder = colors.butterDeep,
                            activeLip = colors.butterDeep,
                            activeTextColor = Color(0xFF4A3928),
                            onClick = { onToggleReaction(AlbumReactionType.LAUGH) }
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

                if (partnerReactions.isNotEmpty()) {
                    val summary = partnerReactions.joinToString(" • ") { r ->
                        val icons = buildString {
                            if (r.heart) append("❤️")
                            if (r.laugh) append("😂")
                        }
                        "${r.authorName.ifBlank { "Partner" }} reacted $icons"
                    }
                    Text(
                        text = summary,
                        color = colors.subtext,
                        style = CloseByType.caption,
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
                                    style = CloseByType.caption,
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
                                    text = if (item.isSharedClear) "Clear photo" else "Delete",
                                    onClick = onConfirmDelete,
                                    containerColor = Color(0xFFA44B37),
                                    borderColor = Color(0xFF7D3424),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    } else {
                        val deleteInk = if (colors.isNight) colors.coral else Color(0xFFA44B37)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Surface(
                                onClick = { confirmDelete = true },
                                shape = RoundedCornerShape(14.dp),
                                color = colors.surface,
                                border = BorderStroke(1.5.dp, deleteInk),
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
                                        tint = deleteInk,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (item.isSharedClear) "Clear photo" else "Delete",
                                        color = deleteInk,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Posted by ${item.authorName} — only they can delete",
                        color = colors.subtext,
                        style = CloseByType.caption,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactReactionChip(
    emoji: String,
    count: Int,
    isSelected: Boolean,
    contentDesc: String,
    activeBg: Color,
    activeBorder: Color,
    activeLip: Color,
    activeTextColor: Color,
    onClick: () -> Unit
) {
    val colors = CloseByTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "reactionChipScale"
    )
    val lipHeight by animateDpAsState(
        targetValue = if (isPressed) 1.dp else 2.dp,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "reactionChipLip"
    )
    val pillShape = RoundedCornerShape(999.dp)

    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
            .semantics {
                selected = isSelected
                contentDescription = contentDesc
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .shadow(
                    elevation = if (isPressed) 1.dp else 3.dp,
                    shape = pillShape,
                    ambientColor = Color(0x283A291D),
                    spotColor = Color(0x283A291D)
                )
                .clip(pillShape)
                .background(if (isSelected) activeLip else colors.lip)
                .padding(bottom = lipHeight)
        ) {
            Box(
                modifier = Modifier
                    .clip(pillShape)
                    .background(if (isSelected) activeBg else colors.chrome)
                    .border(
                        BorderStroke(1.2.dp, if (isSelected) activeBorder else colors.chromeBorder),
                        pillShape
                    )
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (count > 0) "$emoji $count" else emoji,
                    color = if (isSelected) activeTextColor else colors.text,
                    style = CloseByType.captionBold.copy(fontFeatureSettings = "tnum"),
                    maxLines = 1
                )
            }
        }
    }
}

private fun formatAlbumTime(millis: Long): String {
    return if (millis > 10L) DateUtils.formatRelativeTime(millis) else "Sample"
}
