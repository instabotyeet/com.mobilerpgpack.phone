package com.mobilerpgpack.phone.ui.screen.screencontrols.sdl3

import com.mobilerpgpack.phone.engine.EngineTypes
import com.mobilerpgpack.phone.ui.screen.screencontrols.ControlsType
import com.mobilerpgpack.phone.ui.screen.screencontrols.ViewRenderRule
import com.mobilerpgpack.phone.ui.screen.screencontrols.sdl.KeyboardType
import com.mobilerpgpack.phone.ui.screen.screencontrols.sdl.SDLImageButton
import com.mobilerpgpack.phone.ui.screen.screencontrols.sdl.SDLKeyboard
import com.mobilerpgpack.phone.ui.screen.screencontrols.ViewState.Companion.NOT_EXISTING_RES
import org.koin.core.component.inject
import org.koin.core.qualifier.named
import org.libsdl3.app.SDLActivity.onNativeKeyDown
import org.libsdl3.app.SDLActivity.onNativeKeyUp

/** Opens the UZDoom console and brings up the on-screen keyboard in the same press. */
class SDL3ConsoleButton(
    engineType: EngineTypes,
    offsetXPercent: Float = 0f,
    offsetYPercent: Float = 0f,
    sizePercent: Float = 0.13f,
    alpha: Float = 0.65f,
    sdlKeyEvent: Int = 0,
    buttonResId: Int = NOT_EXISTING_RES,
    defaultViewRenderRule: ViewRenderRule = ViewRenderRule.Default,
    controlsType: ControlsType = ControlsType.Default,
    isDeleted: Boolean = false,
    consumeTouchEventsByDefault: Boolean = true,
    ignoreOutOfBoundsTouchEvents: Boolean = false,
    showInQuickPanel: Boolean = false
) : SDLImageButton(
    id = "open_console",
    engineType = engineType,
    offsetXPercent = offsetXPercent,
    offsetYPercent = offsetYPercent,
    sizePercent = sizePercent,
    alpha = alpha,
    sdlKeyEvent = sdlKeyEvent,
    buttonResId = buttonResId,
    defaultViewRenderRule = defaultViewRenderRule,
    controlsType = controlsType,
    isDeleted = isDeleted,
    consumeTouchEventsByDefault = consumeTouchEventsByDefault,
    ignoreOutOfBoundsTouchEvents = ignoreOutOfBoundsTouchEvents,
    showInQuickPanel = showInQuickPanel
) {
    private val keyboard: SDLKeyboard by inject(named(KeyboardType.SDL3Keyboard.name))

    override fun onTouchDown(keyCode: Int) {
        onNativeKeyDown(keyCode)
        keyboard.showKeyboard()
    }

    override fun onTouchUp(keyCode: Int) {
        onNativeKeyUp(keyCode)
    }
}
