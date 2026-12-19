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
    api(project(":hathor-variables"))
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.kotlin.compiler.embeddable)
}

tasks.test {
    systemProperty("hathor.test.classpath", sourceSets.test.get().runtimeClasspath.asPath)
}
