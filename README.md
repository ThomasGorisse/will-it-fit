# Will It Fit

**Answer "will it fit?" in under thirty seconds: share a furniture listing, type three sizes or tap a typical object, check it through your door, hallway, stairs, lift and car boot or see it at real size in your room, and send the photo.**

Free app, no account, no ads, no purchases, works offline.
Android: [Google Play](https://play.google.com/store/apps/details?id=com.gorisse.thomas.willitfit) ("Will It Fit: Furniture & Ruler").
iOS: [App Store](https://apps.apple.com/app/id6843017159) ("Will It Fit: Door & Car Boot"), source in [`ios/`](ios/).

## The screens

1. **Share a listing**. Share a furniture listing, or a selection of its sizes, from a browser or a
   shopping app; the app reads width, depth and height on the phone and checks door, stairs, lift,
   hallway and car in order.
2. **Size** (home). A live 3D room with the object at its size; typical objects or your own sizes
   in cm or inches.
3. **Checks**. Door (six straight orientations), hallway with a right-angle turn, stairs with a
   quarter landing, lift door and cabin, car boot (twenty vehicle profiles plus five generic
   presets, see [CAR_TRUNK_MODE.md](CAR_TRUNK_MODE.md)).
4. **My home**. Enter each space once; every object you keep gets its answer, and moving day shows
   what gets in.
5. **In my room** (AR). The object at real size on the floor; photo with its sizes.
6. **AR tape**. Two points; the distance goes into the object or the space.
7. **Share**. A picture of the check with its verdict and sizes, plus a link that reopens it.

## Built for what comes next

- `fit/Dimensions.kt` is the one dimensions type, with its `DimensionSource` (typed, preset,
  and later measured).
- `ui/MeasureScreen.kt` is the two-point AR tape; its maths (`fit/Tape.kt`) is unit-tested.

## Build

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Kotlin, Jetpack Compose, Material 3 (stable, Compose BOM 2026.09.00), SceneView 4.79.0
(`arsceneview`), AGP 9.5, JDK 21, compileSdk 37, minSdk 28.

The debug build installs as `com.gorisse.thomas.willitfit.debug`, next to the Play version.
Release signing and Play upload are not in this repository.
