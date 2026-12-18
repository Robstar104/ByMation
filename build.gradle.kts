buildscript {
    dependencies {
        // AGP 9 bringt Kotlin mit – hier auf die Version der Liquid-Glass-Bibliothek anheben.
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.roborazzi) apply false
}
