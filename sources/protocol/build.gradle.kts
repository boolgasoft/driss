// The DRISS protocol, shared by the client and the server: the commands, their
// bytes, the connection. Code in commonMain only; the socket is in jvmMain (SocketTransport),
// the iPhone will have its own transport. No iOS target yet (it needs macOS).
plugins {
    id("org.jetbrains.kotlin.multiplatform")
}

kotlin {
    compilerOptions {
        // IOException is an expect class (java.io.IOException on the JVM): accepted as is
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    jvm {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_1_8)
        }
    }

    sourceSets {
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
