plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "br.com.zcciconverter"
    compileSdk = 35
    defaultConfig {
        applicationId = "br.com.zcciconverter"
        minSdk = 26
        targetSdk = 33
        versionCode = 14
        versionName = "2.3"
    }
    externalNativeBuild { cmake { path = file("src/main/cpp/CMakeLists.txt") } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
