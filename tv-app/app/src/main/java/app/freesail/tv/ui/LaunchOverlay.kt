package app.freesail.tv.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import app.freesail.tv.R
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Restrained, non-blocking branded reveal shown once per cold process launch.
 *
 * Uses the exact existing [R.drawable.fs_sails] mark and FreeSail wordmark over [FsColors.Background].
 * The underlying screen composes and fetches data immediately underneath; this overlay never
 * blocks startup and removes itself as soon as the reveal finishes (or on early key input).
 */
@Composable
fun LaunchOverlay(
    onFinished: () -> Unit,
) {
    val finished = rememberUpdatedState(onFinished)
    val logoScale = remember { Animatable(0.90f) }
    val logoAlpha = remember { Animatable(0f) }
    val wordmarkAlpha = remember { Animatable(0f) }
    val curtainAlpha = remember { Animatable(1f) }
    val exitScale = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        coroutineScope {
            launch { logoAlpha.animateTo(1f, FsMotion.fastEffects()) }
            launch { logoScale.animateTo(1f, FsMotion.spatial()) }
            launch {
                delay(70)
                wordmarkAlpha.animateTo(1f, FsMotion.effects())
            }
        }
        delay(170)
        coroutineScope {
            launch { exitScale.animateTo(1.03f, FsMotion.fastEffects()) }
            launch { curtainAlpha.animateTo(0f, FsMotion.fastEffects()) }
        }
        finished.value()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = curtainAlpha.value }
            .background(FsColors.Background),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.graphicsLayer {
                val s = logoScale.value * exitScale.value
                scaleX = s
                scaleY = s
                alpha = logoAlpha.value
            },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.px),
        ) {
            Image(
                painter = painterResource(R.drawable.fs_sails),
                contentDescription = null,
                modifier = Modifier
                    .size(72.px)
                    .clip(RoundedCornerShape(18.px))
                    .background(Color.Black),
            )
            Row(modifier = Modifier.graphicsLayer { alpha = wordmarkAlpha.value }) {
                Text("Free", style = MaterialTheme.typography.displaySmall)
                Text("Sail", color = FsColors.Accent, style = MaterialTheme.typography.displaySmall)
            }
        }
    }
}
