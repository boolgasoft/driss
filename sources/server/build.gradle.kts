// The DRISS server (Java, Swing, JNA), built by Gradle. It speaks the shared
// protocol module. Classes for Java 17 and its API only: Debian 12 ships OpenJDK 17.
plugins {
    java
    // the server's new code is in Kotlin, next to its Java (Kotlin's library is already in
    // lib/, for the protocol)
    id("org.jetbrains.kotlin.jvm")
    // :server:run, to run and debug the server from the IDE (Android Studio, Gradle window).
    application
}

// Java 17 class files and API, as the Java below
kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        freeCompilerArgs.add("-Xjdk-release=17")
    }
}

application {
    mainClass.set("boolgasoft.driss.App")
    // as the jar's manifest (Add-Opens): the application's name under X11, see ServerParams
    applicationDefaultJvmArgs = listOf("--add-opens=java.desktop/sun.awt.X11=ALL-UNNAMED")
}

// The version, from gradle.properties (driss.release, driss.build, driss.protocolMin,
// driss.protocolMax), the app's too: written into BuildVersion.java, generated at build time.
val buildVersion by tasks.registering {
    val lValues = listOf("release", "build", "protocolMin", "protocolMax")
        .map { providers.gradleProperty("driss.$it").get().toInt() }
    val lDir = layout.buildDirectory.dir("generated/version")
    inputs.property("values", lValues)
    outputs.dir(lDir)
    doLast {
        val lFile = lDir.get().file("boolgasoft/driss/BuildVersion.java").asFile
        lFile.parentFile.mkdirs()
        lFile.writeText("""
            |package boolgasoft.driss;
            |
            |/** Generated from gradle.properties at build time: do not edit. */
            |final class BuildVersion {
            |    static final int RELEASE = ${lValues[0]};
            |    static final int BUILD = ${lValues[1]};
            |    static final int PROTOCOL_MIN = ${lValues[2]};
            |    static final int PROTOCOL_MAX = ${lValues[3]};
            |
            |    private BuildVersion() {
            |    }
            |}
            |""".trimMargin(), Charsets.UTF_8)
    }
}
sourceSets.main {
    java.srcDir(buildVersion)
}

// Any JDK from 17 compiles: release 17 keeps the API and the class files at Java 17.
tasks.withType<JavaCompile>().configureEach {
    options.release.set(17)
    options.encoding = "UTF-8"
}

dependencies {
    implementation(project(":protocol"))
    implementation("net.java.dev.jna:jna:5.19.1")
    implementation("net.java.dev.jna:jna-platform:5.19.1")
    // the look of the windows (Swing), in the colours of the graphite skin
    implementation("com.formdev:flatlaf:3.5.4")
}

// driss.jar runs with "java -jar driss.jar". DRISS's own code is all inside it, the shared
// protocol included: from one version to the next, only driss.jar changes. lib/ next to it
// holds the third-party libraries (JNA, FlatLaf, Kotlin's), which change only when upgraded.
val protocolJar = project(":protocol").tasks.named("jvmJar")
val thirdParty = configurations.runtimeClasspath.map { lClasspath ->
    lClasspath.filter { !it.name.startsWith("protocol") }
}

tasks.jar {
    archiveFileName.set("driss.jar")
    dependsOn(protocolJar)
    from(protocolJar.map { lTask -> lTask.outputs.files.map { zipTree(it) } }) {
        exclude("META-INF/**")
    }
    manifest {
        attributes(
            "Main-Class" to "boolgasoft.driss.App",
            // the application's name under X11 (WM_CLASS), set by ServerParams.installLook()
            "Add-Opens" to "java.desktop/sun.awt.X11",
            "Class-Path" to thirdParty.map { lLibs -> lLibs.joinToString(" ") { "lib/${it.name}" } },
        )
    }
}

/** build/dist/: driss.jar and lib/, what is copied to a machine to run the server. */
val dist by tasks.registering(Sync::class) {
    group = "distribution"
    description = "Puts driss.jar and the third-party libraries (lib/) in build/dist."
    from(tasks.jar)
    into(layout.buildDirectory.dir("dist"))
    into("lib") {
        from(thirdParty)
    }
}

/**
 * build/third-party/THIRD-PARTY.txt: the libraries of lib/, their version and their license,
 * read from their POMs, so that the list follows the real dependencies. A library without a
 * known license stops the build rather than leave the file incomplete.
 */
val thirdPartyNotice by tasks.registering {
    group = "distribution"
    description = "Writes THIRD-PARTY.txt: the libraries of lib/ and their licenses."
    val lOut = layout.buildDirectory.file("third-party/THIRD-PARTY.txt")
    inputs.files(configurations.runtimeClasspath)
    outputs.file(lOut)
    doLast {
        // the libraries, not DRISS's own protocol module
        val lModules = configurations.runtimeClasspath.get().incoming.resolutionResult.allComponents
            .map { it.id }.filterIsInstance<org.gradle.api.artifacts.component.ModuleComponentIdentifier>()
            .sortedBy { "${it.group}:${it.module}" }
        val lPoms = configurations.detachedConfiguration(
            *lModules.map { dependencies.create("${it.group}:${it.module}:${it.version}@pom") }.toTypedArray())
        lPoms.isTransitive = false
        val lPomFiles = lPoms.resolve().associateBy { it.name }
        // JNA offers two licenses: DRISS takes the Apache one
        val lChosen = mapOf(
            "net.java.dev.jna" to "Apache License 2.0 (JNA is dual-licensed, LGPL 2.1 or Apache " +
                "License 2.0: used here under the Apache License 2.0)")
        val lText = StringBuilder()
        lText.appendLine("DRISS server: the third-party libraries in lib/")
        lText.appendLine("All are distributed under the terms of the licenses below.")
        for (lModule in lModules) {
            val lPom = lPomFiles["${lModule.module}-${lModule.version}.pom"]
                ?: throw GradleException("no POM for ${lModule.displayName}")
            val lDoc = javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(lPom)
            val lLicenses = lDoc.getElementsByTagName("license").let { lList ->
                (0 until lList.length).map { lIndex ->
                    val lNode = lList.item(lIndex) as org.w3c.dom.Element
                    lNode.getElementsByTagName("name").item(0)?.textContent?.trim().orEmpty()
                }.filter { it.isNotEmpty() }
            }
            val lLicense = lChosen[lModule.group] ?: lLicenses.joinToString(" / ").ifEmpty {
                throw GradleException("no license in the POM of ${lModule.displayName}")
            }
            // the project's own URL: the first <url>, the one of <project>
            val lUrl = lDoc.documentElement.getElementsByTagName("url").let { lList ->
                (0 until lList.length).map { lList.item(it) }
                    .firstOrNull { it.parentNode == lDoc.documentElement }?.textContent?.trim()
            }
            lText.appendLine()
            lText.appendLine("${lModule.group}:${lModule.module} ${lModule.version}")
            if (!lUrl.isNullOrEmpty()) {
                lText.appendLine("  $lUrl")
            }
            lText.appendLine("  License: $lLicense")
        }
        lOut.get().asFile.apply { parentFile.mkdirs() }.writeText(lText.toString(), Charsets.UTF_8)
    }
}
