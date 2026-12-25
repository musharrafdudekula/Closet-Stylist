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
import androidx.compose.foundation.layout.isImeVisible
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import com.example.data.OtpApiException
import com.example.data.OtpClient
import com.example.data.attemptAutoSignIn
import com.example.data.isValidOtpCode
import com.example.data.needsEmailVerification
import com.example.data.onGoogleSignInClicked
import com.example.data.reloadAndCheckEmailVerified
import com.example.data.sanitizeOtpInput
import com.example.data.sendPasswordReset
import com.example.data.sendVerificationEmailLink
import com.example.data.signInWithEmail
import com.example.data.signUpWithEmail
import com.example.ui.components.MomoMascot
import com.example.ui.components.OtpCodeInput
import com.example.ui.theme.ClosetTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val EMAIL_PATTERN = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

private enum class AuthMode {
    SIGN_IN,
    SIGN_UP,
    FORGOT,
    CHECK_EMAIL,
    VERIFY_EMAIL,
}

@Composable
fun AuthScreen(
    pendingVerificationEmail: String? = null,
    onAuthSuccess: () -> Unit,
    onEmailVerified: () -> Unit = onAuthSuccess,
    onSignOutPending: () -> Unit = {},
) {
    val colors = ClosetTheme.colors
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    // QA-03: typed text and the current step survive rotation and process death.
    // Passwords and in-flight "busy" flags deliberately stay in plain remember.
    var mode by rememberSaveable {
        mutableStateOf(if (!pendingVerificationEmail.isNullOrBlank()) AuthMode.VERIFY_EMAIL else AuthMode.SIGN_IN)
    }
    var nickname by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf(pendingVerificationEmail.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var passwordFocused by remember { mutableStateOf(false) }

    var otpCode by rememberSaveable { mutableStateOf("") }
    var resendCooldownSec by rememberSaveable { mutableIntStateOf(0) }
    var otpAutoSentForEmail by rememberSaveable { mutableStateOf<String?>(null) }
    var infoBanner by rememberSaveable { mutableStateOf<String?>(null) }
    var linkSent by rememberSaveable { mutableStateOf(false) }
    var useLinkFallback by remember { mutableStateOf(!OtpClient.isConfigured) }

    var isBusy by remember { mutableStateOf(false) }
    // QA-08: field-level errors shown under the field they belong to.
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    val emailFocus = remember { FocusRequester() }
    val passwordFocus = remember { FocusRequester() }
    // QA-11: each step starts clean: password hidden, no leftover field errors.
    LaunchedEffect(mode) {
        passwordVisible = false
        emailError = null
        passwordError = null
    }
    var isGoogleBusy by remember { mutableStateOf(false) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }

    val anyBusy = isBusy || isGoogleBusy

    // Keep UI synced when MainActivity passes an unverified pending user (e.g. on app resume)
    LaunchedEffect(pendingVerificationEmail) {
        if (!pendingVerificationEmail.isNullOrBlank()) {
            email = pendingVerificationEmail
            mode = AuthMode.VERIFY_EMAIL
            errorMessage = null
        }
    }

    // Live 1-second countdown for resend cooldown
    LaunchedEffect(resendCooldownSec) {
        if (resendCooldownSec > 0) {
            delay(1000L)
            resendCooldownSec -= 1
        }
    }

    fun sendOtpCode(isResend: Boolean = false) {
        if (isBusy || resendCooldownSec > 0) return
        errorMessage = null
        infoBanner = null
        isBusy = true
        scope.launch {
            OtpClient.sendOtp()
                .onSuccess { res ->
                    isBusy = false
                    if (res.alreadyVerified) {
                        onEmailVerified()
                    } else {
                        resendCooldownSec = res.cooldownSec.coerceAtLeast(30)
                        infoBanner = if (isResend) {
                            "A new 6-digit code is on its way."
                        } else {
                            "We sent a 6-digit code to ${email.trim()}."
                        }
                    }
                }
                .onFailure { err ->
                    isBusy = false
                    val apiErr = err as? OtpApiException
                    if (apiErr != null && apiErr.cooldownSec > 0) {
                        resendCooldownSec = apiErr.cooldownSec.coerceAtMost(3600)
                    }
                    errorMessage = err.message ?: "Couldn't send the verification code."
                }
        }
    }

    fun verifyOtpCode() {
        focusManager.clearFocus()
        val clean = sanitizeOtpInput(otpCode)
        if (!isValidOtpCode(clean)) {
            errorMessage = "Enter the 6-digit code from your email."
            return
        }
        errorMessage = null
        infoBanner = null
        isBusy = true
        scope.launch {
            OtpClient.verifyOtp(clean)
                .onSuccess {
                    isBusy = false
                    otpCode = ""
                    onEmailVerified()
                }
                .onFailure { err ->
                    isBusy = false
                    errorMessage = err.message ?: "That code didn't match. Try again."
                }
        }
    }

    fun sendVerificationLink() {
        if (isBusy || resendCooldownSec > 0) return
        errorMessage = null
        infoBanner = null
        isBusy = true
        scope.launch {
            sendVerificationEmailLink()
                .onSuccess {
                    isBusy = false
                    linkSent = true
                    resendCooldownSec = 60
                    infoBanner = "Verification link sent to ${email.trim()}. Open it, then tap Continue."
                }
                .onFailure { err ->
                    isBusy = false
                    errorMessage = err.message ?: "Couldn't send the verification email."
                }
        }
    }

    fun checkVerificationLinkStatus() {
        if (isBusy) return
        errorMessage = null
        infoBanner = null
        isBusy = true
        scope.launch {
            reloadAndCheckEmailVerified()
                .onSuccess { verified ->
                    isBusy = false
                    if (verified) {
                        onEmailVerified()
                    } else {
                        errorMessage = "Your email isn't verified yet. Tap the link in your inbox (check spam too), then try again."
                    }
                }
                .onFailure { err ->
                    isBusy = false
                    errorMessage = err.message ?: "Couldn't check verification status."
                }
        }
    }

    // Auto-send OTP once when arriving at VERIFY_EMAIL with the OTP Worker configured
    LaunchedEffect(mode, email, useLinkFallback) {
        val trimmed = email.trim()
        if (
            mode == AuthMode.VERIFY_EMAIL &&
            OtpClient.isConfigured &&
            !useLinkFallback &&
            trimmed.isNotBlank() &&
            otpAutoSentForEmail != trimmed
        ) {
            otpAutoSentForEmail = trimmed
            sendOtpCode(isResend = false)
        }
    }

    BackHandler(enabled = mode != AuthMode.SIGN_IN) {
        if (mode == AuthMode.VERIFY_EMAIL) {
            otpCode = ""
            otpAutoSentForEmail = null
            infoBanner = null
            errorMessage = null
            onSignOutPending()
        }
        mode = AuthMode.SIGN_IN
        errorMessage = null
        infoBanner = null
        passwordFocused = false
    }

    LaunchedEffect(Unit) {
        if (pendingVerificationEmail.isNullOrBlank()) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = onAuthSuccess,
                onUnauthenticated = {},
                scope = scope,
            )
        }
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
        emailError = null
        passwordError = null
        val trimmedEmail = email.trim()
        if (!EMAIL_PATTERN.matches(trimmedEmail)) {
            emailError = "Enter a valid email address."
            runCatching { emailFocus.requestFocus() }
            return
        }
        when (mode) {
            AuthMode.SIGN_IN -> {
                if (password.length < 6) {
                    passwordError = "Password needs at least 6 characters."
                    runCatching { passwordFocus.requestFocus() }
                    return
                }
                isBusy = true
                scope.launch {
                    signInWithEmail(trimmedEmail, password)
                        .onSuccess {
                            isBusy = false
                            val signedInUser = Firebase.auth.currentUser
                            if (signedInUser != null && needsEmailVerification(signedInUser)) {
                                email = signedInUser.email ?: trimmedEmail
                                otpCode = ""
                                otpAutoSentForEmail = null
                                errorMessage = null
                                infoBanner = null
                                linkSent = false
                                useLinkFallback = !OtpClient.isConfigured
                                mode = AuthMode.VERIFY_EMAIL
                            } else {
                                onAuthSuccess()
                            }
                        }
                        .onFailure { err ->
                            isBusy = false
                            errorMessage = err.message ?: "Something went wrong. Please try again."
                        }
                }
            }

            AuthMode.SIGN_UP -> {
                if (password.length < 6) {
                    passwordError = "Password needs at least 6 characters."
                    runCatching { passwordFocus.requestFocus() }
                    return
                }
                isBusy = true
                scope.launch {
                    signUpWithEmail(trimmedEmail, password, nickname)
                        .onSuccess {
                            isBusy = false
                            otpCode = ""
                            otpAutoSentForEmail = null
                            errorMessage = null
                            infoBanner = null
                            linkSent = false
                            useLinkFallback = !OtpClient.isConfigured
                            mode = AuthMode.VERIFY_EMAIL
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
            AuthMode.VERIFY_EMAIL -> verifyOtpCode()
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.card,
        unfocusedContainerColor = colors.card,
        // QA-10: a neutral focus ring, so coral is reserved for actions and red for errors.
        focusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        unfocusedBorderColor = colors.inputBorder,
        cursorColor = MaterialTheme.colorScheme.onSurface,
    )

    // QA-07: when the keyboard opens, scroll the form so the main button stays reachable.
    val formScroll = rememberScrollState()
    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    val imeVisible = androidx.compose.foundation.layout.WindowInsets.isImeVisible
    LaunchedEffect(imeVisible) {
        if (imeVisible) {
            delay(200)
            formScroll.animateScrollTo(formScroll.maxValue)
        }
    }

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
                .verticalScroll(formScroll)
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
                            AuthMode.SIGN_IN -> "Welcome back" // QA-11: action-style heading, like the other steps
                            AuthMode.SIGN_UP -> "Create your closet"
                            AuthMode.FORGOT -> "Reset password"
                            AuthMode.CHECK_EMAIL -> "Check your email"
                            AuthMode.VERIFY_EMAIL -> "Verify your email"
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
                            AuthMode.VERIFY_EMAIL -> if (!useLinkFallback && OtpClient.isConfigured) {
                                "Enter the 6-digit code sent to ${email.trim()}."
                            } else {
                                "Confirm ${email.trim()} to finish creating your account."
                            }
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

            AnimatedVisibility(visible = infoBanner != null && errorMessage == null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = colors.card,
                    border = BorderStroke(1.dp, colors.border),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MarkEmailRead,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = infoBanner.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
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
            } else if (mode == AuthMode.VERIFY_EMAIL) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    if (OtpClient.isConfigured && !useLinkFallback) {
                        OtpCodeInput(
                            value = otpCode,
                            onValueChange = {
                                otpCode = it
                                errorMessage = null
                            },
                            onComplete = { verifyOtpCode() },
                            enabled = !isBusy,
                            isError = errorMessage != null,
                        )

                        Button(
                            onClick = { verifyOtpCode() },
                            enabled = !isBusy && otpCode.length == 6,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.coral,
                                contentColor = colors.coralForeground,
                                disabledContainerColor = colors.coral.copy(alpha = 0.45f),
                                disabledContentColor = colors.coralForeground.copy(alpha = 0.8f),
                            ),
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("otp_verify_button"),
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = colors.coralForeground,
                                    strokeWidth = 2.dp,
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("Verifying…", style = MaterialTheme.typography.titleSmall)
                            } else {
                                Text("Verify & continue", style = MaterialTheme.typography.titleSmall)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            TextButton(
                                onClick = { sendOtpCode(isResend = true) },
                                enabled = !isBusy && resendCooldownSec == 0,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("otp_resend_button"),
                            ) {
                                Text(
                                    text = if (resendCooldownSec > 0) {
                                        "Resend code in ${resendCooldownSec}s"
                                    } else {
                                        "Resend code"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (resendCooldownSec > 0) colors.mutedForeground else MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        TextButton(
                            onClick = {
                                useLinkFallback = true
                                errorMessage = null
                                infoBanner = null
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .height(48.dp),
                        ) {
                            Text(
                                text = "Use a verification link instead",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.mutedForeground,
                            )
                        }
                    } else {
                        if (!OtpClient.isConfigured) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(24.dp),
                                color = colors.card,
                                border = BorderStroke(1.dp, colors.border),
                            ) {
                                Text(
                                    text = "We'll email you a link to verify your account. Open it on this phone, then come back here.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.mutedForeground,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        }

                        Button(
                            onClick = {
                                if (linkSent) checkVerificationLinkStatus() else sendVerificationLink()
                            },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.coral,
                                contentColor = colors.coralForeground,
                            ),
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("email_link_primary_button"),
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = colors.coralForeground,
                                    strokeWidth = 2.dp,
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("Checking…", style = MaterialTheme.typography.titleSmall)
                            } else {
                                Text(
                                    text = if (linkSent) "I've verified — continue" else "Send verification link",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            }
                        }

                        if (linkSent) {
                            TextButton(
                                onClick = { sendVerificationLink() },
                                enabled = !isBusy && resendCooldownSec == 0,
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .height(48.dp),
                            ) {
                                Text(
                                    text = if (resendCooldownSec > 0) {
                                        "Resend link in ${resendCooldownSec}s"
                                    } else {
                                        "Resend verification link"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (resendCooldownSec > 0) colors.mutedForeground else MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        if (OtpClient.isConfigured) {
                            TextButton(
                                onClick = {
                                    useLinkFallback = false
                                    errorMessage = null
                                },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .height(48.dp),
                            ) {
                                Text(
                                    text = "Back to 6-digit code",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }

                    TextButton(
                        onClick = {
                            otpCode = ""
                            otpAutoSentForEmail = null
                            errorMessage = null
                            infoBanner = null
                            linkSent = false
                            mode = AuthMode.SIGN_IN
                            onSignOutPending()
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .height(48.dp)
                            .testTag("otp_change_email_button"),
                    ) {
                        Text(
                            text = "Use a different email",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.mutedForeground,
                        )
                    }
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
                                emailError = null
                            },
                            isError = emailError != null,
                            supportingText = emailError?.let { msg -> { Text(msg) } },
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
                                .focusRequester(emailFocus)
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
                                    passwordError = null
                                },
                                isError = passwordError != null,
                                supportingText = passwordError?.let { msg -> { Text(msg) } },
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
                                    .focusRequester(passwordFocus)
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
                                    AuthMode.CHECK_EMAIL, AuthMode.VERIFY_EMAIL -> ""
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
                                AuthMode.SIGN_UP, AuthMode.FORGOT, AuthMode.CHECK_EMAIL, AuthMode.VERIFY_EMAIL -> AuthMode.SIGN_IN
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
                                AuthMode.FORGOT, AuthMode.CHECK_EMAIL, AuthMode.VERIFY_EMAIL -> "Back to sign in"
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
