plugins {
    kotlin("jvm") version "2.5.0-Beta2"
    id("com.gradleup.shadow") version "9.6.1"
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    testImplementation("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    implementation("org.jetbrains.kotlin:kotlin-stdlib-jdk8")
}

kotlin {
    jvmToolchain(21)
}

tasks {
    build {
        dependsOn(shadowJar)
    }

    test {
        failOnNoDiscoveredTests = false
    }

    // サーバー内部(Mojang 名)へのリフレクションを、Paper に名前変換させずにそのまま使う
    withType<Jar> {
        manifest {
            attributes("paperweight-mappings-namespace" to "mojang")
        }
    }

    processResources {
        val props = mapOf("version" to version, "description" to project.description)
        filesMatching("paper-plugin.yml") {
            expand(props)
        }
    }

    register<JavaExec>("previewMap") {
        group = "verification"
        classpath = sourceSets["test"].runtimeClasspath
        mainClass.set("net.azisaba.legacyworld.PreviewMapKt")
        args(
            (project.findProperty("seed") ?: "0").toString(),
            (project.findProperty("radius") ?: "16").toString(),
            (project.findProperty("out") ?: layout.buildDirectory.file("preview.png").get().asFile.path).toString(),
        )
        jvmArgs("-Djava.awt.headless=true")
    }
}
