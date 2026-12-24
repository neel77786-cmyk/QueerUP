package com.neel.UpQueer.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.neel.UpQueer.R
import com.neel.UpQueer.data.DiscoveryProfile
import com.neel.UpQueer.data.LocationCoords
import com.neel.UpQueer.data.TapRecord
import com.neel.UpQueer.data.UiState
import com.neel.UpQueer.data.UnitSystem
import com.neel.UpQueer.data.computeDistanceMeters
import com.neel.UpQueer.data.formatDistance
import com.neel.UpQueer.ui.components.BeetrootCard
import com.neel.UpQueer.ui.components.EmptyStateCard
import com.neel.UpQueer.ui.components.ProfileAvatar

@Composable
fun TapsScreen(
    sentTapsState: UiState<List<TapRecord>>,
    incomingTapsState: UiState<List<TapRecord>>,
    profilesByUid: Map<String, DiscoveryProfile>,
    hiddenUserIds: Set<String>,
    myLocation: LocationCoords?,
    unitSystem: UnitSystem,
    onProfileClick: (DiscoveryProfile) -> Unit,
    onClearHistory: (isViewTab: Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val sentTaps = (sentTapsState as? UiState.Success)?.data ?: emptyList()
    val incomingTaps = (incomingTapsState as? UiState.Success)?.data ?: emptyList()
    val clearedRecordIds = remember { mutableStateListOf<String>() }

    val receivedItems = incomingTaps
        .map { tap ->
            val profile = profilesByUid[tap.fromUid] ?: DiscoveryProfile(
                userId = tap.fromUid,
                userIdTag = tap.fromUid.take(8),
                displayName = tap.fromName.removeSuffix("|VIEW").trim().ifBlank { "Member" }
            )
            tap to profile
        }
        .filter { (tap, profile) -> profile.userId !in hiddenUserIds && tap.fromUid !in clearedRecordIds }
        .distinctBy { (_, profile) -> profile.userId }

    val sentItems = sentTaps
        .mapNotNull { tap -> profilesByUid[tap.toUid]?.let { tap to it } }
        .filter { (tap, profile) -> profile.userId !in hiddenUserIds && tap.toUid !in clearedRecordIds }
        .distinctBy { (_, profile) -> profile.userId }

    val receivedTapItems = receivedItems.filter { (tap, _) -> !tap.fromName.endsWith("|VIEW") }
    val sentTapItems = sentItems.filter { (tap, _) -> !tap.fromName.endsWith("|VIEW") }
    val receivedViewItems = receivedItems.filter { (tap, _) -> tap.fromName.endsWith("|VIEW") }
    val sentViewItems = sentItems.filter { (tap, _) -> tap.fromName.endsWith("|VIEW") }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showClearConfirmDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        // Top Taps / Viewed switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            listOf(
                Triple(0, "Taps (${receivedTapItems.size})", Icons.Default.Favorite),
                Triple(1, "Viewed (${receivedViewItems.size})", Icons.Default.Visibility)
            ).forEach { (tabIndex, label, icon) ->
                val isSelected = selectedTab == tabIndex
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { selectedTab = tabIndex }
                        .testTag(if (tabIndex == 0) "taps_tab_taps" else "taps_tab_viewed")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp, horizontal = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        val activeReceived = if (selectedTab == 0) receivedTapItems else receivedViewItems
        val activeSent = if (selectedTab == 0) sentTapItems else sentViewItems

        // Header Row with Clear Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (selectedTab == 0) "Taps Activity" else "Profile Views Activity",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            if (activeReceived.isNotEmpty() || activeSent.isNotEmpty()) {
                OutlinedButton(
                    onClick = { showClearConfirmDialog = true },
                    shape = RoundedCornerShape(99.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier
                        .height(32.dp)
                        .testTag("clear_taps_history_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Clear History",
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Clear",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (activeReceived.isEmpty() && activeSent.isEmpty()) {
                item {
                    if (selectedTab == 0) {
                        EmptyStateCard(
                            icon = Icons.Default.FavoriteBorder,
                            title = "No Taps Yet",
                            subtitle = stringResource(R.string.empty_taps)
                        )
                    } else {
                        EmptyStateCard(
                            icon = Icons.Default.Visibility,
                            title = "No Profile Views Yet",
                            subtitle = "When someone views your profile, their ID will appear here."
                        )
                    }
                }
            } else {
                if (activeReceived.isNotEmpty()) {
                    item {
                        Text(
                            text = if (selectedTab == 0) "Taps Received (${activeReceived.size})" else "Viewed You (${activeReceived.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    items(activeReceived, key = { (_, profile) -> "in_${selectedTab}_${profile.userId}" }) { (tap, profile) ->
                        val isViewOnly = tap.fromName.endsWith("|VIEW")
                        val viewerId = profile.userIdTag.ifBlank { profile.userId.take(8) }
                        TapRowCard(
                            profile = profile,
                            badgeText = if (isViewOnly) "You viewed by $viewerId" else "🔥 Tapped / Liked you",
                            isViewOnly = isViewOnly,
                            viewerId = viewerId,
                            myLocation = myLocation,
                            unitSystem = unitSystem,
                            onClick = { onProfileClick(profile) }
                        )
                    }
                }

                if (activeSent.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (selectedTab == 0) "Your Taps Sent (${activeSent.size})" else "Profiles You Viewed (${activeSent.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    items(activeSent, key = { (_, profile) -> "out_${selectedTab}_${profile.userId}" }) { (tap, profile) ->
                        val isViewOnly = tap.fromName.endsWith("|VIEW")
                        val viewerId = profile.userIdTag.ifBlank { profile.userId.take(8) }
                        TapRowCard(
                            profile = profile,
                            badgeText = if (isViewOnly) "You viewed $viewerId" else "🔥 Tap sent",
                            isViewOnly = isViewOnly,
                            viewerId = viewerId,
                            myLocation = myLocation,
                            unitSystem = unitSystem,
                            onClick = { onProfileClick(profile) }
                        )
                    }
                }
            }
        }
    }

    if (showClearConfirmDialog) {
        val label = if (selectedTab == 0) "Taps" else "Viewed"
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            title = { Text("Clear $label History?") },
            text = { Text("Are you sure you want to clear your $label history?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val activeReceived = if (selectedTab == 0) receivedTapItems else receivedViewItems
                        val activeSent = if (selectedTab == 0) sentTapItems else sentViewItems
                        clearedRecordIds.addAll(activeReceived.map { it.second.userId })
                        clearedRecordIds.addAll(activeSent.map { it.second.userId })
                        onClearHistory(selectedTab == 1)
                        showClearConfirmDialog = false
                    }
                ) {
                    Text("Clear", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun TapRowCard(
    profile: DiscoveryProfile,
    badgeText: String,
    isViewOnly: Boolean,
    viewerId: String,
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
                    text = "ID: $viewerId • ${formatDistance(distance, unitSystem)}",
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
                    imageVector = if (isViewOnly) Icons.Default.Visibility else Icons.Default.Favorite,
                    contentDescription = badgeText,
                    tint = if (isViewOnly) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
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
