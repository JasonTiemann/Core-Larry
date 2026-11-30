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

rootProject.name = "CoreLarry"

include(":app")
include(":core:model")
include(":core:data")
include(":core:health")
include(":core:analysis")
include(":feature:log")
include(":feature:trackers")
include(":feature:insights")
include(":feature:charts")
