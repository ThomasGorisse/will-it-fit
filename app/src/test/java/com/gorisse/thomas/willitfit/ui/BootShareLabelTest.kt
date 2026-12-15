package com.gorisse.thomas.willitfit.ui

import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.fit.BootPreset
import org.junit.Assert.assertEquals
import org.junit.Test

class BootShareLabelTest {
    @Test fun onlyGenericNamesInsideSentencesUseArticles() {
        val inline = mapOf(
            BootPreset.CITY to R.string.boot_share_city_inline,
            BootPreset.COMPACT to R.string.boot_share_compact_inline,
            BootPreset.GENERIC_ESTATE to R.string.boot_share_estate_inline,
            BootPreset.SUV to R.string.boot_share_suv_inline,
            BootPreset.VAN to R.string.boot_share_van_inline,
        )
        assertEquals(BootPreset.entries.filter { it.generic }.toSet(), inline.keys)
        for (preset in BootPreset.entries) {
            assertEquals(preset.label(), preset.shareLabel(standalone = true))
            assertEquals(inline[preset] ?: preset.label(), preset.shareLabel(standalone = false))
        }
    }
}
