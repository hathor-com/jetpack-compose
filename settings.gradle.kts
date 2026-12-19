pluginManagement {
    includeBuild("hathor-format-gradle-composite")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Hathor"
include(":app")
include(":hathor-core")
include(":hathor-theme")
include(":hathor-variables")
include(":hathor-engine")
include(":hathor-compose")
include(":hathor-components")
include(":hathor-format")
include(":hathor-ksp")
include(":hathor-format-gradle")
