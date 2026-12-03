import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val keystoreProperties = Properties().apply {
    val propsFile = rootProject.file("keystore.properties")
    if (propsFile.isFile) {
        propsFile.inputStream().use(::load)
    }
}

android {
    namespace = "com.flytech.sudoku"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.flytech.sudoku"
        minSdk = 24
        targetSdk = 35
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
        versionCode = 3
        versionName = "0.0.3"

        // Strip unused AndroidX locale tables (keep only supported languages)
        resourceConfigurations += listOf("en", "zh", "zh-rCN", "zh-rHK", "zh-rTW", "ja", "ko")
    }

    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a")
            isUniversalApk = true
        }
    }

    signingConfigs {
        create("release") {
            val envStorePath = System.getenv("RELEASE_STORE_FILE")?.takeIf { it.isNotBlank() }
            val propStorePath = keystoreProperties.getProperty("storeFile")?.takeIf { it.isNotBlank() }
            storeFile = when {
                envStorePath != null -> file(envStorePath)
                propStorePath != null -> rootProject.file(propStorePath)
                else -> null
            }
            storePassword = System.getenv("RELEASE_STORE_PASSWORD")?.takeIf { it.isNotBlank() }
                ?: keystoreProperties.getProperty("storePassword")?.takeIf { it.isNotBlank() }
            keyAlias = System.getenv("RELEASE_KEY_ALIAS")?.takeIf { it.isNotBlank() }
                ?: keystoreProperties.getProperty("keyAlias")?.takeIf { it.isNotBlank() }
            keyPassword = System.getenv("RELEASE_KEY_PASSWORD")?.takeIf { it.isNotBlank() }
                ?: keystoreProperties.getProperty("keyPassword")?.takeIf { it.isNotBlank() }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    androidResources {
        noCompress += "webm"
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            excludes += setOf(
                "META-INF/AL2.0",
                "META-INF/LGPL2.1",
                "META-INF/*.kotlin_module",
                "META-INF/*.version",
                "META-INF/com/android/**",
                "META-INF/version-control-info.textproto",
                "kotlin-tooling-metadata.json",
                "DebugProbesKt.bin",
                "kotlin/**"
            )
        }
    }

    sourceSets {
        getByName("main") {
            jniLibs.srcDirs("src/main/jniLibs")
        }
    }
}

base {
    archivesName.set("01sudoku-${android.defaultConfig.versionName}")
}

val verifyReleaseSigning = tasks.register("verifyReleaseSigning") {
    val signing = android.signingConfigs.getByName("release")
    val store = signing.storeFile
    val hasCredentials = listOf(signing.storePassword, signing.keyAlias, signing.keyPassword).all { !it.isNullOrBlank() }
    doLast {
        if (store?.isFile != true || !hasCredentials) {
            throw GradleException("Release signing requires RELEASE_STORE_FILE, RELEASE_STORE_PASSWORD, RELEASE_KEY_ALIAS and RELEASE_KEY_PASSWORD (env vars) or apps/android/keystore.properties.")
        }
    }
}

tasks.matching { it.name in setOf("validateSigningRelease", "packageRelease", "packageReleaseBundle", "signReleaseBundle") }
    .configureEach { dependsOn(verifyReleaseSigning) }

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

tasks.register<Exec>("buildRustJni") {
    group = "rust"
    description = "Compile Rust sudoku-jni into Android .so libraries using cargo-ndk"
    workingDir = file("../../..")
    commandLine("bash", "./tools/scripts/build_rust_android.sh")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    debugImplementation(libs.androidx.ui.tooling)
}
