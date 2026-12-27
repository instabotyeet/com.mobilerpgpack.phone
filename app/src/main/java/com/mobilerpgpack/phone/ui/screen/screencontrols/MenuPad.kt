package com.mobilerpgpack.phone.ui.screen.screencontrols

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
    Column(modifier = Modifier.align(Alignment.BottomStart), horizontalAlignment = Alignment.CenterHorizontally) {
        PadButton("▲", repeats = true) { send(KeyEvent.KEYCODE_DPAD_UP) }
        Row {
            PadButton("◀", repeats = true) { send(KeyEvent.KEYCODE_DPAD_LEFT) }
            Spacer(Modifier.width(56.dp))
            PadButton("▶", repeats = true) { send(KeyEvent.KEYCODE_DPAD_RIGHT) }
        }
        PadButton("▼", repeats = true) { send(KeyEvent.KEYCODE_DPAD_DOWN) }
    }
    Column(modifier = Modifier.align(Alignment.BottomEnd)) {
        PadButton("ENTER", width = 92.dp) { send(KeyEvent.KEYCODE_ENTER) }
        Spacer(Modifier.height(12.dp))
    }
}

private fun send(keyCode: Int) = onKeyDown(keyCode, delayBeforeKeyRelease = 50L)

@Composable
private fun PadButton(
    label: String,
    modifier: Modifier = Modifier,
    width: Dp = 56.dp,
    repeats: Boolean = false,
    onPress: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .size(width, 56.dp)
            .clip(shape)
            .background(Color(0x99151B24))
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
