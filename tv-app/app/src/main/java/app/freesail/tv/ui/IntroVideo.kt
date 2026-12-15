package app.freesail.tv.ui

import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay

/** The launch animation plays once per process, so only on a cold start. */
object Intro {
    var played = false
}

/**
 * Full-screen FreeSail logo animation (res/raw/intro.mp4, 5.2 s, square, black background).
 * Any remote button skips it, and so does Back. If the video can't play, or the TV
 * pauses it, we move on anyway after a few seconds.
 */
@Composable
fun IntroVideo(onDone: () -> Unit) {
    val done by rememberUpdatedState(onDone)
    val finished = remember { booleanArrayOf(false) }
    val finish = { if (!finished[0]) { finished[0] = true; done() } }
    val focus = remember { FocusRequester() }

    BackHandler { finish() }
    LaunchedEffect(Unit) {
        focus.requestFocus()
        delay(8_000)
        finish()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focus)
            .onKeyEvent { if (it.type == KeyEventType.KeyUp) finish(); true }
            .focusable(),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            modifier = Modifier.fillMaxHeight(0.7f).aspectRatio(1f),
            factory = { context ->
                VideoView(context).apply {
                    isFocusable = false // keys go to the Box above, which skips
                    setVideoURI(Uri.parse("android.resource://${context.packageName}/${app.freesail.tv.R.raw.intro}"))
                    setOnPreparedListener { it.setVolume(0f, 0f) }
                    setOnCompletionListener { finish() }
                    setOnErrorListener { _, _, _ -> finish(); true }
                    start()
                }
            },
            onRelease = { it.stopPlayback() },
        )
    }
}
