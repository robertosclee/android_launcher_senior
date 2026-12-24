package com.robertosclee.seniorlauncher.photos

import kotlin.math.abs

/** A rectangle in pixels; [right] and [bottom] are just outside it. */
data class Area(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width get() = right - left
    val height get() = bottom - top
}

/**
 * Finds the separate photos on a sheet: photos next to and under each other with empty space in between, in
 * any number of rows and with any widths. Works on plain RGB pixels.
 */
class PhotoCutter(private val pixels: IntArray, private val width: Int, private val height: Int) {

    /** Colour around and between the photos. */
    private val gap: Int = borderColor()

    /** The photos from left to right and top to bottom, or empty when this is one ordinary photo. */
    fun photos(): List<Area> {
        val minSide = maxOf(MIN_SIDE, minOf(width, height) / 20)
        val found = split(Area(0, 0, width, height), rows = true, triedOther = false)
            .filter { it.width >= minSide && it.height >= minSide }
        val sheet = found.size >= 2 && found.all { isPhoto(it) }
        return if (sheet) found.map { withoutRoundCorners(it) } else emptyList()
    }

    /**
     * The best square part of [area]. With an even background it starts just above the person's head, or is centred
     * on the person in a wide photo. Otherwise it is the middle, or above it in a tall photo because faces are
     * mostly in the upper half.
     */
    fun square(area: Area): Area {
        val side = minOf(area.width, area.height)
        if (area.height > area.width) {
            val top = (personTop(area)?.let { it - side / 20 } ?: (area.top + ((area.height - side) * TALL_PHOTO_TOP).toInt()))
                .coerceIn(area.top, area.bottom - side)
            return Area(area.left, top, area.right, top + side)
        }
        val center = personCenter(area) ?: ((area.left + area.right) / 2)
        val left = (center - side / 2).coerceIn(area.left, area.right - side)
        return Area(left, area.top, left + side, area.bottom)
    }

    /** Cuts [area] along its empty rows, each part along its empty columns, and so on until nothing can be cut. */
    private fun split(area: Area, rows: Boolean, triedOther: Boolean): List<Area> {
        val parts = filledParts(area, rows)
        return when {
            parts.isEmpty() -> emptyList()
            parts.size == 1 && triedOther -> parts
            else -> parts.flatMap { split(it, !rows, triedOther = parts.size == 1) }
        }
    }

    private fun filledParts(area: Area, rows: Boolean): List<Area> {
        val from = if (rows) area.top else area.left
        val to = if (rows) area.bottom else area.right
        val parts = mutableListOf<Area>()
        var start = -1
        for (line in from..to) {
            val empty = line == to || isEmpty(area, line, rows)
            if (!empty && start < 0) start = line
            if (empty && start >= 0) {
                parts += if (rows) area.copy(top = start, bottom = line) else area.copy(left = start, right = line)
                start = -1
            }
        }
        return parts
    }

    private fun isEmpty(area: Area, line: Int, row: Boolean): Boolean {
        val from = if (row) area.left else area.top
        val to = if (row) area.right else area.bottom
        // A few stray pixels (JPEG noise, a hair that sticks out) do not count.
        val allowed = (to - from) / 100
        var filled = 0
        for (i in from until to) {
            if (!isGap(if (row) pixel(i, line) else pixel(line, i)) && ++filled > allowed) return false
        }
        return true
    }

    /** A real photo fills its rectangle, unlike loose drawings or text on a white page. */
    private fun isPhoto(area: Area): Boolean {
        if (area.width > area.height * MAX_RATIO || area.height > area.width * MAX_RATIO) return false
        var filled = 0
        var total = 0
        for (y in area.top until area.bottom step 2) for (x in area.left until area.right step 2) {
            total++
            if (!isGap(pixel(x, y))) filled++
        }
        return filled >= total * MIN_FILLED
    }

    /** Shrinks [area] until its corners are inside the photo. */
    private fun withoutRoundCorners(area: Area): Area {
        val max = minOf(area.width, area.height) / 10
        for (i in 1..max) {
            val a = Area(area.left + i, area.top + i, area.right - i, area.bottom - i)
            val corners = listOf(
                pixel(a.left, a.top), pixel(a.right - 1, a.top), pixel(a.left, a.bottom - 1), pixel(a.right - 1, a.bottom - 1),
            )
            // One pixel more, because the edge itself is a mix of the photo and the gap.
            if (corners.none { isGap(it) }) return if (i < max) Area(a.left + 1, a.top + 1, a.right - 1, a.bottom - 1) else a
        }
        return area
    }

    /** The colour in the top corners, or null when those differ. */
    private fun background(area: Area): Int? =
        pixel(area.left, area.top).takeIf { distance(it, pixel(area.right - 1, area.top)) <= EVEN_BACKGROUND }

    /** First row where something stands out from the background, or null when that is unclear. */
    private fun personTop(area: Area): Int? {
        val background = background(area) ?: return null
        return (area.top until area.top + area.height / 2).firstOrNull { y ->
            (area.left until area.right).count { distance(pixel(it, y), background) > EVEN_BACKGROUND } > area.width / 20
        }
    }

    /** Horizontal middle of whatever stands out from the background in the upper part, or null when that is unclear. */
    private fun personCenter(area: Area): Int? {
        val background = background(area) ?: return null
        var sum = 0L
        var count = 0L
        for (y in area.top until area.top + area.height / 2 step 2) for (x in area.left until area.right step 2) {
            if (distance(pixel(x, y), background) > EVEN_BACKGROUND) {
                sum += x
                count++
            }
        }
        val seen = (area.width / 2L) * (area.height / 4L)
        return if (count > seen / 20) (sum / count).toInt() else null
    }

    private fun borderColor(): Int {
        val edge = ArrayList<Int>()
        for (x in 0 until width) { edge += pixel(x, 0); edge += pixel(x, height - 1) }
        for (y in 0 until height) { edge += pixel(0, y); edge += pixel(width - 1, y) }
        fun median(shift: Int) = edge.map { (it shr shift) and 0xFF }.sorted()[edge.size / 2]
        return (median(16) shl 16) or (median(8) shl 8) or median(0)
    }

    private fun isGap(color: Int) = distance(color, gap) <= GAP_TOLERANCE

    private fun pixel(x: Int, y: Int) = pixels[y * width + x]

    private fun distance(a: Int, b: Int) = maxOf(
        abs(((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)),
        abs(((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)),
        abs((a and 0xFF) - (b and 0xFF)),
    )

    private companion object {
        const val MIN_SIDE = 48
        const val MAX_RATIO = 3
        const val MIN_FILLED = 0.7
        const val GAP_TOLERANCE = 14
        const val EVEN_BACKGROUND = 40
        /** Part of the height that is cut off which comes from the top. */
        const val TALL_PHOTO_TOP = 0.2f
    }
}
