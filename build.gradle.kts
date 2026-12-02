plugins {
    java
    id("xyz.jpenilla.run-paper") version "3.1.0"
}

group = "com.supercat"
version = "1.0.0"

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
}

tasks {
    compileJava {
        // Spigot 1.8.8 loads only class files of version 52 or lower.
        options.release = 8
        options.encoding = "UTF-8"
    }

    processResources {
        val expandProps = mapOf("version" to project.version)
        inputs.properties(expandProps)
        filesMatching("plugin.yml") {
            expand(expandProps)
        }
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
