plugins {
    id("org.jetbrains.kotlin.jvm") version "2.2.10"
    `java-gradle-plugin`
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
    if (gradle.parent == null) {
        implementation(project(":hathor-format"))
    }
    implementation(gradleApi())
    testImplementation("junit:junit:4.13.2")
    testImplementation(gradleTestKit())
}

if (gradle.parent != null) {
    kotlin.sourceSets.getByName("main").kotlin.srcDirs(
        "../hathor-core/src/main/kotlin",
        "../hathor-theme/src/main/kotlin",
        "../hathor-format/src/main/kotlin"
    )
}

gradlePlugin {
    plugins {
        create("hathorFormat") {
            id = "com.mohamed.dev.hathor.format"
            implementationClass = "com.mohamed.dev.hathor.format.gradle.HathorFormatPlugin"
        }
    }
}
