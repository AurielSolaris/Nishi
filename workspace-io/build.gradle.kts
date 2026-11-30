plugins {
    kotlin("jvm")
}

dependencies {
    implementation(project(":editor-core"))
    implementation("com.google.code.gson:gson:2.13.1")
    testImplementation(kotlin("test-junit"))
}
