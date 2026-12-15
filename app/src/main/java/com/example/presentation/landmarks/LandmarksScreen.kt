package com.example.presentation.landmarks

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.BuildConfig
import com.example.R
import com.example.domain.model.CitySummary
import com.example.domain.model.Landmark
import com.example.domain.model.LandmarkCategory
import com.example.domain.model.NearbyPlace
import com.example.domain.model.NearbyPlaceType
import com.example.domain.model.RoutePreview
import com.example.domain.model.UiResource
import com.example.presentation.components.EmptyAtlasCard
import com.example.presentation.components.ErrorStateCard
import com.example.presentation.components.ShimmerBox
import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.tan

/**
 * Landmark Explorer & Interactive TomTom/OSM Map Screen.
 */
@Composable
fun LandmarksScreen(
    uiState: LandmarksUiState,
    onSelectCategory: (LandmarkCategory) -> Unit,
    onDisplayModeChange: (LandmarksDisplayMode) -> Unit,
    onSelectLandmark: (Landmark?) -> Unit,
    onToggleSaveLandmark: (Landmark) -> Unit,
    onSelectNearbyType: (NearbyPlaceType) -> Unit,
    onCalculateRoute: (Landmark) -> Unit,
    onRefreshLandmarks: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    if (uiState.activeCity == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp)
                .testTag("landmarks_screen_root")
        ) {
            EmptyAtlasCard(
                title = "Landmarks & Navigation",
                subtitle = stringResource(R.string.empty_state_hint)
            )
        }
        return
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("landmarks_screen_root")
    ) {
        val isWide = maxWidth >= 780.dp

        Column(modifier = Modifier.fillMaxSize()) {
            // Top controls: Category filter chips + List/Map switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Landmarks & Map",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.weight(1f)
                )
                if (!isWide) {
                    SingleChoiceSegmentedButtonRow {
                        SegmentedButton(
                            selected = uiState.displayMode == LandmarksDisplayMode.LIST,
                            onClick = { onDisplayModeChange(LandmarksDisplayMode.LIST) },
                            shape = SegmentedButtonDefaults.itemShape(0, 2),
                            icon = {
                                Icon(
                                    Icons.AutoMirrored.Filled.FormatListBulleted,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.testTag("landmarks_list_toggle")
                        ) {
                            Text(
                                text = stringResource(R.string.landmarks_view_list),
                                maxLines = 1
                            )
                        }
                        SegmentedButton(
                            selected = uiState.displayMode == LandmarksDisplayMode.MAP,
                            onClick = { onDisplayModeChange(LandmarksDisplayMode.MAP) },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                            icon = {
                                Icon(
                                    Icons.Filled.Map,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.testTag("landmarks_map_toggle")
                        ) {
                            Text(
                                text = stringResource(R.string.landmarks_view_map),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.testTag("landmark_category_chips")
            ) {
                items(LandmarkCategory.entries) { category ->
                    FilterChip(
                        selected = uiState.selectedCategory == category,
                        onClick = { onSelectCategory(category) },
                        label = { Text(category.displayName) },
                        modifier = Modifier.testTag("category_chip_${category.name.lowercase()}")
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (isWide) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            LandmarkListPane(
                                uiState = uiState,
                                onSelectLandmark = onSelectLandmark,
                                onToggleSave = onToggleSaveLandmark,
                                onNavigate = onCalculateRoute,
                                onRefresh = onRefreshLandmarks
                            )
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            InteractiveCityMapPane(
                                city = uiState.activeCity,
                                landmarks = uiState.filteredLandmarks,
                                nearbyPlaces = uiState.nearbyPlaces,
                                selectedNearbyType = uiState.selectedNearbyType,
                                isLoadingNearby = uiState.isLoadingNearby,
                                routePreview = uiState.routePreview,
                                onSelectNearbyType = onSelectNearbyType,
                                onLandmarkPinClick = onSelectLandmark
                            )
                        }
                    }
                } else {
                    if (uiState.displayMode == LandmarksDisplayMode.LIST) {
                        LandmarkListPane(
                            uiState = uiState,
                            onSelectLandmark = onSelectLandmark,
                            onToggleSave = onToggleSaveLandmark,
                            onNavigate = onCalculateRoute,
                            onRefresh = onRefreshLandmarks
                        )
                    } else {
                        InteractiveCityMapPane(
                            city = uiState.activeCity,
                            landmarks = uiState.filteredLandmarks,
                            nearbyPlaces = uiState.nearbyPlaces,
                            selectedNearbyType = uiState.selectedNearbyType,
                            isLoadingNearby = uiState.isLoadingNearby,
                            routePreview = uiState.routePreview,
                            onSelectNearbyType = onSelectNearbyType,
                            onLandmarkPinClick = onSelectLandmark
                        )
                    }
                }
            }
        }
    }

    val selected = uiState.selectedLandmark
    if (selected != null) {
        LandmarkDetailBottomSheet(
            landmark = selected,
            routePreview = uiState.routePreview,
            isCalculatingRoute = uiState.isCalculatingRoute,
            routeError = uiState.routeError,
            onToggleSave = { onToggleSaveLandmark(selected) },
            onCalculateRoute = { onCalculateRoute(selected) },
            onLaunchTurnByTurn = {
                launchExternalMapsNavigation(context, selected.latitude, selected.longitude, selected.name)
            },
            onDismiss = { onSelectLandmark(null) }
        )
    }
}

@Composable
private fun LandmarkListPane(
    uiState: LandmarksUiState,
    onSelectLandmark: (Landmark) -> Unit,
    onToggleSave: (Landmark) -> Unit,
    onNavigate: (Landmark) -> Unit,
    onRefresh: () -> Unit
) {
    when (val res = uiState.landmarksResource) {
        is UiResource.Idle, is UiResource.Loading, is UiResource.Streaming -> {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                repeat(3) {
                    ShimmerBox(modifier = Modifier.fillMaxWidth().height(150.dp))
                }
            }
        }
        is UiResource.Error -> {
            Box(modifier = Modifier.padding(16.dp)) {
                ErrorStateCard(message = res.message, onRetry = onRefresh)
            }
        }
        is UiResource.Success -> {
            val items = uiState.filteredLandmarks
            if (items.isEmpty()) {
                Box(modifier = Modifier.padding(16.dp)) {
                    EmptyAtlasCard(
                        title = "No landmarks in this category",
                        subtitle = "Select another category chip above to explore more sites."
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(items, key = { it.id }) { landmark ->
                        LandmarkCard(
                            landmark = landmark,
                            onClick = { onSelectLandmark(landmark) },
                            onToggleSave = { onToggleSave(landmark) },
                            onNavigateClick = {
                                onSelectLandmark(landmark)
                                onNavigate(landmark)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LandmarkCard(
    landmark: Landmark,
    onClick: () -> Unit,
    onToggleSave: () -> Unit,
    onNavigateClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("landmark_card_${landmark.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.large
    ) {
        Column {
            if (landmark.photoUrl.isNotBlank()) {
                AsyncImage(
                    model = landmark.photoUrl,
                    contentDescription = landmark.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                )
            }
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = landmark.category.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    IconButton(onClick = onToggleSave) {
                        Icon(
                            imageVector = if (landmark.isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            contentDescription = if (landmark.isSaved) stringResource(R.string.landmarks_saved) else stringResource(R.string.landmarks_save),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Text(
                    text = landmark.name,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = landmark.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = landmark.estimatedVisitDuration,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = onNavigateClick,
                        modifier = Modifier.testTag("landmark_navigate_btn_${landmark.id}")
                    ) {
                        Icon(Icons.Filled.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.landmarks_navigate))
                    }
                }
            }
        }
    }
}

@Composable
private fun InteractiveCityMapPane(
    city: CitySummary,
    landmarks: List<Landmark>,
    nearbyPlaces: List<NearbyPlace>,
    selectedNearbyType: NearbyPlaceType,
    isLoadingNearby: Boolean,
    routePreview: RoutePreview?,
    onSelectNearbyType: (NearbyPlaceType) -> Unit,
    onLandmarkPinClick: (Landmark) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(NearbyPlaceType.entries) { type ->
                FilterChip(
                    selected = selectedNearbyType == type,
                    onClick = { onSelectNearbyType(type) },
                    label = { Text(type.displayLabel) }
                )
            }
        }

        if (isLoadingNearby) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        var zoomLevel by remember(city.id) { mutableIntStateOf(13) }
        var panX by remember(city.id) { mutableFloatStateOf(0f) }
        var panY by remember(city.id) { mutableFloatStateOf(0f) }
        var tomTomTilesFailed by remember(city.id) { mutableStateOf(false) }
        var osmTilesFailed by remember(city.id) { mutableStateOf(false) }
        val measuredSize = remember { mutableStateOf(IntSize.Zero) }
        val context = LocalContext.current

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .onSizeChanged {
                    measuredSize.value = it
                }
                .pointerInput(city.id) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        panX = (panX + pan.x).coerceIn(-1800f, 1800f)
                        panY = (panY + pan.y).coerceIn(-1800f, 1800f)
                        if (zoom > 1.15f && zoomLevel < 17) zoomLevel += 1
                        if (zoom < 0.85f && zoomLevel > 10) zoomLevel -= 1
                    }
                }
                .testTag("interactive_city_map")
        ) {
            val gridLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val step = 48.dp.toPx()
                var x = (panX % step + step) % step
                while (x < size.width) {
                    drawLine(gridLineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.5f)
                    x += step
                }
                var y = (panY % step + step) % step
                while (y < size.height) {
                    drawLine(gridLineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5f)
                    y += step
                }
            }

            val tileDp = 256.dp
            val density = LocalDensity.current
            val tileSizePx = with(density) { tileDp.roundToPx() }.coerceAtLeast(256)
            val tomTomKey = BuildConfig.TOMTOM_API_KEY.trim()
            val hasValidTomTomKey = tomTomKey.isNotBlank() &&
                !tomTomKey.startsWith("YOUR_") &&
                !tomTomKey.startsWith("MY_")
            val useTomTom = hasValidTomTomKey && !tomTomTilesFailed
            val useOsm = !useTomTom && !osmTilesFailed

            if (measuredSize.value.width > 0 && measuredSize.value.height > 0) {
                val mapWidth = measuredSize.value.width.toFloat()
                val mapHeight = measuredSize.value.height.toFloat()
                val centerX = mapWidth / 2f + panX
                val centerY = mapHeight / 2f + panY
                val worldScale = 1 shl zoomLevel
                val centerWorldX = lonToWorldX(city.longitude, zoomLevel, tileSizePx)
                val centerWorldY = latToWorldY(city.latitude, zoomLevel, tileSizePx)

                val minTx = floor((centerWorldX - centerX) / tileSizePx).toInt()
                val maxTx = floor((centerWorldX + (mapWidth - centerX)) / tileSizePx).toInt()
                val minTy = floor((centerWorldY - centerY) / tileSizePx).toInt().coerceIn(0, worldScale - 1)
                val maxTy = floor((centerWorldY + (mapHeight - centerY)) / tileSizePx).toInt().coerceIn(0, worldScale - 1)

                for (tx in minTx..maxTx) {
                    val wrappedTx = Math.floorMod(tx, worldScale)
                    for (ty in minTy..maxTy) {
                        val tileOriginX = (tx * tileSizePx.toDouble() - centerWorldX + centerX).roundToInt()
                        val tileOriginY = (ty * tileSizePx.toDouble() - centerWorldY + centerY).roundToInt()
                        val tileUrl = when {
                            useTomTom ->
                                "https://api.tomtom.com/map/1/tile/basic/main/$zoomLevel/$wrappedTx/$ty.png?key=$tomTomKey"
                            useOsm ->
                                "https://tile.openstreetmap.org/$zoomLevel/$wrappedTx/$ty.png"
                            else ->
                                "https://a.basemaps.cartocdn.com/rastertiles/voyager/$zoomLevel/$wrappedTx/$ty.png"
                        }
                        key(zoomLevel, wrappedTx, ty, useTomTom, useOsm) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(tileUrl)
                                    .crossfade(false)
                                    .build(),
                                contentDescription = null,
                                contentScale = ContentScale.FillBounds,
                                onError = {
                                    if (useTomTom) {
                                        tomTomTilesFailed = true
                                    } else if (useOsm) {
                                        osmTilesFailed = true
                                    }
                                },
                                modifier = Modifier
                                    .offset { IntOffset(tileOriginX, tileOriginY) }
                                    .size(tileDp)
                            )
                        }
                    }
                }

                // Route polyline overlay if active
                if (routePreview != null && routePreview.polylinePoints.size >= 2) {
                    val routeColor = MaterialTheme.colorScheme.primary
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val path = Path()
                        routePreview.polylinePoints.forEachIndexed { idx, pt ->
                            val x = (lonToWorldX(pt.longitude, zoomLevel, tileSizePx) - centerWorldX + centerX).toFloat()
                            val y = (latToWorldY(pt.latitude, zoomLevel, tileSizePx) - centerWorldY + centerY).toFloat()
                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(
                            path = path,
                            color = routeColor,
                            style = Stroke(width = 10f, cap = StrokeCap.Round)
                        )
                    }
                }

                // Active city center anchor marker
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.tertiary,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .offset { IntOffset(centerX.roundToInt() - 14, centerY.roundToInt() - 14) }
                        .size(16.dp)
                ) {}

                // Nearby POI pins
                nearbyPlaces.forEach { place ->
                    val px = (lonToWorldX(place.longitude, zoomLevel, tileSizePx) - centerWorldX + centerX).roundToInt()
                    val py = (latToWorldY(place.latitude, zoomLevel, tileSizePx) - centerWorldY + centerY).roundToInt()
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(px - 10, py - 10) }
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondary)
                    )
                }

                // Landmark interactive pins
                landmarks.forEach { landmark ->
                    val px = (lonToWorldX(landmark.longitude, zoomLevel, tileSizePx) - centerWorldX + centerX).roundToInt()
                    val py = (latToWorldY(landmark.latitude, zoomLevel, tileSizePx) - centerWorldY + centerY).roundToInt()
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primary,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .offset { IntOffset(px - 22, py - 36) }
                            .clickable { onLandmarkPinClick(landmark) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.Place,
                                contentDescription = landmark.name,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = landmark.name.take(12),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Zoom & recenter controls + Provider badge
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
                    IconButton(onClick = { if (zoomLevel < 17) zoomLevel++ }) {
                        Text("+", style = MaterialTheme.typography.titleLarge)
                    }
                }
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
                    IconButton(onClick = { if (zoomLevel > 10) zoomLevel-- }) {
                        Text("−", style = MaterialTheme.typography.titleLarge)
                    }
                }
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
                    IconButton(
                        onClick = {
                            panX = 0f
                            panY = 0f
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MyLocation,
                            contentDescription = "Recenter map on ${city.name}"
                        )
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
            ) {
                val mapSource = when {
                    useTomTom -> "TomTom Maps"
                    useOsm -> "OpenStreetMap"
                    else -> "Carto Maps"
                }
                Text(
                    text = "$mapSource • ${city.name} • ${nearbyPlaces.size} ${selectedNearbyType.displayLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        // Nearby places strip below map
        if (nearbyPlaces.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(nearbyPlaces, key = { it.id }) { poi ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.width(210.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = poi.name,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = poi.address.ifBlank { poi.type.displayLabel },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            poi.distanceMeters?.let { d ->
                                Text(
                                    text = "${"%.1f".format(d / 1000.0)} km away",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LandmarkDetailBottomSheet(
    landmark: Landmark,
    routePreview: RoutePreview?,
    isCalculatingRoute: Boolean,
    routeError: String?,
    onToggleSave: () -> Unit,
    onCalculateRoute: () -> Unit,
    onLaunchTurnByTurn: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (landmark.photoUrl.isNotBlank()) {
                AsyncImage(
                    model = landmark.photoUrl,
                    contentDescription = landmark.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(16.dp))
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = landmark.category.displayName.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = landmark.name,
                        style = MaterialTheme.typography.headlineMedium
                    )
                }
                IconButton(onClick = onToggleSave) {
                    Icon(
                        imageVector = if (landmark.isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                        contentDescription = stringResource(R.string.landmarks_save),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${landmark.address} (${"%.4f".format(landmark.latitude)}, ${"%.4f".format(landmark.longitude)})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(landmark.description, style = MaterialTheme.typography.bodyLarge)

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.landmarks_significance), style = MaterialTheme.typography.titleSmall)
                    Text(landmark.historicalSignificance, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.landmarks_visiting_tips), style = MaterialTheme.typography.titleSmall)
                    Text("${landmark.visitingTips} • Est. ${landmark.estimatedVisitDuration}", style = MaterialTheme.typography.bodySmall)
                }
            }

            if (isCalculatingRoute) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (routeError != null) {
                Text(
                    text = routeError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (routePreview != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.testTag("route_preview_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${stringResource(R.string.landmarks_route_preview)} • ${routePreview.providerName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        val km = routePreview.distanceMeters / 1000.0
                        val mins = (routePreview.travelTimeSeconds / 60).coerceAtLeast(1)
                        Text(
                            text = "${"%.1f".format(km)} km • ~$mins min travel",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onCalculateRoute,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("detail_calculate_route_button")
                ) {
                    Icon(Icons.Filled.Directions, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.landmarks_route_preview))
                }
                Button(
                    onClick = onLaunchTurnByTurn,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("detail_launch_navigation_button")
                ) {
                    Icon(Icons.Filled.Navigation, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.landmarks_open_external_maps))
                }
            }
        }
    }
}

private fun launchExternalMapsNavigation(
    context: Context,
    latitude: Double,
    longitude: Double,
    label: String
) {
    val navUri = Uri.parse("google.navigation:q=$latitude,$longitude")
    val navIntent = Intent(Intent.ACTION_VIEW, navUri)
    if (navIntent.resolveActivity(context.packageManager) != null) {
        context.startActivity(navIntent)
        return
    }
    val geoUri = Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude(${Uri.encode(label)})")
    val geoIntent = Intent(Intent.ACTION_VIEW, geoUri)
    if (geoIntent.resolveActivity(context.packageManager) != null) {
        context.startActivity(geoIntent)
        return
    }
    val webUri = Uri.parse("https://www.openstreetmap.org/?mlat=$latitude&mlon=$longitude#map=16/$latitude/$longitude")
    context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
}

private fun lonToWorldX(lon: Double, zoom: Int, tileSize: Int): Double =
    (lon + 180.0) / 360.0 * (1 shl zoom) * tileSize

private fun latToWorldY(lat: Double, zoom: Int, tileSize: Int): Double {
    val clampedLat = lat.coerceIn(-85.0511, 85.0511)
    val rad = Math.toRadians(clampedLat)
    val mercN = asinh(tan(rad))
    return (1.0 - mercN / PI) / 2.0 * (1 shl zoom) * tileSize
}
