plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// version.txt é atualizado pelo release-please; não edite à mão.
val appVersion = providers.fileContents(rootProject.layout.projectDirectory.file("version.txt")).asText.get().trim()
val (major, minor, patch) = appVersion.split(".").map { it.toInt() }
val commit = providers.exec {
    commandLine("git", "rev-parse", "--short", "HEAD")
    isIgnoreExitValue = true
}.standardOutput.asText.map { it.trim().ifEmpty { "sem-commit" } }

val releaseKeystore = providers.environmentVariable("KEYSTORE_FILE").orNull

android {
    namespace = "io.github.ericvalter.firetvhome"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "io.github.ericvalter.firetvhome"
        minSdk = 28 // Fire OS 7
        targetSdk = 29 // docs/decisions/0003
        versionName = appVersion
        versionCode = (major * 10_000 + minor * 100 + patch).coerceAtLeast(1)
        buildConfigField("String", "COMMIT", "\"${commit.get()}\"")
    }

    signingConfigs {
        // Chave de teste fixa e pública: um APK de teste atualiza o outro sem reinstalar.
        getByName("debug") { storeFile = file("debug.keystore") }
        if (releaseKeystore != null) {
            create("release") {
                storeFile = file(releaseKeystore)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            // Convive com a versão oficial na mesma TV.
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
        }
    }

    // Os perfis dos controles vão dentro do APK.
    sourceSets.getByName("main").assets.srcDir(rootProject.layout.projectDirectory.dir("retroarch"))

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        warningsAsErrors = false
        abortOnError = true
        // O app é instalado direto na TV, fora da Play Store: docs/decisions/0003
        disable += "ExpiredTargetSdkVersion"
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation(project(":domain"))
    implementation(platform(libs.compose.bom))
    implementation(libs.androidx.core)
    implementation(libs.androidx.activity.compose)
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.tv.material)
    implementation(libs.zxing.core)

    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}
