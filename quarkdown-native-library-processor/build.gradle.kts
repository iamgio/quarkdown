// Build-time only: ships with the JARs but isn't pulled into the runtime distribution.
extra["noRuntime"] = true

plugins {
    id("quarkdown.jvm")
    alias(libs.plugins.ksp)
}

dependencies {
    testImplementation("org.junit.jupiter:junit-jupiter:6.1.3")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:6.1.3")
    testImplementation(project(":quarkdown-core"))
    kspTest(project(":quarkdown-native-library-processor"))
    implementation(libs.ksp.symbol.processing.api)
    implementation(project(":quarkdown-native-library-annotations"))
}

tasks.test {
    useJUnitPlatform()
}
