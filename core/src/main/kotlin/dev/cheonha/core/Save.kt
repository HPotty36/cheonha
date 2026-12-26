package dev.cheonha.core

import kotlinx.serialization.json.Json

object Save {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    fun encode(g: Game): String = json.encodeToString(Game.serializer(), g)
    fun decode(s: String): Game = json.decodeFromString(Game.serializer(), s)
}
