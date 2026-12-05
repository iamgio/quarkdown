extra["noRuntime"] = true

plugins {
    id("quarkdown.jvm")
}

dependencies {
    implementation(project(":quarkdown-core"))
    implementation(project(":quarkdown-quarkdoc-reader"))
    implementation(libs.kotlinx.serialization.json)
    implementation(project(":quarkdown-native-library-processor"))
    implementation(project(":quarkdown-native-library-annotations"))
    implementation(kotlin("reflect"))

    compileOnly(libs.dokka.core)
    implementation(libs.dokka.base)
    testImplementation(libs.dokka.test.api)
    testImplementation(libs.dokka.base.test.utils)
    testRuntimeOnly(libs.dokka.analysis.kotlin.symbols)
    implementation("com.fleeksoft.ksoup:ksoup:0.2.6")
    implementation("com.vladsch.flexmark:flexmark-html2md-converter:0.64.8")
}
