plugins {
    id("net.fabricmc.fabric-loom") version "1.20.2"
}

group = "gg.resona"
version = "1.0.0"

// must match the server's Minecraft version (plugin/build.gradle.kts) and installer/
val minecraft = "26.4"
val loader = "0.20.1"
val fabricApiVersion = "0.169.4+26.4"

dependencies {
    minecraft("com.mojang:minecraft:$minecraft")
    implementation("net.fabricmc:fabric-loader:$loader")
    // only the modules we use; they travel inside our jar, so players need no other mod
    for (m in listOf("fabric-api-base", "fabric-lifecycle-events-v1", "fabric-networking-api-v1",
            "fabric-key-mapping-api-v1", "fabric-screen-api-v1", "fabric-rendering-v1",
            "fabric-resource-loader-v1", "fabric-transitive-access-wideners-v1")) {
        implementation(fabricApi.module(m, fabricApiVersion))
        include(fabricApi.module(m, fabricApiVersion))
    }
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(25)
}

tasks.withType<JavaCompile> { options.encoding = "UTF-8"; options.release = 25 }

tasks.processResources {
    inputs.property("version", version)
    filesMatching("fabric.mod.json") { expand("version" to version) }
}
