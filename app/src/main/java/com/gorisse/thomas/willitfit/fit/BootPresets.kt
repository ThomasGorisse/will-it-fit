package com.gorisse.thomas.willitfit.fit

/** Each numeric field has explicit provenance; missing published dimensions stay estimates. */
enum class BootMeasure(val target: TapeTarget) {
    OPENING_WIDTH(TapeTarget.BOOT_OPENING_WIDTH),
    OPENING_HEIGHT(TapeTarget.BOOT_OPENING_HEIGHT),
    LENGTH(TapeTarget.BOOT_LENGTH),
    WIDTH(TapeTarget.BOOT_WIDTH),
    HEIGHT(TapeTarget.BOOT_HEIGHT),
    SEATS_DOWN_LENGTH(TapeTarget.BOOT_SEATS_DOWN_LENGTH),
}

/** Centimetres; exact tested variants and source notes are in CAR_TRUNK_MODE.md. */
enum class BootPreset(
    /** Public link key: keep it unchanged when labels or enum names change. */
    val id: String,
    dimensions: Boot,
    val sourceUrl: String? = null,
    val estimated: Set<BootMeasure> = BootMeasure.entries.toSet(),
) {
    CITY("city", Boot(90f, 70f, 55f, 95f, 65f, 120f)),
    COMPACT("compact", Boot(100f, 75f, 75f, 100f, 70f, 150f)),
    GENERIC_ESTATE("generic_estate", Boot(108f, 80f, 103f, 104f, 68f, 180f)),
    SUV("suv", Boot(110f, 85f, 95f, 105f, 80f, 175f)),
    VAN("van", Boot(140f, 125f, 240f, 120f, 130f)),
    ESTATE("estate", Boot(107.4f, 72.9f, 105.5f, 104.3f, 68f, 183.6f),
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/peugeot-308sw-puretech-130-stop-start-allure-5dr",
        setOf(BootMeasure.HEIGHT)),
    PEUGEOT_2008("peugeot_2008", Boot(102f, 77.5f, 78f, 95.5f, 65f, 155f),
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/2008-12-5dr-saloon-2020",
        setOf(BootMeasure.HEIGHT)),
    PEUGEOT_3008("peugeot_3008", Boot(105f, 82.8f, 92.5f, 105f, 70f, 168f),
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/3008-15-5dr-saloon-2021",
        setOf(BootMeasure.HEIGHT)),
    CLIO("clio", Boot(101.2f, 74f, 64.5f, 97.4f, 60f, 129.5f),
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/clio-tce-5dr-hatch-2020",
        setOf(BootMeasure.HEIGHT)),
    CAPTUR("captur", Boot(93.3f, 81.8f, 66.5f, 101.5f, 65f, 144f),
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/captur-tce-5dr-saloon-2020-0",
        setOf(BootMeasure.HEIGHT)),
    KANGOO("kangoo", Boot(119.6f, 111.1f, 102f, 119.4f, 100f, 176f),
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/kangoo-e-tech-electric-ev45-5dr-saloon-2023",
        setOf(BootMeasure.HEIGHT)),
    GOLF("golf", Boot(103.5f, 77.5f, 75.5f, 101f, 60f, 145f),
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/golf-15-etsi-5dr-hatch-2020",
        setOf(BootMeasure.HEIGHT)),
    TIGUAN("tiguan", Boot(115f, 82.8f, 90.5f, 100.5f, 70f, 169f),
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/tiguan-20-tdi-5dr-saloon-2021-0",
        setOf(BootMeasure.HEIGHT)),
    MODEL_Y("model_y", Boot(100.5f, 69f, 111f, 95f, 65f, 193.5f),
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/model-y-maximum-range-awd-5dr-saloon-2021",
        setOf(BootMeasure.HEIGHT)),
    MODEL_3("model_3", Boot(99.5f, 51.5f, 106.5f, 94.5f, 50f, 186.5f),
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/model-3-5dr-hatch-2024",
        setOf(BootMeasure.HEIGHT)),
    DUSTER("duster", Boot(98.2f, 84.5f, 93f, 99.5f, 70f, 162f),
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/duster-hybrid-140-5dr-saloon-2024",
        setOf(BootMeasure.HEIGHT)),
    YARIS("yaris", Boot(89f, 77.2f, 63.5f, 90f, 55f, 138f),
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/yaris-15-hybrid-130-5dr-hatch-2025",
        setOf(BootMeasure.HEIGHT)),
    RAV4("rav4", Boot(104f, 86.5f, 101f, 100f, 75f, 180.5f),
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/rav4-5dr-saloon-2019",
        setOf(BootMeasure.HEIGHT)),
    BERLINGO("berlingo", Boot(119.8f, 100f, 99f, 119.8f, 95f, 175.5f),
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/berlingo-m-5dr-saloon-2019",
        setOf(BootMeasure.HEIGHT)),
    X1("x1", Boot(106.8f, 72.1f, 90f, 100.2f, 65f, 162.5f),
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/x1-sdrive18i-m-sportpaket-steptronic-dkg-5dr-saloon",
        setOf(BootMeasure.HEIGHT)),
    OCTAVIA("octavia", Boot(102.5f, 77.6f, 109f, 100f, 65f, 186f),
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/octavia-combi-15-tsi-5dr-estate-2021",
        setOf(BootMeasure.HEIGHT)),
    CRV("crv", Boot(111.3f, 83f, 88f, 100.5f, 70f, 186f),
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/cr-v-20-i-mmd-ehev-advance-5dr-saloon-2024",
        setOf(BootMeasure.HEIGHT)),
    TUCSON("tucson", Boot(102f, 72.7f, 91f, 104f, 65f, 172.5f),
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/tucson-16-48v-mildhybrid-5dr-saloon-2021",
        setOf(BootMeasure.HEIGHT)),
    F150("f150", Boot(128.524f, 54.356f, 170.434f, 128.524f, 54.356f),
        "https://content.fordpro.com/content/dam/fordpro/us/en-us/pdf/showroom/trucks/f-150/2024/2024_Ford_F-150_Tech_Specs.pdf",
        setOf(BootMeasure.OPENING_WIDTH, BootMeasure.OPENING_HEIGHT)),
    VAN_6M3("van_6m3", Boot(139.1f, 132f, 253.7f, 126.8f, 138.7f),
        "https://cdn.group.renault.com/ren/gb/transversal-assets/brochures/van-ebrochures/TRAFIC-eBrochure.pdf.asset.pdf/13742c53ef.pdf",
        setOf(BootMeasure.OPENING_HEIGHT)),
    ;

    val generic: Boolean get() = sourceUrl == null
    val boot = if (generic) dimensions.copy(fallback = BootMeasure.entries.map { it.target }.toSet()) else dimensions

    companion object {
        fun byId(id: String?): BootPreset? = entries.firstOrNull { it.id == id }
    }
}
