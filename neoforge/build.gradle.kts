plugins {
    id("net.neoforged.moddev") version "2.0.151"
    java
}

// NeoForge 26.x, override with -PneoforgeVersion=<version> (and -PmidnightlibVersion) to check another one
val neoforgeVersion = providers.gradleProperty("neoforgeVersion").getOrElse("26.4.1.5-beta")
val midnightlibVersion = providers.gradleProperty("midnightlibVersion").getOrElse("1.10.1+26.4-neoforge")

sourceSets.main {
    java.srcDir("../minecraft/src/main/java")
}

neoForge {
    version = neoforgeVersion

    runs {
        register("client") { client() }
        register("server") {
            server()
            programArgument("--nogui")
        }
    }

    mods {
        register("sotl") {
            sourceSet(sourceSets.main.get())
            sourceSet(project(":common").sourceSets.main.get())
        }
    }
}

dependencies {
    implementation(project(":common"))
    implementation("maven.modrinth:midnightlib:$midnightlibVersion")
}

tasks.processResources {
    val props = mapOf(
        "version" to project.version,
        "description" to project.property("mod_description")
    )
    inputs.properties(props)
    filesMatching("META-INF/neoforge.mods.toml") {
        expand(props)
    }
    from("../fabric/src/main/resources/assets/sotl/icon.png")
}
