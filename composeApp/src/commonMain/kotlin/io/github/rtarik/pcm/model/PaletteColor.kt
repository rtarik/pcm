package io.github.rtarik.pcm.model

import androidx.compose.ui.graphics.Color
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable
data class PaletteColor(
    @Serializable(with = ColorSerializer::class)
    val color: Color,
)

/** Serialize Compose [Color] as its ARGB hex long (e.g. 0xFFE53935). */
private object ColorSerializer : KSerializer<Color> {
    override val descriptor = PrimitiveSerialDescriptor("Color", PrimitiveKind.LONG)

    override fun serialize(encoder: Encoder, value: Color) {
        val argb = (value.alpha * 255).toLong() shl 24 or
            ((value.red * 255).toLong() shl 16) or
            ((value.green * 255).toLong() shl 8) or
            (value.blue * 255).toLong()
        encoder.encodeLong(argb)
    }

    override fun deserialize(decoder: Decoder): Color {
        return Color(decoder.decodeLong())
    }
}
