// Top-level build file where you can add configuration options common to all sub-projects/modules.

// AGP 9 heeft Kotlin ingebouwd en brengt zelf Kotlin 2.2.10 mee.
// Met deze regel gebruikt het hele project de nieuwere Kotlin-versie uit libs.versions.toml.
buildscript {
    dependencies {
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room) apply false
}
