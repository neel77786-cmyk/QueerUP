package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PeopleOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AgeFilter
import com.example.data.DistanceFilter
import com.example.data.UiState
import com.example.data.UnitSystem
import com.example.data.formatDistance
import com.example.ui.QueerUpViewModel
import com.example.ui.components.BeetrootCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.StatusOfflineMuted
import com.example.ui.theme.StatusOnlineGreen
import com.example.ui.theme.avatarGradientBrush
import com.example.util.ImageUtils

@Composable
fun NearbyScreen(
    nearbyState: UiState<List<QueerUpViewModel.NearbyItem>>,
    searchQuery: String,
    ageFilter: AgeFilter,
    distanceFilter: DistanceFilter,
    unitSystem: UnitSystem,
    hasLocationPermission: Boolean,
    messageCountsByPeer: Map<String, Int>,
    onSearchChange: (String) -> Unit,
    onAgeFilterChange: (AgeFilter) -> Unit,
    onDistanceFilterChange: (DistanceFilter) -> Unit,
    onResetFilters: () -> Unit,
    onRequestLocation: () -> Unit,
    onProfileClick: (QueerUpViewModel.NearbyItem) -> Unit,
    columns: Int = 2,
    modifier: Modifier = Modifier
) {
    var showAgeMenu by remember { mutableStateOf(false) }
    var showDistanceMenu by remember { mutableStateOf(false) }

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        if (!hasLocationPermission) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                BeetrootCard(
                    onClick = onRequestLocation,
                    modifier = Modifier.testTag("location_permission_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Enable Nearby Distance",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Allow approximate location to sort profiles by distance.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = onRequestLocation) {
                            Text("Allow")
                        }
                    }
                }
            }
        }

        // Search & Filter Card
        item(span = { GridItemSpan(maxLineSpan) }) {
            BeetrootCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Search name, @tag, or intent...") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Default.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(imageVector = Icons.Default.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("nearby_search_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box {
                            FilterChip(
                                selected = ageFilter != AgeFilter.ALL,
                                onClick = { showAgeMenu = true },
                                label = { Text("Age: ${ageFilter.label}") },
                                modifier = Modifier.testTag("age_filter_chip")
                            )
                            DropdownMenu(
                                expanded = showAgeMenu,
                                onDismissRequest = { showAgeMenu = false }
                            ) {
                                AgeFilter.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option.label) },
                                        onClick = {
                                            onAgeFilterChange(option)
                                            showAgeMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        Box {
                            FilterChip(
                                selected = distanceFilter != DistanceFilter.ALL,
                                onClick = { showDistanceMenu = true },
                                label = { Text(distanceFilter.label) },
                                modifier = Modifier.testTag("distance_filter_chip")
                            )
                            DropdownMenu(
                                expanded = showDistanceMenu,
                                onDismissRequest = { showDistanceMenu = false }
                            ) {
                                DistanceFilter.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option.label) },
                                        onClick = {
                                            onDistanceFilterChange(option)
                                            showDistanceMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = onResetFilters,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("reset_filters_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reset")
                        }
                    }
                }
            }
        }

        when (nearbyState) {
            is UiState.Loading -> {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            is UiState.Error -> {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyStateCard(
                        icon = Icons.Default.PeopleOutline,
                        title = "Couldn't load nearby people",
                        subtitle = nearbyState.message,
                        actionLabel = "Retry",
                        onAction = onResetFilters
                    )
                }
            }
            is UiState.Success -> {
                if (nearbyState.data.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyStateCard(
                            icon = Icons.Default.PeopleOutline,
                            title = "No one matching nearby",
                            subtitle = stringResource(R.string.empty_nearby),
                            actionLabel = "Reset Filters",
                            onAction = onResetFilters
                        )
                    }
                } else {
                    items(
                        items = nearbyState.data,
                        key = { it.profile.userId }
                    ) { item ->
                        NearbyProfileCard(
                            item = item,
                            unitSystem = unitSystem,
                            hasActiveChat = (messageCountsByPeer[item.profile.userId] ?: 0) > 0,
                            onClick = { onProfileClick(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NearbyProfileCard(
    item: QueerUpViewModel.NearbyItem,
    unitSystem: UnitSystem,
    hasActiveChat: Boolean,
    onClick: () -> Unit
) {
    val profile = item.profile
    val bitmap = remember(profile.avatarBase64) {
        ImageUtils.decodeBase64ToImageBitmap(profile.avatarBase64)
    }

    BeetrootCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.80f)
            .testTag("profile_card_${profile.userId}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(avatarGradientBrush(profile.gradientIndex.toInt()))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = "${profile.displayName} photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = profile.initials.ifBlank { "QU" },
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White.copy(alpha = 0.92f)
                    )
                }

                // Online status dot
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(11.dp)
                        .clip(CircleShape)
                        .background(if (profile.online) StatusOnlineGreen else StatusOfflineMuted)
                        .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                )

                // Tapped heart badge
                if (item.tapped) {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = "Tapped",
                            tint = Color.White,
                            modifier = Modifier
                                .padding(horizontal = 7.dp, vertical = 4.dp)
                                .size(13.dp)
                        )
                    }
                }

                // Active chat badge + intent chip
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = Color.Black.copy(alpha = 0.55f)
                    ) {
                        Text(
                            text = profile.lookingFor,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }

                    if (hasActiveChat) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Chat,
                                contentDescription = "Active chat",
                                tint = Color.White,
                                modifier = Modifier
                                    .padding(5.dp)
                                    .size(12.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${profile.displayName}, ${profile.age}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (profile.emailVerified) {
                    Icon(
                        imageVector = Icons.Default.Verified,
                        contentDescription = "Email verified",
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Text(
                text = formatDistance(item.distanceMeters, unitSystem),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
