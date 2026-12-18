pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io") // NiceHttp (com.github.Blatzar), NewPipeExtractor
    }
}

rootProject.name = "Streaxxio"
include(":app", ":csapi")
