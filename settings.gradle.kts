pluginManagement {
    repositories {
        gradlePluginPortal()
        maven("https://maven.fabricmc.net/")
    }
}

rootProject.name = "StandOnTheLetter"

include("fabric")
include("fabric-legacy")
include("neoforge")
include("paper")
include("common")