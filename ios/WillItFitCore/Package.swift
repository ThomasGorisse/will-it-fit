// swift-tools-version: 5.9
import PackageDescription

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
    .target(name: "WillItFitAppModel", dependencies: ["WillItFitCore"]),
    .testTarget(name: "WillItFitAppModelTests", dependencies: ["WillItFitAppModel"]),
  ]
)
