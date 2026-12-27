package com.mobilerpgpack.phone.ui.screen.screencontrols

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.mobilerpgpack.phone.engine.EngineTypes
import com.mobilerpgpack.phone.ui.screen.screencontrols.ViewState.Companion.NOT_EXISTING_RES
import com.mobilerpgpack.phone.ui.screen.screencontrols.utils.touchListenerModifier
import org.koin.core.component.KoinComponent

abstract class ImageButton(
    id: String,
    val engineType: EngineTypes,
    private val offsetXPercent: Float = 0f,
    private val offsetYPercent: Float = 0f,
    private val sizePercent: Float = 0.13f,
    private val alpha: Float = 0.65f,
    private val buttonResId: Int = NOT_EXISTING_RES,
    defaultViewRenderRule: ViewRenderRule = ViewRenderRule.Default,
    controlsType: ControlsType = ControlsType.Default,
    isDeleted : Boolean = false,
    consumeTouchEventsByDefault : Boolean = true,
    ignoreOutOfBoundsTouchEvents : Boolean = false,
    showInQuickPanel : Boolean = false) : IScreenControlsView, KoinComponent {

    final override var screenController: IScreenController? = null

    final override val viewState: ViewState = ViewState(
        id,
        engineType,
        offsetXPercent = offsetXPercent,
        offsetYPercent = offsetYPercent,
        sizePercent = sizePercent,
        buttonResId = buttonResId,
        alpha = alpha,
        defaultViewRenderRule = defaultViewRenderRule,
        controlsType = controlsType,
        isDeletedInitialState = isDeleted,
        alwaysConsumeTouchEvents = false,
        consumeTouchEventsInitialState = consumeTouchEventsByDefault,
        touchEventsCanIgnoreOutOfBounds = true,
        ignoreOutOfBoundsTouchEventsInitialState = ignoreOutOfBoundsTouchEvents,
        showInQuickPanelInitialState = showInQuickPanel
    )

    @Composable
    override fun DrawView(isEditMode: Boolean, inGame: Boolean, size: Dp) {
        val viewState = remember { viewState }
        Image(painter = painterResource(id = viewState.buttonResId),
            contentDescription = viewState.id,
            // a round translucent plate with the icon inside, as in mobile shooters
            modifier = Modifier.interactiveControlModifier(isEditMode, inGame)
                .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                .padding(size * 0.2f)
        )
    }

    protected abstract fun onClick(context: Context)

    @Composable
    protected fun Modifier.interactiveControlModifier(isEditMode: Boolean, inGame: Boolean,
                                                      changeItemColor : Boolean = true): Modifier {
        val modifier = this
            .fillMaxSize()
            .minimumInteractiveComponentSize()

        if (!inGame){
            return modifier
        }

        val context = LocalContext.current
        return modifier.touchListenerModifier(isEditMode, viewState,changeItemColor, onTouchDown = {
            onClick(context)
        })
    }
}