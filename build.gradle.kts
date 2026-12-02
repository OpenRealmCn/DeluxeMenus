plugins {
    java
    id("xyz.jpenilla.run-paper") version "3.1.0"
}

// version and group live in gradle.properties so the jar name and the release tag
// cannot drift apart.

repositories {
    // CodeMC ships the full Spigot server jar, including the net.minecraft.server and
    // org.bukkit.craftbukkit classes the NMS layer compiles against.
    maven("https://repo.codemc.io/repository/nms/")
    // The spigot poms declare org.bukkit:bukkit, which lives in Spigot's own repo.
    maven("https://hub.spigotmc.org/nexus/content/groups/public/")
    maven("https://repo.extendedclip.com/content/repositories/placeholderapi/")
    maven("https://jitpack.io")
    mavenCentral()
}

java {
    // Build and compile with JDK 21; the bytecode is 8 because these server
    // generations cannot load anything newer.
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

/**
 * One configuration per Spigot release.
 *
 * <p>Every release is the same Maven module, so a single configuration would make
 * Gradle collapse them onto one version and the other NMS generations would vanish
 * from the compile classpath.
 *
 * <p>Order matters: each spigot jar bundles org.bukkit, and javac takes the first
 * match, so the newest goes first. Otherwise 1.12.2's API shadows names like
 * Material.PLAYER_HEAD and PersistentDataType that the sources use.
 */
val nmsVersions = linkedMapOf(
    "nms116r2" to "1.16.2-R0.1-SNAPSHOT",
    "nms116r1" to "1.16.1-R0.1-SNAPSHOT",
    "nms115" to "1.15.2-R0.1-SNAPSHOT",
    "nms114" to "1.14.4-R0.1-SNAPSHOT",
    "nms113r2" to "1.13.2-R0.1-SNAPSHOT",
    "nms113r1" to "1.13-R0.1-SNAPSHOT",
    "nms112" to "1.12.2-R0.1-SNAPSHOT",
)

val nmsConfigs = nmsVersions.map { (name, version) ->
    val configuration = configurations.create(name) {
        isCanBeConsumed = false
        isCanBeResolved = true
    }
    // isTransitive = false: the spigot poms drag in org.bukkit:bukkit, and those
    // coordinates collide across versions, collapsing every generation onto one API.
    // The spigot jar already bundles the API classes the sources need.
    dependencies.add(configuration.name, "org.spigotmc:spigot:$version") {
        isTransitive = false
    }
    configuration
}

/**
 * Soft-dependency APIs that no public Maven repository publishes.
 *
 * <p>HeadDatabase and Heads are optional hooks: the real classes come from those
 * plugins at runtime. These minimal stubs only supply compile-time signatures and
 * are never packaged into the jar.
 */
sourceSets {
    create("stubs") {
        java.setSrcDirs(listOf("stubs/src/main/java"))
    }
}

dependencies {
    compileOnly(files(nmsConfigs))
    compileOnly("me.clip:placeholderapi:2.11.6")
    compileOnly("com.github.MilkBowl:VaultAPI:1.7")

    "stubsCompileOnly"("org.spigotmc:spigot-api:1.16.2-R0.1-SNAPSHOT")

    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks {
    compileJava {
        dependsOn("compileStubsJava")
        classpath += files(sourceSets["stubs"].output)
        options.release = 8
        options.encoding = "UTF-8"
        options.compilerArgs.add("-Xlint:-options")
    }

    withType<JavaCompile>().matching { it.name == "compileStubsJava" }.configureEach {
        options.release = 8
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

    // Guardrail: these server generations reject class files newer than 52.
    // Breaking it is easy and the failure only shows up at server boot, so assert
    // it on every build instead.
    register("checkBytecodeVersion") {
        group = "verification"
        description = "Fails if any main class file targets a Java version newer than 8."
        dependsOn("classes")

        val classesDir = layout.buildDirectory.dir("classes/java/main")
        doLast {
            val dir = classesDir.get().asFile
            if (!dir.isDirectory) {
                error("No compiled classes at ${dir.absolutePath}; run compileJava first.")
            }
            // Kept local to the task body: capturing script-level values breaks the
            // configuration cache.
            val maxClassVersion = 52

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
                    "Classes target a Java version newer than 8, which these servers cannot " +
                            "load (max class file version $maxClassVersion):\n$detail"
                )
            }
        }
    }

    check {
        dependsOn("checkBytecodeVersion")
    }

    // Spigot 1.13 cannot start on JDK 21, so the test server gets JDK 8 while the
    // build itself stays on 21.
    runServer {
        minecraftVersion("1.16.5")

        javaLauncher = project.javaToolchains.launcherFor {
            languageVersion = JavaLanguageVersion.of(8)
        }

        doFirst {
            val runDir = runDirectory.get().asFile
            runDir.mkdirs()
            runDir.resolve("eula.txt").writeText("eula=true\n")
        }
    }
}
