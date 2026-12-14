package com.example.presentation.explore

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.HistoryEdu
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.CityGuide
import com.example.domain.model.CityPhoto
import com.example.domain.model.UiResource
import com.example.presentation.components.EditorialSectionHeader
import com.example.presentation.components.EmptyAtlasCard
import com.example.presentation.components.ErrorStateCard
import com.example.presentation.components.ShimmerBox

/**
 * AI City Explorer & Photo Atlas displaying city etymology, history,
 * cultural profile, practical travel insights, and multi-source gallery.
 */
@Composable
fun ExploreScreen(
    uiState: ExploreUiState,
    onRefreshGuide: () -> Unit,
    onGalleryModeChange: (GalleryViewMode) -> Unit,
    onOpenPhoto: (Int) -> Unit,
    onCloseFullScreenPhoto: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("explore_screen_root")
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("explore_lazy_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            if (uiState.activeCity == null) {
                item(key = "explore_empty") {
                    EmptyAtlasCard(
                        title = "Choose a Destination",
                        subtitle = stringResource(R.string.empty_state_hint)
                    )
                }
                return@LazyColumn
            }

            item(key = "gallery_section") {
                CityPhotoAtlasSection(
                    photos = uiState.photos,
                    isLoading = uiState.isLoadingPhotos,
                    mode = uiState.galleryViewMode,
                    onModeChange = onGalleryModeChange,
                    onPhotoClick = onOpenPhoto
                )
            }

            when (val guideRes = uiState.guideResource) {
                is UiResource.Idle, is UiResource.Loading -> {
                    item(key = "guide_skeleton") {
                        ExploreLoadingSkeleton(statusMessage = "Exploring ${uiState.activeCity.name} with Gemini…")
                    }
                }

                is UiResource.Streaming -> {
                    item(key = "guide_streaming") {
                        ExploreLoadingSkeleton(statusMessage = guideRes.partialText)
                    }
                }

                is UiResource.Error -> {
                    item(key = "guide_error") {
                        ErrorStateCard(
                            message = guideRes.message,
                            onRetry = onRefreshGuide
                        )
                    }
                }

                is UiResource.Success -> {
                    val guide = guideRes.data
                    item(key = "guide_overview") {
                        CityOverviewCard(guide = guide, onRefresh = onRefreshGuide)
                    }
                    item(key = "guide_name_meaning") {
                        CityNameMeaningCard(guide = guide)
                    }
                    item(key = "guide_history") {
                        CityHistoryCard(guide = guide)
                    }
                    item(key = "guide_known_for") {
                        CityKnownForCard(guide = guide)
                    }
                    item(key = "guide_travel_insights") {
                        TravelInsightsSection(guide = guide)
                    }
                }
            }
        }

        val fullIndex = uiState.fullScreenPhotoIndex
        if (fullIndex != null && uiState.photos.isNotEmpty()) {
            FullScreenPhotoViewerDialog(
                photos = uiState.photos,
                initialIndex = fullIndex.coerceIn(0, uiState.photos.lastIndex),
                onDismiss = onCloseFullScreenPhoto
            )
        }
    }
}

@Composable
private fun CityPhotoAtlasSection(
    photos: List<CityPhoto>,
    isLoading: Boolean,
    mode: GalleryViewMode,
    onModeChange: (GalleryViewMode) -> Unit,
    onPhotoClick: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "VISUAL ATLAS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.explore_gallery_title),
                    style = MaterialTheme.typography.headlineMedium
                )
            }
            SingleChoiceSegmentedButtonRow {
                SegmentedButton(
                    selected = mode == GalleryViewMode.CAROUSEL,
                    onClick = { onModeChange(GalleryViewMode.CAROUSEL) },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    modifier = Modifier.testTag("gallery_carousel_toggle")
                ) {
                    Icon(Icons.Filled.ViewCarousel, contentDescription = stringResource(R.string.explore_view_carousel))
                }
                SegmentedButton(
                    selected = mode == GalleryViewMode.GRID,
                    onClick = { onModeChange(GalleryViewMode.GRID) },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    modifier = Modifier.testTag("gallery_grid_toggle")
                ) {
                    Icon(Icons.Filled.GridView, contentDescription = stringResource(R.string.explore_view_grid))
                }
            }
        }

        if (isLoading && photos.isEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(3) {
                    ShimmerBox(modifier = Modifier.width(240.dp).height(160.dp))
                }
            }
        } else if (photos.isEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Text(
                    text = "No gallery photos fetched yet. Pull or refresh to query Wikimedia Commons.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else if (mode == GalleryViewMode.CAROUSEL) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.testTag("city_photos_carousel")
            ) {
                itemsIndexed(photos, key = { _, p -> p.id }) { index, photo ->
                    CityPhotoTile(
                        photo = photo,
                        modifier = Modifier
                            .width(260.dp)
                            .height(175.dp)
                            .clickable { onPhotoClick(index) }
                    )
                }
            }
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.testTag("city_photos_grid")
            ) {
                photos.chunked(2).forEachIndexed { rowIdx, pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEachIndexed { colIdx, photo ->
                            val globalIdx = rowIdx * 2 + colIdx
                            CityPhotoTile(
                                photo = photo,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(145.dp)
                                    .clickable { onPhotoClick(globalIdx) }
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CityPhotoTile(
    photo: CityPhoto,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = photo.thumbnailUrl,
                contentDescription = photo.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "${photo.category} • ${photo.sourceName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CityOverviewCard(
    guide: CityGuide,
    onRefresh: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    Icon(Icons.Filled.Public, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = stringResource(R.string.explore_overview),
                        style = MaterialTheme.typography.headlineMedium
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("refresh_guide_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.explore_regenerate))
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = {}, label = { Text(guide.region.ifBlank { guide.country }) })
                AssistChip(onClick = {}, label = { Text("Pop: ${guide.population}") })
            }

            Text(
                text = guide.introduction,
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = guide.shortOverview,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CityNameMeaningCard(guide: CityGuide) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.testTag("city_name_meaning_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Translate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = stringResource(R.string.explore_name_meaning),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Text(
                text = "“${guide.nameMeaning.meaning}”",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = "${stringResource(R.string.explore_original_language)}: ${guide.nameMeaning.originalLanguage}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = guide.nameMeaning.originStory,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f)
            )
        }
    }
}

@Composable
private fun CityHistoryCard(guide: CityGuide) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.HistoryEdu, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Text(
                    text = stringResource(R.string.explore_history),
                    style = MaterialTheme.typography.headlineMedium
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("FOUNDED", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text(guide.history.founded, style = MaterialTheme.typography.titleSmall)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("FOUNDER", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text(guide.history.founder, style = MaterialTheme.typography.titleSmall)
                }
            }
            Text(
                text = guide.history.significance,
                style = MaterialTheme.typography.bodyMedium
            )
            guide.history.historicalEvents.forEach { event ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("•", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text(event, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun CityKnownForCard(guide: CityGuide) {
    val facets = listOf(
        "Cultural Importance" to guide.knownFor.culturalImportance,
        "Cuisine" to guide.knownFor.cuisine,
        "Tourist Appeal" to guide.knownFor.touristAppeal,
        "Arts & Music" to guide.knownFor.artsAndMusic,
        "Economy & Traditions" to guide.knownFor.economyAndTraditions
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        EditorialSectionHeader(
            title = stringResource(R.string.explore_known_for),
            badge = "City Identity"
        )
        facets.forEach { (title, body) ->
            if (body.isNotBlank()) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = body,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TravelInsightsSection(guide: CityGuide) {
    val insights = guide.travelInsights
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        EditorialSectionHeader(
            title = stringResource(R.string.explore_travel_insights),
            badge = "Gemini Field Guide"
        )

        ExpandableInsightCard(title = "Best Time to Visit", initiallyExpanded = true) {
            Text(insights.bestTimeToVisit, style = MaterialTheme.typography.bodyMedium)
        }

        ExpandableInsightCard(title = "Must-Try Foods", initiallyExpanded = true) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                insights.mustTryFoods.forEach { food ->
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = food,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        ExpandableInsightCard(title = "Local Customs & Cultural Etiquette") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(insights.culturalEtiquette, style = MaterialTheme.typography.bodyMedium)
                insights.localCustoms.forEach { custom ->
                    Text("• $custom", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        ExpandableInsightCard(title = "Transportation Guide") {
            Text(insights.transportationGuide, style = MaterialTheme.typography.bodyMedium)
        }

        ExpandableInsightCard(title = "Safety Tips") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                insights.safetyTips.forEach { tip ->
                    Text("• $tip", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        ExpandableInsightCard(title = "Local Festivals & Hidden Gems") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Festivals", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                insights.localFestivals.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                Spacer(Modifier.height(4.dp))
                Text("Hidden Gems", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                insights.hiddenGems.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
            }
        }

        ExpandableInsightCard(title = "Things Visitors Should Avoid") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                insights.thingsToAvoid.forEach { item ->
                    Text("• $item", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun ExpandableInsightCard(
    title: String,
    initiallyExpanded: Boolean = false,
    content: @Composable () -> Unit
) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand"
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 10.dp)) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun ExploreLoadingSkeleton(statusMessage: String) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(statusMessage, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        ShimmerBox(modifier = Modifier.fillMaxWidth().height(140.dp))
        ShimmerBox(modifier = Modifier.fillMaxWidth().height(120.dp))
        ShimmerBox(modifier = Modifier.fillMaxWidth().height(180.dp))
    }
}

@Composable
private fun FullScreenPhotoViewerDialog(
    photos: List<CityPhoto>,
    initialIndex: Int,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val pagerState = rememberPagerState(initialPage = initialIndex, pageCount = { photos.size })
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val photo = photos[page]
                var scale by remember { mutableFloatStateOf(1f) }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTransformGestures { _, _, zoom, _ ->
                                scale = (scale * zoom).coerceIn(1f, 3.5f)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = photo.imageUrl,
                        contentDescription = photo.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(scaleX = scale, scaleY = scale)
                    )
                }
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .size(48.dp)
            ) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_close), tint = Color.White)
            }

            val current = photos[pagerState.currentPage]
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(16.dp)
            ) {
                Text(
                    text = current.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Text(
                    text = "${current.attribution} (${pagerState.currentPage + 1}/${photos.size})",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.8f)
                )
            }
        }
    }
}
