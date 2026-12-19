plugins {
    id("org.jetbrains.kotlin.jvm") version "2.2.10"
    `java-gradle-plugin`
}

repositories {
    mavenCentral()
}

kotlin {
    sourceSets.getByName("main").kotlin.srcDirs(
        "../hathor-core/src/main/kotlin",
        "../hathor-theme/src/main/kotlin",
        "../hathor-format/src/main/kotlin",
        "../hathor-format-gradle/src/main/kotlin"
    )
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

dependencies {
    implementation(gradleApi())
}

gradlePlugin {
    plugins {
        create("hathorFormat") {
            id = "com.mohamed.dev.hathor.format"
            implementationClass = "com.mohamed.dev.hathor.format.gradle.HathorFormatPlugin"
        }
    }
}
