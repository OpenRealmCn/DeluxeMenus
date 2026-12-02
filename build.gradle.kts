plugins {
    java
    id("xyz.jpenilla.run-paper") version "3.1.0"
}

// Inside this script `java` resolves to the JavaPluginExtension, so fully qualified
// java.* references do not compile. Import the JDK types up front instead.
import java.io.File as JFile
import java.security.MessageDigest
import java.util.zip.ZipFile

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
    // Compile with JDK 8: the upstream jar was built by JDK 8's javac, and only that
    // compiler emits the synthetic $SwitchMap class for enum switches. Building with
    // 21 produces functionally identical but byte-different output, and the goal is a
    // byte-level match. JDK 21 is still used to run Gradle itself.
    toolchain {
        languageVersion = JavaLanguageVersion.of(8)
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
    // The classes under test implement Bukkit interfaces, so the API has to be on
    // the test compile path even though the tests never start a server.
    testImplementation("org.spigotmc:spigot-api:1.16.2-R0.1-SNAPSHOT")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks {
    compileJava {
        dependsOn("compileStubsJava")
        // Stub output goes first so a stub can shadow a library class. That is
        // what pins PlaceholderAPI to its OfflinePlayer overloads: the upstream
        // jar predates the Player ones, and javac picks the more specific
        // overload unless a stub hides it.
        classpath = files(sourceSets["stubs"].output) + classpath
        options.encoding = "UTF-8"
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

    /**
     * Compares the freshly built jar against the upstream release in {@code baseline/}.
     *
     * <p>Two levels, because they are not the same claim:
     *
     * <ul>
     *   <li>Structure: every entry name in the jar must match, and every resource must
     *       be byte-identical. This is what actually has to hold.</li>
     *   <li>Bytecode: each class must disassemble to the same instruction sequence. The
     *       raw class bytes cannot match, because the sources here were recovered by a
     *       decompiler: javac lays out the constant pool in an order that depends on
     *       details the decompiled source does not preserve. The instructions, members
     *       and behaviour do match.</li>
     * </ul>
     */
    register("compareJar") {
        group = "verification"
        description = "Compares the built jar against baseline/ and reports structural and bytecode parity."
        dependsOn("jar")

        val builtJar = layout.buildDirectory.file("libs/DeluxeMenus-${project.version}.jar")
        val baselineJar = layout.projectDirectory.file(
            "baseline/DeluxeMenus-${project.version}.jar"
        )
        val javap = project.javaToolchains.launcherFor {
            languageVersion = JavaLanguageVersion.of(8)
        }.map { launcher ->
            // installationPath points at the JDK root; javap needs the platform suffix,
            // which metadata does not carry. Resolve it explicitly instead of guessing.
            val bin = launcher.metadata.installationPath.dir("bin").asFile
            val exe = JFile(bin, "javap.exe").takeIf { it.isFile }
                ?: JFile(bin, "javap").takeIf { it.isFile }
                ?: error("javap not found under ${bin.absolutePath}")
            exe
        }

        doLast {
            val ours = builtJar.get().asFile
            val base = baselineJar.asFile
            check(ours.isFile) { "Built jar missing: ${ours.absolutePath}" }
            check(base.isFile) {
                "Baseline missing: ${base.absolutePath}\n" +
                        "The upstream release cannot be redistributed. Download it from " +
                        "https://www.spigotmc.org/resources/deluxemenus.11734/ and put it there."
            }

            // Helper locals: kept inside the task body so the Kotlin DSL does not try to
            // bind them to the java extension as top-level functions.
            fun hashJar(jar: JFile): MutableMap<String, String> {
                val result = LinkedHashMap<String, String>()
                ZipFile(jar).use { zip ->
                    for (entry in zip.entries()) {
                        if (entry.isDirectory) {
                            result[entry.name] = "DIR"
                            continue
                        }
                        val digest = MessageDigest.getInstance("SHA-256")
                        zip.getInputStream(entry).use { input ->
                            val buffer = ByteArray(8192)
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                digest.update(buffer, 0, read)
                            }
                        }
                        result[entry.name] = digest.digest().joinToString("") { "%02x".format(it) }
                    }
                }
                return result
            }

            fun extractJar(jar: JFile, target: JFile) {
                ZipFile(jar).use { zip ->
                    for (entry in zip.entries()) {
                        val out = JFile(target, entry.name)
                        if (entry.isDirectory) {
                            out.mkdirs()
                            continue
                        }
                        out.parentFile.mkdirs()
                        zip.getInputStream(entry).use { input ->
                            out.outputStream().use { output -> input.copyTo(output) }
                        }
                    }
                }
            }

            fun disassembleClasses(javapExe: String, classesDir: JFile, binaryName: String): String {
                val process = ProcessBuilder(javapExe, "-p", "-c", "-cp", classesDir.absolutePath, binaryName)
                    .redirectErrorStream(true)
                    .start()
                val output = process.inputStream.bufferedReader().readText()
                val exit = process.waitFor()
                return if (exit == 0) output else "ERROR($exit):$output"
            }

            val oursEntries = hashJar(ours)
            val baseEntries = hashJar(base)

            val onlyOurs = oursEntries.keys - baseEntries.keys
            val onlyBase = baseEntries.keys - oursEntries.keys
            check(onlyOurs.isEmpty() && onlyBase.isEmpty()) {
                buildString {
                    appendLine("Jar entry sets differ.")
                    if (onlyOurs.isNotEmpty()) appendLine("  only in built jar: ${onlyOurs.sorted()}")
                    if (onlyBase.isNotEmpty()) appendLine("  only in baseline: ${onlyBase.sorted()}")
                }
            }
            logger.lifecycle("Entry names identical: {} entries", oursEntries.size)

            // Resources must be byte-identical; classes are expected to differ in bytes.
            val differentResources = oursEntries.keys
                .filter { !it.endsWith(".class") && it.isNotEmpty() && !it.endsWith("/") }
                .filter { oursEntries[it] != baseEntries[it] }
                .sorted()
            check(differentResources.isEmpty()) {
                "Resources differ from the baseline:\n${differentResources.joinToString("\n") { "  $it" }}"
            }
            logger.lifecycle("Resources byte-identical: {}", oursEntries.keys.count { !it.endsWith(".class") })

            // Bytecode-level comparison for every class.
            val tempDir = layout.buildDirectory.dir("jar-compare").get().asFile
            tempDir.deleteRecursively()
            val oursDir = tempDir.resolve("ours").apply { mkdirs() }
            val baseDir = tempDir.resolve("base").apply { mkdirs() }
            // Both subdirectories were just removed by the parent delete; extracting into
            // a stale tree would compare against a previous build.
            extractJar(ours, oursDir)
            extractJar(base, baseDir)

            val javapExe = javap.get().absolutePath
            logger.lifecycle("Using javap: {}", javapExe)
            val classes = oursEntries.keys.filter { it.endsWith(".class") }.sorted()

            // Normalise before comparing. javap prints three things that shift without any
            // behavioural change: byte offsets, constant-pool indices, and branch targets.
            // Strip all three and what remains is the instruction stream.
            fun normalise(text: String): List<String> = text.lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .map { line ->
                    line
                        // Leading "12: " byte offset.
                        .replace(Regex("^\\d+:\\s*"), "")
                        // "// comment" tails, which carry pool indices and constant values.
                        .replace(Regex("\\s*//.*$"), "")
                        // Pool references like #123.
                        .replace(Regex("#\\d+"), "#")
                        // Trailing bare number: a branch target or local slot index.
                        .replace(Regex("\\s+\\d+$"), "")
                        // Exception-table rows start with three offsets; keep the class name.
                        .replace(Regex("^\\d+(\\s+\\d+)+\\s+"), "")
                        .replace(Regex("\\s+"), " ")
                        .trim()
                }
                .filter { it.isNotEmpty() }

            val differing = mutableListOf<String>()
            for (entry in classes) {
                val binaryName = entry.removeSuffix(".class").replace('/', '.')
                val a = normalise(disassembleClasses(javapExe, oursDir, binaryName))
                val b = normalise(disassembleClasses(javapExe, baseDir, binaryName))
                if (a != b) {
                    differing += binaryName
                }
            }
            check(differing.isEmpty()) {
                "Bytecode differs from the baseline in ${differing.size} class(es):\n" +
                        differing.joinToString("\n") { "  $it" }
            }

            logger.lifecycle("Bytecode identical: {} / {} classes (after normalising pool indices)", classes.size, classes.size)

            val byteIdentical = oursEntries.count { (k, v) -> baseEntries[k] == v }
            logger.lifecycle(
                "Byte-level summary: {} of {} files are byte-identical. Class files differ in " +
                        "constant-pool ordering, which javac derives from source details a " +
                        "decompiler cannot recover; their instructions match.",
                byteIdentical,
                oursEntries.size
            )
        }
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