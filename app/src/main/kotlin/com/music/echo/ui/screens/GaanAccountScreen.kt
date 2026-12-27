@file:OptIn(ExperimentalMaterial3Api::class)

package iad1tya.echo.music.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import iad1tya.echo.music.LocalPlayerAwareWindowInsets
import iad1tya.echo.music.R
import iad1tya.echo.music.supabase.CloudSyncState
import iad1tya.echo.music.supabase.CloudSyncStatus
import iad1tya.echo.music.supabase.GaanSessionInfo
import iad1tya.echo.music.viewmodels.GaanAccountViewModel
import iad1tya.echo.music.viewmodels.UsernameCheckState
import java.text.DateFormat
import java.util.Date
import kotlin.math.cos
import kotlin.math.sin

private enum class OnboardingStep {
    CHOOSE,
    SIGN_UP,
    SIGN_IN,
    GUEST_NAME,
    PICK_USERNAME,
}

@Composable
fun GaanAccountScreen(
    navController: NavController,
    isOnboardingModal: Boolean = false,
    onOnboardingComplete: () -> Unit = {},
    viewModel: GaanAccountViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val session by viewModel.session.collectAsState()
    val syncStatus by viewModel.syncStatus.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val error by viewModel.error.collectAsState()
    val message by viewModel.message.collectAsState()
    val usernameCheck by viewModel.usernameCheck.collectAsState()

    var step by rememberSaveable { mutableStateOf(OnboardingStep.CHOOSE) }
    var showAuthOptionsForGuest by rememberSaveable { mutableStateOf(false) }

    val activeStep = when {
        session.needsUsername -> OnboardingStep.PICK_USERNAME
        else -> step
    }

    val insets = LocalPlayerAwareWindowInsets.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0E)),
    ) {
        GaanAmbientCoverDrumBackdrop()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(insets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Top bar lockup (GAAN brand + back button when non-modal)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (!isOnboardingModal) {
                        IconButton(
                            onClick = navController::navigateUp,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f)),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF1F1629),
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.gaan_transparent_logo),
                            contentDescription = "GAAN",
                            tint = Color.Unspecified,
                            modifier = Modifier.padding(4.dp),
                        )
                    }
                    Text(
                        text = "GAAN",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = 2.4.sp,
                        ),
                        color = Color.White,
                    )
                }

                if (session.isSignedInAccount) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0xFF1ED760).copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = "CLOUD SYNC",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                            ),
                            color = Color(0xFF1ED760),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            AnimatedVisibility(visible = !error.isNullOrBlank()) {
                Surface(
                    color = Color(0xFF3B151B),
                    border = BorderStroke(1.dp, Color(0xFFE5484D).copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = error.orEmpty(),
                        color = Color(0xFFFFB4B4),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }

            AnimatedVisibility(visible = !message.isNullOrBlank()) {
                Surface(
                    color = Color(0xFF142E20),
                    border = BorderStroke(1.dp, Color(0xFF1ED760).copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = message.orEmpty(),
                        color = Color(0xFFA7F3D0),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }

            when {
                session.needsUsername -> {
                    PickUsernameStep(
                        suggestedDisplayName = session.suggestedDisplayName ?: session.effectiveName,
                        initialUsername = session.username.orEmpty(),
                        busy = busy,
                        usernameCheck = usernameCheck,
                        onCheckUsername = viewModel::checkUsernameAvailability,
                        onSubmit = { u, d ->
                            viewModel.claimUsername(u, d) {
                                if (isOnboardingModal) onOnboardingComplete()
                            }
                        },
                        onSkip = {
                            viewModel.skipUsernameClaim {
                                if (isOnboardingModal) onOnboardingComplete()
                            }
                        },
                    )
                }

                session.isSignedInAccount -> {
                    SignedInAccountContent(
                        session = session,
                        syncStatus = syncStatus,
                        busy = busy,
                        onUpdateDisplayName = viewModel::updateDisplayName,
                        onSyncNow = viewModel::syncNow,
                        onSignOut = viewModel::signOut,
                    )
                    if (isOnboardingModal) {
                        Button(
                            onClick = onOnboardingComplete,
                            shape = RoundedCornerShape(26.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color(0xFF0A0A0E),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                        ) {
                            Text("Continue to GAAN", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                session.isGuest && !showAuthOptionsForGuest && !isOnboardingModal -> {
                    GuestAccountCard(
                        guestName = session.effectiveName,
                        busy = busy,
                        onUpdateName = { viewModel.continueAsGuest(it) },
                        onUpgradeClick = { showAuthOptionsForGuest = true },
                        onSignOut = viewModel::signOut,
                    )
                }

                else -> {
                    AnimatedContent(targetState = activeStep, label = "OnboardingStep") { curStep ->
                        when (curStep) {
                            OnboardingStep.CHOOSE -> ChooseAuthStep(
                                busy = busy,
                                onGoogleSignIn = {
                                    viewModel.continueWithGoogle(context) {
                                        showAuthOptionsForGuest = false
                                        if (isOnboardingModal) onOnboardingComplete()
                                    }
                                },
                                onCreateAccount = {
                                    viewModel.clearNotices()
                                    step = OnboardingStep.SIGN_UP
                                },
                                onSignIn = {
                                    viewModel.clearNotices()
                                    step = OnboardingStep.SIGN_IN
                                },
                                onGuest = {
                                    viewModel.clearNotices()
                                    step = OnboardingStep.GUEST_NAME
                                },
                                onBackToGuest = if (session.isGuest && showAuthOptionsForGuest) {
                                    { showAuthOptionsForGuest = false }
                                } else null,
                            )

                            OnboardingStep.SIGN_IN,
                            OnboardingStep.SIGN_UP,
                            -> CredentialsAuthStep(
                                isSignUp = curStep == OnboardingStep.SIGN_UP,
                                busy = busy,
                                usernameCheck = usernameCheck,
                                onCheckUsername = viewModel::checkUsernameAvailability,
                                onBack = {
                                    viewModel.clearNotices()
                                    step = OnboardingStep.CHOOSE
                                },
                                onSwitchMode = {
                                    viewModel.clearNotices()
                                    step = if (curStep == OnboardingStep.SIGN_UP) OnboardingStep.SIGN_IN else OnboardingStep.SIGN_UP
                                },
                                onSignIn = { id, pass ->
                                    viewModel.signIn(id, pass) {
                                        showAuthOptionsForGuest = false
                                        if (isOnboardingModal) onOnboardingComplete()
                                    }
                                },
                                onSignUp = { u, p, d, e ->
                                    viewModel.signUp(u, p, d, e) {
                                        showAuthOptionsForGuest = false
                                        if (isOnboardingModal) onOnboardingComplete()
                                    }
                                },
                            )

                            OnboardingStep.GUEST_NAME -> GuestStep(
                                initialGuestName = if (session.isGuest) session.effectiveName else "",
                                busy = busy,
                                onBack = {
                                    viewModel.clearNotices()
                                    step = OnboardingStep.CHOOSE
                                },
                                onSubmit = { name ->
                                    viewModel.continueAsGuest(name) {
                                        showAuthOptionsForGuest = false
                                        if (isOnboardingModal) onOnboardingComplete()
                                    }
                                },
                            )

                            OnboardingStep.PICK_USERNAME -> Unit
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun GaanAmbientCoverDrumBackdrop() {
    val transition = rememberInfiniteTransition(label = "CoverDrumOrbit")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "DrumPhase",
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF141122), Color(0xFF0A0A0E), Color(0xFF08080A))
            )
        )
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFF7C3AED).copy(alpha = 0.24f), Color.Transparent),
                center = Offset(w * (0.28f + 0.08f * cos(phase)), h * (0.18f + 0.04f * sin(phase))),
                radius = w * 0.85f,
            ),
            radius = w * 0.85f,
            center = Offset(w * (0.28f + 0.08f * cos(phase)), h * (0.18f + 0.04f * sin(phase))),
        )
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFFEC4899).copy(alpha = 0.16f), Color.Transparent),
                center = Offset(w * (0.78f - 0.07f * sin(phase)), h * (0.42f + 0.05f * cos(phase))),
                radius = w * 0.72f,
            ),
            radius = w * 0.72f,
            center = Offset(w * (0.78f - 0.07f * sin(phase)), h * (0.42f + 0.05f * cos(phase))),
        )
    }
}

@Composable
private fun ChooseAuthStep(
    busy: Boolean,
    onGoogleSignIn: () -> Unit,
    onCreateAccount: () -> Unit,
    onSignIn: () -> Unit,
    onGuest: () -> Unit,
    onBackToGuest: (() -> Unit)?,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Stream what's new.\nKeep what's yours.",
            style = MaterialTheme.typography.headlineLarge.copy(
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.8).sp,
                lineHeight = 38.sp,
            ),
            color = Color.White,
        )
        Text(
            text = "Your playlists, listening stats and downloads — with you on mobile and desktop.",
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White.copy(alpha = 0.70f),
        )

        Spacer(Modifier.height(18.dp))

        // Bright Google Continue Pill
        Button(
            onClick = onGoogleSignIn,
            enabled = !busy,
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = Color(0xFF111115),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
        ) {
            if (busy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = Color(0xFF111115),
                )
            } else {
                GoogleMark(modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Continue with Google",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
        ) {
            HorizontalDivider(modifier = Modifier.weight(1f), color = Color.White.copy(alpha = 0.14f))
            Text(
                text = "  or  ",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.55f),
            )
            HorizontalDivider(modifier = Modifier.weight(1f), color = Color.White.copy(alpha = 0.14f))
        }

        // Create account pill
        Button(
            onClick = onCreateAccount,
            enabled = !busy,
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF8B5CF6),
                contentColor = Color.White,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) {
            Text(
                text = "Create an account",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            )
        }

        // Sign in outline pill
        OutlinedButton(
            onClick = onSignIn,
            enabled = !busy,
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = Color.White.copy(alpha = 0.05f),
                contentColor = Color.White,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) {
            Text(
                text = "Sign in",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            )
        }

        TextButton(
            onClick = onGuest,
            enabled = !busy,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            Text(
                text = "Continue as guest",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White.copy(alpha = 0.65f),
            )
        }

        if (onBackToGuest != null) {
            TextButton(
                onClick = onBackToGuest,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text("Back to Guest Profile", color = Color.White.copy(alpha = 0.55f))
            }
        }
    }
}

@Composable
private fun CredentialsAuthStep(
    isSignUp: Boolean,
    busy: Boolean,
    usernameCheck: UsernameCheckState,
    onCheckUsername: (String) -> Unit,
    onBack: () -> Unit,
    onSwitchMode: () -> Unit,
    onSignIn: (String, String) -> Unit,
    onSignUp: (String, String, String, String?) -> Unit,
) {
    var identifier by rememberSaveable { mutableStateOf("") }
    var username by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var displayName by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onBack)
                    .padding(vertical = 4.dp, horizontal = 4.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("Back", color = Color.White.copy(alpha = 0.72f), fontWeight = FontWeight.SemiBold)
            }

            TextButton(onClick = onSwitchMode) {
                Text(
                    text = if (isSignUp) "Have an account? Sign in" else "New here? Sign up",
                    color = Color.White.copy(alpha = 0.75f),
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Text(
            text = if (isSignUp) "Create your account" else "Welcome back",
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Black),
            color = Color.White,
        )
        Text(
            text = if (isSignUp) {
                "Your music library and Replay stats sync everywhere."
            } else {
                "Sign in with your GAAN username or email to restore your library."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.68f),
        )

        if (isSignUp) {
            DarkAuthField(
                value = displayName,
                onValueChange = { displayName = it },
                label = "Display name (optional)",
            )
            DarkAuthField(
                value = username,
                onValueChange = {
                    username = it
                    onCheckUsername(it)
                },
                label = "Username",
                supportingText = when (usernameCheck) {
                    UsernameCheckState.CHECKING -> "Checking…"
                    UsernameCheckState.AVAILABLE -> "Available"
                    UsernameCheckState.TAKEN -> "Taken"
                    UsernameCheckState.INVALID -> "3–20 chars: a–z, 0–9, _, @"
                    UsernameCheckState.UNKNOWN -> "Couldn't verify right now"
                    UsernameCheckState.IDLE -> null
                },
                supportingColor = when (usernameCheck) {
                    UsernameCheckState.AVAILABLE -> Color(0xFF1ED760)
                    UsernameCheckState.TAKEN -> Color(0xFFF59E0B)
                    else -> Color.White.copy(alpha = 0.58f)
                },
            )
            DarkAuthField(
                value = email,
                onValueChange = { email = it },
                label = "Email (optional)",
                keyboardType = KeyboardType.Email,
            )
        } else {
            DarkAuthField(
                value = identifier,
                onValueChange = { identifier = it },
                label = "Username or email",
            )
        }

        DarkAuthField(
            value = password,
            onValueChange = { password = it },
            label = if (isSignUp) "Password (at least 8 chars)" else "Password",
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Done,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.72f),
                    )
                }
            },
        )

        Spacer(Modifier.height(4.dp))

        Button(
            onClick = {
                if (isSignUp) {
                    onSignUp(
                        username,
                        password,
                        displayName.ifBlank { username },
                        email.takeIf { it.isNotBlank() },
                    )
                } else {
                    onSignIn(identifier, password)
                }
            },
            enabled = !busy && if (isSignUp) username.isNotBlank() && password.length >= 8 else identifier.isNotBlank() && password.isNotBlank(),
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = Color(0xFF0A0A0E),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) {
            if (busy) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color(0xFF0A0A0E))
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = if (isSignUp) "Create Account" else "Sign In",
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun GuestStep(
    initialGuestName: String,
    busy: Boolean,
    onBack: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    var guestName by rememberSaveable { mutableStateOf(initialGuestName) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onBack)
                .padding(vertical = 4.dp, horizontal = 4.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = Color.White.copy(alpha = 0.72f),
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text("Back", color = Color.White.copy(alpha = 0.72f), fontWeight = FontWeight.SemiBold)
        }

        Text(
            text = "What should we call you?",
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Black),
            color = Color.White,
        )
        Text(
            text = "Everything stays on this phone. You can sign in later anytime to sync across devices.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.68f),
        )
        DarkAuthField(
            value = guestName,
            onValueChange = { guestName = it },
            label = "Guest name",
            imeAction = ImeAction.Done,
        )
        Button(
            onClick = { onSubmit(guestName.ifBlank { "Guest" }) },
            enabled = !busy,
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = Color(0xFF0A0A0E),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) {
            Text("Start Listening", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PickUsernameStep(
    suggestedDisplayName: String,
    initialUsername: String,
    busy: Boolean,
    usernameCheck: UsernameCheckState,
    onCheckUsername: (String) -> Unit,
    onSubmit: (String, String) -> Unit,
    onSkip: () -> Unit,
) {
    var username by rememberSaveable { mutableStateOf(initialUsername) }
    var displayName by rememberSaveable { mutableStateOf(suggestedDisplayName) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            text = "Pick a username",
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Black),
            color = Color.White,
        )
        Text(
            text = "Choose a unique @username for your GAAN account, or skip to continue now.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.68f),
        )
        DarkAuthField(
            value = username,
            onValueChange = {
                username = it
                onCheckUsername(it)
            },
            label = "Username",
            supportingText = when (usernameCheck) {
                UsernameCheckState.CHECKING -> "Checking…"
                UsernameCheckState.AVAILABLE -> "Available"
                UsernameCheckState.TAKEN -> "Taken"
                UsernameCheckState.INVALID -> "3–20 chars: a–z, 0–9, _, @"
                else -> null
            },
            supportingColor = if (usernameCheck == UsernameCheckState.AVAILABLE) Color(0xFF1ED760) else Color.White.copy(alpha = 0.58f),
        )
        DarkAuthField(
            value = displayName,
            onValueChange = { displayName = it },
            label = "Display name",
            imeAction = ImeAction.Done,
        )
        Button(
            onClick = { onSubmit(username, displayName) },
            enabled = !busy && username.isNotBlank(),
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = Color(0xFF0A0A0E),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) {
            Text("Save Username", fontWeight = FontWeight.Bold)
        }
        TextButton(
            onClick = onSkip,
            enabled = !busy,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            Text("Skip for now", color = Color.White.copy(alpha = 0.65f))
        }
    }
}

@Composable
private fun SignedInAccountContent(
    session: GaanSessionInfo,
    syncStatus: CloudSyncStatus,
    busy: Boolean,
    onUpdateDisplayName: (String) -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
) {
    var editingName by rememberSaveable(session.displayName) { mutableStateOf(session.effectiveName) }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color.White.copy(alpha = 0.06f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF8B5CF6).copy(alpha = 0.28f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!session.avatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = session.avatarUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Text(
                            text = session.effectiveName.firstOrNull()?.uppercase() ?: "G",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session.effectiveName,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!session.username.isNullOrBlank()) {
                        Text(
                            text = "@${session.username}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFA78BFA),
                        )
                    }
                    if (!session.email.isNullOrBlank()) {
                        Text(
                            text = session.email,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.62f),
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    DarkAuthField(
                        value = editingName,
                        onValueChange = { editingName = it },
                        label = "Display name",
                        imeAction = ImeAction.Done,
                    )
                }
                FilledTonalButton(
                    onClick = { onUpdateDisplayName(editingName) },
                    enabled = !busy && editingName.isNotBlank() && editingName != session.displayName,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = Color.White.copy(alpha = 0.18f),
                        contentColor = Color.White,
                        disabledContainerColor = Color.White.copy(alpha = 0.08f),
                        disabledContentColor = Color.White.copy(alpha = 0.45f),
                    ),
                ) {
                    Text("Save")
                }
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color.White.copy(alpha = 0.06f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudDone,
                    contentDescription = null,
                    tint = Color(0xFF1ED760),
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = "Two-Way Cloud Sync",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                )
            }
            Text(
                text = "Liked songs, Replay history, and playlists stay synced live across your mobile and desktop apps.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.68f),
            )

            val lastSyncText = if (syncStatus.lastSyncAt > 0L) {
                "Last synced: ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(syncStatus.lastSyncAt))}"
            } else {
                "Not synced yet"
            }
            Text(
                text = if (syncStatus.state == CloudSyncState.SYNCING) "Syncing library…" else lastSyncText,
                style = MaterialTheme.typography.labelMedium,
                color = if (syncStatus.state == CloudSyncState.ERROR) Color(0xFFFF8A8A) else Color(0xFF1ED760),
            )
            if (syncStatus.lastSyncAt > 0L) {
                Text(
                    text = "${syncStatus.syncedLikedCount} liked · ${syncStatus.syncedHistoryCount} history · ${syncStatus.syncedPlaylistCount} playlists",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.72f),
                )
            }
            if (!syncStatus.lastError.isNullOrBlank()) {
                Text(
                    text = syncStatus.lastError,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFFF8A8A),
                )
            }

            Button(
                onClick = onSyncNow,
                enabled = syncStatus.state != CloudSyncState.SYNCING,
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color(0xFF0A0A0E),
                    disabledContainerColor = Color.White.copy(alpha = 0.14f),
                    disabledContentColor = Color.White.copy(alpha = 0.72f),
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (syncStatus.state == CloudSyncState.SYNCING) "Syncing…" else "Sync Now", fontWeight = FontWeight.Bold)
            }
        }
    }

    OutlinedButton(
        onClick = onSignOut,
        enabled = !busy,
        border = BorderStroke(1.dp, Color(0xFFE5484D).copy(alpha = 0.55f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFF8A8A)),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
    ) {
        Text("Sign Out", fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun GuestAccountCard(
    guestName: String,
    busy: Boolean,
    onUpdateName: (String) -> Unit,
    onUpgradeClick: () -> Unit,
    onSignOut: () -> Unit,
) {
    var editingName by rememberSaveable(guestName) { mutableStateOf(guestName) }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color.White.copy(alpha = 0.06f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Guest Session",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
            )
            Text(
                text = "Listening as $guestName. History, liked songs, and playlists stay on this device until you sign in.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.68f),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    DarkAuthField(
                        value = editingName,
                        onValueChange = { editingName = it },
                        label = "Guest name",
                        imeAction = ImeAction.Done,
                    )
                }
                FilledTonalButton(
                    onClick = { onUpdateName(editingName) },
                    enabled = !busy && editingName.isNotBlank() && editingName != guestName,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = Color.White.copy(alpha = 0.18f),
                        contentColor = Color.White,
                        disabledContainerColor = Color.White.copy(alpha = 0.08f),
                        disabledContentColor = Color.White.copy(alpha = 0.45f),
                    ),
                ) {
                    Text("Save")
                }
            }
            Button(
                onClick = onUpgradeClick,
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0A0A0E)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Sign In or Create Cloud Account", fontWeight = FontWeight.Bold)
            }
            TextButton(
                onClick = onSignOut,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text("Switch Account Mode", color = Color.White.copy(alpha = 0.68f))
            }
        }
    }
}

@Composable
private fun DarkAuthField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    supportingText: String? = null,
    supportingColor: Color = Color.White.copy(alpha = 0.58f),
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: @Composable (() -> Unit)? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        supportingText = supportingText?.let { msg ->
            { Text(text = msg, color = supportingColor) }
        },
        singleLine = true,
        visualTransformation = visualTransformation,
        trailingIcon = trailingIcon,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedContainerColor = Color.White.copy(alpha = 0.06f),
            unfocusedContainerColor = Color.White.copy(alpha = 0.04f),
            focusedBorderColor = Color.White.copy(alpha = 0.45f),
            unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
            focusedLabelColor = Color.White.copy(alpha = 0.85f),
            unfocusedLabelColor = Color.White.copy(alpha = 0.55f),
            cursorColor = Color.White,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun GoogleMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val r = size.minDimension / 2f
        val cx = size.width / 2f
        val cy = size.height / 2f
        val stroke = size.minDimension * 0.18f

        // Simplified clean four-color Google G arcs
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -145f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = Offset(cx - r + stroke / 2f, cy - r + stroke / 2f),
            size = androidx.compose.ui.geometry.Size((r - stroke / 2f) * 2f, (r - stroke / 2f) * 2f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke),
        )
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 140f,
            sweepAngle = 75f,
            useCenter = false,
            topLeft = Offset(cx - r + stroke / 2f, cy - r + stroke / 2f),
            size = androidx.compose.ui.geometry.Size((r - stroke / 2f) * 2f, (r - stroke / 2f) * 2f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke),
        )
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 42f,
            sweepAngle = 98f,
            useCenter = false,
            topLeft = Offset(cx - r + stroke / 2f, cy - r + stroke / 2f),
            size = androidx.compose.ui.geometry.Size((r - stroke / 2f) * 2f, (r - stroke / 2f) * 2f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke),
        )
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -5f,
            sweepAngle = 52f,
            useCenter = false,
            topLeft = Offset(cx - r + stroke / 2f, cy - r + stroke / 2f),
            size = androidx.compose.ui.geometry.Size((r - stroke / 2f) * 2f, (r - stroke / 2f) * 2f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke),
        )
        val barPath = Path().apply {
            moveTo(cx, cy - stroke * 0.45f)
            lineTo(cx + r - stroke * 0.1f, cy - stroke * 0.45f)
            lineTo(cx + r - stroke * 0.1f, cy + stroke * 0.45f)
            lineTo(cx, cy + stroke * 0.45f)
            close()
        }
        drawPath(barPath, color = Color(0xFF4285F4))
    }
}
