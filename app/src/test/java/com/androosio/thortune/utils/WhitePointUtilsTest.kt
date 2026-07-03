package com.androosio.thortune.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Host-side unit tests for the pure white-point mapping. These pin the packing that turns a
 * warm↔cool slider position into the `0xRRGGBB` argument of
 * `IColorDisplayManager.setCustomerDisplayColorTemperature` — the mapping was reverse-engineered
 * from the firmware's `CustomerColorDisplayTintController`, so a regression here silently ships a
 * wrong white balance.
 */
class WhitePointUtilsTest {

    private fun r(packed: Int) = (packed shr 16) and 0xFF
    private fun g(packed: Int) = (packed shr 8) and 0xFF
    private fun b(packed: Int) = packed and 0xFF

    @Test
    fun neutral_isOff() {
        // 0 is the firmware's "identity / no correction" argument.
        assertEquals(0, WhitePointUtils.packFor(0f))
    }

    @Test
    fun warm_keepsRedGreenFull_attenuatesBlueToResponsiveFloor() {
        val packed = WhitePointUtils.packFor(1f)
        assertEquals(255, r(packed))
        assertEquals(255, g(packed))
        // Full warmth maps to the responsive floor byte (below it the firmware gain stops changing).
        assertEquals(WhitePointUtils.RESPONSIVE_FLOOR_BYTE, b(packed))
    }

    @Test
    fun cool_keepsBlueFull_attenuatesRedGreenToResponsiveFloor() {
        val packed = WhitePointUtils.packFor(-1f)
        assertEquals(WhitePointUtils.RESPONSIVE_FLOOR_BYTE, r(packed))
        assertEquals(WhitePointUtils.RESPONSIVE_FLOOR_BYTE, g(packed))
        assertEquals(255, b(packed))
    }

    @Test
    fun neutralAndNearNeutralStayInResponsiveBand() {
        // Every non-neutral position must land within [floor, 255] on the attenuated channel(s).
        listOf(0.01f, 0.25f, 0.5f, 0.75f, 1f).forEach { p ->
            val b = WhitePointUtils.packFor(p) and 0xFF
            assertTrue("blue byte $b out of responsive band at $p",
                b in WhitePointUtils.RESPONSIVE_FLOOR_BYTE..255)
        }
    }

    @Test
    fun strengthScalesMonotonically() {
        // A stronger warm setting attenuates blue further (smaller byte), red/green stay full.
        val mild = WhitePointUtils.packFor(0.2f)
        val strong = WhitePointUtils.packFor(0.8f)
        assertEquals(255, r(mild))
        assertEquals(255, r(strong))
        assertTrue("stronger warmth should push blue lower", b(strong) < b(mild))
        assertTrue(b(mild) in 1..255)
    }

    @Test
    fun packedValuesFitSignedInt() {
        // service call passes an i32; every position must map to a non-negative 24-bit value.
        listOf(-1f, -0.5f, -0.01f, 0f, 0.01f, 0.5f, 1f).forEach { p ->
            val packed = WhitePointUtils.packFor(p)
            assertTrue("packed $packed out of range for $p", packed in 0..0xFFFFFF)
        }
    }

    @Test
    fun clampsOutOfRangePositions() {
        assertEquals(WhitePointUtils.packFor(1f), WhitePointUtils.packFor(2f))
        assertEquals(WhitePointUtils.packFor(-1f), WhitePointUtils.packFor(-2f))
    }

    @Test
    fun quantize_snapsToWholePercents() {
        assertEquals(0.79f, WhitePointUtils.quantize(0.794f), 1e-4f)
        assertEquals(0.80f, WhitePointUtils.quantize(0.796f), 1e-4f)
        assertEquals(-0.50f, WhitePointUtils.quantize(-0.499f), 1e-4f)
    }
}
