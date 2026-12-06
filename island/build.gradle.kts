plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

android {
    namespace = "com.afige.island"
    compileSdk = 37
    defaultConfig {
        applicationId = "com.afige.island"
        minSdk = 26
        targetSdk = 37
        versionCode = 444
        versionName = "3.3.12"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
    signingConfigs {
        create("afige") {
            storeFile = file("/root/apkbuilder/island/debug.keystore")
            storePassword = "android"
            keyAlias = "afigeisland"
            keyPassword = "android"
            enableV1Signing = true
            enableV2Signing = true
        }
    }
    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("afige")
        }
    }
    lint { abortOnError = false }
}

dependencies {
    implementation(project(":backdrop"))
    implementation("io.github.kyant0:shapes:1.2.1")
    implementation("top.yukonga.miuix.kmp:miuix-android:0.7.2")
    implementation("androidx.compose.runtime:runtime-android:1.12.0")
    implementation("androidx.compose.ui:ui-android:1.12.0")
    implementation("androidx.compose.ui:ui-graphics-android:1.12.0")
    implementation("androidx.compose.ui:ui-unit-android:1.12.0")
    implementation("androidx.compose.foundation:foundation-android:1.12.0")
    implementation("androidx.compose.foundation:foundation-layout-android:1.12.0")
    implementation("androidx.activity:activity-compose:1.12.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation(fileTree(mapOf("dir" to "/root/apkbuilder/island/dl", "include" to listOf("shizuku*.jar", "provider*.jar", "aidl*.jar", "shared*.jar", "annotation*.jar"))))
}
