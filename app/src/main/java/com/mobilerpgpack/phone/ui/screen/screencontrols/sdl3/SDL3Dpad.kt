package com.mobilerpgpack.phone.ui.screen.screencontrols.sdl3

import com.mobilerpgpack.phone.engine.EngineTypes
import com.mobilerpgpack.phone.ui.screen.screencontrols.ControlsType
import com.mobilerpgpack.phone.ui.screen.screencontrols.sdl.Dpad
import com.mobilerpgpack.phone.ui.screen.screencontrols.ViewRenderRule
import org.libsdl3.app.SDLActivity.*

class SDL3Dpad(
    engineType: EngineTypes,
    offsetXPercent: Float = 0f,
    offsetYPercent: Float = 0f,
    sizePercent: Float = 0.25f,
    defaultViewRenderRule: ViewRenderRule = ViewRenderRule.Default,
    controlsType: ControlsType = ControlsType.Default,
    isDeleted: Boolean = false,
    consumeTouchEventsByDefault: Boolean = true,
    ignoreOutOfBoundsTouchEvents: Boolean = false,
    showInQuickPanel: Boolean = false,
    viewId: String = "dpad"
) : Dpad(
    engineType = engineType,
    offsetXPercent = offsetXPercent,
    offsetYPercent = offsetYPercent,
    sizePercent = sizePercent,
    viewId = viewId,
    defaultViewRenderRule = defaultViewRenderRule,
    controlsType = controlsType,
    isDeleted = isDeleted,
    consumeTouchEventsByDefault = consumeTouchEventsByDefault,
    ignoreOutOfBoundsTouchEvents = ignoreOutOfBoundsTouchEvents,
    showInQuickPanel = showInQuickPanel
) {
    override fun onTouchDown(keyCode: Int) = onNativeKeyDown(keyCode)

    override fun onTouchUp(keyCode: Int) = onNativeKeyUp(keyCode)
}
