import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import com.modrinth.minotaur.ModrinthExtension
import me.modmuss50.mpp.ReleaseType
import org.gradle.api.tasks.bundling.AbstractArchiveTask
import java.nio.ByteBuffer

plugins {
    java
    id("com.gradleup.shadow") version "9.+"
    id("com.modrinth.minotaur") version "2.+"
    id("me.modmuss50.mod-publish-plugin") version "2.2.1"
}

allprojects {
    group = "net.paulem.sotl"
    version = property("mod_version") as String

    repositories {
        mavenCentral()
        maven("https://repo.papermc.io/repository/maven-public/")
        maven("https://maven.fabricmc.net/")
        maven("https://api.modrinth.com/maven") {
            content { includeGroup("maven.modrinth") }
        }
    }
}

subprojects {
    apply(plugin = "java")

    tasks.withType<JavaCompile>().configureEach {
        options.release.set(25)
    }
}

// Fabric 26.x
tasks.shadowJar {
    archiveClassifier.set("fabric")

    from(project(":common").sourceSets.main.get().output)
    from(project(":fabric").sourceSets.main.get().output)

    configurations = emptyList()

    mergeServiceFiles()
}

// Fabric 1.21.x, which is obfuscated and runs on Java 21
val legacyShadowJar by tasks.registering(ShadowJar::class) {
    val legacyRemapJar = project(":fabric-legacy").tasks.named<AbstractArchiveTask>("remapJar")
    dependsOn(legacyRemapJar)

    archiveClassifier.set("fabric-mc1.21")

    from(project(":common").sourceSets.main.get().output)
    from(legacyRemapJar.map { zipTree(it.archiveFile) })

    configurations = emptyList()

    mergeServiceFiles()
}

// NeoForge 26.x
val neoforgeShadowJar by tasks.registering(ShadowJar::class) {
    archiveClassifier.set("neoforge")

    from(project(":common").sourceSets.main.get().output)
    // Looked up lazily: the neoforge project is configured after this one
    from(provider { project(":neoforge").sourceSets.main.get().output })
    dependsOn(":neoforge:classes")

    configurations = emptyList()

    mergeServiceFiles()
}

// Paper plugin (Paper, Purpur, Folia)
// Looked up lazily: the paper project is configured after this one
val paperJar = provider { project(":paper").tasks.named<AbstractArchiveTask>("shadowJar").get() }

// API artifacts for other mods and plugins: the released jars, which contain the common module, and their sources
apply(plugin = "maven-publish")

configure<PublishingExtension> {
    repositories {
        maven("https://maven.paulem.net/releases") {
            name = "paulem"
            credentials {
                username = providers.gradleProperty("MAVEN_USERNAME").orNull
                password = providers.gradleProperty("MAVEN_PASSWORD").orNull
            }
        }
    }

    fun apiArtifact(artifact: String, jar: Any, module: String) {
        val sources = tasks.register<Jar>("${artifact}SourcesJar") {
            archiveBaseName.set(artifact)
            archiveClassifier.set("sources")
            from("common/src/main/java", "common/src/main/resources", "$module/src/main/java")
            if (module != "paper") {
                from("minecraft/src/main/java")
            }
        }
        publications.register<MavenPublication>(artifact) {
            artifactId = artifact
            artifact(jar) { classifier = null }
            artifact(sources)
        }
    }

    apiArtifact("sotl-fabric", tasks.shadowJar, "fabric")
    apiArtifact("sotl-fabric-mc1.21", legacyShadowJar, "fabric")
    apiArtifact("sotl-neoforge", neoforgeShadowJar, "neoforge")
    apiArtifact("sotl-paper", paperJar, "paper")
}

tasks.withType<AbstractPublishToMaven>().configureEach {
    dependsOn(paperJar)
}

tasks.build {
    dependsOn(tasks.shadowJar, legacyShadowJar, neoforgeShadowJar, paperJar)
}

// Gradle reads gradle.properties as ISO-8859-1, so go get them in utf-8 bro
fun asUtf8(value: String): String {
    if (value.any { it.code > 255 }) {
        return value
    }
    val bytes = ByteBuffer.wrap(value.toByteArray(Charsets.ISO_8859_1))
    return runCatching { Charsets.UTF_8.newDecoder().decode(bytes).toString() }.getOrDefault(value)
}

fun ModrinthExtension.configureCommon(loadersProperty: String, gameVersions: List<String>, requiredProjects: List<String>) {
    token.set(providers.gradleProperty("MODRINTH_TOKEN"))
    projectId.set(property("modrinth_id") as String)
    versionType.set(property("modrinth_version_type") as String)
    providers.gradleProperty("modrinth_changelog").orNull?.takeIf { it.isNotBlank() }?.let { changelog.set(asUtf8(it)) }
    loaders.addAll((property(loadersProperty) as String).split(","))
    this.gameVersions.addAll(gameVersions)
    dependencies {
        requiredProjects.forEach { required.project(it) }
    }
}

fun versionsOf(property: String) = (property(property) as String).split(",")

// CF so no Paper plugins on it
publishMods {
    changelog.set(providers.gradleProperty("modrinth_changelog").map { asUtf8(it) }.orElse(""))
    val versionType = property("modrinth_version_type") as String
    type.set(if (versionType == "release") ReleaseType.STABLE else ReleaseType.of(versionType.uppercase()))
    modLoaders.addAll(versionsOf("modrinth_fabric_loaders"))

    fun curseforgeFabric(name: String, jar: TaskProvider<ShadowJar>, title: String, versions: List<String>, java: JavaVersion) {
        curseforge(name) {
            accessToken.set(providers.gradleProperty("CURSEFORGE_TOKEN"))
            projectId.set(property("curseforge_id") as String)
            file.set(jar.flatMap { it.archiveFile })
            displayName.set(title)
            minecraftVersions.addAll(versions)
            javaVersions.add(java)
            client.set(true)
            server.set(true)
            requires("fabric-api", "midnightlib")
        }
    }

    curseforgeFabric(
        "curseforge", tasks.shadowJar,
        "StandOnTheLetter ${project.version} (Fabric)",
        versionsOf("modrinth_game_versions"), JavaVersion.VERSION_25
    )
    curseforgeFabric(
        "curseforgeLegacy", legacyShadowJar,
        "StandOnTheLetter ${project.version} (Fabric, MC 1.21.x)",
        versionsOf("modrinth_legacy_game_versions"), JavaVersion.VERSION_21
    )

    curseforge("curseforgeNeoforge") {
        accessToken.set(providers.gradleProperty("CURSEFORGE_TOKEN"))
        projectId.set(property("curseforge_id") as String)
        file.set(neoforgeShadowJar.flatMap { it.archiveFile })
        displayName.set("StandOnTheLetter ${project.version} (NeoForge)")
        modLoaders.set(listOf("neoforge"))
        minecraftVersions.addAll(versionsOf("modrinth_game_versions"))
        javaVersions.add(JavaVersion.VERSION_25)
        client.set(true)
        server.set(true)
        requires("midnightlib")
    }
}

modrinth {
    configureCommon("modrinth_fabric_loaders", versionsOf("modrinth_game_versions"), listOf("fabric-api", "midnightlib"))
    versionNumber.set("$version+fabric")
    versionName.set("StandOnTheLetter $version (Fabric)")
    uploadFile.set(tasks.shadowJar)
    syncBodyFrom.set(providers.fileContents(layout.projectDirectory.file("README.md")).asText)
}

tasks.named("modrinth") {
    dependsOn(tasks.shadowJar)
}

project(":fabric-legacy") {
    apply(plugin = "com.modrinth.minotaur")

    configure<ModrinthExtension> {
        configureCommon("modrinth_fabric_loaders", versionsOf("modrinth_legacy_game_versions"), listOf("fabric-api", "midnightlib"))
        versionNumber.set("$version+fabric.mc1.21")
        versionName.set("StandOnTheLetter $version (Fabric, MC 1.21.x)")
        uploadFile.set(legacyShadowJar)
    }

    tasks.named("modrinth") {
        dependsOn(legacyShadowJar)
    }

    // root project already syncs
    tasks.named("modrinthSyncBody") {
        enabled = false
    }
}

project(":neoforge") {
    apply(plugin = "com.modrinth.minotaur")

    configure<ModrinthExtension> {
        configureCommon("modrinth_neoforge_loaders", versionsOf("modrinth_game_versions"), listOf("midnightlib"))
        versionNumber.set("$version+neoforge")
        versionName.set("StandOnTheLetter $version (NeoForge)")
        uploadFile.set(neoforgeShadowJar)
    }

    tasks.named("modrinth") {
        dependsOn(neoforgeShadowJar)
    }

    // root project already syncs
    tasks.named("modrinthSyncBody") {
        enabled = false
    }
}

project(":paper") {
    apply(plugin = "com.modrinth.minotaur")

    configure<ModrinthExtension> {
        configureCommon(
            "modrinth_paper_loaders",
            versionsOf("modrinth_paper_extra_game_versions") + versionsOf("modrinth_legacy_game_versions") + versionsOf("modrinth_game_versions"),
            emptyList()
        )
        versionNumber.set("$version+paper")
        versionName.set("StandOnTheLetter $version (Paper)")
        uploadFile.set(paperJar)
    }

    tasks.named("modrinth") {
        dependsOn(paperJar)
    }

    // root project already syncs
    tasks.named("modrinthSyncBody") {
        enabled = false
    }
}
