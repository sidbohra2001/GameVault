import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

val keystoreProps = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

fun localOrEnv(key: String): String =
    (localProps.getProperty(key) ?: System.getenv(key) ?: "")
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")

val appVersionName = "1.1.1"

base {
    archivesName.set("GameVault-v$appVersionName")
}

android {
    namespace = "com.gamevault"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.gamevault"
        minSdk = 26
        targetSdk = 36
        versionCode = 3
        versionName = appVersionName
    }

    signingConfigs {
        val ksPath = keystoreProps.getProperty("storeFile")
        if (!ksPath.isNullOrBlank() && file(ksPath).exists()) {
            create("release") {
                storeFile = file(ksPath)
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // Optional local convenience for debug builds only (never bundled into release APKs)
            buildConfigField("String", "TWITCH_CLIENT_ID", "\"${localOrEnv("TWITCH_CLIENT_ID")}\"")
            buildConfigField("String", "TWITCH_CLIENT_SECRET", "\"${localOrEnv("TWITCH_CLIENT_SECRET")}\"")
        }
        release {
            // Release APKs intentionally ship with empty credentials; users enter their own keys on first launch
            buildConfigField("String", "TWITCH_CLIENT_ID", "\"\"")
            buildConfigField("String", "TWITCH_CLIENT_SECRET", "\"\"")

            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:network"))
    implementation(project(":core:database"))
    implementation(project(":core:data"))
    implementation(project(":core:ui"))
    implementation(project(":feature:home"))
    implementation(project(":feature:search"))
    implementation(project(":feature:detail"))
    implementation(project(":feature:library"))
    implementation(project(":feature:settings"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.compose.material3.window.size)
    implementation(libs.coil.compose)
    implementation(libs.coil.svg)

    testImplementation(libs.junit)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
