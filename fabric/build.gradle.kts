plugins {
    id("net.fabricmc.fabric-loom") version "1.19.7"
    java
}

// Vanilla-only code, shared with the other mod loaders
sourceSets.main {
    java.srcDir("../minecraft/src/main/java")
}

dependencies {
    implementation(project(":common"))

    minecraft("com.mojang:minecraft:26.4.1")
    implementation("net.fabricmc:fabric-loader:0.20.1")
    implementation("net.fabricmc.fabric-api:fabric-api:0.170.0+26.4.1")
    implementation("maven.modrinth:midnightlib:1.10.1+26.4-fabric")
}

tasks.processResources {
    val props = mapOf(
        "version" to project.version,
        "description" to project.property("mod_description"),
        "minecraft" to ">=26.1",
        "java" to ">=25"
    )
    inputs.properties(props)
    filesMatching("fabric.mod.json") {
        expand(props)
    }
}
