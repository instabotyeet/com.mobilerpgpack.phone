package com.mobilerpgpack.phone.ui.screen.screencontrols

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.MutableLiveData
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.libsdl3.app.onKeyDown

internal object MenuPadState {
    const val CONSOLE = 2
    val state = MutableLiveData(0)
}

/** The buttons of the engine's menus and console, in place of the game's. */
@Composable
internal fun MenuPad(state: Int, onKeyboard: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        PadButton("⌨", Modifier.align(Alignment.TopStart), onPress = onKeyboard)
        PadButton("BACK", Modifier.align(Alignment.TopEnd), width = 76.dp) { send(KeyEvent.KEYCODE_ESCAPE) }
        // the console has the keyboard up: nothing else is needed, and it would be in the way
        if (state != MenuPadState.CONSOLE) MenuKeys()
    }
}

@Composable
private fun BoxScope.MenuKeys() {
    // one round pad, away from the corner where a thumb can reach it
    Box(
        modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(start = 44.dp, bottom = 12.dp)
            .size(164.dp)
            .clip(CircleShape)
            .background(Color(0x55101620))
            .border(1.dp, Color(0x33FFFFFF), CircleShape)
            .padding(4.dp)
    ) {
        PadKey("▲", Modifier.align(Alignment.TopCenter), KeyEvent.KEYCODE_DPAD_UP)
        PadKey("◀", Modifier.align(Alignment.CenterStart), KeyEvent.KEYCODE_DPAD_LEFT)
        PadKey("▶", Modifier.align(Alignment.CenterEnd), KeyEvent.KEYCODE_DPAD_RIGHT)
        PadKey("▼", Modifier.align(Alignment.BottomCenter), KeyEvent.KEYCODE_DPAD_DOWN)
    }
    PadButton(
        "ENTER",
        Modifier.align(Alignment.BottomEnd).padding(end = 44.dp, bottom = 44.dp),
        width = 112.dp,
        color = Color(0xCC8E2323)
    ) { send(KeyEvent.KEYCODE_ENTER) }
}

@Composable
private fun PadKey(label: String, modifier: Modifier, keyCode: Int) =
    PadButton(label, modifier, width = 52.dp, height = 52.dp, repeats = true) { send(keyCode) }

private fun send(keyCode: Int) = onKeyDown(keyCode, delayBeforeKeyRelease = 50L)

@Composable
private fun PadButton(
    label: String,
    modifier: Modifier = Modifier,
    width: Dp = 56.dp,
    height: Dp = 56.dp,
    color: Color = Color(0x99151B24),
    repeats: Boolean = false,
    onPress: () -> Unit
) {
    val shape = RoundedCornerShape(height / 2)
    Box(
        modifier = modifier
            .size(width, height)
            .clip(shape)
            .background(color)
            .border(1.dp, Color(0x66FFFFFF), shape)
            .pointerInput(label) {
                detectTapGestures(onPress = {
                    coroutineScope {
                        val job = launch {
                            onPress()
                            if (repeats) {
                                delay(400L)
                                while (true) {
                                    onPress()
                                    delay(110L)
                                }
                            }
                        }
                        tryAwaitRelease()
                        job.cancel()
                    }
                })
            },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontSize = if (label.length > 2) 13.sp else 22.sp, fontWeight = FontWeight.Bold)
    }
}
