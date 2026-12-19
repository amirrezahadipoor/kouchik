plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "ir.kuchik.core.model"
    compileSdk = 37
    compileSdkMinor = 2
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(platform(libs.compose.bom))
    api(libs.compose.ui.geometry)
    api(libs.kotlinx.collections.immutable)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
}
