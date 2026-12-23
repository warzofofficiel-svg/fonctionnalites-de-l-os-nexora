val central = "https://maven-central.storage-download.googleapis.com/maven2" // miroir officiel, plus stable
pluginManagement { repositories { google(); maven("https://maven-central.storage-download.googleapis.com/maven2"); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositories { google(); maven(central); mavenCentral() } }
rootProject.name = "nexora-os"
include(":core", ":launcher")
