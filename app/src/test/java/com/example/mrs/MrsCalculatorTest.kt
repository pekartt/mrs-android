package com.example.mrs

import com.example.mrs.model.MrsCalculator
import com.example.mrs.model.Point2D
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class MrsCalculatorTest {

    @Test
    fun examplePointsMatchExactReferenceValues() {
        val res = MrsCalculator.compute(MrsCalculator.EXAMPLE_POINTS)
        assertNotNull(res)
        res!!

        assertEquals(5.019761, res.center.x, 1e-5)
        assertEquals(-1.978347, res.center.y, 1e-5)
        assertEquals(20.063361, res.dRef, 1e-5)
        assertEquals(19.925735, res.dInner, 1e-5)
        assertEquals(20.200987, res.dOuter, 1e-5)
        assertEquals(0.137626, res.width, 1e-5)
    }

    @Test
    fun perfectCircleHasZeroWidthAndExactDiameter() {
        val cx = -3.5
        val cy = 4.2
        val radius = 7.5
        val pts = (0 until 12).map { i ->
            val a = 2.0 * PI * i / 12.0
            Point2D(cx + radius * cos(a), cy + radius * sin(a))
        }

        val res = MrsCalculator.compute(pts)!!
        assertEquals(cx, res.center.x, 1e-6)
        assertEquals(cy, res.center.y, 1e-6)
        assertEquals(2.0 * radius, res.dRef, 1e-6)
        assertEquals(0.0, res.width, 1e-6)
    }

    @Test
    fun enforcesMaxTwentyFivePoints() {
        val lines = (1..40).joinToString("\n") { i -> "$i.0, ${i * 2}.0" }
        val parsed = MrsCalculator.parsePointList(lines)
        assertEquals(MrsCalculator.MAX_POINTS, parsed.size)
    }

    @Test
    fun handlesSwedishSemicolonDecimalCommaFormat() {
        val text = "1,5; -2,25\n3,0; 4,5"
        val parsed = MrsCalculator.parsePointList(text)
        assertEquals(2, parsed.size)
        assertEquals(1.5, parsed[0].x, 1e-9)
        assertEquals(-2.25, parsed[0].y, 1e-9)
        assertEquals(3.0, parsed[1].x, 1e-9)
        assertEquals(4.5, parsed[1].y, 1e-9)
    }

    @Test
    fun handlesEmptyAndSmallPointSets() {
        assertNull(MrsCalculator.compute(emptyList()))

        val one = MrsCalculator.compute(listOf(Point2D(2.0, -3.0)))!!
        assertEquals(2.0, one.center.x, 1e-9)
        assertEquals(-3.0, one.center.y, 1e-9)
        assertEquals(0.0, one.dRef, 1e-9)

        val two = MrsCalculator.compute(listOf(Point2D(0.0, 0.0), Point2D(6.0, 8.0)))!!
        assertEquals(3.0, two.center.x, 1e-9)
        assertEquals(4.0, two.center.y, 1e-9)
        assertEquals(10.0, two.dRef, 1e-9)
        assertEquals(0.0, two.width, 1e-9)
    }
}
