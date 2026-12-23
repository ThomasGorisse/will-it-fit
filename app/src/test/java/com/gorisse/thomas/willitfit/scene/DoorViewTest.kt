package com.gorisse.thomas.willitfit.scene

import com.gorisse.thomas.willitfit.fit.DoorLimit
import io.github.sceneview.Aabb
import io.github.sceneview.math.Position
import io.github.sceneview.verticalFovDegreesForFocalLength
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.math.tan

class DoorViewTest {

    // The visible area above the sheet on a Pixel 9 (about 1080 × 1500 px), and what is left once
    // the keyboard pushes the sheet up (about 1080 × 870 px).
    private val sheetOnly = 0.72f
    private val withKeyboard = 1.24f

    @Test
    fun `a bed carried on its side is seen whole, door included, with or without the keyboard`() {
        // Bed 160 (170 × 215 × 95 cm) on its side at a 78 × 200 cm door: 95 across, 170 up, 215 along.
        for (aspect in listOf(sheetOnly, withKeyboard)) {
            val view = doorView(dw = 0.78f, dh = 2f, across = 0.95f, up = 1.7f, along = 2.15f, aspect = aspect)
            assertWhole(view, aspect, halfW = 0.475f, up = 1.7f, front = 2.15f + START_GAP)
        }
    }

    @Test
    fun `a three-seat sofa on its back is seen whole, not from inside it`() {
        val along = 2.2f
        val view = doorView(dw = 0.78f, dh = 2f, across = 0.85f, up = 0.95f, along = along, aspect = sheetOnly)
        assertWhole(view, sheetOnly, halfW = 0.45f, up = 0.95f, front = along + START_GAP)
        // Behind the object's near end, and above the doorway.
        assertTrue("eye z ${view.eye.z}", view.eye.z > along + START_GAP)
        assertTrue("eye y ${view.eye.y}", view.eye.y > 2f)
    }

    @Test
    fun `a small object keeps the doorway close`() {
        val view = doorView(dw = 0.78f, dh = 2f, across = 0.6f, up = 0.85f, along = 0.6f, aspect = sheetOnly)
        val d = view.eye - view.target
        assertTrue("distance ${sqrt(d.x * d.x + d.y * d.y + d.z * d.z)}", sqrt(d.x * d.x + d.y * d.y + d.z * d.z) < 6f)
    }

    @Test
    fun `the door is large enough to read the margin on it`() {
        // With one box as high as the door around the whole path, it took a third of the height.
        val view = doorView(dw = 0.78f, dh = 2f, across = 0.85f, up = 0.95f, along = 2.2f, aspect = sheetOnly)
        val bottom = project(view, Position(0.39f, 0f, 0f), sheetOnly).second
        val top = project(view, Position(0.39f, 2f, 0f), sheetOnly).second
        assertTrue("door ${(top - bottom) / 2f} of the height", (top - bottom) / 2f > 0.4f)
    }

    @Test
    fun `the margin's tag, turned to the camera, stays off the wall and over a tall object`() {
        // A sofa on its back, a tall box that passes, one higher than the door.
        for ((limit, up) in listOf(DoorLimit.WIDTH to 0.95f, DoorLimit.HEIGHT to 1.86f, DoorLimit.HEIGHT to 2.3f)) {
            val tag = tagPosition(limit, dw = 0.78f, dh = 2f, up = up)
            val view = doorView(dw = 0.78f, dh = 2f, across = 0.6f, up = up, along = 0.6f, aspect = sheetOnly,
                tag = Aabb(tag, Position(TAG_W / 2f, TAG_H / 2f, TAG_W / 4f)))
            val toEye = view.eye - tag
            val depth = TAG_W / 2f * abs(toEye.x) / sqrt(toEye.x * toEye.x + toEye.z * toEye.z)
            assertTrue("$limit $up: far end at ${tag.z - depth}", tag.z - depth > WALL_THICKNESS / 2f)
            if (limit == DoorLimit.HEIGHT) assertTrue("over the object", tag.y - TAG_H / 2f > up)
        }
    }

    /** Every corner of the doorway, and of the object's path to it, projects inside the visible area. */
    private fun assertWhole(view: DoorView, aspect: Float, halfW: Float, up: Float, front: Float) {
        for (x in listOf(-halfW, halfW)) {
            val door = listOf(0f, 2.06f).flatMap { y -> listOf(-0.075f, 0.075f).map { z -> Position(x, y, z) } }
            val path = listOf(0f, up).flatMap { y -> listOf(-0.075f, front).map { z -> Position(x, y, z) } }
            for (corner in door + path) {
                val (sx, sy) = project(view, corner, aspect)
                assertTrue("corner $corner at x $sx, aspect $aspect", abs(sx) <= 1.001f)
                assertTrue("corner $corner at y $sy, aspect $aspect", abs(sy) <= 1.001f)
            }
        }
    }

    /** Where a point of the room lands: -1 to 1 across and up the visible area. */
    private fun project(view: DoorView, point: Position, aspect: Float): Pair<Float, Float> {
        val tanY = tan(Math.toRadians(verticalFovDegreesForFocalLength(DEFAULT_FOCAL_LENGTH_MM)) / 2.0).toFloat()
        val f = normalize(view.target - view.eye)
        val r = normalize(Position(-f.z, 0f, f.x))
        val u = Position(r.y * f.z - r.z * f.y, r.z * f.x - r.x * f.z, r.x * f.y - r.y * f.x)
        val p = point - view.eye
        val depth = dot(p, f)
        assertTrue("$point behind the camera", depth > 0f)
        return dot(p, r) / depth / (tanY * aspect) to dot(p, u) / depth / tanY
    }

    private fun dot(a: Position, b: Position) = a.x * b.x + a.y * b.y + a.z * b.z
    private fun normalize(a: Position): Position {
        val n = sqrt(dot(a, a)); return Position(a.x / n, a.y / n, a.z / n)
    }
}
