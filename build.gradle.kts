plugins {
    java
    id("xyz.jpenilla.run-paper") version "3.1.0"
}

// version and group come from gradle.properties so the release tag and the jar name stay in sync.

repositories {
    // CodeMC NMS repository. The spigot artifact here ships the full server jar,
    // including net.minecraft.server.<nmsVersion> and org.bukkit.craftbukkit.<nmsVersion>.
    maven("https://repo.codemc.io/repository/nms/")
    mavenCentral()
}

java {
    // Build and compile with JDK 21.
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

dependencies {
    // Same version string as the Spigot API, per CodeMC docs.
    compileOnly("org.spigotmc:spigot:1.8.8-R0.1-SNAPSHOT")

    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")

    // Used by JsonTextTest to prove the escaped payload is real JSON.
    testImplementation("com.google.code.gson:gson:2.11.0")
}

// Lets the verify subproject compile against this project's plugin classes
// without pulling in the compileOnly spigot artifact.
configurations {
    create("pluginJar") {
        isCanBeConsumed = true
        isCanBeResolved = false
    }
}

artifacts {
    add("pluginJar", tasks.named("jar"))
}

tasks {
    compileJava {
        // Spigot 1.8.8 loads only class files of version 52 or lower.
        options.release = 8
        options.encoding = "UTF-8"
        // Silence the "source 8 is obsolete" noise that otherwise hides real warnings.
        options.compilerArgs.add("-Xlint:-options")
    }

    test {
        useJUnitPlatform()
        testLogging {
            events("passed", "skipped", "failed")
        }
    }

    processResources {
        val expandProps = mapOf("version" to project.version)
        inputs.properties(expandProps)
        filesMatching("plugin.yml") {
            expand(expandProps)
        }
    }

    // Guardrail: Spigot 1.8.8 refuses to load anything above class file version 52.
    // Breaking that is easy (bump options.release, add a plugin that overrides it) and
    // the failure only shows up at server boot, so assert it in every build instead.
    register("checkBytecodeVersion") {
        group = "verification"
        description = "Fails if any main class file targets a Java version newer than 8."
        dependsOn("classes")

        // Class file version 52 == Java 8, the newest Spigot 1.8.8 can load.
        // Kept local to the task body: capturing script-level values breaks the configuration cache.
        val maxClassVersion = 52

        val classesDir = layout.buildDirectory.dir("classes/java/main")
        doLast {
            val dir = classesDir.get().asFile
            if (!dir.isDirectory) {
                error("No compiled classes at ${dir.absolutePath}; run compileJava first.")
            }
            val tooNew = dir.walkTopDown()
                .filter { it.isFile && it.extension == "class" }
                .map { file ->
                    val version = file.inputStream().buffered().use { stream ->
                        // major_version is the 8th byte of the class file, big-endian u2.
                        val header = ByteArray(8)
                        if (stream.read(header) != 8) {
                            error("Truncated class file: ${file.absolutePath}")
                        }
                        ((header[6].toInt() and 0xFF) shl 8) or (header[7].toInt() and 0xFF)
                    }
                    file to version
                }
                .filter { (_, version) -> version > maxClassVersion }
                .toList()

            if (tooNew.isNotEmpty()) {
                val detail = tooNew.joinToString("\n") { (file, version) ->
                    "  ${file.relativeTo(dir)}: class file version $version"
                }
                error(
                    "Classes target a Java version newer than 8, which Spigot 1.8.8 cannot load " +
                            "(max class file version $maxClassVersion):\n$detail"
                )
            }
        }
    }

    check {
        dependsOn("checkBytecodeVersion")
    }

    runServer {
        minecraftVersion("1.8.8")

        // Paper 1.8.8 cannot start on JDK 21; the run task gets JDK 8 while the build stays on 21.
        javaLauncher = project.javaToolchains.launcherFor {
            languageVersion = JavaLanguageVersion.of(8)
        }

        // Paper refuses to boot until the EULA flag exists in the run directory.
        doFirst {
            val eula = runDirectory.get().asFile.resolve("eula.txt")
            eula.parentFile.mkdirs()
            eula.writeText("eula=true\n")
        }
    }
}
