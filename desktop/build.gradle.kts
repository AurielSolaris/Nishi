plugins {
    kotlin("jvm")
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21"
    id("org.jetbrains.compose") version "1.9.3"
    application
}

repositories {
    maven("https://packages.jetbrains.team/maven/p/ij/intellij-dependencies") {
        content { includeGroup("org.jetbrains.jediterm") }
    }
}

dependencies {
    implementation("org.jetbrains.jediterm:jediterm-core:3.76")
    implementation("org.jetbrains.jediterm:jediterm-ui:3.76")
    implementation("org.jetbrains.pty4j:pty4j:0.14.0")
    implementation(compose.desktop.currentOs)
    implementation(compose.foundation)
    implementation(compose.material)
    implementation(project(":editor-core"))
    implementation(project(":workspace-io"))
    implementation("com.github.weisj:jsvg:2.2.0")
    testImplementation(kotlin("test-junit"))
}

application {
    mainClass = "dev.nishi.desktop.MainKt"
}

distributions {
    main {
        contents {
            from(rootProject.files("LICENSE", "LICENSE-MIT", "NOTICE.md", "THIRD_PARTY_LICENSE.md")) {
                into("licenses")
            }
            from(layout.projectDirectory.dir("licenses")) {
                into("licenses")
            }
        }
    }
}
