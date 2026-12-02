plugins {
    java
    id("xyz.jpenilla.run-paper") version "3.1.0"
}

description = "Loads DeluxeMenus on a real server and compares the rebuilt jar against the original release."

repositories {
    maven("https://hub.spigotmc.org/nexus/content/groups/public/")
    mavenCentral()
}

java {
    toolchain { languageVersion = JavaLanguageVersion.of(21) }
}

dependencies {
    // Only used by the probe plugin to reflect on the loaded DeluxeMenus instance.
    compileOnly("org.spigotmc:spigot-api:1.16.5-R0.1-SNAPSHOT")
}

/**
 * Compares the rebuilt jar against the upstream release on a real server.
 *
 * <p>The upstream jar is not redistributable, so it is not in the repository. Drop it
 * at {@code baseline/DeluxeMenus-1.13.3-Release.jar} and this task will load both jars
 * in turn and diff what the plugin reports about itself.
 */
tasks {
    compileJava {
        options.release = 8
        options.encoding = "UTF-8"
        options.compilerArgs.add("-Xlint:-options")
    }

    runServer {
        minecraftVersion("1.16.5")
        // Paper 1.16.5 will not start on the JDK 21 used to compile.
        javaLauncher = project.javaToolchains.launcherFor {
            languageVersion = JavaLanguageVersion.of(8)
        }

        // Which jar under test: -PdmJar=original | rebuilt
        val which = (project.findProperty("dmJar") as String?) ?: "rebuilt"

        doFirst {
            val projectRoot = project.rootProject.projectDir.parentFile

            val runDir = runDirectory.get().asFile
            runDir.mkdirs()
            runDir.resolve("eula.txt").writeText("eula=true\n")

            val pluginsDir = runDir.resolve("plugins").apply { mkdirs() }
            pluginsDir.listFiles { f -> f.name.endsWith(".jar") }?.forEach { it.delete() }

            val original = projectRoot.resolve("baseline/DeluxeMenus-1.13.3-Release.jar")
            val rebuilt = projectRoot.resolve("build/libs/DeluxeMenus-1.13.3-Release.jar")
            val chosen = if (which == "original") original else rebuilt

            if (which == "original") {
                check(original.isFile) {
                    "Baseline jar missing.\n" +
                            "The upstream release cannot be redistributed, so put it at:\n" +
                            "  ${original.absolutePath}\n" +
                            "Download it from https://www.spigotmc.org/resources/deluxemenus.11734/"
                }
            } else {
                check(rebuilt.isFile) {
                    "Rebuilt jar missing. Run '../gradlew build' first (expected ${rebuilt.absolutePath})."
                }
            }

            chosen.copyTo(pluginsDir.resolve("DeluxeMenus.jar"), overwrite = true)

            // PlaceholderAPI is a hard dependency; without it DeluxeMenus disables itself.
            val papi = projectRoot.resolve(".verify/PlaceholderAPI.jar")
            check(papi.isFile) {
                "PlaceholderAPI missing at ${papi.absolutePath}.\n" +
                        "Download: https://github.com/PlaceholderAPI/PlaceholderAPI/releases/download/2.12.3/PlaceholderAPI-2.12.3.jar"
            }
            papi.copyTo(pluginsDir.resolve("PlaceholderAPI.jar"), overwrite = true)

            runDir.resolve("probe-result.txt").delete()
            logger.lifecycle("Testing jar: {} ({})", chosen.name, which)
        }

        doLast {
            val runDir = runDirectory.get().asFile
            val result = runDir.resolve("probe-result.txt")
            check(result.isFile) {
                "Probe did not write a result; DeluxeMenus likely failed to enable. " +
                        "See ${runDir.resolve("logs/latest.log").absolutePath}"
            }

            // Keep each run's report so the two jars can be diffed afterwards.
            val which2 = (project.findProperty("dmJar") as String?) ?: "rebuilt"
            val report = project.layout.buildDirectory.file("probe-$which2.txt").get().asFile
            report.parentFile.mkdirs()
            report.writeText(result.readText())
            logger.lifecycle("Probe result saved to {}", report.absolutePath)
            logger.lifecycle("Probe result:\n{}", result.readText().trim())
        }
    }

    /**
     * Diffs the two probe reports produced by {@code runServer -PdmJar=original} and
     * {@code runServer -PdmJar=rebuilt}, and fails on any difference.
     *
     * <p>This is the actual equivalence check: both jars must report the same version,
     * permissions, generated files and public API when loaded on the same server.
     */
    register("compare") {
        group = "verification"
        description = "Fails if the rebuilt jar reports different state than the upstream release."

        val original = layout.buildDirectory.file("probe-original.txt")
        val rebuilt = layout.buildDirectory.file("probe-rebuilt.txt")

        doLast {
            val a = original.get().asFile
            val b = rebuilt.get().asFile
            check(a.isFile) {
                "Missing ${a.absolutePath}. Run: ../gradlew -p . runServer -PdmJar=original"
            }
            check(b.isFile) {
                "Missing ${b.absolutePath}. Run: ../gradlew -p . runServer -PdmJar=rebuilt"
            }

            val expected = a.readLines().filter { it.isNotBlank() }
            val actual = b.readLines().filter { it.isNotBlank() }

            val onlyOriginal = expected - actual.toSet()
            val onlyRebuilt = actual - expected.toSet()

            if (onlyOriginal.isNotEmpty() || onlyRebuilt.isNotEmpty()) {
                val detail = buildString {
                    if (onlyOriginal.isNotEmpty()) {
                        appendLine("Only in upstream release:")
                        onlyOriginal.forEach { appendLine("  $it") }
                    }
                    if (onlyRebuilt.isNotEmpty()) {
                        appendLine("Only in rebuilt jar:")
                        onlyRebuilt.forEach { appendLine("  $it") }
                    }
                }
                error("Rebuilt jar behaves differently from the upstream release:\n$detail")
            }

            logger.lifecycle("Identical: both jars reported the same ${expected.size} lines.")
        }
    }
}
