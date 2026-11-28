// swift-tools-version: 5.9
import PackageDescription

let package = Package(
  name: "WillItFitCore",
  platforms: [.iOS(.v17), .macOS(.v14)],
  products: [.library(name: "WillItFitCore", targets: ["WillItFitCore"])],
  dependencies: [],
  targets: [
    .target(name: "WillItFitCore"),
    .testTarget(name: "WillItFitCoreTests", dependencies: ["WillItFitCore"]),
  ]
)
