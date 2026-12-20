package com.example.core.game

/**
 * Grid indexing and neighbor helpers. Pure Kotlin, zero Android imports.
 */
object GridMath {
    private val OFFSETS = intArrayOf(
        -1, -1,  0, -1,  1, -1,
        -1,  0,          1,  0,
        -1,  1,  0,  1,  1,  1
    )

    fun row(index: Int, size: Int): Int = index / size
    fun col(index: Int, size: Int): Int = index % size
    fun index(row: Int, col: Int, size: Int): Int = row * size + col

    fun neighbors(index: Int, size: Int): IntArray {
        val r = index / size
        val c = index % size
        val buf = IntArray(8)
        var count = 0
        var i = 0
        while (i < OFFSETS.size) {
            val nr = r + OFFSETS[i + 1]
            val nc = c + OFFSETS[i]
            if (nr in 0 until size && nc in 0 until size) {
                buf[count++] = nr * size + nc
            }
            i += 2
        }
        return if (count == 8) buf else buf.copyOf(count)
    }

    fun computeAdjacencyTable(size: Int): Array<IntArray> =
        Array(size * size) { idx -> neighbors(idx, size) }

    fun computeClues(size: Int, cats: Set<Int>): IntArray {
        val clues = IntArray(size * size)
        for (catIdx in cats) {
            for (n in neighbors(catIdx, size)) {
                clues[n]++
            }
        }
        return clues
    }
}
