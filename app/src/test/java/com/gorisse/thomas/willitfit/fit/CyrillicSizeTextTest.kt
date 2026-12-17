package com.gorisse.thomas.willitfit.fit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Listings in Russian and Ukrainian: the units мм / см / м, the sign х, the side names, and the
 * references "см. фото" (ru) and "див. фото" (uk), which point at a picture and give no size.
 */
class CyrillicSizeTextTest {

    private fun cm(text: String, unit: LengthUnit = LengthUnit.CM): Triple<Float?, Float?, Float?>? =
        sizesFromText(text, unit)?.let { Triple(it.widthCm, it.depthCm, it.heightCm) }

    private fun assertSides(w: Float?, d: Float?, h: Float?, text: String, unit: LengthUnit = LengthUnit.CM) {
        val got = cm(text, unit) ?: throw AssertionError("nothing found in: $text")
        listOf(w to got.first, d to got.second, h to got.third).forEachIndexed { i, (want, have) ->
            if (want == null) assertNull("side $i of: $text", have)
            else assertEquals("side $i of: $text", want, have ?: throw AssertionError("side $i missing in: $text"), 0.05f)
        }
    }

    private fun assertNothing(text: String, unit: LengthUnit = LengthUnit.CM) = assertNull(text, cm(text, unit))

    private val inch = LengthUnit.CM_PER_INCH

    /** The horizontal spaces listings put between a number and its unit, or between thousands. */
    private val spaces = listOf(" ", "\u00A0", "\u2009", "\u202F")

    // --- Three sides joined by × or х, however they are spaced ------------------------------------

    @Test
    fun `three sides in millimetres joined by a sign, spaced or glued, are all read`() {
        for (lead in listOf("Размеры: ", "Розміри: ", "")) {
            assertSides(60f, 40f, 40f, "${lead}600мм × 400мм × 400мм")
            assertSides(60f, 40f, 40f, "${lead}600мм× 400мм×400мм")
            assertSides(60f, 40f, 40f, "${lead}600мм ×400мм ×400мм")
            assertSides(60f, 40f, 40f, "${lead}600ммх400ммх400мм")
            assertSides(60f, 40f, 40f, "${lead}600мм х 400мм х 400мм")
            assertSides(60f, 40f, 40f, "${lead}600ммх 400ммх 400мм")
            assertSides(60f, 40f, 40f, "${lead}600ММ Х 400ММ Х 400ММ")
        }
    }

    @Test
    fun `two sides glued with a Cyrillic sign are both read`() {
        assertSides(60f, 40f, null, "600ммх400мм")
        assertSides(60f, 40f, null, "Столешница 600мм×400мм")
    }

    @Test
    fun `the unit once at the end, in centimetres or metres`() {
        assertSides(60f, 40f, 40f, "60х40х40 см")
        assertSides(60f, 40f, 40f, "60 х 40 х 40 см")
        assertSides(60f, 40f, 40f, "60смх40смх40см")
        assertSides(60f, 40f, 40f, "0,6 х 0,4 х 0,4 м")
        assertSides(120f, 60f, 75f, "1200х600х750 мм")
        assertSides(200f, 90f, 80f, "Диван 200 × 90 × 80 см, отличное состояние")
        assertSides(200f, 90f, 80f, "Диван 200 × 90 × 80 см, чудовий стан")
    }

    // --- Spaces ---------------------------------------------------------------------------------

    @Test
    fun `a unit after any horizontal space`() {
        for (sp in spaces) {
            assertSides(60f, null, null, "Ширина:${sp}60${sp}см")
            assertSides(60f, null, null, "Ширина:${sp}600${sp}мм")
            assertSides(200f, null, null, "Довжина:${sp}2${sp}м")
            assertSides(60f, 40f, 40f, "600${sp}мм × 400${sp}мм × 400${sp}мм")
            assertSides(60f, 40f, 40f, "60${sp}х${sp}40${sp}х${sp}40${sp}см")
        }
    }

    @Test
    fun `thousands with a space of any width`() {
        for (sp in spaces) {
            assertSides(120f, null, null, "Ширина: 1${sp}200 мм")
            assertSides(120f, null, null, "Ширина: 1${sp}200${sp}мм")
            assertSides(120f, 60f, 75f, "1${sp}200 мм × 600 мм × 750 мм")
            assertSides(120f, 60f, 75f, "1${sp}200 × 600 × 750 мм")
        }
    }

    // --- References to a picture or a table -------------------------------------------------------

    @Test
    fun `a number before a reference is not a size`() {
        // ru: "см." before what to see means "see", not centimetres.
        assertNothing("Ширина 60 см. фото")
        assertNothing("Ширина: 60 см. таблицу")
        assertNothing("Высота 40 см. Фото 2")
        assertNothing("Ширина 60 см.фото")
        assertNothing("Ширина 60 см. на фото")
        assertNothing("Размер 60 х 40 см. фото")
        assertNothing("60 х 40 х 40 см. таблицу размеров")
        // uk: "див." is always "see".
        assertNothing("Ширина 60 див. фото")
        assertNothing("Висота 40 див. таблицю")
        assertNothing("Розмір 60 х 40 див. фото")
        assertNothing("60 х 40 х 40 див. фото")
    }

    @Test
    fun `only the number right before a reference is left out`() {
        assertSides(null, 40f, null, "Глубина 40 см, высота 40 см. фото")
        assertSides(null, 40f, null, "Глибина 40 см, висота 40 див. фото")
        // After a comma or in brackets, the reference is beside the sizes, not on a number.
        assertSides(60f * inch, 40f * inch, 40f * inch, "60 х 40 х 40, см. фото", LengthUnit.INCH)
        assertSides(60f * inch, 40f * inch, 40f * inch, "60 х 40 х 40, див. фото", LengthUnit.INCH)
        assertSides(60f, 40f, 40f, "Размеры: 60 х 40 х 40 см (см. фото)")
        assertSides(60f, 40f, 40f, "Розміри: 60 х 40 х 40 см (див. фото)")
    }

    @Test
    fun `a side whose number is referenced away does not lend its name to the one before`() {
        // Not 50 cm deep: "50 см Глубина" is not "50 cm of depth" when depth has a number of its own.
        assertSides(60f, null, 50f, "Ширина 60 см. Высота 50 см. Глубина 40 см. Фото 2")
        assertSides(60f, null, 50f, "Ширина 60 см. Висота 50 см. Глибина 40 див. фото")
        assertSides(60f, null, 50f, "Ширина 60 см\nВысота 50 см\nГлубина 40 см. таблицу")
    }

    @Test
    fun `a reference in a sentence of its own leaves the number before it`() {
        val inches = LengthUnit.INCH
        assertSides(60f * inch, 40f * inch, 50f * inch, "Размер 60 х 40 х 50. См. фото", inches)
        assertSides(60f * inch, 40f * inch, 50f * inch, "Розмір 60 х 40 х 50. Див. фото", inches)
        assertSides(60f, 40f, 50f, "Размер 60 х 40 х 50 см. См. фото")
    }

    @Test
    fun `centimetres before anything else that is not a reference stay centimetres`() {
        // A cm default would not tell: the text is read in inches unless it says cm.
        val inches = LengthUnit.INCH
        assertSides(60f, null, null, "Ширина 60 см. без упаковки", inches)
        assertSides(60f, 40f, 40f, "60 х 40 х 40 см. без упаковки", inches)
        assertSides(60f, 40f, 40f, "60 х 40 х 40 см. Без упаковки", inches)
        assertSides(60f, null, null, "Ширина 60 см. Рисовый цвет", inches)
        assertSides(60f, null, null, "Ширина 60 см. В комплекте ножки", inches)
        // On the next line, it is a new sentence about a picture, not the size.
        assertSides(60f, null, null, "Ширина 60 см.\nФото 2", inches)
    }

    // --- Words that only start like a unit --------------------------------------------------------

    @Test
    fun `a word that starts with a unit is not one`() {
        assertNothing("Ширина 60 сметана")
        assertNothing("Ширина 60 рисовый")
        assertNothing("Ширина 60 смотри")
        assertNothing("Ширина 60смотри фото")
        assertNothing("Ширина 60 смарт")
        assertNothing("Ширина 60 ммм")
        assertNothing("Довжина 200 місць")
        assertNothing("Длина 200 мест")
        // The run keeps the app's unit: none of these words is centimetres.
        assertSides(60f * inch, 40f * inch, 40f * inch, "60 х 40 х 40 сметана", LengthUnit.INCH)
        assertSides(60f * inch, 40f * inch, 40f * inch, "60 х 40 х 40 рисовый", LengthUnit.INCH)
        assertSides(60f * inch, 40f * inch, 40f * inch, "60 х 40 х 40 мест", LengthUnit.INCH)
    }

    @Test
    fun `a word with an x in it is not a sign`() {
        assertNothing("Ширина 60 хорошая")
        assertSides(60f, 40f, null, "60 х 40 см, хорошее состояние")
        assertSides(60f, 40f, null, "Хорошее состояние, 60 х 40 см")
    }

    // --- Sides named one by one, line by line -------------------------------------------------------

    @Test
    fun `sides named one by one in Russian and Ukrainian`() {
        assertSides(60f, 40f, 40f, "Ширина: 60 см\nВысота: 40 см\nГлубина: 40 см")
        assertSides(60f, 40f, 40f, "Ширина: 60 см\nВисота: 40 см\nГлибина: 40 см")
        assertSides(60f, 40f, 50f, "ШИРИНА: 60 СМ\nГЛУБИНА: 40 СМ\nВЫСОТА: 50 СМ")
        assertSides(60f, 40f, 50f, "Ширина: 600 мм, глубина: 400 мм, высота: 500 мм")
        assertSides(60f, 40f, 50f, "Ширина: 600 мм, глибина: 400 мм, висота: 500 мм")
        assertSides(200f, 90f, 80f, "Длина 200 см, ширина 90 см, высота 80 см")
        assertSides(200f, 90f, 80f, "Довжина 200 см, ширина 90 см, висота 80 см")
        assertSides(60f, 40f, 50f, "шир. 60 см, глуб. 40 см, выс. 50 см")
        assertSides(60f, 40f, 50f, "шир. 60 см, глиб. 40 см, вис. 50 см")
        assertSides(60f, 40f, 50f, "Тумба шириной 60 см, глубиной 40 см и высотой 50 см")
        assertSides(60f, 40f, 50f, "Тумба шириною 60 см, глибиною 40 см та висотою 50 см")
        assertSides(null, null, 200f, "Высота 2 м")
        // A word with a bare number is not a size, as in the other languages.
        assertNothing("Ширина 3 цвета")
    }

    @Test
    fun `a written order in Cyrillic letters rearranges a plain run`() {
        assertSides(60f, 40f, 50f, "Габариты (ШхГхВ): 60х40х50 см")
        assertSides(60f, 40f, 50f, "Габариты (ШхВхГ): 60х50х40 см")
        assertSides(60f, 40f, 50f, "Габарити (ШхВхГ): 60х50х40 см")
        assertSides(60f, 40f, 50f, "Ш х В х Г: 60 х 50 х 40 см")
        assertSides(60f, 40f, 50f, "Ш×В×Г 600×500×400 мм")
        assertSides(200f, 90f, 80f, "Размеры (ДхШхВ): 200х90х80 см")
        assertSides(200f, 90f, 80f, "Розміри (ДхШхВ): 200х90х80 см")
    }

    @Test
    fun `a Cyrillic letter on a number of a run names its side`() {
        assertSides(60f, 40f, 50f, "Ш 60 х Г 40 х В 50 см")
        assertSides(60f, 40f, 50f, "В 50 х Ш 60 х Г 40 см")
        assertSides(60f, 40f, 50f, "Ш 60 см х Г 40 см х В 50 см")
        assertSides(60f, 40f, 50f, "Размеры, см: Ш 60 х Г 40 х В 50")
        assertSides(200f, 90f, 80f, "Д 200 х Ш 90 х В 80 см")
    }

    @Test
    fun `a lone Cyrillic letter is not a side`() {
        // "в" is also "in", "д." a house number: alone, neither names a side.
        assertSides(120f, 60f, null, "Стол в 2 цветах, 120 х 60 см")
        assertSides(60f, null, null, "Ширина 60 см, в 2 цветах")
        assertNothing("Москва, д. 5, в 3 подъездах")
    }

    // --- A unit heading the numbers, as marketplace tables write it ----------------------------------

    @Test
    fun `a unit after a comma heads the numbers that follow`() {
        // Not 600 cm wide: the run is in the heading's millimetres.
        assertSides(60f, 40f, 50f, "Размеры, мм: 600х400х500")
        assertSides(60f, 40f, 50f, "Розміри, мм: 600х400х500")
        assertSides(60f, 40f, 50f, "Габариты (ШхГхВ), мм: 600х400х500")
        assertSides(60f, 40f, 50f, "Габарити, мм (ШхВхГ): 600х500х400")
        assertSides(200f, 150f, null, "Размер, м: 2 х 1,5")
        assertSides(60f, null, null, "Ширина, мм: 600")
        assertSides(60f, 40f, 50f, "Ширина, мм: 600\nГлубина, мм: 400\nВысота, мм: 500")
        assertSides(60f, 40f, 50f, "Ширина, см 60; Глибина, см 40; Висота, см 50", LengthUnit.INCH)
        // A unit on the numbers wins over the heading.
        assertSides(60f, 40f, 50f, "Размеры, мм: 60 х 40 х 50 см")
    }

    @Test
    fun `a unit alone in brackets heads the numbers that follow`() {
        assertSides(60f, 40f, 50f, "Размеры (мм): 600 х 400 х 500")
        assertSides(60f, 40f, 50f, "Размеры (мм.): 600 х 400 х 500")
        assertSides(60f, 40f, 50f, "Розміри (мм.): 600 х 400 х 500")
        assertSides(60f, 40f, 50f, "Dimensions (mm): 600 x 400 x 500")
        assertSides(30f * inch, 20f * inch, 10f * inch, "Dimensions (in): 30 x 20 x 10")
        // After a number, in brackets, it is the run's own unit, as before.
        assertSides(60f, 40f, 50f, "600 х 400 х 500 (мм)", LengthUnit.INCH)
        assertSides(60f, 40f, 50f, "600 x 400 x 500 (mm)", LengthUnit.INCH)
    }

    @Test
    fun `prepositional headings in Russian and Ukrainian head the numbers that follow`() {
        assertSides(60f, 40f, 50f, "Габариты (в мм): 600 х 400 х 500")
        assertSides(60f, 40f, 50f, "Размеры в мм: 600х400х500")
        assertSides(60f, 40f, 50f, "Размеры в см: 60 х 40 х 50", LengthUnit.INCH)
        assertSides(60f, 40f, 50f, "Размеры в см 60 х 40 х 50", LengthUnit.INCH)
        assertSides(60f, 40f, 50f, "Габарити (у мм): 600 х 400 х 500")
        assertSides(60f, 40f, 50f, "Розміри у мм: 600х400х500")
        assertSides(60f, 40f, 50f, "Розміри в см: 60 х 40 х 50", LengthUnit.INCH)
        assertSides(60f, 40f, 50f, "Розміри у см 60 х 40 х 50", LengthUnit.INCH)
        assertSides(60f, 40f, 50f, "Ширина (в мм): 600\nГлубина в мм: 400\nВысота (мм.): 500")
        assertSides(60f, 40f, 50f, "Ширина (у мм): 600\nГлибина у мм: 400\nВисота (мм.): 500")
    }

    @Test
    fun `city, metro and unrecognised references do not glue onto the numbers before`() {
        // "м." is city (OLX.ua) or metro (Avito), never metres; a line break or sentence end separates runs.
        assertSides(200f, 90f, 80f, "Диван 200 х 90 х 80\nм. Київ")
        assertSides(200f, 90f, 80f, "Диван 200 х 90 х 80\nм. Киевская")
        assertSides(200f, 90f, 80f, "Диван 200 х 90 х 80 м. Киевская")
        assertSides(60f, 40f, 50f, "Розміри, мм: 600 х 400 х 500\nм. Київ")
        assertSides(60f, 40f, 50f, "Размеры, мм: 600 х 400 х 500. м. Киевская")
        assertSides(60f, 40f, 50f, "Размеры, мм: 600 х 400 х 500\nСм. в профиле")
        assertSides(60f, 40f, 50f, "Размеры, мм: 600 х 400 х 500. См. профиль")
    }

    @Test
    fun `a line break separates named sides across lines`() {
        assertNothing("Длина упаковки 70 см\nШирина упаковки 50 см")
        assertSides(
            60f, 40f, 50f,
            "Ширина предмета 60 см\nВысота предмета 50 см\nГлубина предмета 40 см\n" +
                "Ширина упаковки 65 см\nВысота упаковки 55 см\nДлина упаковки 45 см",
        )
        assertSides(60f, 40f, 50f, "Ширина 60 см\nГлубина, мм: 400\nВысота, мм: 500")
        assertSides(60f, 40f, 50f, "Width 60 cm\nDepth (mm): 400\nHeight 50 cm")
        assertSides(60f, 40f, 50f, "Width 60 cm Depth (mm): 400 Height 50 cm")
        assertSides(60f, null, null, "Ширина 60 см\nГлубина, см: уточняйте")
    }

    @Test
    fun `medium size in brackets is never a heading in metres`() {
        assertSides(40f, 30f, 20f, "Storage box (M): 40 x 30 x 20")
        assertSides(40f * inch, 30f * inch, 20f * inch, "Storage box (M): 40 x 30 x 20", LengthUnit.INCH)
        assertSides(40f, 30f, 20f, "Boîte de rangement (M) 40 x 30 x 20")
        assertSides(40f, 30f, 20f, "Коробка (M) 40 х 30 х 20")
        assertSides(30f, 20f, 15f, "Органайзер (М): 30 х 20 х 15")
    }

    @Test
    fun `a heading only reaches the run right after it`() {
        // A Latin symbol after a comma may be the word "in": not a heading.
        assertSides(120f, 60f, null, "Sofa, in 120 x 60")
        // Words between the heading and the run: the run keeps the app's unit.
        assertSides(60f * inch, 40f * inch, null, "Цена 500 руб., м. Киевская, 60 х 40", LengthUnit.INCH)
    }

    @Test
    fun `sides of the item, not of its box`() {
        // Wildberries: "предмета" is the item itself; "упаковки" is the box, which is not read.
        assertSides(60f, 40f, 50f, "Ширина предмета 60 см; Высота предмета 50 см; Глубина предмета 40 см; Длина упаковки 70 см")
        assertSides(60f, 40f, 50f, "Ширина товару 60 см; Висота товару 50 см; Глибина товару 40 см")
        assertNothing("Длина упаковки 70 см, ширина упаковки 50 см")
    }

    // --- Left unread rather than guessed -------------------------------------------------------------

    @Test
    fun `a Cyrillic unit glued to a digit after it is not read`() {
        // "м2" is square metres; "1м80" is not how these listings write a length.
        assertNothing("Площадь 12 м2")
        assertNothing("Длина 1м80")
        assertNothing("Ковёр 2м2")
    }

    // --- The Latin forms keep main's behaviour -------------------------------------------------------

    @Test
    fun `Latin signs and model names keep main's behaviour`() {
        assertSides(60f, 40f, 40f, "600mm× 400mm×400mm")
        assertSides(60f, 40f, 40f, "60cmx40cmx40cm")
        // ASCII x preceded by a space or letters before a spaced digit is not a multiplication sign.
        assertNothing("Lenovo IdeaPad 15 MX 250")
        assertNothing("Honda 2022 CMX 500")
    }

    // --- The name of the object -----------------------------------------------------------------------

    @Test
    fun `a line of Cyrillic sizes is not the object's name`() {
        assertNull(listingName("Ширина 60 см, глубина 40 см, высота 50 см"))
        assertNull(listingName("Ширина 60 см, глибина 40 см, висота 50 см"))
        assertNull(listingName("Габариты (ШхГхВ): 60х40х50 см"))
        assertNull(listingName("Розміри: 60 × 40 × 50 см"))
        assertNull(listingName("ВЫСОТА 50СМ"))
        assertEquals("Диван угловой Милан", listingName("Габариты: 200х90х80 см\nДиван угловой Милан - Hoff"))
        assertEquals("Тумба приліжкова", listingName("https://rozetka.com.ua/p/1\nТумба приліжкова | Rozetka"))
    }
}
