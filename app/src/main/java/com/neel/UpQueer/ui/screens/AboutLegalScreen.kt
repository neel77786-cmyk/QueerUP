package com.neel.UpQueer.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.neel.UpQueer.legal.AboutLegalConfig
import com.neel.UpQueer.legal.AboutLegalContent
import com.neel.UpQueer.legal.LegalSectionItem
import com.neel.UpQueer.ui.components.BeetrootCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutLegalScreen(
    onBack: () -> Unit,
    userAge: Int = 0,
    storedBirthYear: Int = 0,
    isDeletingAccount: Boolean = false,
    onDeleteAccount: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val sections = remember { AboutLegalContent.sections() }
    var expandedSectionId by remember { mutableStateOf<String?>("about") }
    var linkStatusMessage by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showBirthYearDialog by remember { mutableStateOf(false) }
    var birthYearInput by remember { mutableStateOf("") }
    var birthYearError by remember { mutableStateOf<String?>(null) }

    fun openExternalUrl(label: String, url: String) {
        if (!AboutLegalConfig.isLiveUrl(url)) {
            linkStatusMessage = "$label official URL is not configured yet ($url)."
            return
        }
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            linkStatusMessage = "Unable to open browser for $label."
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("About & Legal") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("about_legal_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Tap any section below to read QueerUp's policies, permissions, safety standards, and account controls.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp)
            )

            linkStatusMessage?.let { msg ->
                BeetrootCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { linkStatusMessage = null }) {
                            Text("OK")
                        }
                    }
                }
            }

            sections.forEach { section ->
                val isExpanded = expandedSectionId == section.id
                LegalExpandableCard(
                    section = section,
                    icon = sectionIcon(section.id),
                    isExpanded = isExpanded,
                    onToggle = {
                        expandedSectionId = if (isExpanded) null else section.id
                    },
                    extraContent = {
                        when (section.id) {
                            "terms" -> {
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedButton(
                                    onClick = { openExternalUrl("Terms & Conditions", AboutLegalConfig.TERMS_URL) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Open Official Terms Page")
                                }
                            }
                            "privacy" -> {
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedButton(
                                    onClick = { openExternalUrl("Privacy Policy", AboutLegalConfig.PRIVACY_POLICY_URL) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Open Official Privacy Policy")
                                }
                            }
                            "account_deletion" -> {
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(
                                    onClick = { showDeleteConfirmDialog = true },
                                    enabled = !isDeletingAccount,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("about_delete_account_button")
                                ) {
                                    if (isDeletingAccount) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = MaterialTheme.colorScheme.onError,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Deleting Account...")
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.DeleteForever,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Delete My Account")
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedButton(
                                    onClick = { openExternalUrl("Account Deletion Page", AboutLegalConfig.ACCOUNT_DELETION_URL) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Open Web Deletion Page")
                                }
                            }
                            "contact_support" -> {
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedButton(
                                    onClick = { openExternalUrl("Support Page", AboutLegalConfig.SUPPORT_WEBSITE_URL) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Open Support Page")
                                }
                            }
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showDeleteConfirmDialog && !showBirthYearDialog) {
        // Step 1: Ask for Birth Year confirmation before showing final 45-day deletion message
        val currentYear = remember { java.util.Calendar.getInstance().get(java.util.Calendar.YEAR) }
        AlertDialog(
            onDismissRequest = {
                if (!isDeletingAccount) {
                    showDeleteConfirmDialog = false
                    birthYearInput = ""
                    birthYearError = null
                }
            },
            icon = {
                Icon(
                    imageVector = Icons.Default.DeleteForever,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Verify Your Birth Year") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "To continue account deletion, please enter your 4-digit birth year to verify it matches your profile.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    androidx.compose.material3.OutlinedTextField(
                        value = birthYearInput,
                        onValueChange = { raw ->
                            birthYearInput = raw.filter { it.isDigit() }.take(4)
                            birthYearError = null
                        },
                        label = { Text("Birth Year (e.g. 1998)") },
                        singleLine = true,
                        isError = birthYearError != null,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("delete_birth_year_input")
                    )
                    if (birthYearError != null) {
                        Text(
                            text = birthYearError ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val enteredYear = birthYearInput.toIntOrNull()
                        val expectedYear = when {
                            storedBirthYear > 0 -> storedBirthYear
                            userAge > 0 -> currentYear - userAge
                            else -> null
                        }
                        when {
                            enteredYear == null || birthYearInput.length != 4 -> {
                                birthYearError = "Please enter a valid 4-digit birth year."
                            }
                            expectedYear == null -> {
                                birthYearError = "Could not verify your birth year. Please update your profile age first."
                            }
                            enteredYear != expectedYear -> {
                                birthYearError = "Wrong birth year! Please enter the exact birth year used when creating your account."
                            }
                            else -> {
                                birthYearError = null
                                showBirthYearDialog = true
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Verify & Continue")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmDialog = false
                        birthYearInput = ""
                        birthYearError = null
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showBirthYearDialog) {
        // Step 2: 45-Day Soft-Delete Confirmation Message
        AlertDialog(
            onDismissRequest = {
                if (!isDeletingAccount) {
                    showBirthYearDialog = false
                    showDeleteConfirmDialog = false
                    birthYearInput = ""
                }
            },
            icon = {
                Icon(
                    imageVector = Icons.Default.DeleteForever,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Account Deletion Scheduled") },
            text = {
                Text(
                    "Your birth year matched.\n\nYour profile will be hidden immediately and scheduled for permanent deletion after 45 days. If you log in again within 45 days, your account will be reactivated automatically. Otherwise, your account and all data will be permanently deleted."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBirthYearDialog = false
                        showDeleteConfirmDialog = false
                        birthYearInput = ""
                        onDeleteAccount()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Delete Account")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showBirthYearDialog = false
                        showDeleteConfirmDialog = false
                        birthYearInput = ""
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun LegalExpandableCard(
    section: LegalSectionItem,
    icon: ImageVector,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    extraContent: @Composable () -> Unit
) {
    BeetrootCard(
        onClick = onToggle,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("legal_section_${section.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${section.number}. ${section.title}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = section.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (isExpanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    section.paragraphs.forEach { paragraph ->
                        Text(
                            text = paragraph,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    extraContent()
                }
            }
        }
    }
}

private fun sectionIcon(id: String): ImageVector = when (id) {
    "about" -> Icons.Default.Info
    "terms" -> Icons.Default.Gavel
    "privacy" -> Icons.Default.Lock
    "guidelines" -> Icons.Default.Groups
    "permissions" -> Icons.Default.Security
    "ads_subscriptions" -> Icons.Default.Campaign
    "account_deletion" -> Icons.Default.DeleteForever
    "contact_support" -> Icons.Default.SupportAgent
    else -> Icons.Default.Description
}
