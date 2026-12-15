plugins {
    id("java")
    `maven-publish`
}

group = "io.github.openboatutils"
version = "dev"

repositories {
    mavenCentral()
}

dependencies {}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(21)
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])

            groupId = "io.github.openboatutils"
            artifactId = "protocol"
            version = "dev"
        }
    }

    repositories {
        maven {
            name = "GitHubPackages"

            url = uri(
                "https://maven.pkg.github.com/openboatutils/openboatutils"
            )

            credentials {
                username = System.getenv("GITHUB_ACTOR")
                password = System.getenv("GITHUB_TOKEN")
            }
        }
    }
}