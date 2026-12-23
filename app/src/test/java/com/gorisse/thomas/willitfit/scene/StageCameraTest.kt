package com.gorisse.thomas.willitfit.scene

import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.Preset
import com.gorisse.thomas.willitfit.fit.Space
import com.gorisse.thomas.willitfit.fit.dimensionsIn
import dev.romainguy.kotlin.math.cross
import dev.romainguy.kotlin.math.dot
import dev.romainguy.kotlin.math.length
import dev.romainguy.kotlin.math.normalize
import io.github.sceneview.math.Position
import org.junit.Assert.*
import org.junit.Test

class StageCameraTest {
    private val home = StagePose(Position(2f, 3f, 8f), Position(0f, 1f, 0f))

    @Test fun `a locale can round the same preset but another object or mode has its own camera`() {
        val sofa = Preset.SOFA_3.dimensions
        val inches = Preset.SOFA_3.dimensionsIn(LengthUnit.INCH)
        assertNotEquals(sofa.widthCm, inches.widthCm)
        assertEquals(sofa.stageKey(), inches.stageKey())
        assertNotEquals(sofa.stageKey(), Preset.SOFA_2.dimensions.stageKey())
        assertNotEquals(sofa.withWidth(202f).stageKey(), sofa.withWidth(203f).stageKey())
        assertNotEquals(sofa.stageKey(), sofa.stageKey(Space.DOOR))
        assertNotEquals(sofa.stageKey(Space.LIFT), sofa.stageKey(Space.STAIRS))
    }

    @Test fun `double tap movement starts at the second down even when taps are separated`() {
        val motion = StageTapMotion(8f)
        motion.down(100f, 100f)
        motion.down(140f, 120f)
        assertFalse(motion.exceedsSlop(141f, 121f))
        assertFalse(motion.exceedsSlop(140f, 128f))
        assertTrue(motion.exceedsSlop(140f, 129f))
        assertTrue(motion.exceedsSlop(146f, 126f))
    }
    @Test fun `return from behind orbits outside the object instead of crossing it`() {
        val back = StagePose(Position(0f, 0f, -4f), Position(0f))
        val front = StagePose(Position(0f, 0f, 4f), Position(0f))
        for (i in 0..20) {
            assertEquals(4f, length(interpolateStagePose(back, front, i / 20f).eye), 0.0001f)
        }
        assertEquals(back, interpolateStagePose(back, front, 0f))
        assertEquals(front, interpolateStagePose(back, front, 1f))
    }
    @Test fun `home double tap halves distance along the hit ray`() {
        val hit = Position(0f, 2f, 1f)
        val next = doubleTapFraming(home.eye, home, home.target, hit, 1f)
        assertEquals(hit, next.target)
        assertEquals(length(home.eye - hit) * 0.5f, length(next.eye - hit), 0.0001f)
        assertTrue(length(cross(home.eye - hit, next.eye - hit)) < 0.0001f)
    }
    @Test fun `manual zoom in or out returns to original angle and framing`() {
        for (factor in listOf(0.5f, 0.89f, 1.11f, 2f)) {
            assertEquals(home, doubleTapFraming(home.target + (home.eye - home.target) * factor, home, home.target, null, 1f))
        }
    }
    @Test fun `near home and empty space zooms toward centre outside the sphere`() {
        val next = doubleTapFraming(home.target + (home.eye - home.target) * 1.05f, home, home.target, null, 6f)
        assertEquals(home.target, next.target)
        assertTrue(length(next.eye - next.target) > 6f)
    }
    @Test fun `a hit immediately in front of camera never crosses its surface`() {
        val hit = home.eye - Position(0f, 0f, 0.01f)
        val next = doubleTapFraming(home.eye, home, home.target, hit, 2f)
        assertEquals(home.eye, next.eye)
    }
    @Test fun `empty space focuses the furniture rather than the surrounding scene`() {
        val centre = Position(1f, 0.5f, 2f)
        val next = doubleTapFraming(home.eye, home, home.target, null, 1f, centre)
        assertEquals(centre, next.target)
    }
    @Test fun `a wide object is fitted at the users chosen angle`() {
        val bounds = io.github.sceneview.Aabb(Position(0f, 2f, 0f), Position(3f, 1f, 0.5f))
        val camera = Position(0.1f, 3f, -5f)
        val next = reframeKeepingAngle(camera, bounds.center, home, listOf(bounds), 0.5f)
        // The fit centres the framing on the projected extents, so the target stays inside the box, not on its centre.
        val off = next.target - bounds.center
        assertTrue(kotlin.math.abs(off.x) <= bounds.halfExtent.x && kotlin.math.abs(off.y) <= bounds.halfExtent.y &&
            kotlin.math.abs(off.z) <= bounds.halfExtent.z)
        val a = normalize(camera - bounds.center); val b = normalize(next.eye - next.target)
        assertTrue(length(cross(a, b)) < 0.0001f && dot(a, b) > 0f)
        assertTrue(length(next.eye - next.target) > 3f)
    }
    @Test fun `dimension and viewport changes preserve the users orbit direction`() {
        val pivot = Position(1f, 2f, 3f)
        val camera = Position(-4f, 5f, 1f)
        val next = reframeKeepingAngle(camera, pivot, home)
        assertEquals(home.target, next.target)
        assertEquals(length(home.eye - home.target), length(next.eye - next.target), 0.0001f)
        assertTrue(length(cross(camera - pivot, next.eye - next.target)) < 0.0001f)
    }
}
