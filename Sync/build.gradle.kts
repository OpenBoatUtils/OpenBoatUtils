plugins {
    id("java")
}

group = "io.github.openboatutils"
version = "0.0.1"

repositories {
    mavenCentral()
}

dependencies {
    // OBUSyncPacket lengths only
    implementation(project(":Protocol"))

    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.11.4")
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(21)
}

tasks.test {
    useJUnitPlatform()
}
