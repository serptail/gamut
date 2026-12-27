plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.gamut.core.cast"
    compileSdk = 35
    defaultConfig { minSdk = 26 }
}

dependencies {
    implementation(libs.kotlinx.coroutines.android)
    "fullImplementation"(libs.androidx.mediarouter)
    "fullImplementation"(libs.gms.play.services.cast.framework)
}
