plugins {
    id("net.fabricmc.fabric-loom") version "1.14-SNAPSHOT"
    `maven-publish`
}

group = "dev.leivur"
version = "${property("mod.version")}+${property("deps.minecraft")}"
base.archivesName = "chesttoshulker"

repositories {
    mavenCentral()
    maven("https://api.modrinth.com/maven") {
        content { includeGroup("maven.modrinth") }
    }
    maven("https://maven.terraformersmc.com/releases/") {
        content { includeGroupAndSubgroups("com.terraformersmc") }
    }
}

dependencies {
    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    minecraft("com.mojang:minecraft:${property("deps.minecraft")}")
    implementation("net.fabricmc:fabric-loader:${property("deps.fabric_loader")}")
    implementation("net.fabricmc.fabric-api:fabric-api:${property("deps.fabric_api")}")
    compileOnly("com.terraformersmc:modmenu:${property("deps.modmenu")}")
    // LeivurUI: shared GUI library (client only). Release jar in libs/, not committed; see README.
    compileOnly(files("libs/leivurui-${property("deps.leivurui")}+${property("deps.minecraft")}.jar"))
    localRuntime(files("libs/leivurui-${property("deps.leivurui")}+${property("deps.minecraft")}.jar"))

    // Dev-only companions so the test runs mirror a real setup (Easy Shulker Boxes on client + server).
    localRuntime("maven.modrinth:easy-shulker-boxes:${property("deps.esb")}")
    localRuntime("maven.modrinth:puzzles-lib:${property("deps.puzzleslib")}")
    localRuntime("maven.modrinth:forge-config-api-port:${property("deps.fcap")}")
}

fabricApi {
    configureTests {
        createSourceSet = true
        modId = "chesttoshulker-gametest"
        enableGameTests = false
        enableClientGameTests = true
        eula = true
        clearRunDirectory = true
    }
}

java {
    withSourcesJar()
    sourceCompatibility = JavaVersion.VERSION_25
    targetCompatibility = JavaVersion.VERSION_25
}

tasks.processResources {
    inputs.property("version", project.version)
    filesMatching("fabric.mod.json") { expand("version" to project.version) }
}

tasks.test { useJUnitPlatform() }

loom {
    runs {
        create("serverTest") {
            server()
            name = "Server stress test"
            runDir = "build/servertest-run"
            source(sourceSets["gametest"])
            property("chesttoshulker.servertest", "true")
            ideConfigGenerated(false)
        }
    }
}

// Headless dedicated-server stress test: 400+ chests, Easy Shulker Boxes loaded, exits non-zero on failure.
tasks.register("prepareServerTest") {
    val dir = layout.buildDirectory.dir("servertest-run")
    doFirst {
        val d = dir.get().asFile
        d.mkdirs()
        File(d, "eula.txt").writeText("eula=true\n")
        File(d, "server.properties").writeText(
            "online-mode=false\nlevel-type=minecraft\\:flat\nspawn-protection=0\nview-distance=4\n" +
            "simulation-distance=4\nspawn-monsters=false\nspawn-animals=false\ngenerate-structures=false\n" +
            "level-name=world\nmax-tick-time=-1\n")
        File(d, "world").deleteRecursively()
    }
}
tasks.matching { it.name == "runServerTest" }.configureEach { dependsOn("prepareServerTest") }
