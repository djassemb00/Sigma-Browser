pluginManagement {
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

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // GeckoView is published by Mozilla, not on Maven Central.
        maven("https://maven.mozilla.org/maven2/")
    }
}

rootProject.name = "SigmaBrowser"

include(":app")
include(":core:designsystem")
include(":core:data")
include(":core:engine")
include(":core:engine-api")
include(":core:engine-webview")
include(":feature:browser")
include(":feature:library")
include(":feature:settings")
