plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
}
android {
    namespace = "com.gamut.feature.resolver"
    compileSdk = 37
    buildFeatures { buildConfig = true }
    productFlavors {
        getByName("full") { buildConfigField("boolean", "SELF_UPDATE", "true") }
        getByName("foss") { buildConfigField("boolean", "SELF_UPDATE", "false") }
    }
    compileOptions { isCoreLibraryDesugaringEnabled = true }
    defaultConfig { multiDexEnabled = true }
}
dependencies {
    testImplementation("junit:junit:4.13.2")
    implementation(project(":core:core-model"))
    implementation(project(":core:core-network"))
    implementation(project(":core:core-database"))
    implementation(project(":core:core-common"))
    implementation(project(":core:core-player"))
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    implementation(libs.androidx.work.runtime)
    implementation(libs.retrofit.core)
    implementation(libs.youtubedl.android)
    implementation(libs.newpipe.extractor)
    implementation(libs.okhttp.logging)
    implementation("io.github.dokar3:quickjs-kt-android:1.0.14")
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    implementation(libs.innertubex)
    implementation(libs.quickjs)
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.client.serialization.json)
}
