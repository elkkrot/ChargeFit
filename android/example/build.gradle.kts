plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose)
}

android {
    namespace = "app.talktofit.exerciseplayer.example"
    compileSdk = 36
    defaultConfig {
        applicationId = "app.talktofit.exerciseplayer.example"
        minSdk = 31
        targetSdk = 36
        versionCode = 5
        versionName = "1.3.1"
    }
    buildFeatures { compose = true }
    // All exercises, about 300 MB. Your app only needs the ones it shows.
    sourceSets["main"].assets.srcDir("../../data")
    androidResources { noCompress += "bin" }
}

dependencies {
    implementation(project(":player"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation("androidx.health.connect:connect-client:1.1.0")
}
