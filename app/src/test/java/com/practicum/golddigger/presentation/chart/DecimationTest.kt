package com.practicum.golddigger.presentation.chart

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

class DecimationTest {

    @Test
    fun `short series is kept whole`() {
        val values = doubleArrayOf(3.0, 1.0, 2.0)

        assertArrayEquals(intArrayOf(0, 1, 2), minMaxIndices(values, bucketCount = 10))
    }

    @Test
    fun `long series keeps ends and extremes in order`() {
        val values = DoubleArray(2000) { 100 + 10 * sin(it / 30.0) }
        values[777] = 50.0
        values[1333] = 180.0

        val indices = minMaxIndices(values, bucketCount = 150)

        assertTrue(indices.size <= 2 * 150 + 2)
        assertEquals(0, indices.first())
        assertEquals(1999, indices.last())
        assertTrue(777 in indices)
        assertTrue(1333 in indices)
        assertTrue(indices.toList().zipWithNext().all { (a, b) -> a < b })
    }

    @Test
    fun `every bucket keeps its own minimum and maximum`() {
        val values = DoubleArray(1000) { if (it % 2 == 0) 1.0 else 2.0 }
        values[500] = -5.0

        val kept = minMaxIndices(values, bucketCount = 10).map { values[it] }

        assertEquals(-5.0, kept.min(), 0.0)
        assertEquals(2.0, kept.max(), 0.0)
    }
}
