plugins {
    alias(libs.plugins.android.test)
    alias(libs.plugins.baselineprofile)
}

// Generates app/src/<variant>/generated/baselineProfiles/baseline-prof.txt by driving the app on a
// device or emulator (Android 13+ needs no root). Run:  ./gradlew :app:generateBaselineProfile
android {
    namespace = "com.kidovid.offlinevideoplayer.baselineprofile"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        minSdk = 28
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    targetProjectPath = ":app"

    flavorDimensions += "version"
    productFlavors {
        create("prod") { dimension = "version" }
        create("dev") { dimension = "version" }
    }
}

baselineProfile {
    useConnectedDevices = true
}

dependencies {
    implementation(libs.androidx.test.ext.junit)
    implementation(libs.androidx.uiautomator)
    implementation(libs.androidx.benchmark.macro.junit4)
}
