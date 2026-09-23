plugins {
    kotlin("jvm") version "2.3.20"
    `java-library`
    `maven-publish`
}

group = "org.vib"
version = "1.0.0-SNAPSHOT"


publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])
        }
    }
}

sourceSets {
    val main by getting
    val test by getting

    val benchmark by creating {
        kotlin.srcDir("src/benchmark/kotlin")
        resources.srcDir("src/benchmark/resources")

        compileClasspath += main.output + test.output
        runtimeClasspath += main.output + test.output
    }
}


configurations {
    named("benchmarkImplementation") {
        extendsFrom(configurations["testImplementation"])
    }
    named("benchmarkRuntimeOnly") {
        extendsFrom(configurations["testRuntimeOnly"])
    }
}

tasks.register<Test>("benchmark") {
    description = "Runs the benchmark tests."
    group = "verification"

    testClassesDirs = sourceSets["benchmark"].output.classesDirs
    classpath = sourceSets["benchmark"].runtimeClasspath
    useJUnitPlatform() // <- very important
}


tasks.withType<ProcessResources>().configureEach {
    duplicatesStrategy = DuplicatesStrategy.INCLUDE
}



repositories {
    mavenCentral()
    mavenLocal()
    gradlePluginPortal()
}

dependencies {

    implementation("org.vib:toolbox:1.4-SNAPSHOT")
    implementation("org.vib:logs-processing:1.3.1-SNAPSHOT")
    implementation("org.vib:sml:2.0.0-SNAPSHOT")

    implementation("org.slf4j:slf4j-api:2.0.17")



    testImplementation(kotlin("test"))
    testImplementation("io.kotest:kotest-assertions-core-jvm:5.6.2")
    testImplementation("io.kotest:kotest-property-jvm:5.6.2")
    testImplementation("org.junit.jupiter:junit-jupiter-params:5.9.2")
    testImplementation("org.junit.jupiter:junit-jupiter:5.9.2")
    testImplementation("org.slf4j:slf4j-simple:2.0.13")

//    testImplementation("org.apache.logging.log4j:log4j-core:2.23.1")
//    testImplementation("org.apache.logging.log4j:log4j-slf4j2-impl:2.23.1")
    implementation(kotlin("stdlib-jdk8"))
}

tasks.test {
    useJUnitPlatform()
    jvmArgs = listOf("-Dorg.slf4j.simpleLogger.defaultLogLevel=debug")
}

kotlin {
    jvmToolchain(11)
}

java {
    withJavadocJar()
    withSourcesJar()
}
