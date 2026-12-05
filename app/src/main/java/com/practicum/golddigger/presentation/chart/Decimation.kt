package com.practicum.golddigger.presentation.chart

internal fun minMaxIndices(values: DoubleArray, bucketCount: Int): IntArray {
    val size = values.size
    if (size <= 2 * bucketCount + 2) return IntArray(size) { it }

    val result = ArrayList<Int>(2 * bucketCount + 2)
    result += 0
    val interior = size - 2
    for (bucket in 0 until bucketCount) {
        val start = 1 + (bucket.toLong() * interior / bucketCount).toInt()
        val end = 1 + ((bucket + 1).toLong() * interior / bucketCount).toInt()
        if (start >= end) continue
        var minIndex = start
        var maxIndex = start
        for (i in start + 1 until end) {
            if (values[i] < values[minIndex]) minIndex = i
            if (values[i] > values[maxIndex]) maxIndex = i
        }
        result += minOf(minIndex, maxIndex)
        if (minIndex != maxIndex) result += maxOf(minIndex, maxIndex)
    }
    result += size - 1
    return result.toIntArray()
}
