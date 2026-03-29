rootProject.name = "PCM"
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

val usePublishedPaintMixer = providers
    .gradleProperty("paintMixer.usePublished")
    .orElse("false")
    .get()
    .toBoolean()

pluginManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
    }
}

include(":composeApp")
if (!usePublishedPaintMixer) {
    include(":paintMixerKotlin")
    project(":paintMixerKotlin").projectDir = file("spectralnn-paint-mixer/packages/kotlin")
}
