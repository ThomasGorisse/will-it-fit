package com.gorisse.thomas.willitfit

import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.TextSizes
import com.gorisse.thomas.willitfit.fit.sizesFromText
import org.junit.Assert.*
import org.junit.Test

class SharedListingTextTest {
    @Test fun `title and IKEA link without sizes need selection guidance`() {
        val text = "KIVIK 3-seat sofa - IKEA\nhttps://www.ikea.com/fr/fr/"
        assertNull(sizesFromText(text, LengthUnit.CM))
        assertTrue(containsWebLink(text))
    }

    @Test fun `PAX title still supplies sizes when shared with a link`() {
        val text = "PAX caisson d'armoire, blanc, 100x58x236 cm - IKEA https://www.ikea.com/fr/fr/p/pax-caisson-darmoire-blanc-80458207/"
        assertTrue(containsWebLink(text))
        assertEquals(TextSizes(100f, 58f, 236f), sizesFromText(text, LengthUnit.CM))
    }

    @Test fun `plain text without sizes keeps the plain guidance`() {
        val text = "Sofa in good condition"
        assertNull(sizesFromText(text, LengthUnit.CM))
        assertFalse(containsWebLink(text))
    }

    @Test fun `web links accept both schemes and ignore case`() {
        assertTrue(containsWebLink("Sofa (http://example.com/sofa)."))
        assertTrue(containsWebLink("Sofa HTTPS://example.com/sofa"))
        assertFalse(containsWebLink("ftp://example.com/sofa"))
        assertFalse(containsWebLink("https://"))
    }
}
