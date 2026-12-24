package com.neel.UpQueer.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.neel.UpQueer.data.UiState
import com.neel.UpQueer.data.UserReport
import com.neel.UpQueer.ui.components.BeetrootCard
import com.neel.UpQueer.ui.components.EmptyStateCard
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminReportsScreen(
    isAdmin: Boolean,
    reportsState: UiState<List<UserReport>>,
    onRefresh: () -> Unit = {},
    onModerateReport: (
        reportId: String,
        status: String,
        adminAction: String,
        adminNotes: String,
        reportedUserId: String?,
        onComplete: (Boolean) -> Unit
    ) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    if (!isAdmin) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Restricted") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                EmptyStateCard(
                    icon = Icons.Default.Shield,
                    title = "Admin Access Required",
                    subtitle = "You are not authorized to view moderation reports."
                )
            }
        }
        return
    }

    var selectedStatusFilter by remember { mutableStateOf("all") }
    var editingReport by remember { mutableStateOf<UserReport?>(null) }
    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                        Text("Admin Report Moderation")
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh reports")
                    }
                }
            )
        },
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val allReports = (reportsState as? UiState.Success)?.data ?: emptyList()
            val pendingCount = allReports.count { it.status == "pending" }
            val reviewedCount = allReports.count { it.status == "reviewed" }
            val resolvedCount = allReports.count { it.status == "resolved" }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "all" to "All (${allReports.size})",
                    "pending" to "Pending ($pendingCount)",
                    "reviewed" to "Reviewed ($reviewedCount)",
                    "resolved" to "Resolved ($resolvedCount)"
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = selectedStatusFilter == key,
                        onClick = { selectedStatusFilter = key },
                        label = { Text(label) }
                    )
                }
            }

            when (reportsState) {
                is UiState.Loading -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
                is UiState.Error -> {
                    Column(modifier = Modifier.padding(16.dp)) {
                        EmptyStateCard(
                            icon = Icons.Default.Shield,
                            title = "Could Not Load Reports",
                            subtitle = reportsState.message
                        )
                    }
                }
                is UiState.Success -> {
                    val filtered = if (selectedStatusFilter == "all") {
                        allReports
                    } else {
                        allReports.filter { it.status == selectedStatusFilter }
                    }
                    if (filtered.isEmpty()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            EmptyStateCard(
                                icon = Icons.Default.Flag,
                                title = "No Reports",
                                subtitle = "No reports match this filter."
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filtered, key = { it.reportId.ifBlank { it.id } }) { report ->
                                val snap = report.reportedProfileSnapshot
                                val reportedName = (snap["displayName"] as? String)?.ifBlank { "Member" } ?: "Member"
                                val reportedTag = (snap["userIdTag"] as? String).orEmpty()
                                val reportedAge = (snap["age"] as? Number)?.toLong()
                                val timestampText = report.createdAt?.toDate()?.let { dateFormatter.format(it) } ?: "Just now"

                                BeetrootCard {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = if (reportedAge != null) "$reportedName, $reportedAge" else reportedName,
                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = buildString {
                                                        if (reportedTag.isNotBlank()) append("$reportedTag • ")
                                                        append("UID: ${report.reportedUserId}")
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = when (report.status) {
                                                    "resolved" -> Color(0xFF2E7D32).copy(alpha = 0.22f)
                                                    "reviewed" -> Color(0xFFFFA000).copy(alpha = 0.22f)
                                                    else -> MaterialTheme.colorScheme.errorContainer
                                                }
                                            ) {
                                                Text(
                                                    text = report.status.uppercase(),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = when (report.status) {
                                                        "resolved" -> Color(0xFF66BB6A)
                                                        "reviewed" -> Color(0xFFFFCA28)
                                                        else -> MaterialTheme.colorScheme.error
                                                    },
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                                        ) {
                                            Text(
                                                text = "Reason: ${report.reportReason}",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }

                                        if (report.optionalDescription.isNotBlank()) {
                                            Text(
                                                text = "\"${report.optionalDescription}\"",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }

                                        Text(
                                            text = "Reported: $timestampText • Action: ${report.adminAction}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )

                                        if (report.adminNotes.isNotBlank()) {
                                            Text(
                                                text = "Admin Notes: ${report.adminNotes}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.tertiary
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (report.status == "pending") {
                                                OutlinedButton(
                                                    onClick = {
                                                        onModerateReport(
                                                            report.reportId.ifBlank { report.id },
                                                            "reviewed",
                                                            report.adminAction,
                                                            report.adminNotes,
                                                            report.reportedUserId
                                                        ) {}
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text("Mark Reviewed")
                                                }
                                            }
                                            Button(
                                                onClick = { editingReport = report },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("Take Action")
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
    }

    if (editingReport != null) {
        val target = editingReport!!
        var statusChoice by remember(target.id) { mutableStateOf(target.status) }
        var actionChoice by remember(target.id) { mutableStateOf(target.adminAction) }
        var notesInput by remember(target.id) { mutableStateOf(target.adminNotes) }
        var isSaving by remember(target.id) { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!isSaving) editingReport = null },
            title = { Text("Moderate Report") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Status",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("pending", "reviewed", "resolved").forEach { st ->
                            FilterChip(
                                selected = statusChoice == st,
                                onClick = { statusChoice = st },
                                label = { Text(st.replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }

                    Text(
                        text = "Action on Reported User",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("none", "warned", "suspended", "banned", "dismissed").forEach { act ->
                            FilterChip(
                                selected = actionChoice == act,
                                onClick = {
                                    actionChoice = act
                                    if (act in listOf("suspended", "banned", "dismissed")) {
                                        statusChoice = "resolved"
                                    }
                                },
                                label = { Text(act.replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = notesInput,
                        onValueChange = { if (it.length <= 1000) notesInput = it },
                        label = { Text("Internal Admin Notes") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isSaving,
                    onClick = {
                        isSaving = true
                        onModerateReport(
                            target.reportId.ifBlank { target.id },
                            statusChoice,
                            actionChoice,
                            notesInput,
                            target.reportedUserId
                        ) { ok ->
                            isSaving = false
                            if (ok) editingReport = null
                        }
                    },
                    colors = if (actionChoice == "banned" || actionChoice == "suspended") {
                        ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    } else {
                        ButtonDefaults.buttonColors()
                    }
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Text("Save Action")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isSaving,
                    onClick = { editingReport = null }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}
