package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.MascotMood
import com.example.data.attemptAutoSignIn
import com.example.data.onGoogleSignInClicked
import com.example.data.sendPasswordReset
import com.example.data.signInWithEmail
import com.example.data.signUpWithEmail
import com.example.ui.components.MomoMascot
import com.example.ui.theme.ClosetTheme
import kotlinx.coroutines.launch

private val EMAIL_PATTERN = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

private enum class AuthMode {
    SIGN_IN,
    SIGN_UP,
    FORGOT,
    CHECK_EMAIL,
}

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
) {
    val colors = ClosetTheme.colors
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var mode by remember { mutableStateOf(AuthMode.SIGN_IN) }
    var nickname by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var passwordFocused by remember { mutableStateOf(false) }

    var isBusy by remember { mutableStateOf(false) }
    var isGoogleBusy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val anyBusy = isBusy || isGoogleBusy

    BackHandler(enabled = mode != AuthMode.SIGN_IN) {
        mode = AuthMode.SIGN_IN
        errorMessage = null
        passwordFocused = false
    }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope,
        )
    }

    val mascotMood = when {
        mode == AuthMode.CHECK_EMAIL -> MascotMood.HAPPY
        anyBusy -> MascotMood.THINKING
        passwordFocused && (mode == AuthMode.SIGN_IN || mode == AuthMode.SIGN_UP) -> MascotMood.SHY
        else -> MascotMood.IDLE
    }

    fun submitEmailForm() {
        focusManager.clearFocus()
        errorMessage = null
        val trimmedEmail = email.trim()
        if (!EMAIL_PATTERN.matches(trimmedEmail)) {
            errorMessage = "Please enter a valid email address."
            return
        }
        when (mode) {
            AuthMode.SIGN_IN -> {
                if (password.length < 6) {
                    errorMessage = "Password needs at least 6 characters."
                    return
                }
                isBusy = true
                scope.launch {
                    signInWithEmail(trimmedEmail, password)
                        .onSuccess {
                            isBusy = false
                            onAuthSuccess()
                        }
                        .onFailure { err ->
                            isBusy = false
                            errorMessage = err.message ?: "Something went wrong. Please try again."
                        }
                }
            }

            AuthMode.SIGN_UP -> {
                if (password.length < 6) {
                    errorMessage = "Password needs at least 6 characters."
                    return
                }
                isBusy = true
                scope.launch {
                    signUpWithEmail(trimmedEmail, password, nickname)
                        .onSuccess {
                            isBusy = false
                            onAuthSuccess()
                        }
                        .onFailure { err ->
                            isBusy = false
                            errorMessage = err.message ?: "Something went wrong. Please try again."
                        }
                }
            }

            AuthMode.FORGOT -> {
                isBusy = true
                scope.launch {
                    sendPasswordReset(trimmedEmail)
                        .onSuccess {
                            isBusy = false
                            mode = AuthMode.CHECK_EMAIL
                        }
                        .onFailure { err ->
                            isBusy = false
                            errorMessage = err.message ?: "Something went wrong. Please try again."
                        }
                }
            }

            AuthMode.CHECK_EMAIL -> Unit
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.card,
        unfocusedContainerColor = colors.card,
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = colors.inputBorder,
        cursorColor = MaterialTheme.colorScheme.primary,
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            MomoMascot(
                mood = mascotMood,
                size = 104.dp,
                modifier = Modifier.offset(x = (-8).dp),
            )
            Spacer(Modifier.height(16.dp))

            AnimatedContent(
                targetState = mode,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "authHeader",
            ) { currentMode ->
                Column {
                    Text(
                        text = when (currentMode) {
                            AuthMode.SIGN_IN -> "Closet Stylist"
                            AuthMode.SIGN_UP -> "Create your closet"
                            AuthMode.FORGOT -> "Reset password"
                            AuthMode.CHECK_EMAIL -> "Check your email"
                        },
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = when (currentMode) {
                            AuthMode.SIGN_IN -> "Sign in to open your wardrobe."
                            AuthMode.SIGN_UP -> "One account keeps your wardrobe on every device."
                            AuthMode.FORGOT -> "Enter your email and we'll send you a reset link."
                            AuthMode.CHECK_EMAIL -> "We sent a password reset link to ${email.trim()}."
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.mutedForeground,
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            AnimatedVisibility(visible = errorMessage != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = colors.accent,
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = colors.accentForeground,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accentForeground,
                        )
                    }
                }
            }

            if (mode == AuthMode.CHECK_EMAIL) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    color = colors.accent,
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MarkEmailRead,
                            contentDescription = null,
                            tint = colors.accentForeground,
                            modifier = Modifier.size(24.dp),
                        )
                        Text(
                            text = "It can take a minute to arrive. Check your spam folder too.",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accentForeground,
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = {
                        mode = AuthMode.SIGN_IN
                        errorMessage = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                ) {
                    Text("Back to sign in", style = MaterialTheme.typography.titleSmall)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    if (mode == AuthMode.SIGN_UP) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "What should we call you?",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            OutlinedTextField(
                                value = nickname,
                                onValueChange = {
                                    if (it.length <= 30) {
                                        nickname = it
                                        errorMessage = null
                                    }
                                },
                                placeholder = {
                                    Text("A nickname (optional)", color = colors.mutedForeground)
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(24.dp),
                                colors = fieldColors,
                                textStyle = MaterialTheme.typography.bodyLarge,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words,
                                    imeAction = ImeAction.Next,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_nickname_input"),
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Email",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        OutlinedTextField(
                            value = email,
                            onValueChange = {
                                email = it
                                errorMessage = null
                            },
                            placeholder = {
                                Text("you@example.com", color = colors.mutedForeground)
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            colors = fieldColors,
                            textStyle = MaterialTheme.typography.bodyLarge,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = if (mode == AuthMode.FORGOT) ImeAction.Done else ImeAction.Next,
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { if (mode == AuthMode.FORGOT) submitEmailForm() },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_email_input"),
                        )
                    }

                    if (mode == AuthMode.SIGN_IN || mode == AuthMode.SIGN_UP) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Password",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            OutlinedTextField(
                                value = password,
                                onValueChange = {
                                    password = it
                                    errorMessage = null
                                },
                                placeholder = {
                                    Text("At least 6 characters", color = colors.mutedForeground)
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(24.dp),
                                colors = fieldColors,
                                textStyle = MaterialTheme.typography.bodyLarge,
                                visualTransformation = if (passwordVisible) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { passwordVisible = !passwordVisible },
                                        modifier = Modifier.semantics {
                                            contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                        },
                                    ) {
                                        Icon(
                                            imageVector = if (passwordVisible) {
                                                Icons.Rounded.VisibilityOff
                                            } else {
                                                Icons.Rounded.Visibility
                                            },
                                            contentDescription = null,
                                            tint = colors.mutedForeground,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done,
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { submitEmailForm() },
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { passwordFocused = it.isFocused }
                                    .testTag("auth_password_input"),
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    Button(
                        onClick = { submitEmailForm() },
                        enabled = !anyBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.coral,
                            contentColor = colors.coralForeground,
                            disabledContainerColor = colors.coral.copy(alpha = 0.6f),
                            disabledContentColor = colors.coralForeground,
                        ),
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .shadow(
                                elevation = 14.dp,
                                shape = CircleShape,
                                ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
                                spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.38f),
                            )
                            .alpha(if (isBusy) 0.85f else 1f)
                            .testTag("auth_submit_button"),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = colors.coralForeground,
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("One moment…", style = MaterialTheme.typography.titleSmall)
                        } else {
                            Text(
                                text = when (mode) {
                                    AuthMode.SIGN_IN -> "Sign in"
                                    AuthMode.SIGN_UP -> "Create account"
                                    AuthMode.FORGOT -> "Send reset link"
                                    AuthMode.CHECK_EMAIL -> ""
                                },
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                    }
                }

                // Forgot password + mode switch
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (mode == AuthMode.SIGN_IN) {
                        TextButton(
                            onClick = {
                                mode = AuthMode.FORGOT
                                errorMessage = null
                                passwordFocused = false
                            },
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text(
                                text = "Forgot password?",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.mutedForeground,
                            )
                        }
                    }
                    TextButton(
                        onClick = {
                            mode = when (mode) {
                                AuthMode.SIGN_IN -> AuthMode.SIGN_UP
                                AuthMode.SIGN_UP, AuthMode.FORGOT -> AuthMode.SIGN_IN
                                AuthMode.CHECK_EMAIL -> AuthMode.SIGN_IN
                            }
                            errorMessage = null
                            passwordFocused = false
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("auth_mode_switch"),
                    ) {
                        Text(
                            text = when (mode) {
                                AuthMode.SIGN_IN -> "New here? Create an account"
                                AuthMode.SIGN_UP -> "Already have an account? Sign in"
                                AuthMode.FORGOT, AuthMode.CHECK_EMAIL -> "Back to sign in"
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                // Divider + Google Sign-In
                if (mode == AuthMode.SIGN_IN || mode == AuthMode.SIGN_UP) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f), color = colors.border)
                        Text(
                            text = "or",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.mutedForeground,
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f), color = colors.border)
                    }

                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            errorMessage = null
                            isGoogleBusy = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isGoogleBusy = false
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    isGoogleBusy = false
                                    errorMessage = msg
                                },
                                onAuthCancelled = {
                                    isGoogleBusy = false
                                },
                                scope = scope,
                            )
                        },
                        enabled = !anyBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.card,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            disabledContainerColor = colors.card.copy(alpha = 0.6f),
                            disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        ),
                        border = BorderStroke(1.dp, colors.border),
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("google_sign_in_button"),
                    ) {
                        if (isGoogleBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Connecting…", style = MaterialTheme.typography.titleSmall)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Continue with Google", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }
        }
    }
}
