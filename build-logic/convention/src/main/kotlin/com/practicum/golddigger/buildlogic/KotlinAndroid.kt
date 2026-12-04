package com.practicum.golddigger.buildlogic

import com.android.build.api.dsl.CommonExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType

internal fun Project.configureKotlinAndroid(extension: CommonExtension) {
    val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

    extension.apply {
        compileSdk {
            version = release(37) {
                minorApiLevel = 2
            }
        }

        defaultConfig.minSdk = 24
        defaultConfig.testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        compileOptions.sourceCompatibility = JavaVersion.VERSION_21
        compileOptions.targetCompatibility = JavaVersion.VERSION_21
        compileOptions.isCoreLibraryDesugaringEnabled = true

        lint.disable += "NewerVersionAvailable"
    }

    dependencies {
        add("coreLibraryDesugaring", libs.findLibrary("desugar-jdk-libs").get())
    }
}
