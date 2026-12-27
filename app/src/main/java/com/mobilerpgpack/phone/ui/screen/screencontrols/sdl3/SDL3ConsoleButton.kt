package com.mobilerpgpack.phone.ui.screen.screencontrols.sdl3

import android.view.KeyEvent
import com.mobilerpgpack.phone.engine.EngineTypes
import com.mobilerpgpack.phone.ui.screen.screencontrols.ControlsType
import com.mobilerpgpack.phone.ui.screen.screencontrols.ViewRenderRule
import com.mobilerpgpack.phone.ui.screen.screencontrols.ViewState.Companion.NOT_EXISTING_RES
import com.mobilerpgpack.phone.ui.screen.screencontrols.sdl.SDLImageButton
import com.mobilerpgpack.phone.ui.screen.screencontrols.sdl.SDLKeyboard
import org.koin.core.component.inject
import org.koin.core.qualifier.named
import org.libsdl3.app.SDLActivity.onNativeKeyDown
import org.libsdl3.app.SDLActivity.onNativeKeyUp

/**
 * Opens the UZDoom console and immediately brings up the in-app keyboard.
 * The keyboard's Done action sends Enter, so users can submit console commands
 * without using the unrelated attack/fire control.
 */
class SDL3ConsoleButton(
    id: String,
    engineType: EngineTypes,
    offsetXPercent: Float = 0f,
    offsetYPercent: Float = 0f,
    sizePercent: Float = 0.13f,
    alpha: Float = 0.65f,
    sdlKeyEvent: Int = KeyEvent.KEYCODE_GRAVE,
    buttonResId: Int = NOT_EXISTING_RES,
    useToggle: Boolean = false,
    defaultViewRenderRule: ViewRenderRule = ViewRenderRule.Default,
    controlsType: ControlsType = ControlsType.Default,
    isDeleted: Boolean = false,
    consumeTouchEventsByDefault: Boolean = true,
    ignoreOutOfBoundsTouchEvents: Boolean = false,
    showInQuickPanel: Boolean = false
) : SDLImageButton(
    id, engineType, offsetXPercent, offsetYPercent, sizePercent, alpha, sdlKeyEvent,
    buttonResId, useToggle, defaultViewRenderRule, controlsType, isDeleted,
    consumeTouchEventsByDefault, ignoreOutOfBoundsTouchEvents, showInQuickPanel
) {
    private val keyboard: SDLKeyboard by inject(named("SDL3Keyboard"))

    override fun onTouchDown(keyCode: Int) {
        onNativeKeyDown(keyCode)
    }

    override fun onTouchUp(keyCode: Int) {
        onNativeKeyUp(keyCode)
        keyboard.showKeyboard(useReturnButton = true)
    }
}
