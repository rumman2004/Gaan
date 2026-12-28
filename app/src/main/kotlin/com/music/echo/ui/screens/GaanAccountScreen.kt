@file:OptIn(ExperimentalMaterial3Api::class)

package iad1tya.echo.music.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ErrorOutline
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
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
import kotlin.math.sin

private enum class OnboardingStep {
    CHOOSE,
    SIGN_UP,
    SIGN_IN,
    GUEST_NAME,
    PICK_USERNAME,
}

private val COVER_DRUM_ROWS: List<List<String>> = listOf(
    listOf(
        "https://yt3.googleusercontent.com/TMbA3LImAL96nFkm5cI1x6LiEMvMbRg4IRxEeABd9qpXsfmwKhZHRD1MucnjG5QIsVEp0Vpn7h7M51FH3Q=w226-h226-l90-rj",
        "https://yt3.googleusercontent.com/CH0SThQN0HOk2eV81GGA-Tiftn58G48iy8lEyKNXJjbDSI9ApKKnmt4ncwr5gO_mZoQvFF3HPfHtky1Y=w226-h226-l90-rj",
        "https://yt3.googleusercontent.com/B1bVbj-AbBIJxL7RHJ2B7F9fLCv2reqD-9hPQAQf77cbWpf_a0KQM-d2zHoKCXBbjtKYBlc3-18zK4I=w226-h226-l90-rj",
        "https://yt3.googleusercontent.com/YT8q7RwmbNVf7EcjSii-T5vm7FZI7_mSb_KYvhfKqvKRWdCTB-mzr2jLZCPwYqER3wHFXhuEQKTKmUCJ=w226-h226-l90-rj",
        "https://yt3.googleusercontent.com/dcxXIIlest09vnvKznWM9VWQXu1EL7lKxBzXGzwgmVjmMNBm1dEWT_0qn1xrEZYyKF_qRE1TLq8P_JY_mQ=w226-h226-l90-rj",
        "https://yt3.googleusercontent.com/w9WrUTZckeY-PCYJsytiVyw5tVCtFsirBtnYGRvSIby3oRjYXHaszrbJsyfmZ6mdbE2UB-c7iqjJdR0=w226-h226-l90-rj",
    ),
    listOf(
        "https://yt3.googleusercontent.com/R_cjQK3wwLPEzri1jerx-79zgzGocoKvwGU3NMONaTsaMM0Idd641pfB8r5jgfpn6I8JAoFtf9RBIcI=w226-h226-l90-rj",
        "https://yt3.googleusercontent.com/BBkzOZptuJhomEubnwEAtqJbQzAiUFvdhbXVYChSdh9kmgT3H-dqnVxmtq0_jeNLoFWWmJEghVvFH-Nq1w=w226-h226-l90-rj",
        "https://yt3.googleusercontent.com/-GF5jStF-HFmg6bWDY0j9vB--4F0GXBwoGgn5Pe0u3TlltUqFISBip0Y4mYbzYPjaFX97TmZVBw03o1h=w226-h226-l90-rj",
        "https://yt3.googleusercontent.com/weYQWfEwWNPOuAm34geXN1LkSYPlsJay78NnQgHC3PKsyZcdvBHIsMtqoFh3rioA4XgMdHMQd3h6vH6mbA=w226-h226-l90-rj",
        "https://yt3.googleusercontent.com/0Ke36SSY53TQbmpqzKP4hMPoGiWYQiGI0KJ2CzcwjW4ore9vUMUmyzEi7irEU2MR3FCpNPdwIIuNslS6hg=w226-h226-l90-rj",
        "https://yt3.googleusercontent.com/URvHCfI2iyGAlAwqqBFeaFhU9DeKk_iuX40OIIIj8Zp0wIT3BVsJ2JRMwLLbUB9EZS7t7oDlMrI2S3OvGA=w226-h226-l90-rj",
    ),
    listOf(
        "https://yt3.googleusercontent.com/PSIZ9cf9hpESZwcSz2ylS5I-zIREqCSagxV-X4CJqefrE0sRCktRtFw-a7PlkLygmg7k1nZREKCaSzY=w226-h226-l90-rj",
        "https://yt3.googleusercontent.com/UpJ_IhBqyhQV9b2UGcDxxWDm14kRQ2eY1o9S96AGsbE7Ol8isbpbPA0Yefvg8S8ZGAX9L1g4xaj21zVJ=w226-h226-l90-rj",
        "https://yt3.googleusercontent.com/w20kmKC4GQzTTZn76C2iyRSiLmvZNYJTqro5RIcDJ0X13NGplU5wFU9rXUUMJOLgWCb0QyuAFMtXYsQ=w226-h226-l90-rj",
        "https://yt3.googleusercontent.com/tw5VGXEsehs9OpwnpbubqGp_3Pq9so7QShdyJSlCpXeI2mLRvqRqLNbA7EC4zcNWrFE0_lj9HxpZ23v6=w226-h226-l90-rj",
        "https://yt3.googleusercontent.com/IBwK4LOs4sO-Cd-_5YO4XC2B2N1hvyBvKfr60tT_ljIuwmOuVWWW2NypbcvzKgScVAbRsWEYbmsjfcm2cw=w226-h226-l90-rj",
        "https://yt3.googleusercontent.com/v7NytYEezEIqXU8rIuWe6Rvt3CpjWOe70IVqkkVipgp9TZ5Uk4lbA-GpLy-Wn2vimZhPWZ6NdDiNPuHspg=w226-h226-l90-rj",
    ),
    listOf(
        "https://yt3.googleusercontent.com/bTWlZSenrOAYgH4r6NAzyDraWQR_wLl3OuRexJ_8h3NZUVHEilRSzUmKNa9YMOFSVcF0YtOuzKdXrt2UHg=w226-h226-l90-rj",
        "https://yt3.googleusercontent.com/3q33amH9hzn1dO8IeAX7TMb1QtEVfvVbqd2eSCaelOXNVmfMjbpDYdqD2HSiXtNP6i5Es7oynkWU2NfOXA=w226-h226-l90-rj",
        "https://yt3.googleusercontent.com/F618Qwn2yRlYhCqlMtEMnFHajg4rGZSGeWOF4ro7l3I9R6y7aGfowqqiNQqj6CgVR0yepTK6T5aRSfAF=w226-h226-l90-rj",
        "https://yt3.googleusercontent.com/xlZs7zjh277lx98oHLHWOJc9l4abh9-cPtav9vvlRrrEt0XTqmmQYYK6mm0YJrAKWrbebJlKwtw43c4=w226-h226-l90-rj",
        "https://yt3.googleusercontent.com/-MtYkhdYuOvj8YWHA4afh-OUYMYHNpBpkk047QgGAxLJMLE570Pj0-LQjA2PW1ltedqTusKOjzXvuS8=w226-h226-l90-rj",
        "https://yt3.googleusercontent.com/61uwz4Fic91-Ot8PmBTt-Ln5-N1sK4UnANdyVHqaQRsawpDwIXRxd6yEwqxvIxKUVcDnCutrAFQyG5q3=w226-h226-l90-rj",
    ),
)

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
    var drumTurn by rememberSaveable { mutableIntStateOf(0) }
    var showAuthOptionsForGuest by rememberSaveable { mutableStateOf(false) }

    val activeStep = when {
        session.needsUsername -> OnboardingStep.PICK_USERNAME
        else -> step
    }

    fun navigateStep(next: OnboardingStep, back: Boolean = false) {
        viewModel.clearNotices()
        step = next
        drumTurn += if (back) -1 else 1
    }

    val insets = LocalPlayerAwareWindowInsets.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF07070B)),
    ) {
        GaanAmbientCoverDrumBackdrop(turn = drumTurn)

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(insets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .imePadding(),
        ) {
            val minScreenHeight = maxHeight

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = minScreenHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 20.dp),
            ) {
                // Brand lockup header (logo + wordmark, matching Gaan iOS)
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
                                    .background(Color.White.copy(alpha = 0.09f)),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Image(
                            painter = painterResource(R.drawable.gaan_transparent_logo),
                            contentDescription = "GAAN",
                            modifier = Modifier.size(34.dp),
                        )
                        Image(
                            painter = painterResource(R.drawable.gaan_wordmark),
                            contentDescription = "GAAN",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.height(21.dp),
                        )
                    }

                    if (session.isSignedInAccount) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color(0xFF1ED760).copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Color(0xFF1ED760).copy(alpha = 0.35f)),
                        ) {
                            Text(
                                text = "CLOUD SYNC",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.9.sp,
                                ),
                                color = Color(0xFF1ED760),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                AnimatedVisibility(visible = !error.isNullOrBlank()) {
                    Surface(
                        color = Color(0xFF3B151B).copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, Color(0xFFE5484D).copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = Color(0xFFFF8A8A),
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = error.orEmpty(),
                                color = Color(0xFFFFD0D0),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = !message.isNullOrBlank()) {
                    Surface(
                        color = Color(0xFF112C1E).copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, Color(0xFF1ED760).copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = Color(0xFF1ED760),
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = message.orEmpty(),
                                color = Color(0xFFA7F3D0),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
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
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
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
                                    shape = RoundedCornerShape(28.dp),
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
                        val minChooseHeight = (minScreenHeight - 104.dp).coerceAtLeast(0.dp)
                        val contentModifier = if (activeStep == OnboardingStep.CHOOSE) {
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = minChooseHeight)
                        } else {
                            Modifier.fillMaxWidth()
                        }

                        AnimatedContent(
                            targetState = activeStep,
                            modifier = contentModifier,
                            transitionSpec = {
                                fadeIn(tween(220)) togetherWith fadeOut(tween(160))
                            },
                            label = "OnboardingStep",
                        ) { curStep ->
                            when (curStep) {
                                OnboardingStep.CHOOSE -> ChooseAuthStep(
                                    minHeight = minChooseHeight,
                                    busy = busy,
                                    onGoogleSignIn = {
                                        viewModel.continueWithGoogle(context) {
                                            showAuthOptionsForGuest = false
                                            if (isOnboardingModal) onOnboardingComplete()
                                        }
                                    },
                                    onCreateAccount = { navigateStep(OnboardingStep.SIGN_UP) },
                                    onSignIn = { navigateStep(OnboardingStep.SIGN_IN) },
                                    onGuest = { navigateStep(OnboardingStep.GUEST_NAME) },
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
                                    onGoogleSignIn = {
                                        viewModel.continueWithGoogle(context) {
                                            showAuthOptionsForGuest = false
                                            if (isOnboardingModal) onOnboardingComplete()
                                        }
                                    },
                                    onBack = { navigateStep(OnboardingStep.CHOOSE, back = true) },
                                    onSwitchMode = {
                                        navigateStep(
                                            if (curStep == OnboardingStep.SIGN_UP) OnboardingStep.SIGN_IN else OnboardingStep.SIGN_UP,
                                        )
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
                                    onBack = { navigateStep(OnboardingStep.CHOOSE, back = true) },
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
            }
        }
    }
}

@Composable
private fun GaanAmbientCoverDrumBackdrop(turn: Int) {
    val transition = rememberInfiniteTransition(label = "CoverDrumDrift")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 32_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "DrumPhase",
    )
    val turnOffset by animateFloatAsState(
        targetValue = turn * -32f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessLow),
        label = "DrumTurn",
    )

    Box(modifier = Modifier.fillMaxSize()) {
        // Subtle tilted drifting album artwork drum
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationZ = -6f
                    scaleX = 1.14f
                    scaleY = 1.14f
                }
                .alpha(0.55f),
            verticalArrangement = Arrangement.Center,
        ) {
            COVER_DRUM_ROWS.forEachIndexed { rowIdx, covers ->
                val dir = if (rowIdx % 2 == 0) 1f else -1f
                val rowShiftPx = dir * (sin(drift + rowIdx * 0.9f) * 90f) + (dir * turnOffset)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState(), enabled = false)
                        .graphicsLayer { translationX = rowShiftPx - 48f }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val repeated = covers + covers
                    repeated.forEach { artUrl ->
                        AsyncImage(
                            model = artUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(82.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF1A1826)),
                        )
                    }
                }
            }
        }

        // Deep atmospheric vignette + subtle violet/magenta glow for crisp readability
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to Color(0x8807070B),
                    0.42f to Color(0xC809090F),
                    0.72f to Color(0xEB08080C),
                    1.0f to Color(0xFA07070B),
                ),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFF7C3AED).copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(w * 0.25f, h * 0.22f),
                    radius = w * 0.78f,
                ),
                radius = w * 0.78f,
                center = Offset(w * 0.25f, h * 0.22f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFFEC4899).copy(alpha = 0.14f), Color.Transparent),
                    center = Offset(w * 0.85f, h * 0.45f),
                    radius = w * 0.65f,
                ),
                radius = w * 0.65f,
                center = Offset(w * 0.85f, h * 0.45f),
            )
        }
    }
}

@Composable
private fun ChooseAuthStep(
    minHeight: androidx.compose.ui.unit.Dp,
    busy: Boolean,
    onGoogleSignIn: () -> Unit,
    onCreateAccount: () -> Unit,
    onSignIn: () -> Unit,
    onGuest: () -> Unit,
    onBackToGuest: (() -> Unit)?,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = minHeight),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Stream what's new.\nKeep what's yours.",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-1.0).sp,
                    lineHeight = 39.sp,
                ),
                color = Color.White,
            )
            Text(
                text = "Your playlists, listening stats and downloads — with you on mobile and desktop.",
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                ),
                color = Color.White.copy(alpha = 0.74f),
            )

            Row(
                modifier = Modifier.padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("Cloud sync", "Spotify live", "Replay stats").forEach { pill ->
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                    ) {
                        Text(
                            text = pill,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White.copy(alpha = 0.84f),
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 36.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            GoogleContinuePill(
                onClick = onGoogleSignIn,
                busy = busy,
                bright = true,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = Color.White.copy(alpha = 0.14f))
                Text(
                    text = "  OR  ",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.9.sp,
                    ),
                    color = Color.White.copy(alpha = 0.50f),
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = Color.White.copy(alpha = 0.14f))
            }

            Button(
                onClick = onCreateAccount,
                enabled = !busy,
                shape = CircleShape,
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

            OutlinedButton(
                onClick = onSignIn,
                enabled = !busy,
                shape = CircleShape,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.White.copy(alpha = 0.06f),
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Text(
                    text = "Sign in",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
            }

            TextButton(
                onClick = onGuest,
                enabled = !busy,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 2.dp),
            ) {
                Text(
                    text = "Continue as guest",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White.copy(alpha = 0.68f),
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
}

@Composable
private fun CredentialsAuthStep(
    isSignUp: Boolean,
    busy: Boolean,
    usernameCheck: UsernameCheckState,
    onCheckUsername: (String) -> Unit,
    onGoogleSignIn: () -> Unit,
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
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }

    val passwordsMismatch = isSignUp && confirmPassword.isNotEmpty() && password != confirmPassword
    val canSubmit = !busy && if (isSignUp) {
        username.isNotBlank() &&
            usernameCheck != UsernameCheckState.TAKEN &&
            usernameCheck != UsernameCheckState.INVALID &&
            password.length >= 8 &&
            confirmPassword == password
    } else {
        identifier.isNotBlank() && password.isNotBlank()
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                modifier = Modifier.clickable(onClick = onBack),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Back",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }
            }

            TextButton(onClick = onSwitchMode) {
                Text(
                    text = if (isSignUp) "Have an account? Sign in" else "New here? Sign up",
                    color = Color.White.copy(alpha = 0.78f),
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Text(
            text = if (isSignUp) "Create your account" else "Welcome back",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = 28.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.7).sp,
            ),
            color = Color.White,
        )
        Text(
            text = if (isSignUp) {
                "Your music library and Replay stats sync everywhere."
            } else {
                "Sign in with your GAAN username or email to restore your library."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.70f),
        )

        if (isSignUp) {
            DarkAuthField(
                value = displayName,
                onValueChange = { displayName = it },
                label = "Display name",
                placeholder = "What people see on your profile",
            )
            DarkAuthField(
                value = username,
                onValueChange = {
                    username = it
                    onCheckUsername(it)
                },
                label = "Username",
                placeholder = "Letters, numbers, _ and @",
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
                    UsernameCheckState.TAKEN, UsernameCheckState.INVALID -> Color(0xFFF59E0B)
                    else -> Color.White.copy(alpha = 0.58f)
                },
            )
            DarkAuthField(
                value = email,
                onValueChange = { email = it },
                label = "Email (optional)",
                placeholder = "For password recovery",
                keyboardType = KeyboardType.Email,
            )
        } else {
            DarkAuthField(
                value = identifier,
                onValueChange = { identifier = it },
                label = "Username or email",
                placeholder = "Enter your username or email",
            )
        }

        DarkAuthField(
            value = password,
            onValueChange = { password = it },
            label = "Password",
            placeholder = if (isSignUp) "At least 8 characters" else "Enter your password",
            keyboardType = KeyboardType.Password,
            imeAction = if (isSignUp) ImeAction.Next else ImeAction.Done,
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

        if (isSignUp) {
            DarkAuthField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it },
                label = "Confirm password",
                placeholder = "Re-enter password",
                supportingText = if (passwordsMismatch) "Passwords don't match" else null,
                supportingColor = Color(0xFFFF8A8A),
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            )
        }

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
            enabled = canSubmit,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = Color(0xFF0A0A0E),
                disabledContainerColor = Color.White.copy(alpha = 0.25f),
                disabledContentColor = Color.White.copy(alpha = 0.55f),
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
                text = if (isSignUp) "Create account" else "Sign in",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            HorizontalDivider(modifier = Modifier.weight(1f), color = Color.White.copy(alpha = 0.14f))
            Text(
                text = "  OR  ",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.9.sp,
                ),
                color = Color.White.copy(alpha = 0.50f),
            )
            HorizontalDivider(modifier = Modifier.weight(1f), color = Color.White.copy(alpha = 0.14f))
        }

        GoogleContinuePill(
            onClick = onGoogleSignIn,
            busy = busy,
            bright = false,
        )
    }
}

@Composable
private fun GoogleContinuePill(
    onClick: () -> Unit,
    busy: Boolean,
    bright: Boolean,
) {
    val bg = if (bright) Color.White else Color(0xFF191922).copy(alpha = 0.92f)
    val fg = if (bright) Color(0xFF111115) else Color.White
    val border = if (bright) Color.White.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.2f)

    OutlinedButton(
        onClick = onClick,
        enabled = !busy,
        shape = CircleShape,
        border = BorderStroke(1.dp, border),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = bg,
            contentColor = fg,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp),
    ) {
        if (busy) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = fg,
            )
        } else {
            GoogleMark(modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = "Continue with Google",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = fg,
        )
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
        Surface(
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.08f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
            modifier = Modifier.clickable(onClick = onBack),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Back",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White.copy(alpha = 0.85f),
                )
            }
        }

        Text(
            text = "Continue on this device",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = 28.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.7).sp,
            ),
            color = Color.White,
        )
        Text(
            text = "Everything stays on this phone. You can sign in anytime without losing playlists or Replay stats.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.70f),
        )
        DarkAuthField(
            value = guestName,
            onValueChange = { guestName = it },
            label = "Display name (optional)",
            placeholder = "Listener",
            imeAction = ImeAction.Done,
        )
        Spacer(Modifier.height(4.dp))
        Button(
            onClick = { onSubmit(guestName.ifBlank { "Guest" }) },
            enabled = !busy,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = Color(0xFF0A0A0E),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) {
            Text("Start listening", fontWeight = FontWeight.Bold)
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
            text = "Choose a username",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = 28.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.7).sp,
            ),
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
        color = Color(0xFF101018).copy(alpha = 0.80f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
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
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                        containerColor = Color.White.copy(alpha = 0.20f),
                        contentColor = Color.White,
                        disabledContainerColor = Color.White.copy(alpha = 0.08f),
                        disabledContentColor = Color.White.copy(alpha = 0.45f),
                    ),
                    modifier = Modifier.height(50.dp),
                ) {
                    Text("Save", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color(0xFF101018).copy(alpha = 0.80f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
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
        border = BorderStroke(1.dp, Color(0xFFE5484D).copy(alpha = 0.50f)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color(0xFF1B1014).copy(alpha = 0.78f),
            contentColor = Color(0xFFFF8A8A),
        ),
        shape = CircleShape,
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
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
        color = Color(0xFF101018).copy(alpha = 0.80f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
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
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                        containerColor = Color.White.copy(alpha = 0.20f),
                        contentColor = Color.White,
                        disabledContainerColor = Color.White.copy(alpha = 0.08f),
                        disabledContentColor = Color.White.copy(alpha = 0.45f),
                    ),
                    modifier = Modifier.height(50.dp),
                ) {
                    Text("Save", fontWeight = FontWeight.SemiBold)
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
    placeholder: String = "",
    supportingText: String? = null,
    supportingColor: Color = Color.White.copy(alpha = 0.58f),
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: @Composable (() -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val borderColor = if (focused) Color.White.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.14f)
    val bgColor = if (focused) Color(0xFF191923).copy(alpha = 0.92f) else Color(0xFF13131B).copy(alpha = 0.85f)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White.copy(alpha = 0.72f),
            )
            if (!supportingText.isNullOrBlank()) {
                Text(
                    text = supportingText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = supportingColor,
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = bgColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.36f),
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Normal,
                        ),
                        cursorBrush = SolidColor(Color.White),
                        visualTransformation = visualTransformation,
                        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { focused = it.isFocused },
                    )
                }
                if (trailingIcon != null) {
                    trailingIcon()
                }
            }
        }
    }
}

@Composable
private fun GoogleMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = minOf(w, h)
        val stroke = s * 0.20f
        val r = s / 2f - stroke / 2f
        val cx = w / 2f
        val cy = h / 2f
        val topLeft = Offset(cx - r, cy - r)
        val arcSize = androidx.compose.ui.geometry.Size(r * 2f, r * 2f)

        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -142f,
            sweepAngle = 97f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke),
        )
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 142f,
            sweepAngle = 76f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke),
        )
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 42f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke),
        )
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -4f,
            sweepAngle = 48f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke),
        )
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(cx, cy),
            end = Offset(cx + r + stroke * 0.42f, cy),
            strokeWidth = stroke,
        )
    }
}
