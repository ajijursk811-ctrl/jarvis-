package app.shilex.android.orb

import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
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
 * The small "Listening" card that pops up from the bottom when the wake word or a shake wakes
 * Masuka. It is a window over the current app: no app is opened, the mic and conversation
 * just start. It closes itself a few seconds after she stops, or with the X.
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

@Composable
private fun PopupCard(context: Context, onClose: () -> Unit) {
    val session = VoiceSession.get(context)
    val ui by session.state.collectAsStateWithLifecycle()
    val level by session.level.collectAsStateWithLifecycle()
    val listening = ui.phase != Phase.Off

    // Close a few seconds after she stops talking, so the card doesn't hang around.
    LaunchedEffect(ui.phase) {
        if (ui.phase == Phase.Off) {
            delay(6_000)
            onClose()
        }
    }

    val spin = rememberInfiniteTransition(label = "orb")
    val angle by spin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 9000, easing = LinearEasing)),
        label = "spin",
    )
    val pulse = 1f + 0.06f * level.coerceIn(0f, 1f)

    Box(Modifier.fillMaxWidth().aspectRatio(0.96f)) {
        // The card: its own transparent background, neon border and text.
        Image(
            painter = painterResource(R.drawable.masuka_popup_card),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize(),
        )
        // The glowing orb spins and pulses with her voice.
        Image(
            painter = painterResource(R.drawable.masuka_popup_orb),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth(0.46f)
                .aspectRatio(1f)
                .align(Alignment.Center)
                .rotate(if (listening) angle else 0f)
                .scale(pulse)
                .alpha(if (listening) 1f else 0.55f),
        )
        // The close X at the top right.
        Box(
            Modifier
                .fillMaxWidth(0.16f)
                .fillMaxHeight(0.14f)
                .align(Alignment.TopEnd)
                .clickable { onClose() },
        )
    }
}
