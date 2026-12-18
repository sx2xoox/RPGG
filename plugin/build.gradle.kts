import org.gradle.process.ExecOperations
import java.io.ByteArrayOutputStream
import javax.inject.Inject

plugins {
    java
    id("com.gradleup.shadow") version "9.6.1"
}

group = "gg.resona"
version = "0.1.0"

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

val paperApi = "io.papermc.paper:paper-api:26.4.build.71-alpha"

dependencies {
    compileOnly(paperApi)
    implementation("com.zaxxer:HikariCP:7.1.0") {
        exclude(group = "org.slf4j")
    }
    implementation("org.xerial:sqlite-jdbc:3.55.0.0")
    implementation("org.mariadb.jdbc:mariadb-java-client:3.5.6")

    testImplementation(paperApi)
    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(25)
    options.compilerArgs.addAll(listOf("-Xlint:deprecation", "-Xlint:unchecked", "-parameters"))
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        showStandardStreams = false
    }
}

tasks.processResources {
    filteringCharset = "UTF-8"
    filesMatching("paper-plugin.yml") {
        expand("version" to project.version)
    }
}

// ------------------------------------------------------------------ resource pack (docs/modules/pack.md)
//
// tools/pack/build.py renders resourcepack/ into resourcepack/build/resona-pack.zip and writes the runtime tables the
// plugin reads (src/main/resources/glyphs.json, *_fonts.json) plus the copy the jar embeds
// (src/main/resources/pack/resona-pack.zip), which PackService hosts so the server needs no extra files.
//
//   ./gradlew buildPack                 rebuild the pack (incremental: skipped when resourcepack/ and tools/pack/ are unchanged)
//   ./gradlew checkPack                 run the pack pipeline + validation without writing anything
//   ./gradlew build -Presona.pack=build rebuild the pack before packaging the plugin (release builds)
//   -Presona.python=/path/to/python3    interpreter (default: python3)
//
// The default build packages the committed outputs, so Java work does not need Python.

val repoRoot: File = rootDir.parentFile
val packSources = files(
    fileTree(repoRoot.resolve("resourcepack")) { exclude("build/**") },
    fileTree(repoRoot.resolve("tools/pack")) { exclude("**/__pycache__/**", "**/*.pyc") },
)
val embeddedPack: File = file("src/main/resources/pack/resona-pack.zip")
val glyphTable: File = file("src/main/resources/glyphs.json")

abstract class PackBuildTask : DefaultTask() {
    @get:Inject
    abstract val execOps: ExecOperations

    @get:Input
    abstract val python: Property<String>

    @get:Input
    abstract val checkOnly: Property<Boolean>

    @get:Internal
    abstract val repoDir: DirectoryProperty

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    @TaskAction
    fun run() {
        val repo = repoDir.get().asFile
        val script = repo.resolve("tools/pack/build.py")
        if (!script.isFile) {
            throw GradleException("Resource pack build script not found: $script. Expected entry point: " +
                    "python3 tools/pack/build.py [--check] (writes resourcepack/build/resona-pack.zip, " +
                    "plugin/src/main/resources/glyphs.json and plugin/src/main/resources/pack/resona-pack.zip).")
        }
        val py = python.get()
        val version = try {
            execOps.exec {
                commandLine(py, "-c", "import sys; sys.exit(0 if sys.version_info >= (3, 10) else 3)")
                isIgnoreExitValue = true
            }.exitValue
        } catch (e: Exception) {
            throw GradleException("Python not found ('$py'). The resource pack build needs Python 3.10+ with Pillow, " +
                    "PyYAML and NumPy: install it, or point to an interpreter with -Presona.python=/path/to/python3.", e)
        }
        if (version != 0) throw GradleException("'$py' is older than Python 3.10, which the resource pack build requires.")
        val missing = ByteArrayOutputStream()
        val probe = execOps.exec {
            commandLine(py, "-c", "import importlib.util, sys; m = [n for n in ('PIL', 'yaml', 'numpy') " +
                    "if importlib.util.find_spec(n) is None]; print(' '.join(m)); sys.exit(1 if m else 0)")
            standardOutput = missing
            isIgnoreExitValue = true
        }
        if (probe.exitValue != 0) {
            val names = missing.toString().trim().split(" ").filter { it.isNotEmpty() }.map {
                when (it) { "PIL" -> "Pillow"; "yaml" -> "PyYAML"; "numpy" -> "NumPy"; else -> it }
            }
            throw GradleException("Python modules missing for the resource pack build: ${names.joinToString()}. " +
                    "Install them with: $py -m pip install pillow pyyaml numpy")
        }
        val args = mutableListOf(py, script.absolutePath)
        if (checkOnly.get()) args += "--check"
        val result = execOps.exec {
            workingDir = repo
            commandLine(args)
            isIgnoreExitValue = true
        }
        if (result.exitValue != 0) {
            throw GradleException("Resource pack ${if (checkOnly.get()) "check" else "build"} failed " +
                    "(exit ${result.exitValue}); the errors are listed above.")
        }
    }
}

val pythonExe = providers.gradleProperty("resona.python").orElse("python3")

val buildPack by tasks.registering(PackBuildTask::class) {
    group = "resona"
    description = "Builds the resource pack with tools/pack/build.py and refreshes the embedded copy and glyph tables."
    python.set(pythonExe)
    checkOnly.set(false)
    repoDir.set(repoRoot)
    sources.from(packSources)
    outputs.files(
        repoRoot.resolve("resourcepack/build/resona-pack.zip"),
        repoRoot.resolve("resourcepack/build/resona-pack.sha1"),
        repoRoot.resolve("resourcepack/build/manifest.json"),
        embeddedPack,
        glyphTable,
    )
    // one <set>_fonts.json per font set (resourcepack/fonts/<set>/fonts.yml)
    outputs.files(provider {
        repoRoot.resolve("resourcepack/fonts").listFiles { f -> f.resolve("fonts.yml").isFile }.orEmpty()
            .map { file("src/main/resources/${it.name}_fonts.json") }
    })
}

tasks.register<PackBuildTask>("checkPack") {
    group = "resona"
    description = "Runs the resource pack pipeline and validation without writing anything."
    python.set(pythonExe)
    checkOnly.set(true)
    repoDir.set(repoRoot)
    sources.from(packSources)
}

val packMode = providers.gradleProperty("resona.pack").orElse("embedded")

tasks.processResources {
    mustRunAfter(buildPack)
    when (val mode = packMode.get()) {
        "build" -> dependsOn(buildPack)
        "embedded" -> {}
        else -> throw GradleException("-Presona.pack must be 'embedded' or 'build', not '$mode'")
    }
    val pack = embeddedPack
    val glyphs = glyphTable
    doFirst {
        if (!pack.isFile || !glyphs.isFile) {
            throw GradleException("The plugin must embed the resource pack, but ${if (!pack.isFile) pack else glyphs} is missing. " +
                    "Run ./gradlew buildPack (or build with -Presona.pack=build).")
        }
    }
}

tasks.shadowJar {
    archiveClassifier.set("")
    archiveFileName.set("Resona-${project.version}.jar")
    relocate("com.zaxxer.hikari", "gg.resona.lib.hikari")
    relocate("org.mariadb.jdbc", "gg.resona.lib.mariadb")
    mergeServiceFiles()
}

tasks.jar {
    enabled = false
}

tasks.build {
    dependsOn(tasks.shadowJar)
}

// Copies the built plugin into the local test server, if present.
tasks.register<Copy>("deployLocal") {
    dependsOn(tasks.shadowJar)
    from(tasks.shadowJar.flatMap { it.archiveFile })
    into(providers.environmentVariable("RESONA_SERVER_PLUGINS").orElse("/home/user/server/plugins"))
}
