plugins {
    id("java")
    `maven-publish`
    signing
}

group = "io.github.openboatutils"

repositories {
    mavenCentral()
}

dependencies {}

java {
    withSourcesJar()
    withJavadocJar()
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(21)
}

val cleanCentralBundle by tasks.registering(Delete::class) {
    delete(layout.buildDirectory.dir("central-bundle"))
}

tasks.withType<PublishToMavenRepository>().configureEach {
    if (name.endsWith("ToCentralBundleRepository")) {
        dependsOn(cleanCentralBundle)
    }
}

val centralBundleZip by tasks.registering(Zip::class) {
    dependsOn("publishMavenPublicationToCentralBundleRepository")
    from(layout.buildDirectory.dir("central-bundle"))
    exclude("**/maven-metadata.xml*")
    archiveFileName.set("central-bundle.zip")
    destinationDirectory.set(layout.buildDirectory)
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])

            groupId = "io.github.openboatutils"
            artifactId = "protocol"
            version = "0.5.3"

            pom {
                name.set("OpenBoatUtils Protocol")
                description.set("Protocol library for OpenBoatUtils")
                url.set("https://github.com/openboatutils/openboatutils")

                licenses {
                    license {
                        name.set("MIT License")
                        url.set("https://opensource.org/licenses/MIT")
                    }
                }

                scm {
                    url.set("https://github.com/openboatutils/openboatutils")
                    connection.set(
                        "scm:git:https://github.com/openboatutils/openboatutils.git"
                    )
                }

                developers {
                    developer {
                        id.set("microwavedram")
                        name.set("microwavedram")
                        url.set("https://github.com/microwavedram")
                    }
                }
            }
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
        maven {
            name = "CentralBundle"
            url = uri(layout.buildDirectory.dir("central-bundle"))
        }
    }
}

signing {
    val signingKey = System.getenv("SIGNING_KEY")
    val signingPassword = System.getenv("SIGNING_PASSWORD")

    if (signingKey != null && signingPassword != null) {
        useInMemoryPgpKeys(signingKey, signingPassword)
        sign(publishing.publications)
    }
}