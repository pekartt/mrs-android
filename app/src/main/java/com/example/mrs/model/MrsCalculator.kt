package com.example.mrs.model

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

data class Point2D(
    val x: Double,
    val y: Double
)

data class VoronoiEdge(
    val a: Point2D,
    val b: Point2D,
    val site: Int
)

data class MrsResult(
    val center: Point2D,
    val rInner: Double,
    val rOuter: Double,
    val rRef: Double,
    val dInner: Double,
    val dOuter: Double,
    val dRef: Double,
    val width: Double,
    val source: String,
    val cpEdges: List<VoronoiEdge>,
    val fpEdges: List<VoronoiEdge>,
    val distances: List<Double>,
    val innerContacts: Set<Int>,
    val outerContacts: Set<Int>
)

private data class BBox(
    val xmin: Double,
    val ymin: Double,
    val xmax: Double,
    val ymax: Double
)

private class BestCandidate {
    var center: Point2D = Point2D(0.0, 0.0)
    var rInner: Double = 0.0
    var rOuter: Double = 0.0
    var rRef: Double = 0.0
    var width: Double = Double.POSITIVE_INFINITY
    var source: String = ""
}

object MrsCalculator {
    const val MAX_POINTS = 25

    val EXAMPLE_POINTS = listOf(
        Point2D(15.12, -2.05),
        Point2D(13.05, 3.92),
        Point2D(8.15, 7.48),
        Point2D(1.85, 7.55),
        Point2D(-3.18, 3.80),
        Point2D(-5.08, -2.10),
        Point2D(-3.02, -7.95),
        Point2D(1.95, -11.55),
        Point2D(8.20, -11.42),
        Point2D(13.10, -7.85)
    )

    fun compute(rawPoints: List<Point2D>): MrsResult? {
        val pts = rawPoints.take(MAX_POINTS)
        val n = pts.size
        if (n == 0) return null

        if (n == 1) {
            return MrsResult(
                center = pts[0],
                rInner = 0.0,
                rOuter = 0.0,
                rRef = 0.0,
                dInner = 0.0,
                dOuter = 0.0,
                dRef = 0.0,
                width = 0.0,
                source = "1 punkt",
                cpEdges = emptyList(),
                fpEdges = emptyList(),
                distances = listOf(0.0),
                innerContacts = setOf(0),
                outerContacts = setOf(0)
            )
        }

        if (n == 2) {
            val mid = Point2D(
                0.5 * (pts[0].x + pts[1].x),
                0.5 * (pts[0].y + pts[1].y)
            )
            val d = hypot(pts[1].x - pts[0].x, pts[1].y - pts[0].y)
            val r = 0.5 * d
            return MrsResult(
                center = mid,
                rInner = r,
                rOuter = r,
                rRef = r,
                dInner = d,
                dOuter = d,
                dRef = d,
                width = 0.0,
                source = "2 punkter",
                cpEdges = emptyList(),
                fpEdges = emptyList(),
                distances = listOf(r, r),
                innerContacts = setOf(0, 1),
                outerContacts = setOf(0, 1)
            )
        }

        var xmin = pts[0].x
        var xmax = pts[0].x
        var ymin = pts[0].y
        var ymax = pts[0].y
        for (i in 1 until n) {
            val p = pts[i]
            if (p.x < xmin) xmin = p.x
            if (p.x > xmax) xmax = p.x
            if (p.y < ymin) ymin = p.y
            if (p.y > ymax) ymax = p.y
        }

        val span = max(xmax - xmin, ymax - ymin)
        if (span == 0.0) {
            val allIndices = pts.indices.toSet()
            return MrsResult(
                center = pts[0],
                rInner = 0.0,
                rOuter = 0.0,
                rRef = 0.0,
                dInner = 0.0,
                dOuter = 0.0,
                dRef = 0.0,
                width = 0.0,
                source = "Sammanfallande",
                cpEdges = emptyList(),
                fpEdges = emptyList(),
                distances = List(n) { 0.0 },
                innerContacts = allIndices,
                outerContacts = allIndices
            )
        }

        val cx = 0.5 * (xmin + xmax)
        val cy = 0.5 * (ymin + ymax)
        val m = 1000.0 * span
        val bigBox = BBox(cx - m, cy - m, cx + m, cy + m)

        val best = BestCandidate()
        evalCenter(pts, Point2D(cx, cy), best, "BBox-mitt")

        val cpEdges = buildVoronoi(pts, bigBox, span, farthest = false, best = best)
        val fpEdges = buildVoronoi(pts, bigBox, span, farthest = true, best = best)

        for (ce in cpEdges) {
            val pi = pts[ce.site]
            for (fe in fpEdges) {
                val inter = segmentIntersection(ce.a, ce.b, fe.a, fe.b) ?: continue
                val pj = pts[fe.site]
                val rEst = hypot(inter.x - pi.x, inter.y - pi.y)
                val rOutEst = hypot(inter.x - pj.x, inter.y - pj.y)
                if (rOutEst - rEst < best.width + 1e-9 * span) {
                    evalCenter(pts, inter, best, "2+2 (CP ∩ FP)")
                }
            }
        }

        val tol = max(1e-6 * span, 1e-9)
        val distances = pts.map { p -> hypot(p.x - best.center.x, p.y - best.center.y) }
        val innerContacts = mutableSetOf<Int>()
        val outerContacts = mutableSetOf<Int>()
        distances.forEachIndexed { idx, dist ->
            if (abs(dist - best.rInner) <= tol) innerContacts.add(idx)
            if (abs(dist - best.rOuter) <= tol) outerContacts.add(idx)
        }

        return MrsResult(
            center = best.center,
            rInner = best.rInner,
            rOuter = best.rOuter,
            rRef = best.rRef,
            dInner = 2.0 * best.rInner,
            dOuter = 2.0 * best.rOuter,
            dRef = best.rInner + best.rOuter,
            width = best.width,
            source = best.source,
            cpEdges = cpEdges,
            fpEdges = fpEdges,
            distances = distances,
            innerContacts = innerContacts,
            outerContacts = outerContacts
        )
    }

    fun parsePointList(text: String, maxCount: Int = MAX_POINTS): List<Point2D> {
        val result = mutableListOf<Point2D>()
        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            val parts = if (line.contains(';') || line.contains('\t')) {
                line.split(Regex("[;\\t]+")).map { it.trim().replace(',', '.') }
            } else {
                line.split(Regex("[,\\s]+")).map { it.trim() }
            }
            if (parts.size >= 2) {
                val x = parts[0].toDoubleOrNull()
                val y = parts[1].toDoubleOrNull()
                if (x != null && y != null && x.isFinite() && y.isFinite()) {
                    result.add(Point2D(x, y))
                    if (result.size >= maxCount) break
                }
            }
        }
        return result
    }

    private fun clipPolygonHalfPlane(
        poly: List<Point2D>,
        mx: Double,
        my: Double,
        nx: Double,
        ny: Double
    ): List<Point2D> {
        val count = poly.size
        if (count == 0) return emptyList()
        val out = ArrayList<Point2D>(count + 2)
        for (i in 0 until count) {
            val a = poly[i]
            val b = poly[(i + 1) % count]
            val da = (a.x - mx) * nx + (a.y - my) * ny
            val db = (b.x - mx) * nx + (b.y - my) * ny
            val aIn = da >= 0.0
            val bIn = db >= 0.0
            if (aIn) out.add(a)
            if (aIn != bIn) {
                val t = da / (da - db)
                out.add(Point2D(a.x + t * (b.x - a.x), a.y + t * (b.y - a.y)))
            }
        }
        return out
    }

    private fun pointOnBox(p: Point2D, b: BBox, tol: Double): Boolean {
        return abs(p.x - b.xmin) <= tol || abs(p.x - b.xmax) <= tol ||
            abs(p.y - b.ymin) <= tol || abs(p.y - b.ymax) <= tol
    }

    private fun edgeOnBox(a: Point2D, b: Point2D, box: BBox, tol: Double): Boolean {
        return (abs(a.x - box.xmin) <= tol && abs(b.x - box.xmin) <= tol) ||
            (abs(a.x - box.xmax) <= tol && abs(b.x - box.xmax) <= tol) ||
            (abs(a.y - box.ymin) <= tol && abs(b.y - box.ymin) <= tol) ||
            (abs(a.y - box.ymax) <= tol && abs(b.y - box.ymax) <= tol)
    }

    private fun evalCenter(
        pts: List<Point2D>,
        c: Point2D,
        best: BestCandidate,
        source: String
    ) {
        var rMin = Double.POSITIVE_INFINITY
        var rMax = 0.0
        for (p in pts) {
            val d = hypot(p.x - c.x, p.y - c.y)
            if (d < rMin) rMin = d
            if (d > rMax) rMax = d
        }
        val w = rMax - rMin
        if (w < best.width) {
            best.center = c
            best.rInner = rMin
            best.rOuter = rMax
            best.rRef = 0.5 * (rMin + rMax)
            best.width = w
            best.source = source
        }
    }

    private fun segmentIntersection(
        a: Point2D,
        b: Point2D,
        c: Point2D,
        d: Point2D
    ): Point2D? {
        val rx = b.x - a.x
        val ry = b.y - a.y
        val sx = d.x - c.x
        val sy = d.y - c.y
        val denom = rx * sy - ry * sx
        val scale = hypot(rx, ry) * hypot(sx, sy)
        if (abs(denom) <= 1e-12 * scale) return null

        val qpx = c.x - a.x
        val qpy = c.y - a.y
        val t = (qpx * sy - qpy * sx) / denom
        val u = (qpx * ry - qpy * rx) / denom
        val eps = 1e-9
        return if (t >= -eps && t <= 1.0 + eps && u >= -eps && u <= 1.0 + eps) {
            Point2D(a.x + t * rx, a.y + t * ry)
        } else {
            null
        }
    }

    private fun buildVoronoi(
        pts: List<Point2D>,
        bigBox: BBox,
        span: Double,
        farthest: Boolean,
        best: BestCandidate
    ): List<VoronoiEdge> {
        val edges = mutableListOf<VoronoiEdge>()
        val boxTol = 1e-6 * span
        val edgeEps = 1e-12 * span
        val initPoly = listOf(
            Point2D(bigBox.xmin, bigBox.ymin),
            Point2D(bigBox.xmax, bigBox.ymin),
            Point2D(bigBox.xmax, bigBox.ymax),
            Point2D(bigBox.xmin, bigBox.ymax)
        )

        for (i in pts.indices) {
            var cur = initPoly
            val pi = pts[i]
            for (j in pts.indices) {
                if (i == j) continue
                val pj = pts[j]
                val mx = 0.5 * (pi.x + pj.x)
                val my = 0.5 * (pi.y + pj.y)
                val nx = if (farthest) pj.x - pi.x else pi.x - pj.x
                val ny = if (farthest) pj.y - pi.y else pi.y - pj.y
                if (nx == 0.0 && ny == 0.0) continue
                cur = clipPolygonHalfPlane(cur, mx, my, nx, ny)
                if (cur.size < 3) break
            }
            if (cur.size < 3) continue

            for (v in cur.indices) {
                val a = cur[v]
                val b = cur[(v + 1) % cur.size]
                if (!pointOnBox(a, bigBox, boxTol)) {
                    evalCenter(pts, a, best, if (farthest) "1+3 (FP-hörn)" else "3+1 (CP-hörn)")
                }
                if (hypot(b.x - a.x, b.y - a.y) > edgeEps && !edgeOnBox(a, b, bigBox, boxTol)) {
                    edges.add(VoronoiEdge(a, b, i))
                }
            }
        }
        return edges
    }
}
