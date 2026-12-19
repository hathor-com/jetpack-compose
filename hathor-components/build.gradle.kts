plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.mohamed.dev.hathor.components"
    compileSdk = 37

    defaultConfig {
        minSdk = 28
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
    }
    sourceSets {
        getByName("debug") {
            resources.srcDir(project.layout.buildDirectory.dir("generated/ksp/debug/resources").get().asFile)
        }
        getByName("release") {
            resources.srcDir(project.layout.buildDirectory.dir("generated/ksp/release/resources").get().asFile)
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
    }
}

dependencies {
    api(project(":hathor-compose"))
    ksp(project(":hathor-ksp"))
    api(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.animation)
    api(libs.androidx.compose.foundation)
    api(libs.androidx.compose.material3)
    api(libs.androidx.compose.ui)
    api(libs.androidx.compose.ui.graphics)
}

ksp {
    arg("hathor.moduleId", project.name)
}
