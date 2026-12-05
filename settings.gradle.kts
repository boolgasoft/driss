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
        // Funcboard, the keyboard, built by JitPack from the tags of
        // github.com/boolgasoft/funcboard-android-keyboard-library
        maven("https://jitpack.io") {
            content { includeGroup("com.github.boolgasoft.funcboard-android-keyboard-library") }
        }
        // -Pfuncboard.mavenLocal=true: Funcboard as published on this computer
        // (publishToMavenLocal in funcboard/), to check the published form before JitPack has it
        if (providers.gradleProperty("funcboard.mavenLocal").orNull == "true") {
            mavenLocal {
                content { includeGroup("com.github.boolgasoft.funcboard-android-keyboard-library") }
            }
        }
    }
}

rootProject.name = "DRISS"

// One build for the whole repository: the client, the server and what they
// share. The modules live under sources/; their Gradle names stay short.
//  - protocol: the DRISS protocol, shared by the client and the server (Kotlin Multiplatform);
//  - driss-core: the client's logic, without Android (Kotlin Multiplatform);
//  - app: the Android client;
//  - server: the server (Java, Swing, JNA).
include(":protocol")
project(":protocol").projectDir = file("sources/protocol")
include(":driss-core")
project(":driss-core").projectDir = file("sources/client/core")
include(":app")
project(":app").projectDir = file("sources/client/app")
include(":server")
project(":server").projectDir = file("sources/server")

// The keyboard, Funcboard, is a library of its own
// (github.com/boolgasoft/funcboard-android-keyboard-library): DRISS depends on its published
// version. With its sources in a folder named funcboard next to this one, Gradle builds them
// instead (included build): a change to the keyboard is seen at once, nothing to publish.
// -Pfuncboard.published=true ignores that folder, to build DRISS as a contributor who cloned it
// alone would.
val funcboardSources = file("../funcboard")
if (funcboardSources.isDirectory && providers.gradleProperty("funcboard.published").orNull != "true") {
    includeBuild(funcboardSources)
}
