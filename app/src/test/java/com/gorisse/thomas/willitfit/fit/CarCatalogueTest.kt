package com.gorisse.thomas.willitfit.fit

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class CarCatalogueTest {
    private val objectSize = Dimensions(40f, 50f, 60f)

    @Test fun bundledCatalogueKeepsEveryPublishedCarDistinctValidAndSourced() {
        val published = JSONObject(CarCatalogue.readJson()).getJSONArray("cars").length()
        assertTrue("catalogue shrank to $published cars", published >= 400)
        assertEquals(published, CarCatalogue.cars.size)
        assertEquals(published, CarCatalogue.cars.map { it.id }.toSet().size)
        CarCatalogue.cars.forEach {
            assertTrue(it.id, it.boot.isValid)
            assertTrue(it.id, it.sources.isNotEmpty())
            assertTrue(it.id, it.sources.all { source -> source.name.isNotBlank() && source.url.startsWith("http") })
        }
    }

    @Test fun everyPublishedFigureIsUsedWithoutChangingItsEstimateFlag() {
        val json = JSONObject(CarCatalogue.readJson()).getJSONArray("cars")
        for (i in 0 until json.length()) {
            val source = json.getJSONObject(i)
            val car = CarCatalogue.byId(source.getString("id"))!!
            val dims = source.getJSONObject("dims")
            val fields = listOf(
                Triple("openingWidth", BootMeasure.OPENING_WIDTH, car.boot.openingWidthCm),
                Triple("openingHeight", BootMeasure.OPENING_HEIGHT, car.boot.openingHeightCm),
                Triple("floorLengthSeatsUp", BootMeasure.LENGTH, car.boot.lengthCm),
                Triple("floorWidth", BootMeasure.WIDTH, car.boot.widthCm),
                Triple("height", BootMeasure.HEIGHT, car.boot.heightCm),
                Triple("floorLengthSeatsDown", BootMeasure.SEATS_DOWN_LENGTH, car.boot.seatsDownLengthCm),
            )
            fields.forEach { (key, field, cm) ->
                val figure = dims.optJSONObject(key)
                if (figure != null) assertEquals(figure.getDouble("cm").toFloat(), cm)
                assertEquals(figure == null || figure.optBoolean("estimated"), field in car.estimated)
                assertEquals(car.id, figure == null, field.target in car.boot.fallback)
                assertEquals(car.id, figure?.let { CarSource(it.getString("source"), it.getString("url")) },
                    car.sourceByMeasure[field])
                if (field == BootMeasure.SEATS_DOWN_LENGTH && figure == null) assertNull(car.id, cm)
            }
        }
    }

    @Test fun searchHandlesAliasesAccentsCaseAndGenerationYears() {
        assertTrue(CarCatalogue.search("crv").first().name.contains("CR-V"))
        assertTrue(CarCatalogue.search("VW GOLF").first().name.startsWith("Volkswagen Golf"))
        assertEquals("volkswagen-golf-2012", CarCatalogue.search("golf 2015").first().id)
        assertFalse(CarCatalogue.search("golf 2015").any { it.id == "volkswagen-golf-2019" })
        assertEquals("volkswagen-golf-estate-2013", CarCatalogue.search("golf estate 2015").first().id)
        assertEquals(CarCatalogue.search("citroen").map { it.id }, CarCatalogue.search("CITROËN").map { it.id })
        assertTrue(CarCatalogue.search("ŠKODA").isNotEmpty())
        assertTrue(CarCatalogue.search("no such car").isEmpty())
    }

    @Test fun modelNumbersRankAheadOfYearsAndStillAcceptAGenerationYear() {
        for ((model, generation) in mapOf("2008" to 2019, "3008" to 2024, "5008" to 2024)) {
            for (query in listOf(model, "peugeot $model")) {
                val matches = CarCatalogue.search(query)
                assertEquals(query, "Peugeot $model", matches.first().name)
                assertEquals(query, "peugeot-$model-$generation", CarCatalogue.search("$query 2025").first().id)
            }
        }
        val both = CarCatalogue.search("peugeot 2008")
        assertEquals(listOf("peugeot-2008-2013", "peugeot-2008-2019"), both.take(2).map { it.id })
        assertTrue(both.any { it.name != "Peugeot 2008" && it.preset == null })
        assertTrue(CarCatalogue.search("peugeot 2008 2015").all { it.name == "Peugeot 2008" })
        assertEquals("volkswagen-golf-2008", CarCatalogue.search("golf 2008").first().id)
    }

    @Test fun fourDigitModelsOutrankYearMatchesAndTiesUseTheTitle() {
        assertEquals("peugeot-2008-2013", CarCatalogue.search("2008 2").first().id)
        assertEquals("audi-a3-sedan-2013", CarCatalogue.search("audi a3 2015").first().id)
    }

    @Test fun golfStaysInResultsWhileTypingAndOneTypoIsAllowedOnlyAsAFallback() {
        val query = "golf 2015"
        for (end in 1..query.length) {
            val prefix = query.take(end)
            assertTrue(prefix, CarCatalogue.search(prefix).any { it.id == "volkswagen-golf-2012" })
        }
        for (typo in listOf("glof", "gollf", "golx")) {
            assertEquals(typo, "Volkswagen Golf", CarCatalogue.search(typo).first().name)
        }
        assertEquals("volkswagen-golf-2012", CarCatalogue.search("glof 2015").first().id)
        assertTrue(CarCatalogue.search("golf 1901").isEmpty())
    }

    @Test fun retryDropsOnlyTheYearAndPreservesTheModelAndSpelling() {
        assertEquals("Golf", CarCatalogue.withoutYear("Golf 1901"))
        assertEquals("Golf", CarCatalogue.withoutYear("Golf (1901)"))
        assertEquals("Peugeot 3008", CarCatalogue.withoutYear("Peugeot 3008  2035 "))
        assertEquals("Peugeot 2008", CarCatalogue.withoutYear("2035 Peugeot 2008"))
        assertEquals("Citroën C4", CarCatalogue.withoutYear("Citroën 1990 C4"))
        assertEquals("Golf", CarCatalogue.withoutYear("Golf 2008"))
        for (query in listOf("Peugeot 2008", "5008", "Golf 201", "X2020", "Glof")) {
            assertNull(query, CarCatalogue.withoutYear(query))
        }
    }

    @Test fun emptySearchKeepsSavedCarAndAllOriginalPresetsFirst() {
        val saved = CarCatalogue.cars.last()
        val results = CarCatalogue.search("", saved = saved)
        assertEquals(saved, results.first())
        assertEquals(BootPreset.entries.map { it.id }, results.drop(1).take(25).map { it.id })
        assertEquals(results.size, results.distinctBy { it.id }.size)
    }

    @Test fun emptySearchKeepsTheOriginalAlongsideAnEditedSelection() {
        val car = CarCatalogue.byId("audi-a4-sedan-2009")!!
        val edited = car.copy(boot = car.boot.copy(widthCm = 90f), yours = setOf(BootMeasure.WIDTH))
        val results = CarCatalogue.search("", saved = edited)
        assertEquals(edited.copy(id = "saved"), results.first())
        assertEquals(car, results.single { it.id == car.id })
        assertEquals(results.size, results.distinctBy { it.id }.size)
    }

    @Test fun filteringKeepsAnEditedSelectionRightBeforeItsOriginal() {
        val car = CarCatalogue.byId("volkswagen-golf-2019")!!
        val edited = car.copy(boot = car.boot.copy(openingWidthCm = 111f), yours = setOf(BootMeasure.OPENING_WIDTH))
        val results = CarCatalogue.search("golf", saved = edited)
        val copy = results.indexOfFirst { it.id == "saved" }
        assertEquals(edited.copy(id = "saved"), results[copy])
        assertEquals(car.id, results[copy + 1].id)
        assertEquals(results.size, results.distinctBy { it.id }.size)
        assertTrue(CarCatalogue.search("clio", saved = edited).none { it.id == "saved" })
        assertTrue(CarCatalogue.search("golf", saved = car).none { it.id == "saved" })
    }

    @Test fun everyCatalogueSelectionFillsExactFiguresAndKeepsItsShareKey() {
        CarCatalogue.cars.forEach { car ->
            val check = SharedCheck(objectSize, Space.BOOT, boot = car.boot, bootPresetId = car.id)
            assertTrue(car.id, check.query().contains("bootId=${car.id}"))
            val restored = SharedCheck.parse(check.query())!!
            assertEquals(car.id, restored.bootPresetId)
            assertEquals(car.boot, restored.boot)
        }
    }

    @Test fun oldLinksWithTheExactEstateFallbackCannotConfirmAFoldedFit() {
        val link = "o=170x40x40&boot=88x48x65x103x53&bootDown=183.6&bootId=renault-clio-2026"
        val restored = SharedCheck.parse(link)!!
        assertEquals("renault-clio-2026", restored.bootPresetId)
        val boot = restored.boot!!
        assertNull(boot.seatsDownLengthCm)
        assertEquals(TapeTarget.BOOT_SEATS_DOWN_LENGTH, checkCarBoot(restored.dims, boot).missing)
        val custom = SharedCheck.parse(link.replace("183.6", "175"))!!
        assertNull(custom.bootPresetId)
        assertEquals(175f, custom.boot!!.seatsDownLengthCm)
    }

    @Test fun missingFiguresUseTypicalFallbackWhilePublishedEstimatesKeepTheirValues() {
        val car = JSONObject().put("id", "test").put("make", "Test").put("model", "Car")
            .put("years", "2010–2020").put("dims", JSONObject()
                .put("openingWidth", JSONObject().put("cm", 123.4).put("estimated", true)
                    .put("source", "Maker").put("url", "https://example.com/spec"))
                .put("floorWidth", JSONObject().put("cm", 98).put("estimated", false)
                    .put("source", "Maker").put("url", "https://example.com/spec")))
        val parsed = CarCatalogue.parse(JSONObject().put("cars", org.json.JSONArray().put(car)).toString()).single()
        assertEquals(123.4f, parsed.boot.openingWidthCm)
        assertEquals(98f, parsed.boot.widthCm)
        assertEquals(BootPreset.ESTATE.boot.heightCm, parsed.boot.heightCm)
        assertEquals(BootPreset.ESTATE.boot.lengthCm, parsed.boot.lengthCm)
        assertEquals(BootMeasure.entries.toSet() - BootMeasure.WIDTH, parsed.estimated)
        assertEquals(listOf(CarSource("Maker", "https://example.com/spec")), parsed.sources)
    }

    @Test fun allLegacyKeysAndLinksStillResolveAndEditedFiguresLoseTheirCatalogueClaim() {
        val keys = listOf("city", "compact", "generic_estate", "suv", "van", "estate", "peugeot_2008",
            "peugeot_3008", "clio", "captur", "kangoo", "golf", "tiguan", "model_y", "model_3",
            "duster", "yaris", "rav4", "berlingo", "x1", "octavia", "crv", "tucson", "f150", "van_6m3")
        assertEquals(keys, BootPreset.entries.map { it.id })
        keys.forEach { id ->
            val car = CarCatalogue.byId(id)!!
            assertEquals(BootPreset.byId(id)!!.boot, car.boot)
            val check = SharedCheck(objectSize, Space.BOOT, boot = car.boot)
            assertEquals(id, SharedCheck.parse(check.query())!!.bootPresetId)
        }
        val car = CarCatalogue.cars.first()
        val edited = SharedCheck(objectSize, Space.BOOT, boot = car.boot.copy(widthCm = 42f), bootPresetId = car.id)
        assertFalse(edited.query().contains("bootId="))
    }

    @Test fun searchStaysFastWhileTypingOverTheWholeCatalogue() {
        // One search per keystroke, as the Find your car dialog does. The Pixel 4a froze for up to
        // 1.35 s per key with 1,121 cars when every keystroke recompiled patterns for every car.
        val typed = listOf("subaru outback 2012", "golf estate 2015", "peugeot 308 sw", "vw caddy maxi")
        CarCatalogue.search("warm up")
        val start = System.nanoTime()
        for (text in typed) for (end in 1..text.length) CarCatalogue.search(text.substring(0, end))
        val ms = (System.nanoTime() - start) / 1_000_000
        assertTrue("${typed.sumOf { it.length }} searches took $ms ms", ms < 1_500)
        assertEquals("volkswagen-golf-estate-2013", CarCatalogue.search("golf estate 2015").first().id)
    }

    @Test fun catalogueExposesBodyStyleAndDimensionCoverageForEveryCar() {
        CarCatalogue.cars.forEach { car ->
            assertNotNull(car.id, car.body)
            assertTrue(car.id, car.make.isNotBlank())
            assertTrue(car.id, car.model.isNotBlank())
            val cov = car.coverage
            assertEquals(car.id, BootMeasure.entries.size, cov.total)
            assertEquals(car.id, cov.total, cov.published + cov.estimated + cov.unknown)
        }
        val golf7 = CarCatalogue.byId("volkswagen-golf-2012")!!
        assertEquals(CarBody.HATCHBACK, golf7.body)
        assertEquals("Golf", golf7.model)
        assertEquals(5, golf7.coverage.published)
        assertEquals(0, golf7.coverage.estimated)
        assertEquals(1, golf7.coverage.missing)
        assertEquals(0, golf7.coverage.yours)
        assertEquals(1, golf7.coverage.nonPublished)
        assertFalse(golf7.coverage.allPublished)

        val golfEstate = CarCatalogue.byId("volkswagen-golf-estate-2013")!!
        assertEquals(CarBody.ESTATE, golfEstate.body)
        assertEquals(6, golfEstate.coverage.published)
        assertEquals(0, golfEstate.coverage.estimated)
        assertEquals(0, golfEstate.coverage.missing)
        assertEquals(0, golfEstate.coverage.nonPublished)
        assertTrue(golfEstate.coverage.allPublished)

        val tonale = CarCatalogue.byId("alfa-romeo-tonale-2022")!!
        assertEquals(5, tonale.coverage.published)
        assertEquals(1, tonale.coverage.estimated)
        assertEquals(0, tonale.coverage.missing)

        val bmw2 = CarCatalogue.byId("bmw-2-series-coupe-2021")!!
        assertEquals(4, bmw2.coverage.published)
        assertEquals(1, bmw2.coverage.estimated)
        assertEquals(1, bmw2.coverage.missing)

        val editedEstate = golfEstate.copy(
            boot = golfEstate.boot.copy(widthCm = 95f),
            yours = setOf(BootMeasure.WIDTH),
            provenance = golfEstate.provenance + (BootMeasure.WIDTH to BootProvenance(BootOrigin.TYPED)),
        )
        assertEquals(5, editedEstate.coverage.published)
        assertEquals(0, editedEstate.coverage.estimated)
        assertEquals(0, editedEstate.coverage.missing)
        assertEquals(1, editedEstate.coverage.yours)
    }

    @Test fun groupingPreservesSearchOrderSplitsBodyStylesAndIsolatesGenericTemplatesAtBottom() {
        val golfMatches = CarCatalogue.search("golf")
        val golfGroups = CarCatalogue.groupResults(golfMatches)
        assertTrue(golfGroups.isNotEmpty())
        assertEquals("Volkswagen Golf", golfGroups.first().title)
        assertEquals(CarBody.HATCHBACK, golfGroups.first().body)
        // Order inside each group matches CarCatalogue.search verbatim.
        val expectedHatchIds = golfMatches.filter {
            (it.preset == null && it.name == "Volkswagen Golf" && it.body == CarBody.HATCHBACK) ||
                it.preset == BootPreset.GOLF
        }.map { it.id }
        assertEquals(expectedHatchIds, golfGroups.first().entries.map { it.id })
        assertTrue(golfGroups.any { it.title == "Volkswagen Golf Estate" && it.body == CarBody.ESTATE })

        // Models that changed body style across generations split into separate groups.
        val peugeot5008 = CarCatalogue.groupResults(CarCatalogue.search("peugeot 5008"))
            .filter { it.title == "Peugeot 5008" }
        assertEquals(setOf(CarBody.SUV, CarBody.MPV), peugeot5008.map { it.body }.toSet())

        // Empty search puts all 5 generic templates together in one group at the bottom.
        val emptyMatches = CarCatalogue.search("")
        val emptyGroups = CarCatalogue.groupResults(emptyMatches, genericGroupTitle = "Generic templates")
        assertEquals(emptyGroups.size, emptyGroups.map { it.id }.toSet().size)
        assertEquals(emptyMatches.size, emptyGroups.sumOf { it.entries.size })
        val last = emptyGroups.last()
        assertTrue(last.generic)
        assertEquals("Generic templates", last.title)
        assertEquals(
            setOf(BootPreset.CITY.id, BootPreset.COMPACT.id, BootPreset.GENERIC_ESTATE.id, BootPreset.SUV.id, BootPreset.VAN.id),
            last.entries.map { it.id }.toSet(),
        )
        assertTrue(emptyGroups.dropLast(1).none { it.generic })
    }

    @Test fun preloadAsyncLoadsCatalogueOnBackgroundThread() {
        CarCatalogue.resetForTest()
        assertFalse(CarCatalogue.isLoaded)
        val latch = java.util.concurrent.CountDownLatch(1)
        var loaderThreadName: String? = null
        CarCatalogue.preloadAsync { task ->
            Thread({
                loaderThreadName = Thread.currentThread().name
                task.run()
                latch.countDown()
            }, "test-catalogue-bg").start()
        }
        assertTrue("background preload timed out", latch.await(5, java.util.concurrent.TimeUnit.SECONDS))
        assertEquals("test-catalogue-bg", loaderThreadName)
        assertTrue(CarCatalogue.isLoaded)
        assertTrue(CarCatalogue.cars.size >= 400)
    }

    @Test fun openingPreviewFormatsInUserUnitAndMarksMissingSides() {
        val golf7 = CarCatalogue.byId("volkswagen-golf-2012")!!
        assertEquals("101.9 × 54.4 cm", golf7.openingPreviewDimensions(LengthUnit.CM, java.util.Locale.UK))
        assertEquals("101,9 × 54,4 cm", golf7.openingPreviewDimensions(LengthUnit.CM, java.util.Locale.FRANCE))
        assertEquals("40.1 × 21.4 in", golf7.openingPreviewDimensions(LengthUnit.INCH, java.util.Locale.US))

        val compact = CarCatalogue.byId(BootPreset.COMPACT.id)!!
        assertEquals("100 × 75 cm", compact.openingPreviewDimensions(LengthUnit.CM, java.util.Locale.UK))

        val missingHeight = CarCatalogue.byId("alfa-romeo-159-sportwagon-2006")!!
        assertEquals("93.3 × — cm", missingHeight.openingPreviewDimensions(LengthUnit.CM, java.util.Locale.UK))
    }
}
