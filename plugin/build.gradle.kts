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
