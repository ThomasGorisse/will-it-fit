// swift-tools-version: 5.9
import PackageDescription

// Linux runs the portable checks on PRs. The nightly Xcode suite also tests
// App Groups, Apple's language fallback and camera framing with simd.
#if os(Linux)
let appleSources = ["ListingHome.swift", "ShareEntryPrompt.swift", "StageFraming.swift"]
let appleTests = ["SharedHomeFileTests.swift", "ShareEntryPromptTests.swift", "StageFramingTests.swift", "VocabularyTests.swift"]
#else
let appleSources: [String] = []
let appleTests: [String] = []
#endif

let package = Package(
  name: "WillItFitCore",
  platforms: [.iOS(.v17), .macOS(.v14)],
  products: [
    .library(name: "WillItFitCore", targets: ["WillItFitCore"]),
    .library(name: "WillItFitAppModel", targets: ["WillItFitAppModel"]),
  ],
  dependencies: [],
  targets: [
    .target(name: "WillItFitCore", resources: [.copy("Resources/cars.json")]),
    .testTarget(name: "WillItFitCoreTests", dependencies: ["WillItFitCore"]),
    .target(name: "WillItFitAppModel", dependencies: ["WillItFitCore"], exclude: appleSources),
    .testTarget(name: "WillItFitAppModelTests", dependencies: ["WillItFitAppModel"], exclude: appleTests),
  ]
)
