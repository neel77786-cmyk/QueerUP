package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DiscoveryProfile
import com.example.data.LocationCoords
import com.example.data.TapRecord
import com.example.data.UiState
import com.example.data.UnitSystem
import com.example.data.computeDistanceMeters
import com.example.data.formatDistance
import com.example.ui.components.BeetrootCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ProfileAvatar

@Composable
fun TapsScreen(
    sentTapsState: UiState<List<TapRecord>>,
    incomingTapsState: UiState<List<TapRecord>>,
    profilesByUid: Map<String, DiscoveryProfile>,
    hiddenUserIds: Set<String>,
    myLocation: LocationCoords?,
    unitSystem: UnitSystem,
    onProfileClick: (DiscoveryProfile) -> Unit,
    modifier: Modifier = Modifier
) {
    val sentTaps = (sentTapsState as? UiState.Success)?.data ?: emptyList()
    val incomingTaps = (incomingTapsState as? UiState.Success)?.data ?: emptyList()

    val receivedItems = incomingTaps
        .mapNotNull { tap -> profilesByUid[tap.fromUid]?.let { tap to it } }
        .filter { (_, profile) -> profile.userId !in hiddenUserIds }
        .distinctBy { (_, profile) -> profile.userId }

    val sentItems = sentTaps
        .mapNotNull { tap -> profilesByUid[tap.toUid]?.let { tap to it } }
        .filter { (_, profile) -> profile.userId !in hiddenUserIds }
        .distinctBy { (_, profile) -> profile.userId }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        if (receivedItems.isEmpty() && sentItems.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.FavoriteBorder,
                    title = "No Taps Yet",
                    subtitle = stringResource(R.string.empty_taps)
                )
            }
        } else {
            if (receivedItems.isNotEmpty()) {
                item {
                    Text(
                        text = "Views & Taps (${receivedItems.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                items(receivedItems, key = { (_, profile) -> "in_${profile.userId}" }) { (tap, profile) ->
                    val isViewOnly = tap.fromName.endsWith("|VIEW")
                    TapRowCard(
                        profile = profile,
                        badgeText = if (isViewOnly) "👀 Viewed you just now" else "🔥 Tapped / Liked you",
                        myLocation = myLocation,
                        unitSystem = unitSystem,
                        onClick = { onProfileClick(profile) }
                    )
                }
            }

            if (sentItems.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Your Views & Taps (${sentItems.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                items(sentItems, key = { (_, profile) -> "out_${profile.userId}" }) { (tap, profile) ->
                    val isViewOnly = tap.fromName.endsWith("|VIEW")
                    TapRowCard(
                        profile = profile,
                        badgeText = if (isViewOnly) "👀 You viewed" else "🔥 Tap sent",
                        myLocation = myLocation,
                        unitSystem = unitSystem,
                        onClick = { onProfileClick(profile) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TapRowCard(
    profile: DiscoveryProfile,
    badgeText: String,
    myLocation: LocationCoords?,
    unitSystem: UnitSystem,
    onClick: () -> Unit
) {
    val distance = computeDistanceMeters(myLocation, profile.latitude, profile.longitude)
    BeetrootCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tap_card_${profile.userId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProfileAvatar(
                initials = profile.initials,
                gradientIndex = profile.gradientIndex.toInt(),
                avatarBase64 = profile.avatarBase64,
                online = profile.online,
                size = 54.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${profile.displayName}, ${profile.age}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${formatDistance(distance, unitSystem)} • ${profile.lookingFor}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = badgeText,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
    }
}
