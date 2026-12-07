pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        gradlePluginPortal()
        // Maven Central is blocked in some sandboxed networks; these official mirrors
        // serve the exact same artifacts.
        maven("https://maven-central.storage-download.googleapis.com/maven2")
        maven("https://cache-redirector.jetbrains.com/maven-central")
        mavenCentral()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven("https://maven-central.storage-download.googleapis.com/maven2")
        maven("https://cache-redirector.jetbrains.com/maven-central")
        mavenCentral()
    }
}

rootProject.name = "IOT Manager"
include(":app")
