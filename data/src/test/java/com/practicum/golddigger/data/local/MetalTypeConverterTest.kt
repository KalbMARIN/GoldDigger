package com.practicum.golddigger.data.local

import com.practicum.golddigger.domain.model.MetalType
import org.junit.Assert.assertEquals
import org.junit.Test

class MetalTypeConverterTest {

    private val converter = MetalTypeConverter()

    @Test
    fun `unknown metal text falls back to gold`() {
        assertEquals(MetalType.GOLD, converter.toMetal("PALLADIUM"))
    }

    @Test
    fun `every metal round trips through text`() {
        MetalType.entries.forEach { metal ->
            assertEquals(metal, converter.toMetal(converter.fromMetal(metal)))
        }
    }
}
