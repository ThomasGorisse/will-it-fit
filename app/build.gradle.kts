plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Copy the shared catalogue verbatim; changes invalidate the asset task automatically.
val carAssets = tasks.register<Sync>("generateCarAssets") {
    from(rootProject.layout.projectDirectory.file("catalogue/cars.json"))
    into(layout.buildDirectory.dir("generated/carAssets"))
}

android {
    sourceSets.getByName("main").assets.srcDir(layout.buildDirectory.dir("generated/carAssets").get().asFile)
    sourceSets.getByName("test").resources.srcDir(rootProject.file("catalogue"))
    namespace = "com.gorisse.thomas.willitfit"
    // SceneView 4.69 AARs declare minCompileSdk 37.
    compileSdk = 37

    defaultConfig {
        // Same Play listing as the 2.x flavor of ar-model-viewer.
        applicationId = "com.gorisse.thomas.willitfit"
        minSdk = 28
        targetSdk = 36
        // Epoch minutes, like the 2.x deploy workflow: 29 908 470 = 2026-11-12, above every
        // 2.x upload (last one 2026-10-28). A release build passes -PversionCode=<minutes now>.
        versionCode = (findProperty("versionCode") as String?)?.toInt() ?: 29_908_470
        versionName = "3.6.3"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            // Installs next to the Play version on a test phone.
            applicationIdSuffix = ".debug"
            // Phones and the Apple-silicon emulator are all arm64: a lighter APK for the shared
            // test devices, whose storage runs out first.
            // The GitHub emulator is x86_64: qa-captures.yml passes -PqaAbi=x86_64, or Filament
            // runs under ARM translation there and crashes in FEngine::loop.
            ndk { abiFilters += (project.findProperty("qaAbi") as String?) ?: "arm64-v8a" }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            // No signing config here: release signing happens outside this repo.
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
    }
}

dependencies {
    implementation(libs.sceneview.ar)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.play.review)
    implementation(libs.install.referrer)
    implementation(libs.androidx.work.runtime)

    testImplementation(libs.junit)
    testImplementation("org.json:json:20240303")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}

// SharedVectorsTest reads the cross-platform vectors in ../testdata: with the build cache on, a
// change there must run the unit tests again.
tasks.withType<Test>().configureEach {
    inputs.file(rootProject.layout.projectDirectory.file("catalogue/cars.json"))
    inputs.dir(rootProject.layout.projectDirectory.dir("testdata"))
        .withPathSensitivity(PathSensitivity.RELATIVE)
        .withPropertyName("sharedTestVectors")
    // Names the shared-vector tests in the log, so a CI run shows that Android read them.
    addTestListener(object : TestListener {
        override fun beforeSuite(suite: TestDescriptor) {}
        override fun afterSuite(suite: TestDescriptor, result: TestResult) {}
        override fun beforeTest(testDescriptor: TestDescriptor) {}
        override fun afterTest(testDescriptor: TestDescriptor, result: TestResult) {
            if (testDescriptor.className?.endsWith(".SharedVectorsTest") == true) {
                println("${testDescriptor.className} > ${testDescriptor.name} ${result.resultType}")
            }
        }
    })
}

// Asset merging must wait for the catalogue copy, for debug and release alike.
tasks.named("preBuild").configure { dependsOn(carAssets) }
