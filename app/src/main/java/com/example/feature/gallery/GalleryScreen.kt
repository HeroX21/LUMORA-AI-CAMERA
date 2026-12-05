package com.example.feature.gallery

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.PhotoEntity
import com.example.ui.theme.LumoraBackground
import com.example.ui.theme.LumoraElevatedBorder
import com.example.ui.theme.LumoraError
import com.example.ui.theme.LumoraPrimaryAccent
import com.example.ui.theme.LumoraPrimaryText
import com.example.ui.theme.LumoraSecondaryAccent
import com.example.ui.theme.LumoraSecondarySurface
import com.example.ui.theme.LumoraSecondaryText
import com.example.ui.theme.LumoraSurface
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LumoraGalleryScreen(
    photos: List<PhotoEntity>,
    onSelectPhotoForEditor: (Long) -> Unit,
    onToggleFavourite: (PhotoEntity) -> Unit,
    onDeletePhoto: (Long) -> Unit,
    onNavigateToCamera: () -> Unit
) {
    var showOnlyFavourites by remember { mutableStateOf(false) }
    var inspectedPhoto by remember { mutableStateOf<PhotoEntity?>(null) }
    var photoPendingDeletion by remember { mutableStateOf<PhotoEntity?>(null) }
    var viewingOriginalInInspector by remember { mutableStateOf(false) }

    val displayedPhotos = remember(photos, showOnlyFavourites) {
        if (showOnlyFavourites) photos.filter { it.isFavourite } else photos
    }

    val groupedByDate = remember(displayedPhotos) {
        val fmt = SimpleDateFormat("EEEE, MMM d, yyyy", Locale.US)
        displayedPhotos.groupBy { fmt.format(Date(it.createdAt)) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LumoraBackground)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("gallery_screen")
    ) {
        // Header & Filter Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Lumora Pro Gallery",
                    style = MaterialTheme.typography.headlineMedium,
                    color = LumoraPrimaryText
                )
                Text(
                    text = "${photos.size} Dual-File Photographs (Original + Natural Pro)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LumoraSecondaryText
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !showOnlyFavourites,
                    onClick = { showOnlyFavourites = false },
                    label = { Text("All (${photos.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = LumoraPrimaryAccent,
                        selectedLabelColor = LumoraBackground
                    ),
                    modifier = Modifier.testTag("gallery_filter_all")
                )
                FilterChip(
                    selected = showOnlyFavourites,
                    onClick = { showOnlyFavourites = true },
                    label = { Text("Favourites") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = LumoraPrimaryAccent,
                        selectedLabelColor = LumoraBackground
                    ),
                    modifier = Modifier.testTag("gallery_filter_favourites")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (displayedPhotos.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = null,
                        tint = LumoraSecondaryText,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (showOnlyFavourites) "No Favourite Photographs Yet" else "Gallery is Empty",
                        style = MaterialTheme.typography.titleLarge,
                        color = LumoraPrimaryText
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Capture a photograph to automatically run the 17-stage Natural Pro pipeline.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LumoraSecondaryText
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onNavigateToCamera,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LumoraPrimaryAccent,
                            contentColor = LumoraBackground
                        )
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open Pro Viewfinder", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 160.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("gallery_grid")
            ) {
                groupedByDate.forEach { (dateHeader, datePhotos) ->
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            text = dateHeader.uppercase(Locale.US),
                            style = MaterialTheme.typography.labelMedium,
                            color = LumoraSecondaryAccent,
                            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                        )
                    }

                    items(datePhotos, key = { it.id }) { photo ->
                        GalleryPhotoCard(
                            photo = photo,
                            onTapCard = {
                                viewingOriginalInInspector = false
                                inspectedPhoto = photo
                            },
                            onOpenInEditor = { onSelectPhotoForEditor(photo.id) },
                            onToggleFavourite = { onToggleFavourite(photo) },
                            onRequestDelete = { photoPendingDeletion = photo }
                        )
                    }
                }
            }
        }
    }

    // Full-Screen Inspector Modal with Original vs Enhanced Toggle
    inspectedPhoto?.let { photo ->
        AlertDialog(
            onDismissRequest = { inspectedPhoto = null },
            containerColor = LumoraSurface,
            title = {
                Column {
                    Text(
                        text = photo.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = LumoraPrimaryText
                    )
                    Text(
                        text = "${photo.width}×${photo.height} • ${photo.isoInfo} • ${photo.shutterInfo} • ${photo.apertureInfo}",
                        style = MaterialTheme.typography.labelSmall,
                        color = LumoraSecondaryText
                    )
                }
            },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val activePath = if (viewingOriginalInInspector) photo.originalUri else photo.enhancedUri
                    val imgModel = if (activePath.startsWith("/")) File(activePath) else activePath
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(LumoraBackground)
                            .border(1.dp, LumoraElevatedBorder, RoundedCornerShape(14.dp))
                    ) {
                        AsyncImage(
                            model = imgModel,
                            contentDescription = photo.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )

                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                                .background(LumoraBackground.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (viewingOriginalInInspector) {
                                    "UNTOUCHED ORIGINAL FILE"
                                } else {
                                    "NATURAL PRO (${photo.appliedIntensity}%)"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (viewingOriginalInInspector) LumoraPrimaryText else LumoraSecondaryAccent
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Toggle between Original file and Enhanced file
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !viewingOriginalInInspector,
                            onClick = { viewingOriginalInInspector = false },
                            label = { Text("Natural Pro File") },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = viewingOriginalInInspector,
                            onClick = { viewingOriginalInInspector = true },
                            label = { Text("Original File") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val targetId = photo.id
                        inspectedPhoto = null
                        onSelectPhotoForEditor(targetId)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LumoraPrimaryAccent,
                        contentColor = LumoraBackground
                    )
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Before/After Editor", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { inspectedPhoto = null }) {
                    Text("Close", color = LumoraSecondaryText)
                }
            }
        )
    }

    // Delete Confirmation Dialog
    photoPendingDeletion?.let { photo ->
        AlertDialog(
            onDismissRequest = { photoPendingDeletion = null },
            containerColor = LumoraSurface,
            title = {
                Text(
                    text = "Delete Photograph?",
                    style = MaterialTheme.typography.titleLarge,
                    color = LumoraPrimaryText
                )
            },
            text = {
                Text(
                    text = "This will permanently remove both the original capture and the Natural Pro enhanced file for \"${photo.title}\" from Lumora storage.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LumoraSecondaryText
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePhoto(photo.id)
                        photoPendingDeletion = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LumoraError,
                        contentColor = LumoraPrimaryText
                    ),
                    modifier = Modifier.testTag("confirm_delete_photo_button")
                ) {
                    Text("Delete Both Files", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { photoPendingDeletion = null }) {
                    Text("Cancel", color = LumoraSecondaryText)
                }
            }
        )
    }
}

@Composable
private fun GalleryPhotoCard(
    photo: PhotoEntity,
    onTapCard: () -> Unit,
    onOpenInEditor: () -> Unit,
    onToggleFavourite: () -> Unit,
    onRequestDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = LumoraSurface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, LumoraElevatedBorder, RoundedCornerShape(16.dp))
            .clickable { onTapCard() }
            .testTag("gallery_photo_card_${photo.id}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .background(LumoraSecondarySurface)
            ) {
                val imgModel = if (photo.thumbnailUri.startsWith("/")) {
                    File(photo.thumbnailUri)
                } else {
                    photo.thumbnailUri
                }
                AsyncImage(
                    model = imgModel,
                    contentDescription = photo.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Top-left Original + Enhanced dual badge
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .background(LumoraBackground.copy(alpha = 0.84f), RoundedCornerShape(6.dp))
                        .border(1.dp, LumoraSecondaryAccent.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (photo.appliedIntensity > 0) {
                            "ORIG + PRO ${photo.appliedIntensity}%"
                        } else {
                            "ORIGINAL ONLY"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = LumoraSecondaryAccent
                    )
                }

                // Top-right Favourite button
                IconButton(
                    onClick = onToggleFavourite,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(LumoraBackground.copy(alpha = 0.72f))
                        .testTag("favourite_button_${photo.id}")
                ) {
                    Icon(
                        imageVector = if (photo.isFavourite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Toggle Favourite",
                        tint = if (photo.isFavourite) LumoraError else LumoraPrimaryText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = photo.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = LumoraPrimaryText,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${photo.width}×${photo.height} • ${photo.isoInfo} • ${photo.shutterInfo}",
                    style = MaterialTheme.typography.labelSmall,
                    color = LumoraSecondaryText
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(LumoraSecondarySurface)
                            .clickable { onOpenInEditor() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("open_editor_button_${photo.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit in Natural Pro Editor",
                            tint = LumoraPrimaryAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Compare / Edit",
                            style = MaterialTheme.typography.labelMedium,
                            color = LumoraPrimaryAccent
                        )
                    }

                    IconButton(
                        onClick = onRequestDelete,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("delete_photo_button_${photo.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete Photo",
                            tint = LumoraSecondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
