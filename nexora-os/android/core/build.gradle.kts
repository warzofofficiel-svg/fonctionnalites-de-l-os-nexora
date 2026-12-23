plugins { id("com.android.library"); kotlin("android"); kotlin("plugin.compose") }
android { namespace = "os.nexora.core"; compileSdk = 36; defaultConfig { minSdk = 29 }; buildFeatures { compose = true } }
kotlin { jvmToolchain(21); compilerOptions { jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17 } }
android.compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
dependencies {
    api(platform("androidx.compose:compose-bom:2025.09.00"))
    api("androidx.compose.foundation:foundation"); api("androidx.compose.ui:ui"); api("androidx.compose.animation:animation")
    api("androidx.activity:activity-compose:1.11.0"); api("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
}
