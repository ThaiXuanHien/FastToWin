// #215 B: generates the Android Baseline Profile for :app (see README.md in this folder).
plugins {
    alias(libs.plugins.android.test)
    alias(libs.plugins.androidx.baselineprofile)
}

android {
    namespace = "com.hienthai.fastowin.baselineprofile"
    compileSdk = 37

    defaultConfig {
        minSdk = 29
        targetSdk = 37
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    targetProjectPath = ":app"

    // Mirror :app's flavors so each app variant has a matching generator variant.
    flavorDimensions += "environment"
    productFlavors {
        create("dev") { dimension = "environment" }
        create("prod") { dimension = "environment" }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

baselineProfile {
    // Use a connected device (a phone on Android 13+ or an emulator), not a Gradle managed device.
    useConnectedDevices = true
}

// Generate only from the dev flavor: it talks to the local dev server, never to production. The profile
// is merged into app/src/main, so prod release builds ship the same profile.
androidComponents {
    beforeVariants(selector().withFlavor("environment" to "prod")) { it.enable = false }
}

dependencies {
    implementation(libs.androidx.junit)
    implementation(libs.androidx.uiautomator)
    implementation(libs.androidx.benchmark.macro.junit4)
}
