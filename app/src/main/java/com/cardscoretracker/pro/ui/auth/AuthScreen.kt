package com.cardscoretracker.pro.ui.auth

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cardscoretracker.pro.R
import com.cardscoretracker.pro.auth.AuthState
import com.cardscoretracker.pro.ui.theme.*
import kotlinx.coroutines.launch

/**
 * Bespoke "Royal Deck" Authentication screen featuring animated fanned playing cards,
 * matte luxury palette, tactile form card, email/password auth, forgot password flow,
 * and one-tap Google Sign-In via Android Credential Manager.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(
    authViewModel: AuthViewModel,
    isDarkTheme: Boolean = true,
    onLoginSuccess: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val authState by authViewModel.authState.collectAsStateWithLifecycle()
    val isResettingPassword by authViewModel.isResettingPassword.collectAsStateWithLifecycle()

    var isRegisterMode by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    // Focus state for interactive card hand fan animation
    var isEmailFocused by remember { mutableStateOf(false) }
    var isPasswordFocused by remember { mutableStateOf(false) }
    val isInputFocused = isEmailFocused || isPasswordFocused

    val fanAngleOffset by animateFloatAsState(
        targetValue = if (isInputFocused) 8f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "fan_angle_offset"
    )

    // Forgot password sheet state
    var showResetSheet by remember { mutableStateOf(false) }
    var resetEmail by remember { mutableStateOf("") }
    var resetError by remember { mutableStateOf<String?>(null) }

    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // Navigation on login success
    LaunchedEffect(authState) {
        if (authState is AuthState.LoggedIn) {
            onLoginSuccess()
        }
    }

    val textColor = if (isDarkTheme) White else IndigoText
    val subTextColor = if (isDarkTheme) LightGray else IndigoSoft
    val goldColor = Color(0xFFD4AF37)

    val gradientBrush = if (isDarkTheme) {
        Brush.verticalGradient(colors = listOf(DarkSurface, Color(0xFF131C31), Color(0xFF0D1424)))
    } else {
        Brush.verticalGradient(colors = listOf(LightBgStart, LightBgMid, LightBgEnd))
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = Color.Transparent
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(brush = gradientBrush)
                .padding(paddingValues),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // ── 1. Royal Deck Animated Floating Card Hand ────────────────
                FloatingCardHand(
                    fanAngleOffset = fanAngleOffset,
                    isDarkTheme = isDarkTheme
                )

                Spacer(modifier = Modifier.height(16.dp))

                // App Title & Subtitle
                Text(
                    text = "Card Score Tracker Pro",
                    color = textColor,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = if (isRegisterMode) "Create an account to sync your games & scores"
                           else "Sync your games & track every round",
                    color = subTextColor,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                // ── 2. Tactile Matte Form Card ───────────────────────────────
                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn(animationSpec = tween(500)) + slideInVertically(initialOffsetY = { 40 })
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .wrapContentHeight(),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDarkTheme) DarkCard.copy(alpha = 0.95f) else LightCard
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                        border = BorderStroke(
                            1.dp,
                            Brush.verticalGradient(
                                colors = listOf(
                                    goldColor.copy(alpha = 0.35f),
                                    if (isDarkTheme) White.copy(alpha = 0.08f) else LightCardBorder
                                )
                            )
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // Segmented Pill Selector (Sign In / Create Account)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        color = if (isDarkTheme) Color(0xFF14244D) else Color(0xFFE8EEF8),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Button(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        isRegisterMode = false
                                        authViewModel.clearError()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (!isRegisterMode) VibrantOrange else Color.Transparent,
                                        contentColor = if (!isRegisterMode) White else if (isDarkTheme) LightGray else IndigoSoft
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Sign In", fontWeight = FontWeight.Bold)
                                }

                                Button(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        isRegisterMode = true
                                        authViewModel.clearError()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isRegisterMode) VibrantOrange else Color.Transparent,
                                        contentColor = if (isRegisterMode) White else if (isDarkTheme) LightGray else IndigoSoft
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Create Account", fontWeight = FontWeight.Bold)
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Error Banner
                            AnimatedVisibility(visible = authState is AuthState.Error) {
                                val errorMsg = (authState as? AuthState.Error)?.message ?: ""
                                Surface(
                                    color = LoserRed.copy(alpha = 0.15f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 16.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ErrorOutline,
                                            contentDescription = "Error",
                                            tint = LoserRedLight
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = errorMsg,
                                            color = LoserRedLight,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            // Email Field
                            OutlinedTextField(
                                value = email,
                                onValueChange = {
                                    email = it
                                    authViewModel.clearError()
                                },
                                label = { Text("Email Address") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Email,
                                        contentDescription = null,
                                        tint = VibrantOrange
                                    )
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Next
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { isEmailFocused = it.isFocused },
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = VibrantOrange,
                                    unfocusedBorderColor = if (isDarkTheme) White.copy(alpha = 0.3f) else LightInputBorder,
                                    focusedTextColor = textColor,
                                    unfocusedTextColor = textColor,
                                    cursorColor = VibrantOrange
                                )
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            // Password Field
                            OutlinedTextField(
                                value = password,
                                onValueChange = {
                                    password = it
                                    authViewModel.clearError()
                                },
                                label = { Text("Password") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = VibrantOrange
                                    )
                                },
                                trailingIcon = {
                                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                        Icon(
                                            imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                        )
                                    }
                                },
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        keyboardController?.hide()
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        if (isRegisterMode) {
                                            authViewModel.register(email, password)
                                        } else {
                                            authViewModel.login(email, password)
                                        }
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { isPasswordFocused = it.isFocused },
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = VibrantOrange,
                                    unfocusedBorderColor = if (isDarkTheme) White.copy(alpha = 0.3f) else LightInputBorder,
                                    focusedTextColor = textColor,
                                    unfocusedTextColor = textColor,
                                    cursorColor = VibrantOrange
                                )
                            )

                            // Forgot Password Trigger (Sign In Mode only)
                            if (!isRegisterMode) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            resetEmail = email.trim()
                                            resetError = null
                                            showResetSheet = true
                                        },
                                        contentPadding = PaddingValues(vertical = 4.dp, horizontal = 4.dp)
                                    ) {
                                        Text(
                                            text = "Forgot Password?",
                                            color = if (isDarkTheme) LightBlue else VibrantOrange,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.height(12.dp))
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // ── 3. Primary Action CTA Button ("Log In") ────────
                            val isLoading = authState is AuthState.Loading
                            val isFormValid = email.isNotBlank() && password.isNotBlank()

                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    keyboardController?.hide()
                                    if (isRegisterMode) {
                                        authViewModel.register(email, password)
                                    } else {
                                        authViewModel.login(email, password)
                                    }
                                },
                                enabled = !isLoading && isFormValid,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VibrantOrange,
                                    disabledContainerColor = VibrantOrange.copy(alpha = 0.4f)
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        color = White,
                                        modifier = Modifier.size(22.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text(
                                        text = if (isRegisterMode) "Create Account" else "Sign In 🃏",
                                        color = White,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // "OR" Divider
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HorizontalDivider(
                                    modifier = Modifier.weight(1f),
                                    color = if (isDarkTheme) White.copy(alpha = 0.2f) else Color.Black.copy(alpha = 0.15f)
                                )
                                Text(
                                    text = "  OR  ",
                                    color = subTextColor,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                HorizontalDivider(
                                    modifier = Modifier.weight(1f),
                                    color = if (isDarkTheme) White.copy(alpha = 0.2f) else Color.Black.copy(alpha = 0.15f)
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Google One-Tap Outlined Pill Button
                            OutlinedButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    keyboardController?.hide()
                                    authViewModel.clearError()
                                    authViewModel.signInWithGoogle(context)
                                },
                                enabled = !isLoading,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (isDarkTheme) White.copy(alpha = 0.3f) else Color.Black.copy(alpha = 0.2f)
                                ),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (isDarkTheme) Color(0xFF192A56) else Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_google_logo),
                                        contentDescription = "Google Logo",
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = "Continue with Google",
                                        color = textColor,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Bottom Account Switcher Row
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = if (isRegisterMode) "Already have an account?" else "Don't have an account?",
                                    color = subTextColor,
                                    fontSize = 13.sp
                                )
                                TextButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        isRegisterMode = !isRegisterMode
                                        authViewModel.clearError()
                                    },
                                    contentPadding = PaddingValues(horizontal = 6.dp)
                                ) {
                                    Text(
                                        text = if (isRegisterMode) "Sign In" else "Sign Up",
                                        color = VibrantOrange,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // ── Forgot Password ModalBottomSheet ──────────────────────────────────
        if (showResetSheet) {
            ModalBottomSheet(
                onDismissRequest = { showResetSheet = false },
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                containerColor = if (isDarkTheme) DarkCard else LightCard,
                dragHandle = { BottomSheetDefaults.DragHandle() }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 32.dp, top = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.LockReset,
                        contentDescription = null,
                        tint = VibrantOrange,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Reset Password",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Enter your registered email address below to receive a password reset link.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = subTextColor,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    if (resetError != null) {
                        Surface(
                            color = LoserRed.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                        ) {
                            Text(
                                text = resetError!!,
                                color = LoserRedLight,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = resetEmail,
                        onValueChange = {
                            resetEmail = it
                            resetError = null
                        },
                        label = { Text("Email Address") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Email,
                                contentDescription = null,
                                tint = VibrantOrange
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                keyboardController?.hide()
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                authViewModel.sendPasswordResetEmail(
                                    email = resetEmail,
                                    onSuccess = {
                                        showResetSheet = false
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                message = "Reset link dealt! Check your inbox (and definitely your Spam folder 👀).",
                                                duration = SnackbarDuration.Short
                                            )
                                        }
                                    },
                                    onError = { err -> resetError = err }
                                )
                            }
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = VibrantOrange,
                            unfocusedBorderColor = if (isDarkTheme) White.copy(alpha = 0.3f) else LightInputBorder,
                            focusedTextColor = textColor,
                            unfocusedTextColor = textColor,
                            cursorColor = VibrantOrange
                        )
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Playful Spam Folder Callout Note
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isDarkTheme) Color(0xFF14244D) else LightChipBg,
                        border = BorderStroke(1.dp, if (isDarkTheme) LightBlue.copy(alpha = 0.3f) else LightCardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.MarkEmailUnread,
                                contentDescription = null,
                                tint = VibrantOrange,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Budget Alert: Because of our zero-budget server, our reset email got dealt straight into your Spam folder. Check there if it's missing from your inbox!",
                                style = MaterialTheme.typography.bodySmall,
                                color = subTextColor,
                                fontSize = 12.sp,
                                lineHeight = 16.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Button(
                        onClick = {
                            keyboardController?.hide()
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            authViewModel.sendPasswordResetEmail(
                                email = resetEmail,
                                onSuccess = {
                                    showResetSheet = false
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            message = "Reset link dealt! Check your inbox (and definitely your Spam folder 👀).",
                                            duration = SnackbarDuration.Short
                                        )
                                    }
                                },
                                onError = { err -> resetError = err }
                            )
                        },
                        enabled = !isResettingPassword && resetEmail.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = VibrantOrange),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        if (isResettingPassword) {
                            CircularProgressIndicator(
                                color = White,
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = "Send Reset Link",
                                color = White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

// ── Royal Deck Playing Cards Composables ─────────────────────────────────────

@Composable
private fun FloatingCardHand(
    fanAngleOffset: Float,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "floating_cards")
    val translateY by infiniteTransition.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "card_sway"
    )

    val spotlightColor = if (isDarkTheme) Color(0xFFD4AF37) else RoyalBlue

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(130.dp)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            spotlightColor.copy(alpha = if (isDarkTheme) 0.18f else 0.12f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = size.maxDimension * 0.75f
                    )
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier.offset(y = translateY.dp),
            contentAlignment = Alignment.Center
        ) {
            // Left Card: Q♣ (-14° - fanAngleOffset)
            PlayingCardItem(
                rank = "Q",
                suit = "♣",
                suitColor = if (isDarkTheme) LightGray else Color(0xFF1E293B),
                rotationAngle = -14f - fanAngleOffset,
                offsetX = (-38).dp,
                offsetY = 8.dp,
                isDarkTheme = isDarkTheme
            )

            // Right Card: A♠ (+14° + fanAngleOffset)
            PlayingCardItem(
                rank = "A",
                suit = "♠",
                suitColor = if (isDarkTheme) LightBlue else RoyalBlue,
                rotationAngle = 14f + fanAngleOffset,
                offsetX = 38.dp,
                offsetY = 8.dp,
                isDarkTheme = isDarkTheme
            )

            // Center Card: K♦ (0°, elevated)
            PlayingCardItem(
                rank = "K",
                suit = "♦",
                suitColor = Color(0xFFE53935), // Ruby Red
                rotationAngle = 0f,
                offsetX = 0.dp,
                offsetY = (-10).dp,
                isDarkTheme = isDarkTheme,
                elevation = 12.dp
            )
        }
    }
}

@Composable
private fun PlayingCardItem(
    rank: String,
    suit: String,
    suitColor: Color,
    rotationAngle: Float,
    offsetX: Dp,
    offsetY: Dp,
    isDarkTheme: Boolean,
    elevation: Dp = 6.dp
) {
    val cardBg = if (isDarkTheme) Color(0xFF162032) else Color(0xFFFCFBF9)
    val goldBorder = Color(0xFFD4AF37)

    Surface(
        modifier = Modifier
            .offset(x = offsetX, y = offsetY)
            .graphicsLayer {
                rotationZ = rotationAngle
            }
            .width(72.dp)
            .height(108.dp),
        shape = RoundedCornerShape(10.dp),
        color = cardBg,
        shadowElevation = elevation,
        border = BorderStroke(1.2.dp, goldBorder.copy(alpha = 0.75f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(6.dp)
        ) {
            // Top-Left Pip
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.align(Alignment.TopStart)
            ) {
                Text(
                    text = rank,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = suitColor
                )
                Text(
                    text = suit,
                    fontSize = 10.sp,
                    color = suitColor
                )
            }

            // Center Large Suit Emblem
            Text(
                text = suit,
                fontSize = 28.sp,
                color = suitColor.copy(alpha = 0.9f),
                modifier = Modifier.align(Alignment.Center)
            )

            // Bottom-Right Pip (Inverted representation)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.align(Alignment.BottomEnd)
            ) {
                Text(
                    text = suit,
                    fontSize = 10.sp,
                    color = suitColor
                )
                Text(
                    text = rank,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = suitColor
                )
            }
        }
    }
}
