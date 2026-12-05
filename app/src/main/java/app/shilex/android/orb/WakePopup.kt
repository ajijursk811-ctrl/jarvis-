package app.shilex.android.orb

import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.shilex.android.Diag
import app.shilex.android.R
import app.shilex.android.assistant.Phase
import app.shilex.android.assistant.VoiceSession
import kotlinx.coroutines.delay

/**
 * The small listening card that pops up from the bottom when the wake word or a shake wakes
 * Masuka. No app opens. The orb stays pinned in place: at rest it breathes very slowly and
 * softly; while she listens or speaks it beats like a heartbeat with her voice, and its colour
 * moves red, pink and violet. It closes with the X, or a few seconds after she stops.
 */
object WakePopup {
    private var host: OverlayHost? = null

    fun show(context: Context) {
        val app = context.applicationContext
        if (host != null || !FloatingOrb.allowed(app)) return
        val windows = app.getSystemService(WindowManager::class.java)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.BOTTOM }
        val overlay = OverlayHost(app)
        overlay.open { PopupCard(app) { close(app) } }
        runCatching { windows.addView(overlay.view, params) }
            .onSuccess { host = overlay; Diag.i("popup: shown") }
            .onFailure { Diag.w("popup: couldn't show (${it.javaClass.simpleName})") }
    }

    fun close(context: Context) {
        val overlay = host ?: return
        host = null
        runCatching { context.applicationContext.getSystemService(WindowManager::class.java).removeView(overlay.view) }
        overlay.close()
        Diag.i("popup: hidden")
    }
}

/** The colours the main orb moves through while she talks (red, pink, violet). */
private val TALK_COLOURS = listOf(
    Color(0xFFFF2B2B), Color(0xFFFF4FA3), Color(0xFFB04DFF), Color(0xFFFF2B2B),
)
private val REST_GREEN = Color(0xFF39FF4F)
private val RIM_BLUE = Color(0xFF3D9BFF)

@Composable
private fun PopupCard(context: Context, onClose: () -> Unit) {
    val session = VoiceSession.get(context)
    val ui by session.state.collectAsStateWithLifecycle()
    val level by session.level.collectAsStateWithLifecycle()
    val talking = ui.phase == Phase.Listening || ui.phase == Phase.Speaking || ui.phase == Phase.Connecting

    // Close a few seconds after she stops, so the card doesn't hang around.
    LaunchedEffect(ui.phase) {
        if (ui.phase == Phase.Off) {
            delay(6_000)
            onClose()
        }
    }

    // At rest: a very slow, very soft breath. Nothing moves when she is not talking.
    val rest = rememberInfiniteTransition(label = "rest")
    val breath by rest.animateFloat(
        initialValue = 1f,
        targetValue = 1.02f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 3600, easing = LinearEasing), repeatMode = androidx.compose.animation.core.RepeatMode.Reverse),
        label = "breath",
    )
    // While talking: a heartbeat that follows the loudness of her voice, with a quick beat up and a slow fall.
    val beat by animateFloatAsState(
        targetValue = if (talking) 1f + 0.22f * level.coerceIn(0f, 1f) else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "beat",
    )
    // Colour cycles only while she talks; at rest it is the steady green.
    val colourCycle = rememberInfiniteTransition(label = "colour")
    val phase by colourCycle.animateFloat(
        initialValue = 0f,
        targetValue = (TALK_COLOURS.size - 1).toFloat(),
        animationSpec = infiniteRepeatable(tween(durationMillis = 2400, easing = LinearEasing)),
        label = "phase",
    )
    val mainColour = if (talking) {
        val i = phase.toInt().coerceIn(0, TALK_COLOURS.size - 2)
        val t = phase - i
        lerp(TALK_COLOURS[i], TALK_COLOURS[i + 1], t)
    } else {
        REST_GREEN
    }

    Box(Modifier.fillMaxWidth().aspectRatio(1.05f)) {
        // The card: transparent background, neon border and text, as designed.
        Image(
            painter = painterResource(R.drawable.masuka_popup_card),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize(),
        )
        // The orb, pinned to the same spot. Its scale is the only thing that changes.
        val scale = if (talking) beat else breath
        Box(
            Modifier
                .fillMaxWidth(0.62f)
                .aspectRatio(1f)
                .align(Alignment.Center)
                .scale(scale),
        ) {
            // The blue side of the ring, always blue.
            Image(
                painter = painterResource(R.drawable.masuka_orb_rim),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.tint(RIM_BLUE, BlendMode.SrcIn),
                modifier = Modifier.fillMaxSize(),
            )
            // The main glow, which takes the colour.
            Image(
                painter = painterResource(R.drawable.masuka_orb_main),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.tint(mainColour, BlendMode.SrcIn),
                modifier = Modifier.fillMaxSize(),
            )
        }
        // The close area at the top right (the X in the design).
        Box(
            Modifier
                .fillMaxWidth(0.16f)
                .fillMaxHeight(0.14f)
                .align(Alignment.TopEnd)
                .clickable { onClose() },
        )
    }
}

private fun lerp(a: Color, b: Color, t: Float): Color = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
    alpha = 1f,
)
