`cars.json` is the package-testable copy of the shared `catalogue/cars.json`.
Update both together; ios.yml checks that their bytes match before running Swift tests.
The app also bundles the canonical catalogue through ios/project.yml. CarCatalogue loads
it lazily, falling back to the Swift package resource when running package tests.
