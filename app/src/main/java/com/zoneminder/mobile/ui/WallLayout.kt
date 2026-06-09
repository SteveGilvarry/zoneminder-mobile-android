package com.zoneminder.mobile.ui

/**
 * 2D slicing-tree wall layout — the Kotlin counterpart of the iOS `WallLayout.optimal`. Recursively
 * splits the screen left|right or top/bottom so a tall portrait can sit beside a stacked column,
 * etc., filling the screen far better than flat rows while keeping every camera's true aspect.
 *
 * It searches slicing trees (cameras considered in aspect-sorted order, contiguous groupings) and
 * picks the one whose composite aspect best matches the container: side-by-side aspects add,
 * stacked aspects inverse-add. Each tile is letterboxed within its returned cell.
 */
object WallLayout {
    /** A camera placed at an absolute rect (in the same units as the passed width/height). */
    data class Placement(val index: Int, val x: Float, val y: Float, val width: Float, val height: Float)

    fun optimal(aspects: List<Float>, width: Float, height: Float, gap: Float): List<Placement> {
        val n = aspects.size
        if (n == 0 || width <= 1f || height <= 1f) return emptyList()
        val containerAR = width / height

        // Aspect-sorted order so contiguous groups are natural (portraits together).
        val order = (0 until n).sortedBy { aspects[it] }
        val asp = order.map { aspects[it] }

        val tree = solve(0, n, containerAR, asp).node
        // Fill the whole container edge-to-edge (no outer margin) so tiles are as large as possible;
        // each video fits its cell, touching one pair of edges per its aspect.
        val out = ArrayList<Placement>(n)
        realize(tree, 0f, 0f, width, height, order, out)
        val half = gap / 2f
        return out.map { Placement(it.index, it.x + half, it.y + half, it.width - gap, it.height - gap) }
    }

    private sealed interface Node { val ar: Float }
    private data class Leaf(val sortedIndex: Int, override val ar: Float) : Node
    private data class VSplit(val a: Node, val b: Node, override val ar: Float) : Node  // side by side
    private data class HSplit(val a: Node, val b: Node, override val ar: Float) : Node  // stacked

    private data class Solution(val node: Node, val ar: Float, val cost: Float)

    private fun solve(i: Int, j: Int, target: Float, aspects: List<Float>): Solution {
        if (j - i == 1) {
            val ar = aspects[i]
            return Solution(Leaf(i, ar), ar, mismatch(ar, target))
        }
        var best: Solution? = null
        for (k in (i + 1) until j) {
            val fracA = (k - i).toFloat() / (j - i).toFloat()
            // Vertical split (side by side, shared height): child aspects add to target.
            run {
                val tA = maxOf(0.01f, target * fracA)
                val tB = maxOf(0.01f, target * (1 - fracA))
                val a = solve(i, k, tA, aspects)
                val b = solve(k, j, tB, aspects)
                val node = VSplit(a.node, b.node, a.ar + b.ar)
                val sol = Solution(node, a.ar + b.ar, a.cost + b.cost)
                if (best == null || sol.cost < best!!.cost) best = sol
            }
            // Horizontal split (stacked, shared width): inverse aspects add to 1/target.
            run {
                val inv = 1 / target
                val invA = maxOf(0.01f, inv * fracA)
                val invB = maxOf(0.01f, inv * (1 - fracA))
                val a = solve(i, k, 1 / invA, aspects)
                val b = solve(k, j, 1 / invB, aspects)
                val combined = 1 / (1 / a.ar + 1 / b.ar)
                val node = HSplit(a.node, b.node, combined)
                val sol = Solution(node, combined, a.cost + b.cost)
                if (best == null || sol.cost < best!!.cost) best = sol
            }
        }
        return best!!
    }

    private fun realize(node: Node, x: Float, y: Float, w: Float, h: Float, order: List<Int>, out: MutableList<Placement>) {
        when (node) {
            is Leaf -> out.add(Placement(order[node.sortedIndex], x, y, w, h))
            is VSplit -> {
                val wA = w * node.a.ar / (node.a.ar + node.b.ar)
                realize(node.a, x, y, wA, h, order, out)
                realize(node.b, x + wA, y, w - wA, h, order, out)
            }
            is HSplit -> {
                val hA = h * (1 / node.a.ar) / (1 / node.a.ar + 1 / node.b.ar)
                realize(node.a, x, y, w, hA, order, out)
                realize(node.b, x, y + hA, w, h - hA, order, out)
            }
        }
    }

    private fun mismatch(a: Float, b: Float): Float {
        if (a <= 0f || b <= 0f) return 1f
        return 1 - minOf(a, b) / maxOf(a, b)
    }
}
