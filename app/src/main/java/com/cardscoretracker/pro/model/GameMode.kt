package com.cardscoretracker.pro.model

import kotlinx.serialization.Serializable

@Serializable
enum class GameMode(val displayName: String) {
    MODE_240("240 Mode"),
    MODE_7S("7s Mode"),
    MODE_5S("5s Mode")
}
