package com.mit.tradesim.core.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.jsonPrimitive

object FlexibleDoubleSerializer : KSerializer<Double> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("FlexibleDouble", PrimitiveKind.DOUBLE)

    override fun deserialize(decoder: Decoder): Double {
        return if (decoder is JsonDecoder) {
            val element = decoder.decodeJsonElement()
            element.jsonPrimitive.content.toDoubleOrNull() ?: 0.0
        } else {
            decoder.decodeDouble()
        }
    }

    override fun serialize(encoder: Encoder, value: Double) {
        encoder.encodeDouble(value)
    }
}

@Serializable
data class CandleItem(
    val timestamp: Long,
    @Serializable(with = FlexibleDoubleSerializer::class) val open: Double,
    @Serializable(with = FlexibleDoubleSerializer::class) val high: Double,
    @Serializable(with = FlexibleDoubleSerializer::class) val low: Double,
    @Serializable(with = FlexibleDoubleSerializer::class) val close: Double,
    val volume: Long
)

@Serializable
data class CandlesResponse(
    val symbol: String,
    val timeframe: String,
    val candles: List<CandleItem> = emptyList()
)
