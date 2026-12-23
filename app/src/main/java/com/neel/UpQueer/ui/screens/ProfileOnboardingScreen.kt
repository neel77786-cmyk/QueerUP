package com.neel.UpQueer.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.neel.UpQueer.R
import com.neel.UpQueer.data.QueerUpConstants
import com.neel.UpQueer.data.buildInitials
import com.neel.UpQueer.data.generateRandomUserTag
import com.neel.UpQueer.data.generateUserTag
import com.neel.UpQueer.ui.QueerUpViewModel
import com.neel.UpQueer.ui.components.BeetrootCard
import com.neel.UpQueer.ui.components.PolicyTab
import com.neel.UpQueer.ui.components.ProfileAvatar
import com.neel.UpQueer.ui.components.TermsAndPolicyDialog
import com.neel.UpQueer.util.ImageUtils
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileOnboardingScreen(
    currentUserId: String,
    defaultDisplayName: String,
    verificationState: QueerUpViewModel.EmailVerificationUiState = QueerUpViewModel.EmailVerificationUiState(),
    isEmailVerified: Boolean = false,
    verifiedEmail: String? = null,
    onVerifyOrSendEmail: () -> Unit = {},
    onCheckVerificationStatus: () -> Unit = {},
    onOpenEmailOtp: () -> Unit = {},
    onSaveProfile: (
        displayName: String,
        age: Int,
        bio: String,
        lookingFor: String,
        playRole: String,
        avatarBase64: String?,
        userIdTag: String,
        height: String,
        bodyType: String,
        gender: String,
        relationshipStatus: String,
        onDone: (Boolean) -> Unit
    ) -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    var generatedUserId by remember(currentUserId) { mutableStateOf(generateUserTag(currentUserId)) }
    var copiedId by remember { mutableStateOf(false) }

    val currentYear = remember { java.util.Calendar.getInstance().get(java.util.Calendar.YEAR) }
    var displayName by remember { mutableStateOf("") }
    var birthYearText by remember { mutableStateOf("") }
    var lookingFor by remember { mutableStateOf("") }
    var playRole by remember { mutableStateOf<String?>(null) }
    var height by remember { mutableStateOf("") }
    var bodyType by remember { mutableStateOf<String?>(null) }
    var gender by remember { mutableStateOf<String?>(null) }
    var relationshipStatus by remember { mutableStateOf<String?>(null) }
    var bio by remember { mutableStateOf("") }
    var avatarBase64 by remember { mutableStateOf<String?>(null) }

    var acceptedTerms by remember { mutableStateOf(false) }
    var activePolicyTab by remember { mutableStateOf<PolicyTab?>(null) }

    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showMissingHighlights by remember { mutableStateOf(false) }
    var avatarWarning by remember { mutableStateOf<String?>(null) }
    var isCheckingAvatar by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    val warningYellow = Color(0xFFFFD600)
    val parsedYearForValidation = birthYearText.toIntOrNull() ?: 0
    val computedAgeForValidation = if (parsedYearForValidation in 1900..currentYear) currentYear - parsedYearForValidation else 0
    val isNameMissing = showMissingHighlights && displayName.trim().isEmpty()
    val isBirthYearMissing = showMissingHighlights && (birthYearText.length != 4 || computedAgeForValidation < 18 || computedAgeForValidation > 99)
    val isRoleMissing = showMissingHighlights && playRole == null
    val isHeightMissing = showMissingHighlights && height.trim().isEmpty()
    val isBodyTypeMissing = showMissingHighlights && bodyType == null
    val isGenderMissing = showMissingHighlights && gender == null
    val isRelationshipMissing = showMissingHighlights && relationshipStatus == null
    val isLookingForMissing = showMissingHighlights && lookingFor.isEmpty()
    val isBioMissing = showMissingHighlights && bio.trim().isEmpty()
    val isTermsMissing = showMissingHighlights && !acceptedTerms

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                avatarWarning = null
                isCheckingAvatar = true
                val encoded = ImageUtils.encodeUriToBase64Jpeg(context, uri, maxDimension = 512, quality = 75)
                if (encoded != null) {
                    val (isSafe, reason) = com.neel.UpQueer.auth.VercelOtpService.checkProfileAvatar(encoded)
                    if (isSafe) {
                        avatarBase64 = encoded
                    } else {
                        avatarWarning = reason ?: "⚠ Nude or explicit photos are not allowed. Please upload another photo."
                    }
                } else {
                    errorMsg = "Could not load selected photo."
                }
                isCheckingAvatar = false
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        BeetrootCard(
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(68.dp)
                            .clickable {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .testTag("onboarding_avatar_picker")
                    ) {
                        ProfileAvatar(
                            initials = buildInitials(displayName),
                            gradientIndex = abs(currentUserId.hashCode()) % 7,
                            avatarBase64 = avatarBase64,
                            online = if (avatarWarning == null) true else null,
                            size = 68.dp
                        )
                        if (avatarWarning != null) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(CircleShape)
                                    .background(Color.Red.copy(alpha = 0.55f))
                                    .border(2.dp, Color(0xFFFF5252), CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Block,
                                    contentDescription = "Photo banned",
                                    tint = Color.White,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.onboarding_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.onboarding_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isCheckingAvatar,
                            modifier = Modifier.testTag("onboarding_upload_photo_button")
                        ) {
                            if (isCheckingAvatar) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Checking...")
                            } else {
                                Icon(
                                    imageVector = Icons.Default.AddAPhoto,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (avatarBase64 == null) "Add Photo" else "Change Photo")
                            }
                        }
                        if (avatarWarning != null) {
                            Text(
                                text = avatarWarning!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }
                }

                // Generated User ID Card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Badge,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    text = "GENERATED USER ID",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = generatedUserId,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.testTag("onboarding_generated_user_id")
                                )
                                if (copiedId) {
                                    Text(
                                        text = "Copied to clipboard",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    generatedUserId = generateRandomUserTag()
                                    copiedId = false
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("onboarding_regenerate_id_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Generate new User ID",
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                            }
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(generatedUserId))
                                    copiedId = true
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("onboarding_copy_id_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "Copy User ID"
                                )
                            }
                        }
                    }
                }

                // Name & Age
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { if (it.length <= 24) displayName = it },
                        label = { Text("Display Name") },
                        placeholder = { Text("e.g. Aarav") },
                        singleLine = true,
                        colors = if (isNameMissing) {
                            OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = warningYellow,
                                unfocusedBorderColor = warningYellow,
                                focusedLabelColor = warningYellow,
                                unfocusedLabelColor = warningYellow
                            )
                        } else {
                            OutlinedTextFieldDefaults.colors()
                        },
                        modifier = Modifier
                            .weight(1.7f)
                            .testTag("onboarding_name_input")
                    )

                    val parsedBirthYear = birthYearText.toIntOrNull() ?: 0
                    val computedAge = if (parsedBirthYear in 1900..currentYear) currentYear - parsedBirthYear else 0
                    OutlinedTextField(
                        value = birthYearText,
                        onValueChange = { input ->
                            val digits = input.filter { it.isDigit() }.take(4)
                            birthYearText = digits
                        },
                        label = { Text("Birth Year") },
                        placeholder = { Text("e.g. 1998") },
                        supportingText = if (birthYearText.length == 4 && computedAge in 18..99) {
                            { Text("Age: $computedAge yrs") }
                        } else null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = if (isBirthYearMissing) {
                            OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = warningYellow,
                                unfocusedBorderColor = warningYellow,
                                focusedLabelColor = warningYellow,
                                unfocusedLabelColor = warningYellow
                            )
                        } else {
                            OutlinedTextFieldDefaults.colors()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("onboarding_age_input")
                    )
                }

                // Role Play Selection
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Role Play",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isRoleMissing) warningYellow else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = if (isRoleMissing) {
                            Modifier
                                .fillMaxWidth()
                                .border(1.5.dp, warningYellow, RoundedCornerShape(12.dp))
                                .padding(8.dp)
                        } else {
                            Modifier.fillMaxWidth()
                        }
                    ) {
                        QueerUpConstants.PLAY_ROLE_OPTIONS.forEach { option ->
                            val label = option.ifEmpty { "Prefer not to say" }
                            FilterChip(
                                selected = playRole == option,
                                onClick = { playRole = option },
                                label = { Text(label) },
                                modifier = Modifier.testTag(
                                    "onboarding_role_${label.lowercase().replace(" ", "_")}"
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = height,
                        onValueChange = { if (it.length <= 20) height = it },
                        label = { Text("Height (e.g. 167 cm)") },
                        singleLine = true,
                        colors = if (isHeightMissing) {
                            OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = warningYellow,
                                unfocusedBorderColor = warningYellow,
                                focusedLabelColor = warningYellow,
                                unfocusedLabelColor = warningYellow
                            )
                        } else {
                            OutlinedTextFieldDefaults.colors()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Body Type",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isBodyTypeMissing) warningYellow else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = if (isBodyTypeMissing) {
                            Modifier
                                .fillMaxWidth()
                                .border(1.5.dp, warningYellow, RoundedCornerShape(12.dp))
                                .padding(8.dp)
                        } else {
                            Modifier.fillMaxWidth()
                        }
                    ) {
                        QueerUpConstants.BODY_TYPE_OPTIONS.forEach { option ->
                            FilterChip(
                                selected = bodyType == option,
                                onClick = { bodyType = option },
                                label = { Text(option.ifEmpty { "None" }) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Gender",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isGenderMissing) warningYellow else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = if (isGenderMissing) {
                            Modifier
                                .fillMaxWidth()
                                .border(1.5.dp, warningYellow, RoundedCornerShape(12.dp))
                                .padding(8.dp)
                        } else {
                            Modifier.fillMaxWidth()
                        }
                    ) {
                        QueerUpConstants.GENDER_OPTIONS.forEach { option ->
                            FilterChip(
                                selected = gender == option,
                                onClick = { gender = option },
                                label = { Text(option.ifEmpty { "None" }) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Relationship Status",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isRelationshipMissing) warningYellow else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = if (isRelationshipMissing) {
                            Modifier
                                .fillMaxWidth()
                                .border(1.5.dp, warningYellow, RoundedCornerShape(12.dp))
                                .padding(8.dp)
                        } else {
                            Modifier.fillMaxWidth()
                        }
                    ) {
                        QueerUpConstants.RELATIONSHIP_OPTIONS.forEach { option ->
                            FilterChip(
                                selected = relationshipStatus == option,
                                onClick = { relationshipStatus = option },
                                label = { Text(option.ifEmpty { "None" }) }
                            )
                        }
                    }
                }

                // Looking For Selection
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Looking For",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isLookingForMissing) warningYellow else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = if (isLookingForMissing) {
                            Modifier
                                .fillMaxWidth()
                                .border(1.5.dp, warningYellow, RoundedCornerShape(12.dp))
                                .padding(8.dp)
                        } else {
                            Modifier.fillMaxWidth()
                        }
                    ) {
                        QueerUpConstants.LOOKING_FOR_OPTIONS.forEach { option ->
                            FilterChip(
                                selected = lookingFor == option,
                                onClick = { lookingFor = option },
                                label = { Text(option) },
                                modifier = Modifier.testTag("onboarding_intent_${option.lowercase().replace(" ", "_")}")
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = bio,
                    onValueChange = { if (it.length <= 160) bio = it },
                    label = { Text("Short Bio") },
                    placeholder = { Text("Tell nearby people a little about yourself...") },
                    minLines = 2,
                    maxLines = 3,
                    colors = if (isBioMissing) {
                        OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = warningYellow,
                            unfocusedBorderColor = warningYellow,
                            focusedLabelColor = warningYellow,
                            unfocusedLabelColor = warningYellow
                        )
                    } else {
                        OutlinedTextFieldDefaults.colors()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_bio_input")
                )

                // Inline Firebase Email Verification Section
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(
                        1.dp,
                        if (isEmailVerified) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)
                        else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (isEmailVerified) Icons.Default.Verified else Icons.Default.MarkEmailRead,
                                    contentDescription = null,
                                    tint = if (isEmailVerified) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = if (isEmailVerified) "Email Verified" else "Email Verification",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isEmailVerified && !verifiedEmail.isNullOrBlank()) {
                                            verifiedEmail
                                        } else {
                                            verificationState.targetEmail.ifBlank {
                                                "Verify your signed-in email via Firebase Auth"
                                            }
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isEmailVerified) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            TextButton(
                                onClick = onOpenEmailOtp,
                                modifier = Modifier.testTag("onboarding_verify_email_button")
                            ) {
                                Text(if (isEmailVerified) "View" else "Full View")
                            }
                        }

                        if (!isEmailVerified) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onVerifyOrSendEmail,
                                    enabled = !verificationState.isBusy &&
                                        verificationState.cooldownSeconds == 0,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("onboarding_send_verification_button")
                                ) {
                                    if (verificationState.isBusy) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Checking...")
                                    } else if (verificationState.cooldownSeconds > 0) {
                                        Text("Resend (${verificationState.cooldownSeconds}s)")
                                    } else {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (verificationState.verificationSent) "Resend Link" else "Verify Email")
                                    }
                                }

                                OutlinedButton(
                                    onClick = onCheckVerificationStatus,
                                    enabled = !verificationState.isBusy,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("onboarding_check_verification_button")
                                ) {
                                    Text("Check Status")
                                }
                            }

                            if (!verificationState.errorMessage.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = verificationState.errorMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            } else if (!verificationState.successMessage.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = verificationState.successMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Terms & Conditions & Privacy Policy Acceptance
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(if (isTermsMissing) 1.5.dp else 1.dp, if (isTermsMissing) warningYellow else MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { acceptedTerms = !acceptedTerms }
                        ) {
                            Checkbox(
                                checked = acceptedTerms,
                                onCheckedChange = { acceptedTerms = it },
                                modifier = Modifier.testTag("onboarding_age_checkbox")
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "I confirm I am 18+ and accept QueerUp's Terms & Conditions and Privacy Policy.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Gavel,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(15.dp)
                            )
                            TextButton(
                                onClick = { activePolicyTab = PolicyTab.TERMS },
                                modifier = Modifier.testTag("onboarding_terms_link")
                            ) {
                                Text("Terms & Conditions")
                            }
                            TextButton(
                                onClick = { activePolicyTab = PolicyTab.PRIVACY },
                                modifier = Modifier.testTag("onboarding_privacy_link")
                            ) {
                                Text("Privacy Policy")
                            }
                        }
                    }
                }

                if (errorMsg != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = warningYellow.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, warningYellow),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMsg ?: "",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = warningYellow,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        val trimmedName = displayName.trim()
                        val birthYear = birthYearText.toIntOrNull() ?: 0
                        val age = if (birthYear in 1900..currentYear) currentYear - birthYear else 0
                        val trimmedHeight = height.trim()
                        val trimmedBio = bio.trim()
                        showMissingHighlights = true
                        when {
                            trimmedName.isEmpty() -> errorMsg = "Please enter your display name."
                            birthYearText.length != 4 || age < 18 || age > 99 -> errorMsg = "Please enter a valid 4-digit birth year (age 18-99)."
                            playRole == null -> errorMsg = "Please select your Role Play."
                            trimmedHeight.isEmpty() -> errorMsg = "Please enter your height."
                            bodyType == null -> errorMsg = "Please select your Body Type."
                            gender == null -> errorMsg = "Please select your Gender."
                            relationshipStatus == null -> errorMsg = "Please select your Relationship Status."
                            lookingFor.isEmpty() -> errorMsg = "Please select what you are Looking For."
                            trimmedBio.isEmpty() -> errorMsg = "Please enter your short bio."
                            !acceptedTerms -> errorMsg = "Please confirm you are 18+ and accept the Terms & Conditions."
                            else -> {
                                showMissingHighlights = false
                                errorMsg = null
                                isSaving = true
                                onSaveProfile(
                                    trimmedName,
                                    age,
                                    trimmedBio,
                                    lookingFor,
                                    playRole.orEmpty(),
                                    avatarBase64,
                                    generatedUserId,
                                    trimmedHeight,
                                    bodyType.orEmpty(),
                                    gender.orEmpty(),
                                    relationshipStatus.orEmpty()
                                ) { ok ->
                                    isSaving = false
                                    if (!ok) errorMsg = "Could not create account. Please try again."
                                }
                            }
                        }
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("onboarding_submit_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Create Account & Enter QueerUp")
                    }
                }

                OutlinedButton(
                    onClick = onSignOutClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_signout_button")
                ) {
                    Text("Switch Google Account")
                }
            }
        }
    }

    activePolicyTab?.let { tab ->
        TermsAndPolicyDialog(
            initialTab = tab,
            onAccept = { acceptedTerms = true },
            onDismiss = { activePolicyTab = null }
        )
    }
}
