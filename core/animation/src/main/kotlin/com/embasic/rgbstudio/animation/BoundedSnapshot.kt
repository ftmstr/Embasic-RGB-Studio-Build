package com.embasic.rgbstudio.animation

import java.util.Collections

/** Reject oversize before allocation; cap iteration even if a caller mutates a collection.
 * Callers must not mutate inputs concurrently; exceptions do not publish partial state. */
internal fun <T> boundedSnapshot(input: List<T>, max: Int): List<T> {
    require(max >= 0 && input.size in 0..max)
    val copy = ArrayList<T>(minOf(input.size.coerceAtLeast(0), max))
    for (value in input) {
        require(copy.size < max)
        copy.add(value)
    }
    return Collections.unmodifiableList(copy)
}
