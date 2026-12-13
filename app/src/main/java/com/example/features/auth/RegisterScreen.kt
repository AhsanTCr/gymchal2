package com.example.features.auth

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.config.AppConfig
import com.example.ui.components.ApexSubScreenTopBar
import com.example.ui.components.MemberAvatar
import com.example.ui.components.PrimaryAthleticButton
import com.example.ui.theme.LocalGymSemanticColors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(
    viewModel: AuthViewModel,
    isAuthenticatedOnboarding: Boolean = false,
    onRegistrationSuccess: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.registerState.collectAsStateWithLifecycle()
    val semantic = LocalGymSemanticColors.current
    val context = LocalContext.current

    BackHandler(enabled = !isAuthenticatedOnboarding || state.currentStep != RegisterStep.DETAILS) {
        if (!viewModel.goBackRegisterStep() && !isAuthenticatedOnboarding) {
            onNavigateBack()
        }
    }

    var revealStep by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        for (step in 1..4) {
            revealStep = step
            delay(100)
        }
    }

    var showDatePicker by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> viewModel.setRegisterAvatar(uri?.toString()) }
    )

    val formattedJoinDate = remember(state.joiningDateMillis) {
        SimpleDateFormat("EEE, MMM dd, yyyy", Locale.US).format(Date(state.joiningDateMillis))
    }

    val studioBackdrop = Brush.verticalGradient(
        listOf(
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.surfaceContainerLow,
            MaterialTheme.colorScheme.background
        )
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(studioBackdrop)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp)
        ) {
            ApexSubScreenTopBar(
                title = when (state.currentStep) {
                    RegisterStep.DETAILS -> "New Member"
                    RegisterStep.SELECT_GYM -> stringResource(R.string.onboarding_tap_gym_title)
                    RegisterStep.JOINING_DATE -> stringResource(R.string.onboarding_joining_date_title)
                },
                subtitle = when (state.currentStep) {
                    RegisterStep.DETAILS -> "Step 1 of 3 • Personal Details"
                    RegisterStep.SELECT_GYM -> "Step 2 of 3 • Club Verification"
                    RegisterStep.JOINING_DATE -> "Step 3 of 3 • Start Date"
                },
                onBackClick = {
                    if (!viewModel.goBackRegisterStep()) {
                        if (isAuthenticatedOnboarding) {
                            viewModel.signOut(context)
                        } else {
                            onNavigateBack()
                        }
                    }
                }
            )

            // Labeled 3-step athletic progress strip
            val stepLabels = listOf("1. Details", "2. Club", "3. Start")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RegisterStep.entries.forEachIndexed { index, _ ->
                    val completedOrActive = index <= state.currentStep.ordinal
                    val isCurrent = index == state.currentStep.ordinal
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .background(
                                    brush = if (completedOrActive) {
                                        Brush.horizontalGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.primary,
                                                semantic.infoCyan
                                            )
                                        )
                                    } else {
                                        Brush.horizontalGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.outlineVariant,
                                                MaterialTheme.colorScheme.outlineVariant
                                            )
                                        )
                                    },
                                    shape = CircleShape
                                )
                        )
                        Text(
                            text = stepLabels.getOrElse(index) { "" },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (completedOrActive) semantic.infoCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            AnimatedContent(
                targetState = state.currentStep,
                transitionSpec = {
                    val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                    (slideInHorizontally(tween(240)) { (it / 3) * dir } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(200)) { -(it / 3) * dir } + fadeOut(tween(180)))
                },
                label = "register_step_transition"
            ) { step ->
                when (step) {
                    RegisterStep.DETAILS -> {
                        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                            AnimatedVisibility(
                                visible = revealStep >= 1,
                                enter = fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 5 }
                            ) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(22.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    tonalElevation = 2.dp,
                                    shadowElevation = 3.dp,
                                    border = BorderStroke(1.dp, semantic.infoCyan.copy(alpha = 0.3f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.BottomEnd) {
                                            MemberAvatar(
                                                fullName = state.fullName.ifBlank { "Member" },
                                                avatarUri = state.selectedAvatarUri,
                                                size = 68.dp,
                                                borderColor = MaterialTheme.colorScheme.primary
                                            )
                                            Surface(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .testTag("register_pick_photo_button"),
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.primary,
                                                onClick = {
                                                    photoPickerLauncher.launch(
                                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                    )
                                                }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.AddAPhoto,
                                                        contentDescription = "Select profile picture",
                                                        tint = MaterialTheme.colorScheme.onPrimary,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Photo",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = if (state.selectedAvatarUri == null) "Choose Photo" else "Change Photo",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier
                                                    .clickable {
                                                        photoPickerLauncher.launch(
                                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                        )
                                                    }
                                                    .padding(vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            AnimatedVisibility(
                                visible = revealStep >= 2,
                                enter = fadeIn(tween(280)) + slideInVertically(tween(280)) { it / 5 }
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 1.dp,
                                    shadowElevation = 2.dp,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(18.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = state.fullName,
                                            onValueChange = { viewModel.updateRegisterField(fullName = it) },
                                            label = { Text("Full Name") },
                                            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("register_fullname_input"),
                                            shape = MaterialTheme.shapes.small
                                        )

                                        OutlinedTextField(
                                            value = state.phone,
                                            onValueChange = { viewModel.updateRegisterField(phone = it) },
                                            label = { Text("Phone (Optional)") },
                                            leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("register_phone_input"),
                                            shape = MaterialTheme.shapes.small
                                        )

                                        if (state.email.isNotBlank()) {
                                            OutlinedTextField(
                                                value = state.email,
                                                onValueChange = { viewModel.updateRegisterField(email = it) },
                                                label = { Text("Email") },
                                                leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                                                readOnly = isAuthenticatedOnboarding,
                                                singleLine = true,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("register_email_input"),
                                                shape = MaterialTheme.shapes.small
                                            )
                                        }

                                        AnimatedVisibility(
                                            visible = revealStep >= 3,
                                            enter = fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 4 }
                                        ) {
                                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                                OutlinedTextField(
                                                    value = state.fitnessGoal,
                                                    onValueChange = { viewModel.updateRegisterField(fitnessGoal = it) },
                                                    label = { Text("Goal") },
                                                    leadingIcon = { Icon(Icons.Rounded.FitnessCenter, contentDescription = null) },
                                                    singleLine = true,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("register_goal_input"),
                                                    shape = MaterialTheme.shapes.small
                                                )

                                                OutlinedTextField(
                                                    value = state.referralCode,
                                                    onValueChange = { viewModel.updateRegisterField(referralCode = it) },
                                                    label = { Text("Referral Code (Optional)") },
                                                    placeholder = { Text("GP-REF-1042") },
                                                    leadingIcon = { Icon(Icons.Rounded.CardGiftcard, contentDescription = null) },
                                                    singleLine = true,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("register_referral_input"),
                                                    shape = MaterialTheme.shapes.small
                                                )
                                            }
                                        }

                                        RegisterErrorBanner(state.errorMessage)

                                        Spacer(modifier = Modifier.height(4.dp))

                                        AnimatedVisibility(
                                            visible = revealStep >= 4,
                                            enter = fadeIn(tween(260))
                                        ) {
                                            PrimaryAthleticButton(
                                                text = "Continue",
                                                testTag = "register_next_gym_button",
                                                onClick = { viewModel.proceedToGymSelection() }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    RegisterStep.SELECT_GYM -> {
                        val isWaliSelected = state.selectedGymName == AppConfig.DEFAULT_CLUB_BRAND_NAME
                        Column(
                            modifier = Modifier.padding(horizontal = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.onboarding_tap_gym_title),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Select your training club below and enter your club verification code.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    // Interactive Wali & Sons Card
                                    Surface(
                                        onClick = { viewModel.selectGym(AppConfig.DEFAULT_CLUB_BRAND_NAME) },
                                        shape = RoundedCornerShape(18.dp),
                                        color = if (isWaliSelected) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        },
                                        border = BorderStroke(
                                            width = if (isWaliSelected) 2.dp else 1.dp,
                                            color = if (isWaliSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant
                                            }
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("register_gym_wali_sons_card")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(16.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = if (isWaliSelected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                                },
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.FitnessCenter,
                                                        contentDescription = null,
                                                        tint = if (isWaliSelected) {
                                                            MaterialTheme.colorScheme.onPrimary
                                                        } else {
                                                            MaterialTheme.colorScheme.primary
                                                        }
                                                    )
                                                }
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = stringResource(R.string.club_wali_and_sons),
                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.LocationOn,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                    Text(
                                                        text = "Verified Member Club • Code Required",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            if (isWaliSelected) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = "Selected",
                                                    tint = semantic.activeGreen
                                                )
                                            }
                                        }
                                    }

                                    // Club verification code input (required once Wali & Sons is tapped)
                                    AnimatedVisibility(
                                        visible = isWaliSelected,
                                        enter = fadeIn(tween(200)) + expandVertically(),
                                        exit = fadeOut(tween(160)) + shrinkVertically()
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            OutlinedTextField(
                                                value = state.gymAccessCode,
                                                onValueChange = viewModel::updateGymAccessCode,
                                                label = { Text(stringResource(R.string.onboarding_gym_code_label)) },
                                                placeholder = { Text(stringResource(R.string.onboarding_gym_code_hint)) },
                                                leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("register_gym_code_input"),
                                                shape = MaterialTheme.shapes.small
                                            )
                                            Text(
                                                text = "Ask reception or your trainer at ${AppConfig.DEFAULT_CLUB_BRAND_NAME} for the 6-digit gym code.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    RegisterErrorBanner(state.errorMessage)

                                    PrimaryAthleticButton(
                                        text = "Continue",
                                        testTag = "register_confirm_gym_button",
                                        onClick = { viewModel.proceedToJoiningDate() }
                                    )
                                }
                            }
                        }
                    }

                    RegisterStep.JOINING_DATE -> {
                        Column(
                            modifier = Modifier.padding(horizontal = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.onboarding_joining_date_title),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Pick your joining / start date at ${state.selectedGymName.ifBlank { AppConfig.DEFAULT_CLUB_BRAND_NAME }}.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    // Quick presets
                                    val todayMs = remember { System.currentTimeMillis() }
                                    val yesterdayMs = remember {
                                        Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }.timeInMillis
                                    }
                                    val monthStartMs = remember {
                                        Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 1) }.timeInMillis
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf(
                                            "Today" to todayMs,
                                            "Yesterday" to yesterdayMs,
                                            "1st of Month" to monthStartMs
                                        ).forEach { (label, presetMs) ->
                                            val isClose = kotlin.math.abs(state.joiningDateMillis - presetMs) < 3_600_000L
                                            FilterChip(
                                                selected = isClose,
                                                onClick = { viewModel.updateJoiningDate(presetMs) },
                                                label = { Text(label) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                                                )
                                            )
                                        }
                                    }

                                    Surface(
                                        onClick = { showDatePicker = true },
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("register_joining_date_card")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(16.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.CalendarMonth,
                                                contentDescription = "Select joining date",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Joining Date",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = formattedJoinDate,
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            Text(
                                                text = "Change",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = semantic.activeGreenContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = "Club: ${state.selectedGymName.ifBlank { AppConfig.DEFAULT_CLUB_BRAND_NAME }}",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = semantic.activeGreen
                                            )
                                            Text(
                                                text = "Verified member setup ready to save.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    RegisterErrorBanner(state.errorMessage)

                                    if (state.isSubmitting) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                                            Spacer(modifier = Modifier.size(10.dp))
                                            Text("Creating Account...")
                                        }
                                    } else {
                                        PrimaryAthleticButton(
                                            text = stringResource(R.string.onboarding_complete_setup),
                                            testTag = "register_submit_button",
                                            onClick = { viewModel.submitRegistration(context, onRegistrationSuccess) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                if (isAuthenticatedOnboarding) {
                    TextButton(
                        onClick = { viewModel.signOut(context) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("register_switch_account_button")
                    ) {
                        Text(
                            text = "Switch Account",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                } else {
                    TextButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("register_signin_link")
                    ) {
                        Text(
                            text = "Already registered? Sign In",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            RegisterCreatorFooterCard(
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = state.joiningDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { viewModel.updateJoiningDate(it) }
                        showDatePicker = false
                    },
                    modifier = Modifier.testTag("register_date_picker_confirm")
                ) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun RegisterErrorBanner(errorMessage: String?) {
    val semantic = LocalGymSemanticColors.current
    if (!errorMessage.isNullOrBlank()) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = semantic.alertCoralContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = semantic.alertCoral,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

@Composable
private fun RegisterCreatorFooterCard(
    modifier: Modifier = Modifier
) {
    val semantic = LocalGymSemanticColors.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("register_creator_footer"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp,
        border = BorderStroke(
            1.dp,
            Brush.horizontalGradient(
                listOf(
                    semantic.infoCyan.copy(alpha = 0.45f),
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                )
            )
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            semantic.infoCyanContainer.copy(alpha = 0.42f),
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                        )
                    )
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = semantic.infoCyan.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, semantic.infoCyan.copy(alpha = 0.4f)),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = semantic.infoCyan,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "${AppConfig.CREATOR_NAME} • ${AppConfig.CREATOR_HANDLE}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${AppConfig.CREATOR_TAGLINE} • Powered by ${AppConfig.DEFAULT_CLUB_BRAND_NAME}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
