plugins {
    kotlin("jvm")
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21"
    id("org.jetbrains.compose") version "1.9.3"
    application
}

dependencies {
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
        }
    }
}
