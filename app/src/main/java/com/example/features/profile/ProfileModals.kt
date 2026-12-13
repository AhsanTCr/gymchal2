package com.example.features.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.models.AttendanceRecord
import com.example.models.MemberProfile
import com.example.ui.components.StudioModalSurface
import com.example.ui.theme.LocalGymSemanticColors
import com.example.utils.ValidationUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StyledEditProfileDialog(
    member: MemberProfile,
    isSaving: Boolean,
    onSave: (
        fullName: String,
        handle: String,
        bio: String,
        phone: String,
        fitnessGoal: String,
        onValidationError: (String) -> Unit
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current

    var draftName by remember(member.fullName) { mutableStateOf(member.fullName) }
    var draftHandle by remember(member.handle) { mutableStateOf(member.handle) }
    var draftBio by remember(member.bio) { mutableStateOf(member.bio) }
    var draftPhone by remember(member.phone) {
        mutableStateOf(if (member.phone == "Not added") "" else member.phone)
    }
    var draftGoal by remember(member.fitnessGoal) { mutableStateOf(member.fitnessGoal) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val quickGoals = remember {
        listOf("Strength & 140g Protein", "Lean Cut", "Hypertrophy", "Endurance")
    }
    val isHandleValid = ValidationUtils.isValidAthleteHandle(draftHandle)

    StudioModalSurface(
        title = "Edit Athlete Profile",
        subtitle = "Identity, handle & personal goal",
        icon = Icons.Rounded.Edit,
        accentColor = MaterialTheme.colorScheme.primary,
        onDismiss = { if (!isSaving) onDismiss() },
        testTag = "edit_profile_dialog"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = draftName,
                onValueChange = {
                    draftName = it.take(80)
                    errorText = null
                },
                label = { Text("Full Name") },
                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_profile_name_input")
            )

            OutlinedTextField(
                value = draftHandle,
                onValueChange = { raw ->
                    draftHandle = raw.removePrefix("@")
                        .lowercase()
                        .filter { it.isLetterOrDigit() || it == '_' }
                        .take(30)
                    errorText = null
                },
                label = { Text("Public @Handle (optional)") },
                prefix = {
                    Text(
                        text = "@",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                leadingIcon = { Icon(Icons.Rounded.AlternateEmail, contentDescription = null) },
                supportingText = {
                    Text(
                        text = if (!isHandleValid && draftHandle.isNotEmpty()) {
                            "Use 2–30 lowercase letters, numbers, or _"
                        } else {
                            "Shown beneath your name on profile"
                        }
                    )
                },
                isError = !isHandleValid && draftHandle.isNotEmpty(),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_profile_handle_input")
            )

            OutlinedTextField(
                value = draftBio,
                onValueChange = {
                    draftBio = it.replace("\n", " ").take(90)
                    errorText = null
                },
                label = { Text("Athlete Bio / Motto (optional)") },
                placeholder = { Text("e.g. 5am compound lifts • consistency first") },
                supportingText = {
                    Text("${draftBio.length}/90")
                },
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_profile_bio_input")
            )

            OutlinedTextField(
                value = draftPhone,
                onValueChange = {
                    draftPhone = it.take(32)
                    errorText = null
                },
                label = { Text("Phone (optional)") },
                leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_profile_phone_input")
            )

            OutlinedTextField(
                value = draftGoal,
                onValueChange = {
                    draftGoal = it.take(140)
                    errorText = null
                },
                label = { Text("Primary Goal") },
                leadingIcon = { Icon(Icons.Rounded.FitnessCenter, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_profile_goal_input")
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                quickGoals.forEach { preset ->
                    FilterChip(
                        selected = draftGoal.equals(preset, ignoreCase = true),
                        onClick = { draftGoal = preset },
                        label = {
                            Text(
                                text = preset,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    )
                }
            }

            if (!errorText.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semantic.alertCoralContainer,
                    border = BorderStroke(1.dp, semantic.alertCoral.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.alertCoral,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isSaving,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("edit_profile_cancel_button"),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Text("Cancel")
            }

            Button(
                onClick = {
                    onSave(draftName, draftHandle, draftBio, draftPhone, draftGoal) { msg ->
                        errorText = msg
                    }
                },
                enabled = !isSaving,
                modifier = Modifier
                    .weight(1.2f)
                    .heightIn(min = 48.dp)
                    .testTag("edit_profile_save_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text("Save Changes", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun StyledAttendanceHistoryDialog(
    records: List<AttendanceRecord>,
    onDismiss: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current

    StudioModalSurface(
        title = stringResource(R.string.profile_training_log),
        subtitle = "${records.size} verified entrance scans",
        icon = Icons.Rounded.History,
        accentColor = MaterialTheme.colorScheme.primary,
        onDismiss = onDismiss,
        testTag = "attendance_history_dialog"
    ) {
        if (records.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FitnessCenter,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = "No sessions logged yet",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Scan the gym entrance QR to start your streak.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                records.take(15).forEach { rec ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = semantic.activeGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rec.dateLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = rec.zoneLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = rec.checkInTime,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("attendance_history_done_button"),
            shape = MaterialTheme.shapes.medium
        ) {
            Text("Done", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun StyledSignOutConfirmDialog(
    email: String,
    onConfirmSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current

    StudioModalSurface(
        title = stringResource(R.string.profile_sign_out_title),
        subtitle = email.ifBlank { "Google Account Session" },
        icon = Icons.AutoMirrored.Rounded.Logout,
        accentColor = semantic.alertCoral,
        onDismiss = onDismiss,
        testTag = "sign_out_confirm_dialog"
    ) {
        Text(
            text = stringResource(R.string.profile_sign_out_message),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("cancel_sign_out_button"),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Text("Stay Signed In")
            }

            Button(
                onClick = onConfirmSignOut,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("confirm_sign_out_button"),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = semantic.alertCoral,
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = stringResource(R.string.profile_sign_out),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun StyledDeleteAccountConfirmDialog(
    email: String,
    deleteState: AccountDeleteUiState,
    onConfirmDelete: () -> Unit,
    onReauthAndDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    var confirmationText by remember { mutableStateOf("") }
    val isDeleting = deleteState is AccountDeleteUiState.Deleting
    val needsReauth = deleteState is AccountDeleteUiState.ReauthRequired
    val isConfirmed = confirmationText.trim().equals("DELETE", ignoreCase = true)

    StudioModalSurface(
        title = stringResource(R.string.profile_delete_account_title),
        subtitle = email.ifBlank { "Permanent Account Removal" },
        icon = Icons.Rounded.DeleteForever,
        accentColor = semantic.alertCoral,
        onDismiss = { if (!isDeleting) onDismiss() },
        testTag = "delete_account_confirm_dialog"
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = semantic.alertCoralContainer,
            border = BorderStroke(1.dp, semantic.alertCoral.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = semantic.alertCoral,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.profile_delete_account_message),
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.alertCoral
                )
            }
        }

        if (needsReauth) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = semantic.warningAmberContainer,
                border = BorderStroke(1.dp, semantic.warningAmber.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "For security, Google requires a fresh sign-in before deleting your account. Tap below to verify with Google and finish deletion.",
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.warningAmber,
                    modifier = Modifier.padding(12.dp)
                )
            }
        } else {
            OutlinedTextField(
                value = confirmationText,
                onValueChange = { confirmationText = it.take(16) },
                label = { Text(stringResource(R.string.profile_delete_account_confirm_hint)) },
                placeholder = { Text("DELETE") },
                singleLine = true,
                enabled = !isDeleting,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("delete_account_confirm_input")
            )
        }

        if (deleteState is AccountDeleteUiState.Error) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = semantic.alertCoralContainer,
                border = BorderStroke(1.dp, semantic.alertCoral.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = deleteState.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.alertCoral,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isDeleting,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("cancel_delete_account_button"),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Text("Cancel")
            }

            Button(
                onClick = { if (needsReauth) onReauthAndDelete() else onConfirmDelete() },
                enabled = !isDeleting && (needsReauth || isConfirmed),
                modifier = Modifier
                    .weight(1.3f)
                    .heightIn(min = 48.dp)
                    .testTag("confirm_delete_account_button"),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = semantic.alertCoral,
                    contentColor = Color.White
                )
            ) {
                if (isDeleting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                } else {
                    Text(
                        text = if (needsReauth) {
                            stringResource(R.string.profile_delete_account_reauth)
                        } else {
                            stringResource(R.string.profile_delete_account)
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
