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
    }
}

rootProject.name = "Kuchik"

include(
    ":app",
    ":design",
    ":core:model",
    ":core:media",
    ":core:data",
    ":feature:home",
    ":feature:image",
    ":feature:video",
    ":feature:queue",
    ":feature:settings",
    ":feature:pro",
    ":baselineprofile",
)
