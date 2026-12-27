package com.neel.UpQueer.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neel.UpQueer.data.InAppNotification
import com.neel.UpQueer.ui.theme.LocalIsMonochromeTheme
import com.neel.UpQueer.ui.theme.StatusOfflineMuted
import com.neel.UpQueer.ui.theme.StatusOnlineGreen
import com.neel.UpQueer.ui.theme.avatarGradientBrush
import com.neel.UpQueer.ui.theme.monochromeAvatarBrush
import com.neel.UpQueer.util.ImageUtils

@Composable
fun BeetrootCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    val cardModifier = if (onClick != null) {
        modifier
            .clip(shape)
            .clickable(onClick = onClick)
    } else {
        modifier
    }

    val isBw = LocalIsMonochromeTheme.current
    Card(
        modifier = cardModifier,
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isBw) 0.dp else 2.dp),
        content = content
    )
}

@Composable
fun ProfileAvatar(
    initials: String,
    gradientIndex: Int,
    avatarBase64: String?,
    online: Boolean? = null,
    size: Dp = 56.dp,
    cornerRadius: Dp = 16.dp,
    showOnlineDot: Boolean = true,
    modifier: Modifier = Modifier
) {
    val isBw = LocalIsMonochromeTheme.current
    val decodeTargetPx = (size.value * 3f).toInt().coerceIn(96, 320)
    val bitmap = ImageUtils.rememberDecodedImageBitmap(avatarBase64, maxDimension = decodeTargetPx)
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(if (isBw) monochromeAvatarBrush(gradientIndex) else avatarGradientBrush(gradientIndex))
            .border(1.dp, if (isBw) Color(0xFF444444) else Color.White.copy(alpha = 0.16f), shape),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "Profile photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = initials.ifBlank { "QU" },
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = (size.value * 0.34f).sp,
                    fontWeight = FontWeight.Bold
                ),
                color = Color.White
            )
        }

        if (showOnlineDot && online != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(2.dp)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (online) StatusOnlineGreen else StatusOfflineMuted)
                    .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
            )
        }
    }
}

@Composable
fun NotificationBanner(
    notification: InAppNotification?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = notification != null,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = modifier
    ) {
        notification?.let { note ->
            val isBwBanner = LocalIsMonochromeTheme.current
            Surface(
                shape = RoundedCornerShape(18.dp),
                shadowElevation = if (isBwBanner) 0.dp else 10.dp,
                color = if (isBwBanner) Color(0xFF0A0A0A) else Color.Transparent,
                border = BorderStroke(
                    1.dp,
                    if (isBwBanner) Color.White else MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .then(
                        if (isBwBanner) {
                            Modifier
                        } else {
                            Modifier.background(
                                Brush.horizontalGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.secondaryContainer
                                    )
                                )
                            )
                        }
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = note.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = note.body,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("dismiss_notification_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss notification",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BeetrootCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onAction,
                    modifier = Modifier.testTag("empty_state_action_button")
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

enum class PolicyTab {
    TERMS,
    PRIVACY
}

@Composable
fun TermsAndPolicyDialog(
    initialTab: PolicyTab = PolicyTab.TERMS,
    onAccept: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        BeetrootCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("terms_policy_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (selectedTab == PolicyTab.TERMS) Icons.Default.Gavel else Icons.Default.PrivacyTip,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (selectedTab == PolicyTab.TERMS) "Terms & Conditions" else "Privacy Policy",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_policy_dialog_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close policy dialog"
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedTab == PolicyTab.TERMS,
                        onClick = { selectedTab = PolicyTab.TERMS },
                        label = { Text("Terms & Conditions") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("policy_tab_terms")
                    )
                    FilterChip(
                        selected = selectedTab == PolicyTab.PRIVACY,
                        onClick = { selectedTab = PolicyTab.PRIVACY },
                        label = { Text("Privacy Policy") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("policy_tab_privacy")
                    )
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 200.dp, max = 340.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (selectedTab == PolicyTab.TERMS) {
                            PolicySection(
                                heading = "1. 18+ Adult Eligibility",
                                body = "QueerUp is strictly for adults aged 18 and older. By creating an account, you confirm that your declared age is truthful and that you meet the legal age of adulthood in your region."
                            )
                            PolicySection(
                                heading = "2. Community Conduct & Safety",
                                body = "Treat members with respect and consent. Harassment, hate speech, impersonation, spam, solicitation, or sharing non-consensual imagery is strictly prohibited and may result in profile hiding or account removal."
                            )
                            PolicySection(
                                heading = "3. Your Generated User ID & Content",
                                body = "You are responsible for the profile details, photos, Role Play tags, and chat messages you publish on QueerUp. You can pause Nearby visibility or sign out at any time from Settings."
                            )
                            PolicySection(
                                heading = "4. Email Verification & Account Security",
                                body = "Email OTP verification confirms ownership of your contact email and unlocks a verified profile badge. Never share your 6-digit OTP code or Secret Space 4-digit PIN with anyone."
                            )
                        } else {
                            PolicySection(
                                heading = "1. Data We Store",
                                body = "We store your Google-authenticated UID, generated QueerUp User ID, display name, age, bio, looking-for intent, optional Role Play tag, and approximate location (only if you grant location permission)."
                            )
                            PolicySection(
                                heading = "2. Private Email & OTP Isolation",
                                body = "Your email address and OTP verification hashes are stored strictly in your private owner-only account record and are never exposed on public Nearby profiles. Public profiles show only a boolean verified indicator."
                            )
                            PolicySection(
                                heading = "3. Secret Space Privacy",
                                body = "Photos saved to Secret Space are locked behind your 4-digit PIN and protected with owner-only database rules and screen capture shielding while unlocked."
                            )
                            PolicySection(
                                heading = "4. Your Controls",
                                body = "You can hide any member, toggle Nearby discoverability off in Settings, or delete Secret Space photos at any time."
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        onAccept?.invoke()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("accept_policy_button")
                ) {
                    Text(if (onAccept != null) "I Agree & Close" else "Close")
                }
            }
        }
    }
}

@Composable
private fun PolicySection(
    heading: String,
    body: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = heading,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.tertiary
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
