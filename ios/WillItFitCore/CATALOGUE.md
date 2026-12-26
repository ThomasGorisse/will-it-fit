`cars.json` is the package-testable copy of the shared `catalogue/cars.json`.
Update both together. The PR and nightly checks compare their bytes before running Swift tests.
The app also bundles the canonical catalogue through ios/project.yml. CarCatalogue loads
it lazily, falling back to the Swift package resource when running package tests.
