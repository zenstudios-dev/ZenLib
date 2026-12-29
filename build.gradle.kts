plugins {
  `java-library`
  `maven-publish`
  id("com.diffplug.spotless") version "8.12.0"
}

group = "com.zenstudios"

version = "0.1.0-SNAPSHOT" // x-release-please-version

val paperApiVersion = providers.gradleProperty("paperApiVersion").getOrElse("1.21-R0.1-SNAPSHOT")
val buildJava = providers.gradleProperty("buildJava").getOrElse("21").toInt()

repositories {
  mavenCentral()
  maven("https://repo.papermc.io/repository/maven-public/")
  maven("https://jitpack.io")
}

dependencies {
  compileOnly("io.papermc.paper:paper-api:$paperApiVersion")
  compileOnly("com.github.MilkBowl:VaultAPI:1.7.1")

  testImplementation("io.papermc.paper:paper-api:$paperApiVersion")
  testImplementation("com.github.MilkBowl:VaultAPI:1.7.1")
  testImplementation(platform("org.junit:junit-bom:5.14.5"))
  testImplementation("org.junit.jupiter:junit-jupiter")
  testImplementation("org.mockito:mockito-core:5.25.0")
  testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
  toolchain.languageVersion.set(JavaLanguageVersion.of(buildJava))
  withSourcesJar()
  withJavadocJar()
}

tasks.withType<JavaCompile>().configureEach {
  options.release.set(21)
  options.encoding = "UTF-8"
  options.compilerArgs.addAll(listOf("-Xlint:all", "-Werror"))
}

tasks.javadoc {
  (options as StandardJavadocDocletOptions).apply {
    encoding = "UTF-8"
    addStringOption("Xdoclint:none", "-quiet")
  }
}

tasks.test { useJUnitPlatform() }

tasks.processResources {
  val props = mapOf("version" to project.version.toString())
  inputs.properties(props)
  filteringCharset = "UTF-8"
  filesMatching("paper-plugin.yml") { expand(props) }
}

tasks.jar {
  archiveBaseName.set("ZenLib")
  archiveVersion.set(project.version.toString())
}

tasks.withType<AbstractArchiveTask>().configureEach {
  isPreserveFileTimestamps = false
  isReproducibleFileOrder = true
}

spotless {
  java {
    target("src/**/*.java")
    googleJavaFormat("2.0.0")
    removeUnusedImports()
    trimTrailingWhitespace()
    endWithNewline()
  }
  kotlinGradle {
    target("*.gradle.kts")
    ktfmt("0.64")
  }
}

publishing {
  publications {
    create<MavenPublication>("mavenJava") {
      from(components["java"])
      artifactId = "zenlib"
    }
  }
}

// Disposable live-server integration test fixtures; excluded from release artifacts.
val serverTest =
    sourceSets.create("serverTest") {
      compileClasspath += sourceSets.main.get().compileClasspath + sourceSets.main.get().output
    }

val verifierJar =
    tasks.register<Jar>("verifierJar") {
      dependsOn(tasks.named(serverTest.classesTaskName))
      from(serverTest.output.classesDirs) {
        include("com/zenstudios/zenlib/verify/ZenLibVerifierPlugin*.class")
      }
      from("src/serverTest/resources/verifier")
      archiveBaseName.set("ZenLibVerifier")
      archiveVersion.set(project.version.toString())
      destinationDirectory.set(layout.buildDirectory.dir("verification"))
    }

val incompatibleProbeJar =
    tasks.register<Jar>("incompatibleProbeJar") {
      dependsOn(tasks.named(serverTest.classesTaskName))
      from(serverTest.output.classesDirs) {
        include("com/zenstudios/zenlib/verify/IncompatibleProbePlugin*.class")
      }
      from("src/serverTest/resources/incompatible")
      archiveBaseName.set("ZenLibIncompatibleProbe")
      archiveVersion.set(project.version.toString())
      destinationDirectory.set(layout.buildDirectory.dir("verification"))
    }

tasks.register("serverTestJars") { dependsOn(verifierJar, incompatibleProbeJar) }
