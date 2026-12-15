package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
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
import com.example.data.ChatRoom
import com.example.data.DiscoveryProfile
import com.example.data.LocationCoords
import com.example.data.UiState
import com.example.data.UnitSystem
import com.example.data.computeDistanceMeters
import com.example.data.formatDistance
import com.example.ui.components.BeetrootCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ProfileAvatar

@Composable
fun ChatsScreen(
    chatRoomsState: UiState<List<ChatRoom>>,
    currentUserId: String,
    profilesByUid: Map<String, DiscoveryProfile>,
    hiddenUserIds: Set<String>,
    myLocation: LocationCoords?,
    unitSystem: UnitSystem,
    onOpenChat: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val rooms = (chatRoomsState as? UiState.Success)?.data ?: emptyList()
    val visibleRooms = rooms.mapNotNull { room ->
        val peerUid = room.participants.firstOrNull { it != currentUserId } ?: return@mapNotNull null
        if (peerUid in hiddenUserIds) return@mapNotNull null
        room to profilesByUid[peerUid]
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxSize()
    ) {
        if (visibleRooms.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Filled.Chat,
                    title = "No Recent Chats",
                    subtitle = stringResource(R.string.empty_chats)
                )
            }
        } else {
            item {
                Text(
                    text = "Recent Chats (${visibleRooms.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
            }
            items(visibleRooms, key = { it.first.id }) { (room, peerProfile) ->
                val peerUid = room.participants.first { it != currentUserId }
                val peerName = peerProfile?.let { "${it.displayName}, ${it.age}" } ?: "QueerUp Member"
                val distanceText = peerProfile?.let {
                    formatDistance(computeDistanceMeters(myLocation, it.latitude, it.longitude), unitSystem)
                } ?: "Nearby"
                val preview = if (room.lastSenderUid == currentUserId) {
                    "You: ${room.lastMessage}"
                } else {
                    room.lastMessage
                }

                BeetrootCard(
                    onClick = { onOpenChat(peerUid) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chat_row_$peerUid")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProfileAvatar(
                            initials = peerProfile?.initials ?: "QU",
                            gradientIndex = peerProfile?.gradientIndex?.toInt() ?: 0,
                            avatarBase64 = peerProfile?.avatarBase64,
                            online = peerProfile?.online,
                            size = 52.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = peerName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = distanceText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = preview,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
