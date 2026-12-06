plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

android {
    namespace = "com.kyant.backdrop"
    compileSdk = 37
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("androidx.compose.runtime:runtime-android:1.12.0")
    implementation("androidx.compose.ui:ui-android:1.12.0")
    implementation("androidx.compose.ui:ui-graphics-android:1.12.0")
    implementation("androidx.compose.ui:ui-geometry-android:1.12.0")
    implementation("androidx.compose.ui:ui-unit-android:1.12.0")
    implementation("androidx.compose.ui:ui-text-android:1.12.0")
    implementation("androidx.compose.ui:ui-util-android:1.12.0")
    implementation("androidx.compose.foundation:foundation-android:1.12.0")
    implementation("androidx.compose.foundation:foundation-layout-android:1.12.0")
    implementation("androidx.compose.animation:animation-android:1.12.0")
    implementation("androidx.compose.animation:animation-core-android:1.12.0")
    implementation("io.github.kyant0:shapes:1.2.1")
}
