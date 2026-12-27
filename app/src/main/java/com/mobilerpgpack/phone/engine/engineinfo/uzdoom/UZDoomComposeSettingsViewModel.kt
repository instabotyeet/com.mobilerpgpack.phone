package com.mobilerpgpack.phone.engine.engineinfo.uzdoom

import android.content.Context
import com.mobilerpgpack.phone.engine.EngineTypes
import com.mobilerpgpack.phone.engine.engineinfo.utils.UZDoomModsModel
import com.mobilerpgpack.phone.engine.engineinfo.utils.viewmodel.IniViewModel
import com.mobilerpgpack.phone.main.KoinModulesProvider
import com.mobilerpgpack.phone.utils.Ini
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.core.component.inject
import org.koin.core.qualifier.named

class UZDoomComposeSettingsViewModel : IniViewModel(){
    private val context : Context by inject ()
    private val scope : CoroutineScope by inject (
        named(KoinModulesProvider.MAIN_THREAD_COROUTINE_KEY))
    // the engine runs the Dev build only (UZDoomEngineInfo): a "Legacy" version left in old preferences
    // made these settings edit an ini the engine never reads
    private val uzDoomIni : Ini by lazy {
        Ini ("${UZDoomEngineInfo.DEV_GZDOOM_USER_FOLDER_NAME}/uzdoom.ini", removeSpacesBetweenSeparator = true)
    }
    @Volatile
    private var isEngineVersionSaving = false

    val uzDoomMods : UZDoomModsModel by inject (named(EngineTypes.UZDoom.toString()))

    val renderAPIAsLiveData by lazy {
        uzDoomIni.getIntValue(PREFERRED_RENDER_API)
    }
    val autoLoadBrightMapsAsLiveData by lazy {
        uzDoomIni.getBooleanValue(AUTOLOAD_BRIGHTMAPS)
    }
    val autoLoadWideScreenAsLiveData by lazy {
        uzDoomIni.getBooleanValue(AUTOLOAD_WIDESCREEN)
    }
    val autoLoadLightsAsLiveData by lazy {
        uzDoomIni.getBooleanValue(AUTOLOAD_LIGHTS)
    }

    val pbrLightAsLiveData by lazy { uzDoomIni.getFloatValue(PBR_LIGHT, 1f) }
    val pbrReflectAsLiveData by lazy { uzDoomIni.getFloatValue(PBR_REFLECT, 0.5f) }
    val pbrShineAsLiveData by lazy { uzDoomIni.getFloatValue(PBR_SHINE, 1f) }
    val pbrRoughAsLiveData by lazy { uzDoomIni.getFloatValue(PBR_ROUGH, 1f) }
    val pbrFillAsLiveData by lazy { uzDoomIni.getFloatValue(PBR_FILL, 1f) }
    val pbrMetalAsLiveData by lazy { uzDoomIni.getFloatValue(PBR_METAL, 1f) }
    val pbrAoAsLiveData by lazy { uzDoomIni.getFloatValue(PBR_AO, 1f) }
    val pbrEnvContrastAsLiveData by lazy { uzDoomIni.getFloatValue(PBR_ENV_CONTRAST, 1f) }

    val pbrReliefAsLiveData by lazy { uzDoomIni.getFloatValue(PBR_RELIEF, 1f) }
    val pbrAmbientAsLiveData by lazy { uzDoomIni.getFloatValue(PBR_AMBIENT, 1f) }

    var pbrRelief: Float
        get() = pbrReliefAsLiveData.value ?: 1f
        set(value) = uzDoomIni.setValue(PBR_RELIEF, value.coerceIn(0f, 4f))
    var pbrAmbient: Float
        get() = pbrAmbientAsLiveData.value ?: 1f
        set(value) = uzDoomIni.setValue(PBR_AMBIENT, value.coerceIn(0f, 3f))

    val useOpenGLESRender get() = renderAPI == UZDoomRenderAPI.OpenGLES

    var renderAPI : UZDoomRenderAPI
        get() = UZDoomRenderAPI.fromValue(renderAPIAsLiveData.value!!)
        set(value) = uzDoomIni.setValue(PREFERRED_RENDER_API,value.value)

    var autoLoadBrightMaps : Boolean
        get() = autoLoadBrightMapsAsLiveData.value!!
        set(value) = uzDoomIni.setValue(AUTOLOAD_BRIGHTMAPS, value)

    var autoLoadWideScreen: Boolean
        get() = autoLoadWideScreenAsLiveData.value!!
        set(value) = uzDoomIni.setValue(AUTOLOAD_WIDESCREEN, value)

    var autoLoadLights : Boolean
        get() = autoLoadLightsAsLiveData.value!!
        set(value) = uzDoomIni.setValue(AUTOLOAD_LIGHTS, value)

    var pbrLight: Float
        get() = pbrLightAsLiveData.value ?: 1f
        set(value) = uzDoomIni.setValue(PBR_LIGHT, value.coerceIn(0f, 12f))
    var pbrReflect: Float
        get() = pbrReflectAsLiveData.value ?: 0.5f
        set(value) = uzDoomIni.setValue(PBR_REFLECT, value.coerceIn(0f, 4.5f))
    var pbrShine: Float
        get() = pbrShineAsLiveData.value ?: 1f
        set(value) = uzDoomIni.setValue(PBR_SHINE, value.coerceIn(0f, 7.5f))
    var pbrRough: Float
        get() = pbrRoughAsLiveData.value ?: 1f
        set(value) = uzDoomIni.setValue(PBR_ROUGH, value.coerceIn(0.1f, 3f))
    var pbrFill: Float
        get() = pbrFillAsLiveData.value ?: 1f
        set(value) = uzDoomIni.setValue(PBR_FILL, value.coerceIn(0f, 4.5f))
    var pbrMetal: Float
        get() = pbrMetalAsLiveData.value ?: 1f
        set(value) = uzDoomIni.setValue(PBR_METAL, value.coerceIn(0f, 3f))
    var pbrAo: Float
        get() = pbrAoAsLiveData.value ?: 1f
        set(value) = uzDoomIni.setValue(PBR_AO, value.coerceIn(0f, 3f))
    var pbrEnvContrast: Float
        get() = pbrEnvContrastAsLiveData.value ?: 1f
        set(value) = uzDoomIni.setValue(PBR_ENV_CONTRAST, value.coerceIn(0.25f, 3f))

    fun resetPbrSettings() {
        pbrLight = 1f
        pbrReflect = 0.5f
        pbrShine = 1f
        pbrRough = 1f
        pbrFill = 1f
        pbrMetal = 1f
        pbrAo = 1f
        pbrEnvContrast = 1f
        pbrRelief = 1f
        pbrAmbient = 1f
    }

    // Selaco loads the mods (-file, its Mods folder) only with enablemods on (d_main.cpp). Off by default, and
    // the engine turns it on by itself only at a start with no mods: a first start with the app's mods list
    // left them out silently. Written before the engine reads the ini (-config)
    fun enableSelacoMods() {
        if (!uzDoomIni.getBooleanValue(SELACO_ENABLE_MODS).value!!) {
            uzDoomIni.setValue(SELACO_ENABLE_MODS, true)
        }
    }

    override fun reloadIniFiles() {
        uzDoomIni.load()
        super.reloadIniFiles()
    }

    override fun unloadIniFiles() {
        uzDoomIni.clear()
        super.unloadIniFiles()
    }

    companion object{
        private const val AUTOLOAD_BRIGHTMAPS = "GlobalSettings.autoloadbrightmaps"
        private const val AUTOLOAD_LIGHTS = "GlobalSettings.autoloadlights"
        private const val AUTOLOAD_WIDESCREEN = "GlobalSettings.autoloadwidescreen"
        private const val SELACO_ENABLE_MODS = "GlobalSettings.enablemods"
        private const val PBR_LIGHT = "GlobalSettings.r_pbr_light"
        private const val PBR_REFLECT = "GlobalSettings.r_pbr_reflect"
        private const val PBR_SHINE = "GlobalSettings.r_pbr_shine"
        private const val PBR_ROUGH = "GlobalSettings.r_pbr_rough"
        private const val PBR_FILL = "GlobalSettings.gles_pbr_fill"
        private const val PBR_METAL = "GlobalSettings.r_pbr_metal"
        private const val PBR_AO = "GlobalSettings.r_pbr_ao"
        private const val PBR_RELIEF = "GlobalSettings.r_pbr_relief"
        private const val PBR_AMBIENT = "GlobalSettings.r_pbr_ambient"
        private const val PBR_ENV_CONTRAST = "GlobalSettings.r_pbr_envcontrast"
        const val PREFERRED_RENDER_API = "GlobalSettings.vid_preferbackend"
    }
}

