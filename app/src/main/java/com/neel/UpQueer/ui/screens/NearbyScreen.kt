package com.neel.UpQueer.ui.screens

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
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import com.neel.UpQueer.R
import com.neel.UpQueer.ads.NativeAdUnits
import com.neel.UpQueer.ads.NativeAdvancedAdCard
import com.neel.UpQueer.ads.rememberNativeAd
import com.neel.UpQueer.data.AgeFilter
import com.neel.UpQueer.data.DiscoveryProfile
import com.neel.UpQueer.data.DistanceFilter
import com.neel.UpQueer.data.UiState
import com.neel.UpQueer.data.UnitSystem
import com.neel.UpQueer.data.formatDistance
import com.neel.UpQueer.ui.QueerUpViewModel
import com.neel.UpQueer.ui.components.BeetrootCard
import com.neel.UpQueer.ui.components.EmptyStateCard
import com.neel.UpQueer.ui.theme.LocalIsMonochromeTheme
import com.neel.UpQueer.ui.theme.StatusOfflineMuted
import com.neel.UpQueer.ui.theme.StatusOnlineGreen
import com.neel.UpQueer.ui.theme.avatarGradientBrush
import com.neel.UpQueer.ui.theme.monochromeAvatarBrush
import com.neel.UpQueer.util.ImageUtils

@OptIn(ExperimentalMaterial3Api::class)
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
    myProfile: DiscoveryProfile? = null,
    onMyProfileClick: () -> Unit = {},
    selectedRoleFilter: String = "All",
    selectedStatusFilter: String = "All",
    columns: Int = 3,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    isLoadingMore: Boolean = false,
    hasMoreProfiles: Boolean = false,
    loadMoreError: String? = null,
    onLoadMore: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val gridState = rememberLazyGridState()

    val displayedItems = remember(nearbyState, selectedRoleFilter, selectedStatusFilter) {
        if (nearbyState is UiState.Success) {
            nearbyState.data
                .distinctBy { it.profile.userId }
                .filter { item ->
                    val role = item.profile.playRole.trim()
                    val matchesRole = when (selectedRoleFilter) {
                        "All" -> true
                        "Top" -> role.equals("Top", ignoreCase = true) || role.equals("Vers Top", ignoreCase = true)
                        "Bottom" -> role.equals("Bottom", ignoreCase = true) || role.equals("Vers Bottom", ignoreCase = true)
                        "Vers" -> role.contains("Vers", ignoreCase = true)
                        else -> true
                    }
                    val matchesStatus = when (selectedStatusFilter) {
                        "Online" -> item.profile.online
                        "Offline" -> !item.profile.online
                        else -> true
                    }
                    matchesRole && matchesStatus
                }
        } else {
            emptyList()
        }
    }

    val shouldLoadMore by remember(hasMoreProfiles, isLoadingMore, loadMoreError) {
        derivedStateOf {
            val layoutInfo = gridState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            hasMoreProfiles && !isLoadingMore && loadMoreError == null &&
                totalItems > 0 && lastVisible >= totalItems - 4
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            onLoadMore()
        }
    }

    val isBw = LocalIsMonochromeTheme.current
    val nativeAd1 = rememberNativeAd(NativeAdUnits.nearbyNativeUnit1())
    val nativeAd2 = rememberNativeAd(NativeAdUnits.nearbyNativeUnit2())

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize()
    ) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxSize()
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

        // Top-right current user profile header
        if (myProfile != null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BeetrootCard(
                        onClick = onMyProfileClick
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = myProfile.displayName.ifBlank { "Me" },
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (myProfile.online) "Online" else "Offline",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (myProfile.online) StatusOnlineGreen else StatusOfflineMuted
                                )
                            }
                            com.neel.UpQueer.ui.components.ProfileAvatar(
                                initials = myProfile.initials.ifBlank { "QU" },
                                gradientIndex = myProfile.gradientIndex.toInt(),
                                avatarBase64 = myProfile.avatarBase64,
                                online = myProfile.online,
                                size = 36.dp,
                                cornerRadius = 10.dp
                            )
                        }
                    }
                }
            }
        }

        // Slim Search Box
        item(span = { GridItemSpan(maxLineSpan) }) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search name, @tag, or intent...", style = MaterialTheme.typography.bodySmall) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchChange("") },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear search",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("nearby_search_input")
            )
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
                        onAction = onRefresh
                    )
                }
            }
            is UiState.Success -> {
                if (displayedItems.isEmpty()) {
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
                    val firstChunk = displayedItems.take(6)
                    val secondChunk = displayedItems.drop(6).take(6)
                    val remainingChunk = displayedItems.drop(12)

                    items(
                        items = firstChunk,
                        key = { it.profile.userId },
                        contentType = { "profile_card" }
                    ) { item ->
                        NearbyProfileCard(
                            item = item,
                            isBw = isBw,
                            unitSystem = unitSystem,
                            hasActiveChat = (messageCountsByPeer[item.profile.userId] ?: 0) > 0,
                            onClick = { onProfileClick(item) }
                        )
                    }

                    nativeAd1?.let { ad ->
                        item(
                            key = "nearby_native_ad_1",
                            span = { GridItemSpan(maxLineSpan) },
                            contentType = "native_ad"
                        ) {
                            NativeAdvancedAdCard(nativeAd = ad)
                        }
                    }

                    if (secondChunk.isNotEmpty()) {
                        items(
                            items = secondChunk,
                            key = { it.profile.userId },
                            contentType = { "profile_card" }
                        ) { item ->
                            NearbyProfileCard(
                                item = item,
                                isBw = isBw,
                                unitSystem = unitSystem,
                                hasActiveChat = (messageCountsByPeer[item.profile.userId] ?: 0) > 0,
                                onClick = { onProfileClick(item) }
                            )
                        }

                        nativeAd2?.let { ad ->
                            item(
                                key = "nearby_native_ad_2",
                                span = { GridItemSpan(maxLineSpan) },
                                contentType = "native_ad"
                            ) {
                                NativeAdvancedAdCard(nativeAd = ad)
                            }
                        }
                    }

                    if (remainingChunk.isNotEmpty()) {
                        items(
                            items = remainingChunk,
                            key = { it.profile.userId },
                            contentType = { "profile_card" }
                        ) { item ->
                            NearbyProfileCard(
                                item = item,
                                isBw = isBw,
                                unitSystem = unitSystem,
                                hasActiveChat = (messageCountsByPeer[item.profile.userId] ?: 0) > 0,
                                onClick = { onProfileClick(item) }
                            )
                        }
                    }

                    // Pagination footer: loading indicator, error retry, or end-of-list message
                    item(
                        key = "nearby_pagination_footer",
                        span = { GridItemSpan(maxLineSpan) }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                isLoadingMore -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "Loading more profiles...",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                loadMoreError != null -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = loadMoreError,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                        TextButton(onClick = onLoadMore) {
                                            Text("Retry")
                                        }
                                    }
                                }
                                !hasMoreProfiles -> {
                                    Text(
                                        text = "You've seen all available profiles.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
}

@Composable
private fun NearbyProfileCard(
    item: QueerUpViewModel.NearbyItem,
    isBw: Boolean,
    unitSystem: UnitSystem,
    hasActiveChat: Boolean,
    onClick: () -> Unit
) {
    val profile = item.profile
    val bitmap = ImageUtils.rememberDecodedImageBitmap(profile.avatarBase64, maxDimension = 320)

    BeetrootCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .testTag("profile_card_${profile.userId}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (isBw) monochromeAvatarBrush(profile.gradientIndex.toInt())
                    else avatarGradientBrush(profile.gradientIndex.toInt())
                )
                .border(
                    width = 1.dp,
                    color = if (isBw) Color.White else Color.White.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp)
                ),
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
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White.copy(alpha = 0.92f)
                )
            }

            // Online status dot (top-right)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isBw && profile.online -> Color.White
                            isBw -> Color(0xFF555555)
                            profile.online -> StatusOnlineGreen
                            else -> StatusOfflineMuted
                        }
                    )
                    .border(1.dp, MaterialTheme.colorScheme.surface, CircleShape)
            )

            // Tapped heart badge (top-left)
            if (item.tapped) {
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = if (isBw) Color.White else MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, if (isBw) Color.Black else Color.White.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = "Tapped",
                        tint = if (isBw) Color.Black else Color.White,
                        modifier = Modifier
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                            .size(10.dp)
                    )
                }
            }

            // Name & active chat overlaid on bottom of photo
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = if (isBw) 0.78f else 0.55f))
                    .padding(horizontal = 5.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${profile.displayName}, ${profile.age}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )

                if (hasActiveChat) {
                    Surface(
                        shape = CircleShape,
                        color = if (isBw) Color.White else MaterialTheme.colorScheme.primary.copy(alpha = 0.9f)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Chat,
                            contentDescription = "Active chat",
                            tint = if (isBw) Color.Black else Color.White,
                            modifier = Modifier
                                .padding(4.dp)
                                .size(10.dp)
                        )
                    }
                }
            }
        }
    }
}
