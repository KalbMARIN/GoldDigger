package com.practicum.golddigger.data.local

import androidx.room.TypeConverter
import com.practicum.golddigger.domain.model.MetalType

class MetalTypeConverter {

    @TypeConverter
    fun fromMetal(metal: MetalType): String = metal.name

    @TypeConverter
    fun toMetal(text: String): MetalType =
        MetalType.entries.firstOrNull { it.name == text } ?: MetalType.GOLD
}
