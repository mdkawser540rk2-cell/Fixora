pluginManagement {
    // Official R8 override mechanism; Kotlin 2.4 needs D8/R8 9.1.29 or newer; 9.1.31 is a published Google Maven release.
    buildscript {
        repositories { google(); mavenCentral() }
        dependencies { classpath("com.android.tools:r8:9.1.31") }
    }
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }
rootProject.name = "Fixora"
include(":app")
