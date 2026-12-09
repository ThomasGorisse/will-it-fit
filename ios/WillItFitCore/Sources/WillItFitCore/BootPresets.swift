public enum BootPreset: String, Codable, CaseIterable, Sendable {
  case city = "CITY"
  case compact = "COMPACT"
  case genericEstate = "GENERIC_ESTATE"
  case suv = "SUV"
  case van = "VAN"
  case estate = "ESTATE"
  case peugeot2008 = "PEUGEOT_2008"
  case peugeot3008 = "PEUGEOT_3008"
  case clio = "CLIO"
  case captur = "CAPTUR"
  case kangoo = "KANGOO"
  case golf = "GOLF"
  case tiguan = "TIGUAN"
  case modelY = "MODEL_Y"
  case model3 = "MODEL_3"
  case duster = "DUSTER"
  case yaris = "YARIS"
  case rav4 = "RAV4"
  case berlingo = "BERLINGO"
  case x1 = "X1"
  case octavia = "OCTAVIA"
  case crv = "CRV"
  case tucson = "TUCSON"
  case f150 = "F150"
  case van6m3 = "VAN_6M3"

  public var linkID: String { rawValue.lowercased() }

  public var boot: Boot {
    switch self {
    case .city:
      return Boot(
        openingWidthCm: 90, openingHeightCm: 70, lengthCm: 55, widthCm: 95, heightCm: 65,
        seatsDownLengthCm: 120)
    case .compact:
      return Boot(
        openingWidthCm: 100, openingHeightCm: 75, lengthCm: 75, widthCm: 100, heightCm: 70,
        seatsDownLengthCm: 150)
    case .genericEstate:
      return Boot(
        openingWidthCm: 108, openingHeightCm: 80, lengthCm: 103, widthCm: 104, heightCm: 68,
        seatsDownLengthCm: 180)
    case .suv:
      return Boot(
        openingWidthCm: 110, openingHeightCm: 85, lengthCm: 95, widthCm: 105, heightCm: 80,
        seatsDownLengthCm: 175)
    case .van:
      return Boot(
        openingWidthCm: 140, openingHeightCm: 125, lengthCm: 240, widthCm: 120, heightCm: 130)
    case .estate:
      return Boot(
        openingWidthCm: 107.4, openingHeightCm: 72.9, lengthCm: 105.5, widthCm: 104.3, heightCm: 68,
        seatsDownLengthCm: 183.6)
    case .peugeot2008:
      return Boot(
        openingWidthCm: 102, openingHeightCm: 77.5, lengthCm: 78, widthCm: 95.5, heightCm: 65,
        seatsDownLengthCm: 155)
    case .peugeot3008:
      return Boot(
        openingWidthCm: 105, openingHeightCm: 82.8, lengthCm: 92.5, widthCm: 105, heightCm: 70,
        seatsDownLengthCm: 168)
    case .clio:
      return Boot(
        openingWidthCm: 101.2, openingHeightCm: 74, lengthCm: 64.5, widthCm: 97.4, heightCm: 60,
        seatsDownLengthCm: 129.5)
    case .captur:
      return Boot(
        openingWidthCm: 93.3, openingHeightCm: 81.8, lengthCm: 66.5, widthCm: 101.5, heightCm: 65,
        seatsDownLengthCm: 144)
    case .kangoo:
      return Boot(
        openingWidthCm: 119.6, openingHeightCm: 111.1, lengthCm: 102, widthCm: 119.4, heightCm: 100,
        seatsDownLengthCm: 176)
    case .golf:
      return Boot(
        openingWidthCm: 103.5, openingHeightCm: 77.5, lengthCm: 75.5, widthCm: 101, heightCm: 60,
        seatsDownLengthCm: 145)
    case .tiguan:
      return Boot(
        openingWidthCm: 115, openingHeightCm: 82.8, lengthCm: 90.5, widthCm: 100.5, heightCm: 70,
        seatsDownLengthCm: 169)
    case .modelY:
      return Boot(
        openingWidthCm: 100.5, openingHeightCm: 69, lengthCm: 111, widthCm: 95, heightCm: 65,
        seatsDownLengthCm: 193.5)
    case .model3:
      return Boot(
        openingWidthCm: 99.5, openingHeightCm: 51.5, lengthCm: 106.5, widthCm: 94.5, heightCm: 50,
        seatsDownLengthCm: 186.5)
    case .duster:
      return Boot(
        openingWidthCm: 98.2, openingHeightCm: 84.5, lengthCm: 93, widthCm: 99.5, heightCm: 70,
        seatsDownLengthCm: 162)
    case .yaris:
      return Boot(
        openingWidthCm: 89, openingHeightCm: 77.2, lengthCm: 63.5, widthCm: 90, heightCm: 55,
        seatsDownLengthCm: 138)
    case .rav4:
      return Boot(
        openingWidthCm: 104, openingHeightCm: 86.5, lengthCm: 101, widthCm: 100, heightCm: 75,
        seatsDownLengthCm: 180.5)
    case .berlingo:
      return Boot(
        openingWidthCm: 119.8, openingHeightCm: 100, lengthCm: 99, widthCm: 119.8, heightCm: 95,
        seatsDownLengthCm: 175.5)
    case .x1:
      return Boot(
        openingWidthCm: 106.8, openingHeightCm: 72.1, lengthCm: 90, widthCm: 100.2, heightCm: 65,
        seatsDownLengthCm: 162.5)
    case .octavia:
      return Boot(
        openingWidthCm: 102.5, openingHeightCm: 77.6, lengthCm: 109, widthCm: 100, heightCm: 65,
        seatsDownLengthCm: 186)
    case .crv:
      return Boot(
        openingWidthCm: 111.3, openingHeightCm: 83, lengthCm: 88, widthCm: 100.5, heightCm: 70,
        seatsDownLengthCm: 186)
    case .tucson:
      return Boot(
        openingWidthCm: 102, openingHeightCm: 72.7, lengthCm: 91, widthCm: 104, heightCm: 65,
        seatsDownLengthCm: 172.5)
    case .f150:
      return Boot(
        openingWidthCm: 128.524, openingHeightCm: 54.356, lengthCm: 170.434, widthCm: 128.524,
        heightCm: 54.356)
    case .van6m3:
      return Boot(
        openingWidthCm: 139.1, openingHeightCm: 132, lengthCm: 253.7, widthCm: 126.8,
        heightCm: 138.7)
    }
  }
  public var sourceUrl: String? {
    switch self {
    case .city: return nil
    case .compact: return nil
    case .genericEstate: return nil
    case .suv: return nil
    case .van: return nil
    case .estate:
      return
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/peugeot-308sw-puretech-130-stop-start-allure-5dr"
    case .peugeot2008:
      return
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/2008-12-5dr-saloon-2020"
    case .peugeot3008:
      return
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/3008-15-5dr-saloon-2021"
    case .clio:
      return
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/clio-tce-5dr-hatch-2020"
    case .captur:
      return
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/captur-tce-5dr-saloon-2020-0"
    case .kangoo:
      return
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/kangoo-e-tech-electric-ev45-5dr-saloon-2023"
    case .golf:
      return
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/golf-15-etsi-5dr-hatch-2020"
    case .tiguan:
      return
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/tiguan-20-tdi-5dr-saloon-2021-0"
    case .modelY:
      return
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/model-y-maximum-range-awd-5dr-saloon-2021"
    case .model3:
      return
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/model-3-5dr-hatch-2024"
    case .duster:
      return
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/duster-hybrid-140-5dr-saloon-2024"
    case .yaris:
      return
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/yaris-15-hybrid-130-5dr-hatch-2025"
    case .rav4:
      return
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/rav4-5dr-saloon-2019"
    case .berlingo:
      return
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/berlingo-m-5dr-saloon-2019"
    case .x1:
      return
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/x1-sdrive18i-m-sportpaket-steptronic-dkg-5dr-saloon"
    case .octavia:
      return
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/octavia-combi-15-tsi-5dr-estate-2021"
    case .crv:
      return
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/cr-v-20-i-mmd-ehev-advance-5dr-saloon-2024"
    case .tucson:
      return
        "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/tucson-16-48v-mildhybrid-5dr-saloon-2021"
    case .f150:
      return
        "https://content.fordpro.com/content/dam/fordpro/us/en-us/pdf/showroom/trucks/f-150/2024/2024_Ford_F-150_Tech_Specs.pdf"
    case .van6m3:
      return
        "https://cdn.group.renault.com/ren/gb/transversal-assets/brochures/van-ebrochures/TRAFIC-eBrochure.pdf.asset.pdf/13742c53ef.pdf"
    }
  }
  public var estimated: Set<BootMeasure> {
    switch self {
    case .city: return Set(BootMeasure.allCases)
    case .compact: return Set(BootMeasure.allCases)
    case .genericEstate: return Set(BootMeasure.allCases)
    case .suv: return Set(BootMeasure.allCases)
    case .van: return Set(BootMeasure.allCases)
    case .estate: return [.height]
    case .peugeot2008: return [.height]
    case .peugeot3008: return [.height]
    case .clio: return [.height]
    case .captur: return [.height]
    case .kangoo: return [.height]
    case .golf: return [.height]
    case .tiguan: return [.height]
    case .modelY: return [.height]
    case .model3: return [.height]
    case .duster: return [.height]
    case .yaris: return [.height]
    case .rav4: return [.height]
    case .berlingo: return [.height]
    case .x1: return [.height]
    case .octavia: return [.height]
    case .crv: return [.height]
    case .tucson: return [.height]
    case .f150: return [.openingWidth, .openingHeight]
    case .van6m3: return [.openingHeight]
    }
  }
  public var generic: Bool { sourceUrl == nil }
}
