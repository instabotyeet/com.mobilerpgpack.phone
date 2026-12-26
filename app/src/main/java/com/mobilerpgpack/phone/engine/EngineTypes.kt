package com.mobilerpgpack.phone.engine

enum class EngineTypes {
    WolfensteinRpg,
    DoomRpg,
    Doom2Rpg,
    Doom64ExPlus,
    Doom64ExPlusEnhanced,
    PsyDoom,
    UZDoom,
    PerfectDark,
    ArxLibertatis,
    FTEQW,
    Widelands,
    VanillaConquer,
    Classic_RBDOOM_3_BFG,
    Daikatana,
    Prey;

    companion object{
        val DefaultActiveEngine = UZDoom

        // a saved name of an engine removed from the app (Dhewm3, OpenXRAY) is the default engine
        // UZDoom-only build: the other engines are not in the APK, whatever an old saved name says
        fun fromName(name: String?): EngineTypes = DefaultActiveEngine
    }
}