package com.gorisse.thomas.willitfit.fit

import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedCheckTest {
    @Test fun bootFoldedLengthRoundTripsWithoutChangingOldLinks() {
        val check = SharedCheck(Dimensions(160f, 40f, 50f), Space.BOOT, boot = BootPreset.ESTATE.boot)
        val parsed = SharedCheck.parse(check.query())!!
        assertEquals(check, parsed)
        assertTrue(checkCarBoot(parsed.dims, parsed.boot!!).rearSeatsDown)
        for (bad in listOf("NaN", "0", "1001", "180x190", "-5")) {
            val legacy = SharedCheck.parse("o=160x40x50&boot=108x80x103x104x68&bootDown=$bad")!!
            assertEquals(Boot.ESTATE, legacy.boot)
        }
        assertEquals(null, SharedCheck.parse("o=160x40x50&boot=108x80x103x104x68")!!.boot!!.seatsDownLengthCm)
    }

    @Test fun liftLinkRoundTripsAndRejectsInvalidCabins() {
        val check = SharedCheck(Dimensions(60f, 60f, 85f), Space.LIFT, lift = Lift.TYPICAL, unit = LengthUnit.INCH)
        assertTrue(check.query().contains("lift=80x200x100x125x210"))
        val parsed = SharedCheck.parse(check.query())!!
        assertEquals(Space.LIFT, parsed.space)
        assertEquals(Lift.TYPICAL, parsed.lift)
        assertEquals(LengthUnit.INCH, parsed.unit)
        for (bad in listOf("0x200x100x125x210", "80x200x100x125", "80xNaNx100x125x210", "80x200x100x125x1001")) {
            assertEquals(null, SharedCheck.parse("o=60x60x85&lift=$bad")!!.lift)
        }
    }

    private val sofa = Preset.SOFA_3.dimensions

    @Test fun doorRoundTrips() {
        val check = SharedCheck(sofa, Space.DOOR, door = Door(80f, 204f))
        assertEquals("o=220x95x85&p=sofa3&door=80x204", check.query())
        val back = SharedCheck.parse(check.query())!!
        assertEquals(check.copy(dims = sofa.copy(source = DimensionSource.TYPED)), back)
        assertEquals(back.query(), check.query())
    }

    @Test fun onlyTheObjectTravelsWhenTheSpaceIsAnExample() {
        val obj = SharedCheck(Preset.SOFA_3.dimensionsIn(LengthUnit.INCH), unit = LengthUnit.INCH)
        val spaces = listOf(
            obj.copy(space = Space.DOOR, door = Door(76.2f, 203.2f)),
            SharedCheck(obj.dims, Space.BOOT, boot = BootPreset.ESTATE.boot, unit = obj.unit),
            obj.copy(space = Space.HALL, hall = Hall.TYPICAL),
            obj.copy(space = Space.LIFT, lift = Lift.TYPICAL),
            obj.copy(space = Space.STAIRS, stairs = Stairs.TYPICAL),
        )
        for (check in spaces) {
            assertEquals(obj.link(), check.link(exampleSpace = true))
            assertEquals(check.space, SharedCheck.parse(check.link(exampleSpace = false).substringAfter('#'))!!.space)
        }
    }

    @Test fun linkIsOnTheSite() {
        assertEquals(
            "https://thomasgorisse.github.io/willitfit/check/#o=220x95x85&p=sofa3&door=80x204",
            SharedCheck(sofa, Space.DOOR, door = Door(80f, 204f)).link(),
        )
    }

    @Test fun bootAndHallRoundTrip() {
        val boot = SharedCheck(Dimensions(61f, 59f, 85f), Space.BOOT, boot = Boot.ESTATE)
        assertEquals("o=61x59x85&boot=108x80x103x104x68", boot.query())
        assertEquals(boot, SharedCheck.parse(boot.query()))
        val hall = SharedCheck(Dimensions(200f, 90f, 80f), Space.HALL, hall = Hall.TYPICAL)
        assertEquals(hall, SharedCheck.parse("#" + hall.query()))
    }

    @Test fun inchesKeepTheExactSizesSent() {
        val check = SharedCheck(Preset.SOFA_3.dimensionsIn(LengthUnit.INCH), Space.HALL, hall = Hall.TYPICAL_INCH, unit = LengthUnit.INCH)
        assertTrue(check.query().endsWith("&u=in"))
        val back = SharedCheck.parse(check.query())!!
        assertEquals("sofa3", back.dims.presetId)
        // The sizes sent, not the receiver's rounding of the preset.
        assertEquals(DimensionSource.TYPED, back.dims.source)
        assertEquals(check.dims.widthCm, back.dims.widthCm, 0.00051f)
        assertEquals(check.dims.depthCm, back.dims.depthCm, 0.00051f)
        assertEquals(check.dims.heightCm, back.dims.heightCm, 0.00051f)
        assertEquals(check.hall!!.widthCm, back.hall!!.widthCm, 0.00051f)
        assertEquals(check.hall.turnWidthCm, back.hall.turnWidthCm, 0.00051f)
        assertEquals(check.hall.ceilingCm, back.hall.ceilingCm, 0.00051f)
        assertEquals(LengthUnit.INCH, back.unit)
        assertEquals(36f, LengthUnit.INCH.fromCm(back.hall!!.widthCm), 0.05f)
    }

    @Test fun aTypedInchDoorRestoresEveryBitAlongsideThe360Door() {
        val typed = parseUsableLength("33.5 in", LengthUnit.CM)!!
        // Include the adjacent Float from the report even if the keyboard conversion
        // lands on the shorter decimal. Both share the same 3.6.0 representation.
        for (width in listOf(typed, 85.090004f)) {
            val check = SharedCheck(Dimensions(width, width, width), Space.DOOR,
                door = Door(width, 200f), unit = LengthUnit.INCH)
            val query = check.query()
            val (oldObject, oldDoor) = doorReadBy360(query)
            assertEquals(85.09f, oldDoor.widthCm, 0f)
            assertEquals(oldDoor.widthCm, oldObject.widthCm, 0f)
            if (width != oldDoor.widthCm) assertTrue(query.contains("&exact="))
            val current = SharedCheck.parse(query)!!
            assertEquals(width.toRawBits(), current.dims.widthCm.toRawBits())
            assertEquals(width.toRawBits(), current.door!!.widthCm.toRawBits())
        }
    }

    @Test fun aCatalogVehicleKeepsItsVerdictAtTheHeightBoundary() {
        val vehicle = BootPreset.F150
        for (height in listOf(54.38f, vehicle.boot.heightCm)) {
            val check = SharedCheck(Dimensions(height, height, height), Space.BOOT, boot = vehicle.boot)
            val received = SharedCheck.parse(check.query())!!
            assertEquals(check, received)
            assertEquals("f150", received.bootPresetId)
            assertEquals(vehicle, BootPreset.byId(received.bootPresetId))
            assertEquals(checkCarBoot(check.dims, vehicle.boot), checkCarBoot(received.dims, received.boot!!))
        }
        assertFalse(checkCarBoot(Dimensions(54.38f, 54.38f, 54.38f), vehicle.boot).fits)
        assertTrue(checkCarBoot(Dimensions(54.356f, 54.356f, 54.356f), vehicle.boot).fits)
    }

    @Test fun everyCatalogVehicleRoundTripsItsExactSizesAndStableKey() {
        assertEquals(BootPreset.entries.size, BootPreset.entries.map { it.id }.toSet().size)
        for (vehicle in BootPreset.entries) {
            val check = SharedCheck(Dimensions(61.123f, 59.321f, 85.432f), Space.BOOT, boot = vehicle.boot)
            assertEquals(check, SharedCheck.parse(check.query()))
        }
    }

    @Test fun generatedSizesRemainReadableBy360AtFitBoundaries() {
        val checks = listOf(
            SharedCheck(Dimensions(85.090004f, 84.61375f, 999.999f), Space.DOOR, door = Door(85.09f, 200f)),
            SharedCheck(Dimensions(85.09f, 85.09f, 85.09f), Space.DOOR, door = Door(85.09f, 200f)),
            SharedCheck(Dimensions(85.091f, 85.091f, 85.091f), Space.DOOR, door = Door(85.09f, 200f)),
        ) + BootPreset.entries.map { SharedCheck(Dimensions(54.356f, 54.356f, 54.356f), Space.BOOT, boot = it.boot) }
        val sizeKeys = setOf("o", "door", "boot", "bootDown", "hall", "lift", "stairs")
        for (check in checks) {
            val fields = check.query().split('&').associate { it.substringBefore('=') to it.substringAfter('=') }
            // Mirror the old numeric reader's limit rather than trusting the new parser.
            fields.filterKeys { it in sizeKeys }.values.flatMap { it.split('x') }.forEach { size ->
                assertTrue(size, size.length <= 7)
                assertTrue(size, size.all { it.isDigit() || it == '.' })
                assertTrue(size, size.substringAfter('.', "").length <= 3)
                assertTrue(size, size.toFloat().isFinite())
            }
            val received = SharedCheck.parse(check.query())!!
            if (check.space == Space.DOOR) {
                assertEquals(checkDoor(check.dims, check.door!!).fits, checkDoor(received.dims, received.door!!).fits)
            }
        }
        assertTrue(checks.first().query().startsWith("o=85.09x84.614x999.999"))
        assertTrue(checkDoor(checks[1].dims, checks[1].door!!).fits)
        assertFalse(checkDoor(checks[2].dims, checks[2].door!!).fits)
    }

    /** Door path from 3.6.0 (465d3bb): its query limit, keyed lookup and seven-character numbers. */
    private fun doorReadBy360(query: String): Pair<Dimensions, Door> {
        require(query.length <= 512)
        val fields = query.split('&').associate { it.substringBefore('=') to it.substringAfter('=') }
        fun numbers(key: String, count: Int): List<Float> = fields.getValue(key).split('x').map {
            require(it.length in 1..7 && it.all { c -> c.isDigit() || c == '.' })
            it.toFloat()
        }.also { require(it.size == count) }
        val obj = numbers("o", 3)
        val door = numbers("door", 2)
        return Dimensions(obj[0], obj[1], obj[2]) to Door(door[0], door[1])
    }

    @Test fun exactExtensionPreservesBothSidesOfContactAndOldReadersStillGetAValidCheck() {
        for ((size, expected) in listOf(
            79.9996f to "o=80x80x80&door=80x200&exact=o:79.9996x79.9996x79.9996",
            80f to "o=80x80x80&door=80x200",
            80.0004f to "o=80x80x80&door=80x200&exact=o:80.0004x80.0004x80.0004",
        )) {
            val original = SharedCheck(Dimensions(size, size, size), Space.DOOR, door = Door(80f, 200f))
            val url = original.query()
            assertEquals(expected, url)
            val legacyFields = url.split('&').filterNot { it.startsWith("exact=") }.joinToString("&")
            assertEquals("o=80x80x80&door=80x200", legacyFields)
            val (legacyObject, legacyDoor) = doorReadBy360(url)
            assertEquals(0f, checkDoor(legacyObject, legacyDoor).marginCm, 0f)
            val current = SharedCheck.parse(url)!!
            assertEquals(size.toRawBits(), current.dims.widthCm.toRawBits())
            assertEquals(80f - size, checkDoor(current.dims, current.door!!).marginCm, 0f)
        }
        val rounded = "o=80x80x80&door=80x200"
        for (invalid in listOf("o:90x90x90", "door:NaNx200", "o:80x80", "unknown:80")) {
            assertEquals(SharedCheck.parse(rounded), SharedCheck.parse("$rounded&exact=$invalid"))
        }
        val check = SharedCheck(Dimensions(80f, 80f, 80f), Space.DOOR, door = Door(79.9996f, 200f))
        assertEquals(check, SharedCheck.parse(check.query()))
    }

    @Test fun readsSwiftExactObjectAndDoorInInches() {
        val swift = "o=85.09x85.09x85.09&door=85.09x200&exact=o:85.090004x85.090004x85.090004~door:85.090004x200.0&u=in"
        val width = 85.090004f
        val expected = SharedCheck(Dimensions(width, width, width), Space.DOOR,
            door = Door(width, 200f), unit = LengthUnit.INCH)
        assertEquals(expected, SharedCheck.parse(swift))
        assertEquals(swift, expected.query())
    }

    @Test fun oldRoundedLinksAndUnknownVehicleKeysStillOpenTheirOwnSizes() {
        val old = "o=54.4x54.4x54.4&boot=128.5x54.4x170.4x128.5x54.4"
        val legacy = SharedCheck.parse(old)!!
        assertTrue(checkCarBoot(legacy.dims, legacy.boot!!).fits)
        assertNull(legacy.bootPresetId)
        assertEquals(legacy, SharedCheck.parse("$old&bootId=unknown"))
        assertEquals(legacy, SharedCheck.parse("$old&bootId=f150"))
        val sofa = SharedCheck.parse("o=221x94x83.8&p=sofa3&hall=91.4x91.4x243.8&u=in")!!
        assertEquals("sofa3", sofa.dims.presetId)
        assertEquals(221f, sofa.dims.widthCm)
    }

    @Test fun typedSizesKeepNoPresetName() {
        val back = SharedCheck.parse("o=200x90x80&p=sofa3&door=80x204")!!
        assertNull(back.dims.presetId)
        assertEquals(DimensionSource.TYPED, back.dims.source)
    }

    @Test fun presetSizesSentWithoutNameKeepTheirSizes() {
        val back = SharedCheck.parse("o=60x60x85&boot=108x80x103x104x68")!!
        assertEquals("washer", back.dims.presetId)
        assertEquals(DimensionSource.TYPED, back.dims.source)
        assertEquals(60f, back.dims.widthCm)
    }

    @Test fun readsPlayReferrerNextToUtm() {
        val back = SharedCheck.parse("utm_source=share&o=220x95x85&door=80x204")!!
        assertEquals(Space.DOOR, back.space)
        assertEquals(80f, back.door!!.widthCm)
    }

    @Test fun objectAloneStillOpens() {
        val back = SharedCheck.parse("o=220x95x85&door=80")!!
        assertNull(back.space)
        assertEquals(220f, back.dims.widthCm)
    }

    @Test fun refusesWhatIsNotACheck() {
        listOf(null, "", "utm_source=share", "o=220x95", "o=0x95x85", "o=220x95x9999", "o=-1x2x3",
            "o=1e3x2x3", "o=NaNx2x3", "o=%ZZ", "o=" + "1".repeat(600)).forEach {
            assertNull(it, SharedCheck.parse(it))
        }
    }

    @Test fun stairsLinkRoundTripsBothLandingsAndUnits() {
        for (unit in LengthUnit.entries) for (turn in listOf(false, true)) {
            val stairs = Stairs.typicalFor(unit).copy(turn = turn)
            val check = SharedCheck(Dimensions(60f, 60f, 85f), Space.STAIRS, stairs = stairs, unit = unit)
            val parsed = SharedCheck.parse(check.query())!!
            assertEquals(Space.STAIRS, parsed.space)
            assertEquals(unit, parsed.unit)
            assertEquals(turn, parsed.stairs!!.turn)
            assertEquals(stairs.widthCm, parsed.stairs.widthCm, 0.06f)
            assertEquals(stairs.headroomCm, parsed.stairs.headroomCm, 0.06f)
            assertEquals(stairs.riseCm, parsed.stairs.riseCm, 0.06f)
            assertEquals(stairs.goingCm, parsed.stairs.goingCm, 0.06f)
        }
        for (bad in listOf("80x200x18x25x2", "80x200x9x25x0", "NaNx200x18x25x0", "80x200x18x25")) {
            assertEquals(null, SharedCheck.parse("o=60x60x85&stairs=$bad")!!.space)
        }
    }

}
