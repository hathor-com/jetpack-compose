plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
    }
}

dependencies {
    api(project(":hathor-core"))
    api(project(":hathor-theme"))
    testImplementation(libs.junit)
    testImplementation(project(":hathor-engine"))
    testImplementation(libs.kotlinx.coroutines.test)
}
