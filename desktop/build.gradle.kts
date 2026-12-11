import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm") version "2.5.0"
    id("org.jetbrains.compose") version "1.13.0"
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0"
    id("org.jetbrains.kotlin.plugin.serialization") version "2.5.0"
}

group = "com.purecopy"
version = "1.0.0"

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)

    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.2")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
}

compose.desktop {
    application {
        mainClass = "com.purecopy.reader.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Exe)
            packageName = "CopyCopy"
            packageVersion = "1.0.0"
            description = "Lightweight ad-free manga & light novel reader"
            vendor = "CopyCopy"

            windows {
                iconFile.set(project.file("icon.ico"))
            }
        }
    }
}
