plugins { id("com.android.application"); kotlin("android"); kotlin("plugin.compose") }
android {
    namespace = "os.nexora.launcher"; compileSdk = 36
    defaultConfig { applicationId = "os.nexora.launcher"; minSdk = 29; targetSdk = 36; versionCode = 1; versionName = "0.1" }
    buildFeatures { compose = true }
    // Clé de signature : android/dev.keystore et son mot de passe restent hors du dépôt (voir README).
    val keyFile = rootProject.file("dev.keystore"); val keyPass = System.getenv("NEXORA_KEY_PASS") ?: rootProject.file("local.properties").takeIf { it.exists() }?.readLines()?.firstOrNull { it.startsWith("nexora.keyPass=") }?.substringAfter("=")
    val signed = keyFile.exists() && keyPass != null
    if (signed) signingConfigs { create("dev") { storeFile = keyFile; storePassword = keyPass; keyAlias = "dev"; keyPassword = keyPass } }
    buildTypes { release { if (signed) signingConfig = signingConfigs["dev"]; isMinifyEnabled = true; isShrinkResources = true; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt")) } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    testOptions.unitTests { isIncludeAndroidResources = true; all {
        it.systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
        it.systemProperty("robolectric.pixelCopyRenderMode", "hardware"); it.maxHeapSize = "3g"
        it.testLogging { events("passed", "failed", "skipped"); exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
    } }
}
kotlin { jvmToolchain(21); compilerOptions { jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17 } }
dependencies {
    implementation(project(":core"))
    testImplementation("junit:junit:4.13.2"); testImplementation("org.robolectric:robolectric:4.16")
    testImplementation("androidx.compose.ui:ui-test-junit4"); debugImplementation("androidx.compose.ui:ui-test-manifest")
}
