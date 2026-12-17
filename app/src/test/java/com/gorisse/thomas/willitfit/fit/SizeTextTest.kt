package com.gorisse.thomas.willitfit.fit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SizeTextTest {

    private fun cm(text: String, unit: LengthUnit = LengthUnit.CM): Triple<Float?, Float?, Float?>? =
        sizesFromText(text, unit)?.let { Triple(it.widthCm, it.depthCm, it.heightCm) }

    private fun assertSides(w: Float?, d: Float?, h: Float?, text: String, unit: LengthUnit = LengthUnit.CM) {
        val got = cm(text, unit) ?: throw AssertionError("nothing found in: $text")
        listOf(w to got.first, d to got.second, h to got.third).forEachIndexed { i, (want, have) ->
            if (want == null) assertNull("side $i of: $text", have)
            else assertEquals("side $i of: $text", want, have!!, 0.05f)
        }
    }

    @Test
    fun `a plain run of three is width, depth, height`() {
        assertSides(223f, 98f, 83f, "Dimensions : 223 x 98 x 83 cm")
        assertSides(223f, 98f, 83f, "223×98×83cm")
        assertSides(223f, 98f, 83f, "Canapé 3 places, 223 X 98 X 83 cm, très bon état")
        assertSides(223f, 98f, 83f, "2,23 x 0,98 x 0,83 m")
        assertSides(60f, 60f, 85f, "600 x 600 x 850 mm")
    }

    @Test
    fun `feet and inches are a single side in a shared listing`() {
        for (width in listOf("3'6\"", "3' 6\"", "3’6”", "3′6″", "3 ft 6 in")) {
            val text = "$width x 38\" x 40\""
            assertSides(106.68f, 96.52f, 101.6f, text)
            val obj = sizesFromText(text, LengthUnit.CM)!!.applyTo(Dimensions(1f, 1f, 1f))
            assertFalse(checkDoor(obj, Door(90f, 200f)).fits)
        }
        assertSides(106.68f, null, null, "Largeur : 3 ft 6 in")
        assertSides(182.88f, 91.44f, 60.96f, "6' x 3' x 2'")
        assertNull(cm("3' 6 x 38\" x 40\""))
        assertNull(cm("3'-6\" x 38\" x 40\""))
        assertNull(cm("3' 1/0\" x 38\" x 40\""))
        assertNull(cm("3 ft six in x 38\" x 40\""))
    }

    @Test
    fun `letters on the numbers say which side is which`() {
        assertSides(223f, 98f, 83f, "Dimensions du produit : 98P x 223L x 83H centimètres")
        assertSides(87f * 2.54f, 37f * 2.54f, 33f * 2.54f, "Product Dimensions: 37\"D x 87\"W x 33\"H")
        assertSides(87f * 2.54f, 37f * 2.54f, 33f * 2.54f, "W 87 x D 37 x H 33 in")
        assertSides(223f, 98f, 83f, "L 223 x l 98 x H 83 cm")
        assertSides(223f, 98f, 83f, "B 223 x T 98 x H 83 cm")
    }

    @Test
    fun `a written order rearranges a plain run`() {
        assertSides(223f, 98f, 83f, "Maße (H x B x T): 83 x 223 x 98 cm")
        assertSides(223f, 98f, 83f, "L x P x H : 223 x 98 x 83 cm")
    }

    @Test
    fun `sides named one by one, in every language`() {
        assertSides(223f, 98f, 83f, "Largeur : 223 cm\nProfondeur : 98 cm\nHauteur : 83 cm")
        assertSides(223f, 98f, 83f, "Width: 223 cm Depth: 98 cm Height: 83 cm")
        assertSides(223f, 98f, 83f, "Breite: 223 cm, Tiefe: 98 cm, Höhe: 83 cm")
        assertSides(223f, 98f, 83f, "Ancho: 223 cm · Fondo: 98 cm · Alto: 83 cm")
        assertSides(223f, 98f, 83f, "Larghezza 223 cm, Profondità 98 cm, Altezza 83 cm")
        assertSides(223f, 98f, 83f, "Largura: 223 cm; Profundidade: 98 cm; Altura: 83 cm")
        assertSides(223f, 98f, 83f, "Longueur 223 cm, largeur 98 cm, hauteur 83 cm")
        assertSides(null, null, 83f, "Il fait 83 cm de haut")
        assertSides(223f, null, 83f, "223 cm wide and 83 cm high")
    }

    @Test
    fun `a bed's two sizes and its height`() {
        assertSides(160f, 200f, 95f, "Lit 160 x 200 cm, hauteur 95 cm")
        assertSides(160f, 200f, null, "Matelas 160x200")
    }

    @Test
    fun `numbers without a unit take the app's unit`() {
        assertSides(87f * 2.54f, 37f * 2.54f, 33f * 2.54f, "87 x 37 x 33", LengthUnit.INCH)
        assertSides(223f, 98f, 83f, "223 x 98 x 83")
    }

    @Test
    fun `text without a size gives nothing`() {
        assertNull(cm("Superbe canapé, à venir chercher sur place"))
        assertNull(cm("Large 3 seater sofa, 2 cushions"))
        assertNull(cm("Réfrigérateur 300 L, classe A"))
        assertNull(cm("2 x 3 places"))
        assertNull(cm("https://www.leboncoin.fr/ad/ameublement/2871234567"))
    }

    @Test
    fun `found sides replace only those sides, typed`() {
        val start = Preset.SOFA_3.dimensions
        val got = sizesFromText("hauteur 95 cm", LengthUnit.CM)!!.applyTo(start)
        assertEquals(Dimensions(start.widthCm, start.depthCm, 95f, DimensionSource.TYPED, null), got)
    }

    @Test
    fun `listings found in review read right`() {
        // A fourth named measure is another part of the object, not a free side; it never crashes.
        assertSides(223f, 98f, 83f, "Width: 223 cm; Depth: 98 cm; Height: 83 cm; Seat depth: 55 cm")
        assertSides(223f, 98f, 83f, "Maße (HxBxT): 83 x 223 x 98 cm")
        assertSides(180f, 90f, 75f, "Dimensions : 1m80 x 90cm x 75cm")
        assertSides(35.5f * 2.54f, 24f * 2.54f, 72f * 2.54f, "35 1/2\"W x 24\"D x 72\"H")
        assertSides(120f, 60f, 75f, "Dimensions: 1 200 x 600 x 750 mm")
        assertSides(120f, 60f, 75f, "Dimensions: 1\u00a0200 x 600 x 750 mm")
        assertSides(120f, 60f, 75f, "Breite: 1.200 mm, Tiefe: 600 mm, Höhe: 750 mm")
        assertSides(120.5f, null, null, "Largeur : 1.205 m")
    }

    // --- Thousands marks before millimetres -------------------------------------------------

    @Test
    fun `a thousands mark is read as one once the run is known to be in millimetres`() {
        // German catalogues: the unit comes once, after the last number.
        assertSides(120f, 60f, 75f, "1.200 × 600 × 750 mm")
        assertSides(120f, 60f, 75f, "Maße: 1.200 x 600 x 750 mm")
        assertSides(120f, 60f, 75f, "1,200 x 600 x 750 mm")
        assertSides(180f, 40f, 200f, "Abmessungen (B x T x H): 1.800 x 400 x 2.000 mm")
        assertSides(160f, 90f, 75f, "Esstisch LxBxH 1.600 x 900 x 750 mm")
        assertSides(120f, 60f, null, "Tischplatte 1.200 x 600 mm")
        // Already read before, and still: the unit on each number, or sides named one by one.
        assertSides(120f, 60f, 210f, "Schrank, Maße: B 1.200 mm x T 600 mm x H 2.100 mm")
        assertSides(120f, 60f, 75f, "1.200mm x 600mm x 750mm")
        assertSides(200f, 90f, 75f, "Länge 2.000 mm, Breite 900 mm, Höhe 750 mm")
        assertSides(60f, 56f, 202f, "600x560x2020 mm")
    }

    @Test
    fun `thousands and a decimal part, each with its mark, are one number`() {
        for (width in listOf("1.200,50", "1,200.50")) {
            val text = "$width × 600 × 750 mm"
            // Not 5 x 60 x 75 cm, read from the "50" on.
            assertSides(120.05f, 60f, 75f, text)
            val obj = sizesFromText(text, LengthUnit.CM)!!.applyTo(Dimensions(1f, 1f, 1f))
            assertEquals(120.05f, obj.widthCm, 0.001f)
            assertEquals(60f, obj.depthCm, 0.001f)
            assertEquals(75f, obj.heightCm, 0.001f)
            // The smallest face is 60 cm: it does not go through a 50 cm opening.
            assertFalse(checkDoor(obj, Door(50f, 200f)).fits)
        }
        assertSides(120.05f, 60f, 75f, "B 1.200,50 mm x T 600 mm x H 750 mm")
        assertSides(120.05f, null, null, "Breite: 1.200,50 mm")
        assertSides(120.05f, null, null, "Width: 1,200.50 mm.")
        assertSides(250.05f, 120.05f, 75f, "2.500,50 x 1.200,50 x 750 mm")
    }

    @Test
    fun `a number before a decimal size is not its thousands`() {
        // A count, then a size: a space does not glue them.
        assertSides(152.4f, 213.4f, null, "Lot de 2 152,4 x 213,4 cm")
        assertSides(120.5f, 60f, null, "4 120,5 x 60 cm")
        // So a space is not read as a thousands mark before a decimal part, here as before.
        assertSides(20.05f, 60f, 75f, "1 200,50 × 600 × 750 mm")
    }

    @Test
    fun `the same mark stays a decimal one in metres, centimetres and inches`() {
        assertSides(200f, 160f, 45f, "2.000 x 1.600 x 0.450 m")
        assertSides(120.5f, 98f, 83f, "1.205 x 0.98 x 0.83 m")
        assertSides(120.5f, 60.25f, 75f, "120.500 x 60.250 x 75.000 cm")
        assertSides(47.25f * 2.54f, 23.625f * 2.54f, 29.5f * 2.54f, "47.250\" x 23.625\" x 29.500\"")
        assertSides(223f, 98f, 83f, "2,230 x 0,980 x 0,830 m")
    }

    @Test
    fun `a side too thin or too long to be one is left out, the others stand`() {
        assertSides(160f, 230f, null, "Tapis 160 x 230 x 0,5 cm")
        assertSides(120f, 60f, null, "Plateau en verre : 120 × 60 × 0,5 cm")
        assertSides(60f, 90f, null, "Miroir 600 x 900 x 4 mm")
        assertSides(null, 60f, 75f, "0,5 x 60 x 75 cm")
        assertSides(null, 60f, 75f, "12000 x 600 x 750 mm")
    }

    @Test
    fun `a side that cannot be read gives nothing rather than two sides beside an old one`() {
        assertNull(cm("1/0 x 60 x 75 cm"))
        assertNull(cm("0/0 x 60 x 75 cm"))
        // Neither 12 mm nor 12 m: the mark gives no size either way.
        assertNull(cm("12.000 x 600 x 750 mm"))
    }

    // --- Long texts --------------------------------------------------------------------------

    /** How often the reading looks at a token: the same for the same text, on any machine. */
    private fun visits(text: String): Int = Visits().also { sizesFromText(text, LengthUnit.CM, it) }.count

    @Test
    fun `twice the text is read in twice the visits, not four times`() {
        // Each of these was read again from each of its numbers, or shifted the rest of the list.
        val pieces = listOf("12 x ", "3'6\" ", "L 12 x ", "1.200 mm x ", "4 x W 45 x ", "1.200,50 x ", "3' , ", "1,200,300,400,", "1.200.300.400.")
        for (piece in pieces) {
            val n = MAX_SIZE_TEXT_LENGTH / piece.length / 4 // four times is still whole, nothing cut off
            val counts = listOf(1, 2, 4).map { times ->
                val repeats = n * times
                val count = visits(piece.repeat(repeats))
                // A few visits for each character, however long the text.
                val bound = 4L * piece.length * repeats
                assertTrue("$piece: $count visits for $repeats pieces", count >= repeats && count <= bound)
                count
            }
            // No clock: the count is exact, and so is its growth, but for the two ends of the text.
            assertTrue("$piece: $counts", counts[1] <= 2 * counts[0] + 16)
            assertTrue("$piece: $counts", counts[2] <= 4 * counts[0] + 16)
        }
    }

    @Test
    fun `a long list of grouped numbers is not read to its end from each number`() {
        // The count does not see what a pattern reads: a wide limit on the clock does. Linear, this
        // takes a few milliseconds; read again from each of its 50,000 numbers, far longer.
        for (list in listOf("1,200,300,400,", "1.200.300.400.", "1 200 300 400 ")) {
            val text = list.repeat(MAX_SIZE_TEXT_LENGTH / list.length)
            val fastest = (1..3).minOf {
                val start = System.nanoTime()
                sizesFromText(text, LengthUnit.CM)
                System.nanoTime() - start
            }
            assertTrue("$list: ${fastest / 1_000_000} ms", fastest < 2_000_000_000L)
        }
    }

    @Test
    fun `four sizes with a side each are not a triplet made of the last three`() {
        // Only the side named on its own is read.
        assertSides(null, 40f, null, "L 120 x l 60 x H 75 x P 40 cm")
    }

    @Test
    fun `four plain numbers in a run give nothing, as before`() {
        assertNull(cm("120 x 60 x 75 x 40 cm"))
    }

    @Test
    fun `a count before the sizes is not one of them`() {
        assertSides(45f, 52f, 90f, "Stühle 4 x B 45 x T 52 x H 90 cm")
        assertSides(45f, 52f, 90f, "4 x H 90 x B 45 x T 52 cm")
        assertSides(45f, 52f, 90f, "2 Stück, 2 x 45B x 52T x 90H cm")
    }

    @Test
    fun `a count before two sizes does not make a third one`() {
        // Four of them, 45 wide and 52 deep: not 4 x 45 x 52 cm, and no height is given.
        for (text in listOf("4 x W 45 x D 52 cm", "Chairs: 4 x W 45 x D 52 cm", "4 x 45W x 52D cm")) {
            assertSides(45f, 52f, null, text)
            assertEquals(text, 2, sizesFromText(text, LengthUnit.CM)!!.count)
            // The height stays what it was: the object is not said to be whole.
            assertEquals(Dimensions(45f, 52f, 77f), sizesFromText(text, LengthUnit.CM)!!.applyTo(Dimensions(1f, 1f, 77f)))
        }
        for (text in listOf("4 x W 45 x D 52 x H 90 cm", "4 x 45W x 52D x 90H cm")) {
            assertSides(45f, 52f, 90f, text)
            assertEquals(text, 3, sizesFromText(text, LengthUnit.CM)!!.count)
        }
        assertSides(50f, 40f, 30f, "2 x L 50 x l 40 x H 30 cm")
        // Without a side on them, the numbers are still sizes.
        assertSides(40f, 45f, 52f, "40 x 45 x 52 cm")
        // A first size without its letter is a size: too big for a count, or not the smallest.
        assertSides(120f, 60f, 75f, "120 x l 60 x H 75")
        assertSides(200f, 90f, 85f, "200 x P 90 x H 85 cm")
        assertSides(25f, 45f, 52f, "25 x W 45 x D 52 cm")
        // A shelf 18 cm deep keeps its depth: over ten is a size.
        assertSides(18f, 80f, 30f, "18 x L 80 x H 30 cm")
        assertEquals(3, sizesFromText("18 x L 80 x H 30 cm", LengthUnit.CM)!!.count)
        assertEquals(2, sizesFromText("4 x W 45 x D 52", LengthUnit.CM)!!.count)
        assertSides(12f, 10f, 30f, "12 x D 10 x H 30 cm")
        assertSides(4.5f, 45f, 52f, "4,5 x W 45 x D 52 cm")
    }

    @Test
    fun `a whole page selected still gives its sizes`() {
        val page = "Lorem ipsum dolor sit amet.\n".repeat(5_000) // 140,000 characters
        assertSides(223f, 98f, 83f, page + "Dimensions du produit : 223 x 98 x 83 cm")
        assertSides(223f, 98f, 83f, "Dimensions du produit : 223 x 98 x 83 cm\n" + page + page)
    }

    @Test
    fun `where the reading stops, a run is left out, never read short`() {
        val lines = "Lorem ipsum dolor sit amet.\n".repeat(7_000) // 196,000 characters
        fun upTo98(before: String) = before + "a".repeat(MAX_SIZE_TEXT_LENGTH - before.length - "223 x 98".length - 1) + " "
        // The limit falls right after "98": the line is left out whole, not read as 223 x 98.
        assertNull(cm(upTo98(lines) + "223 x 98 x 83 cm"))
        // Without a line break, the run the limit falls in is not read either.
        val flat = "lorem ".repeat(30_000)
        assertNull(cm(upTo98(flat) + "223 x 98 x 83 cm"))
        assertNull(cm(upTo98(flat) + "223 x 98  x 83 cm"))
        assertNull(cm(upTo98(flat) + " 223 x 98 x 83 cm"))
    }

    @Test
    fun `Russian listings use Cyrillic units and separators`() {
        assertSides(60f, 40f, 40f, "600 × 400 × 400 мм")
        assertSides(60f, 40f, 40f, "600W × 400D × 400H мм")
        assertSides(60f, 40f, 40f, "Стол 600ммх400ммх400мм")
        assertSides(60f, 40f, 40f, "600мм× 400мм× 400мм")
        assertSides(60f, 40f, 40f, "60 х 40 х 40 см", LengthUnit.INCH)
        assertSides(60f, 40f, 40f, "0,6 × 0,4 × 0,4 м")
        assertSides(60f, 40f, 40f, "600 × 400 × 400 миллиметров")
        for (unit in listOf("дюйм", "дюйма", "дюймов")) {
            assertSides(50.8f, 25.4f, null, "20 × 10 $unit")
        }
    }

    @Test
    fun `Japanese listings use kana and full-width unit symbols`() {
        for (unit in listOf("ミリ", "ミリメートル", "ｍｍ", "㎜")) {
            assertSides(60f, 40f, 40f, "サイズ：６００×４００×４００$unit")
        }
        assertSides(60f, 40f, null, "60×40センチ", LengthUnit.INCH)
        assertSides(60f, 40f, null, "600×400［ｍｍ］")
        assertSides(50.8f, 25.4f, null, "20×10インチ")
    }

    @Test
    fun `Chinese listings use metric and inch variants`() {
        for (unit in listOf("厘米", "公分", "㎝")) {
            assertSides(110f, 67f, null, "桌子 110x67 $unit", LengthUnit.INCH)
        }
        for (unit in listOf("毫米", "公釐")) {
            assertSides(60f, 40f, 40f, "600×400×400$unit")
        }
        assertSides(60f, 40f, null, "0.6×0.4公尺")
        assertSides(50.8f, 25.4f, null, "20×10英吋")
    }

    @Test
    fun `Korean listings use Hangul units`() {
        assertSides(60f, 40f, 40f, "책상 600×400×400 밀리미터")
        assertSides(60f, 40f, null, "60×40센티미터", LengthUnit.INCH)
        assertSides(60f, 40f, null, "60×40cm", LengthUnit.INCH)
        assertSides(50.8f, 25.4f, null, "20×10인치")
    }

    @Test
    fun `localized Latin unit names override the app unit`() {
        for (unit in listOf("centimetrů", "centymetrów", "senttimetriä", "santimetre", "sentimeter")) {
            assertSides(60f, 40f, null, "60 × 40 $unit", LengthUnit.INCH)
        }
        for (unit in listOf("palců", "cali", "tuumaa", "inç", "inci", "tum", "tommer")) {
            assertSides(50.8f, 25.4f, null, "20 × 10 $unit")
        }
    }

    @Test
    fun `unrecognized words keep the default unit and break a run`() {
        assertSides(60f, 40f, null, "60 × 40 pixels × 50")
        assertSides(60f, 40f, null, "60 × 40 мкм")
        assertSides(60f, 40f, null, "60 × 40 мм²")
        assertSides(60f, 40f, null, "60 × 40 mx")
        assertSides(50.8f, 25.4f, null, "20 × 10 cubits", LengthUnit.INCH)
    }

    @Test
    fun `prose on the next line leaves the run intact`() {
        assertSides(60f, 40f, 40f, "60 × 40 × 40\nSolid oak")
        assertSides(60f, 40f, null, "Table 60 × 40, oak")
        assertSides(60f, 40f, null, "Table 60 × 40 cm oak")
    }

    @Test
    fun `named dimensions take precedence over an image size in pixels`() {
        assertSides(120f, 60f, 75f, "Image: 800 × 600 pixels\nWidth: 120 cm\nDepth: 60 cm\nHeight: 75 cm")
    }

    @Test
    fun `CJK prose can follow a unit without a space`() {
        assertSides(60f, 40f, 40f, "60×40×40センチです")
        assertSides(60f, 40f, 40f, "60×40×40センチです", LengthUnit.INCH)
        assertSides(60f, 40f, null, "600×400ｍｍです")
        assertSides(60f, 40f, null, "60×40ｃｍです", LengthUnit.INCH)
        assertSides(60f, 40f, null, "600×400毫米厚")
        assertSides(60f, 40f, null, "600×400밀리미터입니다")
    }

    // --- Digits of other scripts -------------------------------------------------------------

    @Test
    fun `full-width and other scripts' digits are read like plain ones`() {
        assertSides(120f, 60f, 75f, "１２０ x ６０ x ７５ cm")
        assertSides(120f, 60f, 75f, "サイズ：１２０×６０×７５ｃｍ")
        assertSides(120f, 60f, 75f, "１２０ｘ６０ｘ７５ｃｍ")
        assertSides(120.5f, 60f, 75f, "１２０．５ x ６０ x ７５ cm")
        assertSides(120f, 60f, 75f, "١٢٠ x ٦٠ x ٧٥ cm")
        assertSides(120f, 60f, 75f, "۱۲۰ × ۶۰ × ۷۵ cm")
        assertSides(120f, 60f, 75f, "१२० x ६० x ७५ cm")
        assertSides(120f, 60f, 75f, "Ｗ１２０ × Ｄ６０ × Ｈ７５ cm")
        assertSides(120f, 60f, 75f, "１.２００ × ６００ × ７５０ mm")
    }

    @Test
    fun `a superscript is not a digit`() {
        assertNull(cm("Tapis 12m²"))
        assertNull(cm("Volume 2 m³, surface 12 m²"))
        // A fraction or metres-and-centimetres written in another script read the same.
        assertSides(35.5f * 2.54f, 24f * 2.54f, 72f * 2.54f, "３５ １/２\"W x ２４\"D x ７２\"H")
        assertSides(180f, 90f, 75f, "１ｍ８０ x ９０ｃｍ x ７５ｃｍ")
    }

    // --- Listings as they are written ----------------------------------------------------------

    @Test
    fun `listings as the big sites write them`() {
        // IKEA
        assertSides(228f, 95f, 83f, "Largeur: 228 cm\nProfondeur: 95 cm\nHauteur: 83 cm")
        assertSides(89.75f * 2.54f, 37.375f * 2.54f, 32.625f * 2.54f, "Width: 89 3/4 \" Depth: 37 3/8 \" Height: 32 5/8 \"")
        // Amazon
        assertSides(200f, 90f, 75f, "Produktabmessungen ‎90T x 200B x 75H cm")
        assertSides(47.2f * 2.54f, 23.6f * 2.54f, 29.5f * 2.54f, "Item Dimensions LxWxH: 47.2 x 23.6 x 29.5 inches")
        // Leboncoin
        assertSides(180f, 90f, 75f, "Table en chêne L 180 x l 90 x H 75 cm, à venir chercher sur place")
        assertSides(240f, 160f, 85f, "Canapé d'angle, dimensions : longueur 2m40 profondeur 1m60 hauteur 85 cm")
        // Kleinanzeigen
        assertSides(220f, 95f, 85f, "Sofa BxTxH 220x95x85 cm, Nichtraucherhaushalt")
        assertSides(180f, 40f, 200f, "Regal B 180 cm, T 40 cm, H 200 cm, nur Abholung")
    }
}
