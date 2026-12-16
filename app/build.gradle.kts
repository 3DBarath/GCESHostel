import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
    kotlin("plugin.serialization") version "2.2.0"
    // Stripped for migration: google-services.json is not present in repository
    // id("com.google.gms.google-services")
    // id("com.google.firebase.crashlytics")
    // id("com.google.firebase.firebase-perf")
}

android {
    namespace = "com.barath.gceshostel"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.barath.gceshostel"
        minSdk = 24
        targetSdk = 36
        versionCode = (project.property("appVersionCode") as String).toInt()
        versionName = project.property("appVersion") as String

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    val keystoreProps = Properties().apply {
        val keystoreFile = rootProject.file("keystore.properties")
        val localFile = rootProject.file("local.properties")
        if (keystoreFile.exists()) {
            keystoreFile.inputStream().use { load(it) }
        } else if (localFile.exists()) {
            localFile.inputStream().use { load(it) }
        }
    }

    fun signingProp(envName: String, propName: String): String {
        return System.getenv(envName)?.takeIf { it.isNotBlank() }
            ?: keystoreProps.getProperty(propName)?.takeIf { it.isNotBlank() }
            ?: ""
    }

    signingConfigs {
        create("debugConfig") {
            storeFile = file("${rootDir}/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        create("release") {
            val releaseStoreFile = signingProp("RELEASE_STORE_FILE", "RELEASE_STORE_FILE")
            if (releaseStoreFile.isNotBlank()) {
                storeFile = file(releaseStoreFile)
            }
            storePassword = signingProp("RELEASE_STORE_PASSWORD", "RELEASE_STORE_PASSWORD")
            keyAlias = signingProp("RELEASE_KEY_ALIAS", "RELEASE_KEY_ALIAS")
            keyPassword = signingProp("RELEASE_KEY_PASSWORD", "RELEASE_KEY_PASSWORD")
        }
    }

    buildTypes {
        release {
            val releaseSigning = signingConfigs.getByName("release")
            if (releaseSigning.storeFile?.exists() == true &&
                !releaseSigning.storePassword.isNullOrBlank() &&
                !releaseSigning.keyAlias.isNullOrBlank() &&
                !releaseSigning.keyPassword.isNullOrBlank()
            ) {
                signingConfig = releaseSigning
            }
            buildConfigField("String", "API_BASE_URL", "\"https://hostel-api.gces.net.in/\"")
            buildConfigField(
                "String",
                "API_BASE_URLS",
                "\"https://hostel-api.gces.net.in/,https://3dbarath-gcesjar.hf.space/,https://gcesjar-fast.onrender.com/,https://3dbarath-gcesjar2.hf.space/\""
            )
            isMinifyEnabled = true
            isShrinkResources = true
            // A release build that installs side by side with the normal one:
            //   ./gradlew :app:assembleRelease -Pgces.idSuffix=.debug
            (project.findProperty("gces.idSuffix") as String?)?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { applicationIdSuffix = it }
            proguardFiles(getDefaultProguardFile("proguard-android.txt"), "proguard-rules.pro")
        }
        debug {
            signingConfig = signingConfigs.getByName("debugConfig")
            applicationIdSuffix = ".debug"
            // A debug build can point at a local test server without editing this file:
            //   ./gradlew :app:assembleDebug -Pgces.debugApiBaseUrl=http://10.0.2.2:10000/
            // Without the property, debug builds use the usual servers.
            val localApi = (project.findProperty("gces.debugApiBaseUrl") as String?)?.trim()?.takeIf { it.isNotEmpty() }
            buildConfigField("String", "API_BASE_URL", "\"${localApi ?: "https://hostel-api.gces.net.in/"}\"")
            buildConfigField(
                "String",
                "API_BASE_URLS",
                "\"${localApi ?: "https://hostel-api.gces.net.in/,https://3dbarath-gcesjar.hf.space/,https://gcesjar-fast.onrender.com/,https://3dbarath-gcesjar2.hf.space/"}\""
            )
            // buildConfigField("String", "API_BASE_URL", "\"http://127.0.0.1:7860/\"")
            // buildConfigField("String", "API_BASE_URL", "\"http://10.0.2.2:7860/\"")
        }

    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
        isCoreLibraryDesugaringEnabled = true
    }
    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_1_8)
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true

    }
}

composeCompiler {
    stabilityConfigurationFiles.add(layout.projectDirectory.file("compose_compiler_config.conf"))
}

dependencies {
    implementation(project(":common"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material3.window.size)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)

    implementation(libs.androidx.navigation.compose)
    implementation(libs.hilt.andriod)
    implementation(libs.hilt.navigation)
    ksp(libs.hilt.compiler)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.datastore.preferences)
    implementation("androidx.security:security-crypto:1.1.0-alpha06")

    implementation(libs.extended.icon)
    implementation(libs.retrofit)
    implementation(libs.okhttp)
    implementation(libs.okhttp.sse)
    implementation(libs.logging.interceptor)
    implementation(libs.retrofit.serializer)
    implementation(platform("com.google.firebase:firebase-bom:34.8.0"))
    // Stripped firebase-perf and firebase-analytics (require google-services.json)
    implementation("com.google.firebase:firebase-crashlytics")
    implementation("com.google.firebase:firebase-messaging")
    implementation("androidx.localbroadcastmanager:localbroadcastmanager:1.1.0")

    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.4")

    implementation(libs.coil.compose)
    implementation(libs.androidx.graphics.shapes)
}
