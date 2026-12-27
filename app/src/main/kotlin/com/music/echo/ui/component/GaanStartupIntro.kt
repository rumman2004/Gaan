package iad1tya.echo.music.ui.component

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import iad1tya.echo.music.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Soft deceleration: quick start, long gentle finish.
private val SmoothOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val RippleEasing = CubicBezierEasing(0.33f, 1f, 0.68f, 1f)

private const val LOGO_IN_MS = 650
private const val RIPPLE_COUNT = 3
private const val RIPPLE_MS = 1100
private const val RIPPLE_STAGGER_MS = 180L
private const val HOLD_MS = 1350L
private const val EXIT_MS = 350

/**
 * Tracks per-process cold start so the startup brand reveal + Dmaj9 chime
 * plays once per launch, matching Gaan iOS `src/services/intro.ts`.
 */
object GaanStartupIntroState {
    @Volatile
    private var playedInThisProcess = false

    fun shouldPlay(): Boolean = !playedInThisProcess

    fun markPlayed() {
        playedInThisProcess = true
    }
}

/**
 * Launch brand reveal and Dmaj9 chime: the GAAN lockup eases in, soft ripples
 * spread from behind it, then the whole screen fades into the app.
 */
@Composable
fun GaanStartupIntro(
    onDone: () -> Unit = {},
) {
    val shouldPlay = remember { GaanStartupIntroState.shouldPlay() }
    var visible by remember { mutableStateOf(shouldPlay) }
    if (!visible) return

    val appContext = LocalContext.current.applicationContext
    val currentOnDone by rememberUpdatedState(onDone)
    val colorScheme = MaterialTheme.colorScheme
    val rippleColor = colorScheme.primary
    val wordmarkTint =
        if (colorScheme.surface.luminance() > 0.5f) Color.Black else Color.White

    val overlayAlpha = remember { Animatable(1f) }
    val logoProgress = remember { Animatable(0f) }
    val wordmarkProgress = remember { Animatable(0f) }
    val ripples = remember { List(RIPPLE_COUNT) { Animatable(0f) } }

    LaunchedEffect(Unit) {
        GaanStartupIntroState.markPlayed()

        // Not tied to the overlay, so the chime can ring out after the fade.
        launch(Dispatchers.IO) { playIntroChime(appContext) }

        launch {
            logoProgress.animateTo(1f, tween(LOGO_IN_MS, easing = SmoothOut))
        }
        launch {
            delay(120L)
            wordmarkProgress.animateTo(1f, tween(LOGO_IN_MS, easing = SmoothOut))
        }
        ripples.forEachIndexed { index, ripple ->
            launch {
                delay(index * RIPPLE_STAGGER_MS)
                // Linear time; easing is applied to the radius while drawing.
                ripple.animateTo(1f, tween(RIPPLE_MS, easing = LinearEasing))
            }
        }

        delay(HOLD_MS)
        overlayAlpha.animateTo(0f, tween(EXIT_MS, easing = FastOutSlowInEasing))
        visible = false
        currentOnDone()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = overlayAlpha.value }
            .background(colorScheme.surface)
            // Block taps from reaching the app underneath during the intro.
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent().changes.forEach { it.consume() }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val startRadius = 90.dp.toPx() // clears the logo and wordmark
            val endRadius = 190.dp.toPx()

            ripples.forEach { ripple ->
                val t = ripple.value
                val fadeIn = (t / 0.18f).coerceAtMost(1f)
                val fadeOut = (1f - t) * (1f - t)
                val strength = fadeIn * fadeOut
                if (strength <= 0.001f) return@forEach

                val radius =
                    startRadius + (endRadius - startRadius) * RippleEasing.transform(t)

                // Soft glow trailing inside the ring
                drawCircle(
                    brush = Brush.radialGradient(
                        0.65f to rippleColor.copy(alpha = 0f),
                        1f to rippleColor.copy(alpha = 0.22f * strength),
                        center = center,
                        radius = radius,
                    ),
                    radius = radius,
                )
                // Hairline edge that thins as it travels
                drawCircle(
                    color = rippleColor.copy(alpha = 0.60f * strength),
                    radius = radius,
                    style = Stroke(width = (2f - 1.25f * t).dp.toPx()),
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.graphicsLayer {
                // Gentle push forward while the screen fades out
                val scale = 1f + 0.05f * (1f - overlayAlpha.value)
                scaleX = scale
                scaleY = scale
            },
        ) {
            Image(
                painter = painterResource(R.drawable.gaan_transparent_logo),
                contentDescription = "GAAN",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(72.dp)
                    .graphicsLayer {
                        val p = logoProgress.value
                        alpha = p
                        scaleX = 0.90f + 0.10f * p
                        scaleY = 0.90f + 0.10f * p
                    }
                    .clip(RoundedCornerShape(16.dp)),
            )
            Image(
                painter = painterResource(R.drawable.gaan_wordmark),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.tint(wordmarkTint),
                modifier = Modifier
                    .width(105.dp)
                    .height(35.dp)
                    .graphicsLayer {
                        val p = wordmarkProgress.value
                        alpha = p
                        translationY = (1f - p) * 8.dp.toPx()
                    },
            )
        }
    }
}

private fun playIntroChime(context: Context) {
    val player = MediaPlayer()
    try {
        player.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        context.resources.openRawResourceFd(R.raw.intro_chime).use { afd ->
            player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
        }
        player.setVolume(0.8f, 0.8f)
        player.setOnCompletionListener { it.release() }
        player.prepare()
        player.start()
    } catch (_: Exception) {
        player.release()
    }
}