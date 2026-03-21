package io.github.rtarik.pcm.model

import kotlinx.serialization.Serializable
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@Serializable
data class Palette(
    val id: String,
    val name: String,
    val colors: List<PaletteColor>,
    val isDefault: Boolean = false,
) {
    companion object {
        @OptIn(ExperimentalUuidApi::class)
        fun generateId(): String = Uuid.random().toString()
    }
}
