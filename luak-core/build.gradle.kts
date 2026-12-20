import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.time.Duration

plugins {
    kotlin("multiplatform")
    `maven-publish`
}

val generatedBuildInfo = layout.buildDirectory.dir("generated-src/build-info/commonMain/kotlin")

val generateBuildInfo = tasks.register("generateBuildInfo") {
    group = "build"
    description = "Generates multiplatform build metadata."
    val output = generatedBuildInfo.map { it.file("net/blueva/luak/BuildInfo.kt") }
    outputs.file(output)

    doLast {
        output.get().asFile.apply {
            parentFile.mkdirs()
            writeText(
                """
                package net.blueva.luak

                internal object BuildInfo {
                    const val VERSION: String = "Luak ${project.version}"
                }
                """.trimIndent() + "\n"
            )
        }
    }
}

@OptIn(ExperimentalWasmDsl::class)
kotlin {
    // The interpreter checks Lua values itself; Kotlin's own null assertions only cost time.
    compilerOptions {
        freeCompilerArgs.addAll("-Xno-param-assertions", "-Xno-call-assertions", "-Xno-receiver-assertions")
    }

    // The runtime supports Java 8. -Xjdk-release also checks that no newer JDK API is used.
    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_1_8)
            freeCompilerArgs.add("-Xjdk-release=1.8")
        }
    }
    js {
        nodejs()
    }
    wasmJs {
        nodejs()
    }
    wasmWasi {
        // Deprecated since Kotlin 2.5.0, removal scheduled for 2.7.
        @Suppress("DEPRECATION")
        nodejs()
    }
    linuxX64()
    linuxArm64()
    mingwX64()
    macosArm64()

    jvmToolchain(17)
    withSourcesJar(publish = true)

    sourceSets {
        // I/O stream classes with zero platform dependency (no JS interop, no
        // WASI syscalls) - shared by every non-JVM, non-Native target,
        // including WASI.
        jsMain {
            kotlin.srcDir("src/portableIoMain/kotlin")
        }
        wasmJsMain {
            kotlin.srcDir("src/portableIoMain/kotlin")
        }
        wasmWasiMain {
            kotlin.srcDir("src/portableIoMain/kotlin")
        }
        // Platform-neutral actuals specific to a JS-hosted engine's process
        // model (still no JS interop themselves, but only ever used by the
        // two JS-hosted targets) - not shared with wasmWasiMain, which has
        // its own Platform.wasmWasi.kt/WeakReference.wasmWasi.kt.
        jsMain {
            kotlin.srcDir("src/nonJvmMain/kotlin")
        }
        wasmJsMain {
            kotlin.srcDir("src/nonJvmMain/kotlin")
        }
        // JS-engine-specific actuals (process/console/node:fs) - only for the
        // two targets that actually run inside a JS host. Never wired into
        // wasmWasiMain: a WASI host has none of that.
        jsMain {
            kotlin.srcDir("src/jsHostMain/kotlin")
        }
        wasmJsMain {
            kotlin.srcDir("src/jsHostMain/kotlin")
        }
        // 64-bit file offsets: fseek/ftell use C `long`, which is 32 bits on
        // Windows and 64 elsewhere, so the two families get their own actual.
        linuxX64Main {
            kotlin.srcDir("src/nativePosixMain/kotlin")
        }
        linuxArm64Main {
            kotlin.srcDir("src/nativePosixMain/kotlin")
        }
        macosArm64Main {
            kotlin.srcDir("src/nativePosixMain/kotlin")
        }
        mingwX64Main {
            kotlin.srcDir("src/nativeWindowsMain/kotlin")
        }
        commonMain {
            kotlin.srcDir(generatedBuildInfo)
        }
        commonTest {
            dependencies {
                implementation(kotlin("test"))
            }
        }
    }
}

tasks.matching { it.name.startsWith("compile") && it.name.contains("Kotlin") }.configureEach {
    dependsOn(generateBuildInfo)
}

// Consumers on Java 8 resolve the artifact by this attribute, which would otherwise follow the toolchain.
configurations.matching { it.name == "jvmApiElements" || it.name == "jvmRuntimeElements" }.configureEach {
    attributes.attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, 8)
}

// Runs the JVM tests on another Java version, for example -PtestJvm=8.
providers.gradleProperty("testJvm").orNull?.let { version ->
    tasks.named<Test>("jvmTest") {
        javaLauncher.set(
            project.extensions.getByType<JavaToolchainService>().launcherFor {
                languageVersion.set(JavaLanguageVersion.of(version))
            },
        )
    }
}

// Bounds every test task so an unresumed coroutine continuation fails
// deterministically instead of hanging CI; kotlin.test has no portable
// per-test timeout, but Task.timeout works on every target uniformly.
tasks.matching { it.name.endsWith("Test") }.configureEach {
    timeout.set(Duration.ofMinutes(10))
}

tasks.matching { it.name.endsWith("SourcesJar", ignoreCase = true) }.configureEach {
    dependsOn(generateBuildInfo)
}

publishing {
    publications.withType<MavenPublication>().configureEach {
        pom {
            name.set("Luak Core")
            description.set("Kotlin Multiplatform embeddable Lua 5.2 runtime, compiler, and parser.")
            url.set("https://github.com/BluevaDevelopment/Luak")
            licenses {
                license {
                    name.set("MIT License")
                    url.set("https://opensource.org/licenses/MIT")
                    distribution.set("repo")
                }
            }
            developers {
                developer {
                    id.set("blueva")
                    name.set("Blueva Development")
                    url.set("https://github.com/BluevaDevelopment")
                }
            }
            scm {
                connection.set("scm:git:https://github.com/BluevaDevelopment/Luak.git")
                developerConnection.set("scm:git:ssh://git@github.com/BluevaDevelopment/Luak.git")
                url.set("https://github.com/BluevaDevelopment/Luak")
            }
        }
    }
    repositories {
        maven {
            name = "BluevaRepo"
            url = uri("https://repo.blueva.net/releases")
            credentials {
                username = providers.environmentVariable("BLUEVA_REPO_USERNAME").orNull
                password = providers.environmentVariable("BLUEVA_REPO_SECRET").orNull
            }
        }
    }
}
