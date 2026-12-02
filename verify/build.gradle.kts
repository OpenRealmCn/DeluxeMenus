plugins {
    java
    id("xyz.jpenilla.run-paper") version "3.1.0"
}

description = "Runs the NMS188 NMS paths against a real Paper 1.8.8 server."

repositories {
    maven("https://repo.codemc.io/repository/nms/")
    mavenCentral()
}

java {
    toolchain { languageVersion = JavaLanguageVersion.of(21) }
}

/**
 * Consumes the root project's plugin jar for compilation.
 *
 * <p>A project dependency would drag in the root's compileOnly spigot artifact, and
 * referencing another project's build directory directly is rejected by Gradle, so the
 * root publishes the jar through an explicit configuration instead.
 */
val tested: Configuration = configurations.create("tested") {
    isCanBeConsumed = false
    isCanBeResolved = true
}

dependencies {
    compileOnly("org.spigotmc:spigot:1.8.8-R0.1-SNAPSHOT")
    tested(project(mapOf("path" to ":", "configuration" to "pluginJar")))
}

// Resolve to a single file at configuration time so the run task only captures a
// Provider, which the configuration cache can serialize.
val testedJar: Provider<File> = tested.elements.map { it.single().asFile }

tasks {
    compileJava {
        classpath += files(testedJar)
        options.release = 8
        options.encoding = "UTF-8"
        options.compilerArgs.add("-Xlint:-options")
    }

    runServer {
        minecraftVersion("1.8.8")
        // Paper 1.8.8 cannot start on the JDK 21 used to compile.
        javaLauncher = project.javaToolchains.launcherFor {
            languageVersion = JavaLanguageVersion.of(8)
        }

        val jarFile = testedJar
        val resultFile = runDirectory.map { it.file("harness-result.txt") }

        doFirst {
            val runDir = runDirectory.get().asFile
            runDir.mkdirs()
            runDir.resolve("eula.txt").writeText("eula=true\n")

            val pluginsDir = runDir.resolve("plugins").apply { mkdirs() }
            // Remove stale copies so a rebuild is actually re-tested.
            pluginsDir.listFiles { f -> f.name.endsWith(".jar") }?.forEach { it.delete() }

            val jar = jarFile.get()
            check(jar.isFile) { "Plugin jar not found at ${jar.absolutePath}" }
            jar.copyTo(pluginsDir.resolve("NMS188.jar"), overwrite = true)

            // A stale result from a previous run would mask a crash.
            runDir.resolve("harness-result.txt").delete()
        }

        doLast {
            val result = resultFile.get().asFile
            check(result.isFile) {
                "Harness did not write a result; the server likely crashed before checks ran."
            }
            val summary = result.readText().trim()
            logger.lifecycle("Harness result: {}", summary)
            check(summary.contains("failures=0")) { "Harness reported failures: $summary" }
        }
    }
}
