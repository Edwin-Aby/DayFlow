package com.example.ui.screens

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auth.LocalAuthManager
import com.example.ui.components.AmbientLiquidBackdrop
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.bounceScale
import com.example.ui.components.liquidLensBorder
import com.example.ui.components.liquidOpticalSheen
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalDayFlowColors
import kotlinx.coroutines.launch

private enum class SignInMethod(val label: String) {
    PASSWORD("Password"),
    PIN("Quick PIN"),
    RECOVERY("Recovery Key"),
    DEVICE_LOCK("Device Lock")
}

@Composable
fun AuthScreen(
    authManager: LocalAuthManager,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var isCreateMode by rememberSaveable { mutableStateOf(false) }
    var signInMethod by rememberSaveable { mutableStateOf(SignInMethod.PASSWORD) }
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var quickPin by rememberSaveable { mutableStateOf("") }
    var recoveryKeyInput by rememberSaveable { mutableStateOf("") }
    var newResetPassword by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var issuedRecoveryKey by rememberSaveable { mutableStateOf<String?>(null) }
    var hasDeviceUnlockAccount by remember { mutableStateOf(false) }

    LaunchedEffect(authManager) {
        hasDeviceUnlockAccount = authManager.hasDeviceUnlockAccount()
    }

    val keyguardManager = remember(context) {
        context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    }
    val isDeviceSecure = remember(keyguardManager) {
        keyguardManager?.isDeviceSecure == true
    }

    val deviceCredentialLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            isLoading = true
            errorMessage = null
            scope.launch {
                val res = authManager.signInWithDeviceUnlock(username)
                isLoading = false
                res.onSuccess { onAuthSuccess() }
                    .onFailure { err ->
                        errorMessage = err.localizedMessage ?: "Device unlock sign-in failed."
                    }
            }
        } else {
            errorMessage = "Device verification was canceled."
        }
    }

    val submit: () -> Unit = {
        if (!isLoading) {
            focusManager.clearFocus()
            errorMessage = null

            if (!isCreateMode && signInMethod == SignInMethod.DEVICE_LOCK) {
                if (!isDeviceSecure || keyguardManager == null) {
                    errorMessage = "Set a screen lock (PIN, pattern, or biometric) in Android Settings first."
                } else {
                    @Suppress("DEPRECATION")
                    val confirmIntent = keyguardManager.createConfirmDeviceCredentialIntent(
                        "Unlock DayFlow",
                        "Verify your device lock to sign in"
                    )
                    if (confirmIntent != null) {
                        deviceCredentialLauncher.launch(confirmIntent)
                    } else {
                        errorMessage = "Device credential prompt unavailable on this device."
                    }
                }
            } else {
                isLoading = true
                scope.launch {
                    if (isCreateMode) {
                        val regResult = authManager.register(
                            rawUsername = username,
                            rawPassword = password,
                            confirmPassword = confirmPassword,
                            rawQuickPin = quickPin
                        )
                        isLoading = false
                        regResult.onSuccess { created ->
                            issuedRecoveryKey = created.recoveryKey
                        }.onFailure { err ->
                            errorMessage = err.localizedMessage ?: "Could not create account."
                        }
                    } else {
                        val signInResult = when (signInMethod) {
                            SignInMethod.PASSWORD -> authManager.signIn(username, password)
                            SignInMethod.PIN -> authManager.signInWithPin(username, quickPin)
                            SignInMethod.RECOVERY -> authManager.signInWithRecoveryKey(
                                rawUsername = username,
                                rawRecoveryKey = recoveryKeyInput,
                                rawNewPassword = newResetPassword
                            )
                            SignInMethod.DEVICE_LOCK -> authManager.signInWithDeviceUnlock(username)
                        }
                        isLoading = false
                        signInResult.onSuccess {
                            onAuthSuccess()
                        }.onFailure { err ->
                            errorMessage = err.localizedMessage ?: "Authentication failed."
                        }
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surfaceContainerLow
                    )
                )
            )
    ) {
        AmbientLiquidBackdrop(isDarkTheme = isDarkTheme)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .widthIn(max = 540.dp)
                .align(Alignment.Center),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Start
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDarkTheme) 0.72f else 0.85f),
                        shape = RoundedCornerShape(50.dp),
                        border = liquidLensBorder(isDarkTheme = isDarkTheme, accent = MaterialTheme.colorScheme.primary)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    LiquidGlassIconButton(
                        icon = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = if (isDarkTheme) "Switch to Light mode" else "Switch to Dark mode",
                        isDarkTheme = isDarkTheme,
                        onClick = onToggleTheme,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("auth_theme_toggle_button")
                    )
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    text = "Shape your day with clarity.",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = "Plan tasks by category and priority, stay sharp in Focus Mode, and build daily habit streaks.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(16.dp))

                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (isDarkTheme) 0.88f else 0.94f).compositeOver(MaterialTheme.colorScheme.background)
                    ),
                    border = liquidLensBorder(isDarkTheme = isDarkTheme),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_morning_hero),
                        contentDescription = "Sunlit daily planner desk illustration",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(144.dp)
                            .clip(MaterialTheme.shapes.large)
                    )
                }
            }

            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (isDarkTheme) 0.78f else 0.88f).compositeOver(MaterialTheme.colorScheme.background)
                ),
                border = liquidLensBorder(isDarkTheme = isDarkTheme),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidOpticalSheen(isDarkTheme = isDarkTheme)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !isCreateMode,
                            onClick = {
                                if (isCreateMode) {
                                    isCreateMode = false
                                    errorMessage = null
                                }
                            },
                            label = { Text(stringResource(R.string.sign_in)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("mode_sign_in_chip")
                        )
                        FilterChip(
                            selected = isCreateMode,
                            onClick = {
                                if (!isCreateMode) {
                                    isCreateMode = true
                                    errorMessage = null
                                }
                            },
                            label = { Text(stringResource(R.string.create_account)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("mode_create_account_chip")
                        )
                    }

                    AnimatedVisibility(visible = !isCreateMode) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Sign-in method",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SignInMethod.entries.forEach { method ->
                                    FilterChip(
                                        selected = signInMethod == method,
                                        onClick = {
                                            signInMethod = method
                                            errorMessage = null
                                        },
                                        label = { Text(method.label) },
                                        modifier = Modifier.testTag("signin_method_${method.name}")
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = username,
                        onValueChange = {
                            username = it
                            errorMessage = null
                        },
                        label = {
                            Text(
                                if (!isCreateMode && signInMethod == SignInMethod.DEVICE_LOCK) {
                                    "Username (optional if only 1 device-lock account)"
                                } else {
                                    "Username"
                                }
                            )
                        },
                        placeholder = { Text("e.g. demo or alex_planner") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.PersonOutline,
                                contentDescription = null
                            )
                        },
                        singleLine = true,
                        enabled = !isLoading,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Ascii,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("username_input")
                    )

                    if (isCreateMode || signInMethod == SignInMethod.PASSWORD) {
                        OutlinedTextField(
                            value = password,
                            onValueChange = {
                                password = it
                                errorMessage = null
                            },
                            label = { Text("Password") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null
                                )
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = { passwordVisible = !passwordVisible },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = if (passwordVisible) {
                                            Icons.Rounded.VisibilityOff
                                        } else {
                                            Icons.Rounded.Visibility
                                        },
                                        contentDescription = if (passwordVisible) {
                                            "Hide password"
                                        } else {
                                            "Show password"
                                        }
                                    )
                                }
                            },
                            singleLine = true,
                            enabled = !isLoading,
                            visualTransformation = if (passwordVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = if (isCreateMode) ImeAction.Next else ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { focusManager.moveFocus(FocusDirection.Down) },
                                onDone = { submit() }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("password_input")
                        )
                    }

                    AnimatedVisibility(visible = isCreateMode) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = confirmPassword,
                                onValueChange = {
                                    confirmPassword = it
                                    errorMessage = null
                                },
                                label = { Text("Confirm password") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null
                                    )
                                },
                                singleLine = true,
                                enabled = !isLoading,
                                visualTransformation = if (passwordVisible) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Next
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("confirm_password_input")
                            )
                            OutlinedTextField(
                                value = quickPin,
                                onValueChange = { next ->
                                    if (next.length <= 8 && next.all { it.isDigit() }) {
                                        quickPin = next
                                        errorMessage = null
                                    }
                                },
                                label = { Text("Optional Quick PIN (4–8 digits)") },
                                placeholder = { Text("e.g. 2026") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Pin,
                                        contentDescription = null
                                    )
                                },
                                singleLine = true,
                                enabled = !isLoading,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.NumberPassword,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(onDone = { submit() }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("register_pin_input")
                            )
                            Text(
                                text = "Username: 3–24 chars • Password: 6+ chars • A personal Recovery Key is generated automatically.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    AnimatedVisibility(visible = !isCreateMode && signInMethod == SignInMethod.PIN) {
                        OutlinedTextField(
                            value = quickPin,
                            onValueChange = { next ->
                                if (next.length <= 8 && next.all { it.isDigit() }) {
                                    quickPin = next
                                    errorMessage = null
                                }
                            },
                            label = { Text("Quick PIN (4–8 digits)") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Pin,
                                    contentDescription = null
                                )
                            },
                            singleLine = true,
                            enabled = !isLoading,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.NumberPassword,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { submit() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quick_pin_input")
                        )
                    }

                    AnimatedVisibility(visible = !isCreateMode && signInMethod == SignInMethod.RECOVERY) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = recoveryKeyInput,
                                onValueChange = {
                                    recoveryKeyInput = it.uppercase()
                                    errorMessage = null
                                },
                                label = { Text("Recovery Key") },
                                placeholder = { Text("DF-XXXX-XXXX-XXXX") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Key,
                                        contentDescription = null
                                    )
                                },
                                singleLine = true,
                                enabled = !isLoading,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Ascii,
                                    imeAction = ImeAction.Next
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("recovery_key_input")
                            )
                            OutlinedTextField(
                                value = newResetPassword,
                                onValueChange = {
                                    newResetPassword = it
                                    errorMessage = null
                                },
                                label = { Text("Set new password (optional)") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null
                                    )
                                },
                                singleLine = true,
                                enabled = !isLoading,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(onDone = { submit() }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("recovery_new_password_input")
                            )
                        }
                    }

                    AnimatedVisibility(visible = !isCreateMode && signInMethod == SignInMethod.DEVICE_LOCK) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = if (!isDeviceSecure) {
                                        "No Android screen lock detected on this device."
                                    } else if (!hasDeviceUnlockAccount) {
                                        "Sign in once with Password or Quick PIN, then enable Device Lock in Preferences."
                                    } else {
                                        "Use your device biometric, pattern, or screen PIN to unlock DayFlow."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }

                    if (errorMessage != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    val submitInteraction = remember { MutableInteractionSource() }
                    Button(
                        onClick = submit,
                        enabled = !isLoading,
                        interactionSource = submitInteraction,
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .bounceScale(submitInteraction, pressedScale = 0.96f)
                            .minimumInteractiveComponentSize()
                            .testTag("auth_submit_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.5.dp
                            )
                        } else {
                            Text(
                                text = when {
                                    isCreateMode -> stringResource(R.string.create_account)
                                    signInMethod == SignInMethod.DEVICE_LOCK -> "Verify Device Lock"
                                    signInMethod == SignInMethod.PIN -> "Unlock with PIN"
                                    signInMethod == SignInMethod.RECOVERY -> "Sign in with Recovery Key"
                                    else -> stringResource(R.string.sign_in)
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    if (!isCreateMode) {
                        OutlinedButton(
                            onClick = {
                                username = LocalAuthManager.SAMPLE_USERNAME
                                when (signInMethod) {
                                    SignInMethod.PIN -> quickPin = LocalAuthManager.SAMPLE_PIN
                                    SignInMethod.RECOVERY -> recoveryKeyInput = LocalAuthManager.SAMPLE_RECOVERY_KEY
                                    else -> password = LocalAuthManager.SAMPLE_PASSWORD
                                }
                                errorMessage = null
                            },
                            enabled = !isLoading,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("fill_sample_login_button")
                        ) {
                            Text(
                                text = when (signInMethod) {
                                    SignInMethod.PIN -> "Use sample PIN (${LocalAuthManager.SAMPLE_USERNAME} / ${LocalAuthManager.SAMPLE_PIN})"
                                    SignInMethod.RECOVERY -> "Use sample recovery (${LocalAuthManager.SAMPLE_USERNAME})"
                                    else -> "Use sample login (${LocalAuthManager.SAMPLE_USERNAME} / ${LocalAuthManager.SAMPLE_PASSWORD})"
                                },
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    Text(
                        text = if (isCreateMode) {
                            "Already have an account? Switch to Sign in above."
                        } else {
                            "Secured on-device with salted PBKDF2 hashing & 5-attempt lockout protection."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FeatureHighlightRow(
                    icon = Icons.Rounded.CheckCircleOutline,
                    tint = MaterialTheme.colorScheme.primary,
                    title = "Categorized Daily Timeline",
                    subtitle = "Search by #tag or title and filter by Work, Health, or Priority."
                )
                FeatureHighlightRow(
                    icon = Icons.Rounded.NotificationsActive,
                    tint = MaterialTheme.colorScheme.secondary,
                    title = "Focus Sanctuary & Reminders",
                    subtitle = "Dedicated Pomodoro Focus tab, box breathing reset, and timely alerts."
                )
                FeatureHighlightRow(
                    icon = Icons.Rounded.LocalFireDepartment,
                    tint = LocalDayFlowColors.current.streakAmber,
                    title = "Streaks & Flow Rewards",
                    subtitle = "Earn bonus points and celebration badges when exceeding daily goals."
                )
            }
        }
        }
    }

    if (issuedRecoveryKey != null) {
        val keyText = issuedRecoveryKey.orEmpty()
        AlertDialog(
            onDismissRequest = {
                issuedRecoveryKey = null
                onAuthSuccess()
            },
            title = { Text("Save Your Recovery Key") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Keep this one-time key safe. You can use it to sign back in or reset your password if you ever forget it:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = keyText,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        issuedRecoveryKey = null
                        onAuthSuccess()
                    }
                ) {
                    Text("I Saved It")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(keyText))
                    }
                ) {
                    Text("Copy")
                }
            }
        )
    }
}

@Composable
private fun FeatureHighlightRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.14f))
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
