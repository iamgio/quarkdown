plugins {
    id("quarkdown.jvm")
}

dependencies {
    testImplementation("org.apache.pdfbox:pdfbox:3.0.8")
    implementation(libs.kotlinx.coroutines.core)
    implementation(project(":quarkdown-core"))
    implementation(project(":quarkdown-html"))
    implementation(project(":quarkdown-install-layout-navigator"))
    implementation(project(":quarkdown-interaction"))
    implementation(project(":quarkdown-server"))
}
