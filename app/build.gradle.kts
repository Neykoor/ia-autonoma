plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.ia.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.ia.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 7
        versionName = "0.7"
    }
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.p12")
            storeType = "pkcs12"
            storePassword = "android"
            keyAlias = "debug"
            keyPassword = "android"
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies {
    implementation(project(":core"))
    implementation(project(":memory"))
    implementation(project(":brain"))
    implementation(project(":local"))
    implementation(project(":research"))
    implementation(project(":control"))
    implementation(project(":sandbox"))
}
kotlin { jvmToolchain(17) }
