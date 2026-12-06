plugins { id("com.android.library") }

android {
    namespace = "com.afige.glassdeps"
    compileSdk = 35
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    // 显式使用 -android 变体（KMP 根坐标的 aar 是空壳）
    implementation("androidx.compose.runtime:runtime-android:1.13.0")
    implementation("androidx.compose.runtime:runtime-saveable-android:1.13.0")
    implementation("androidx.compose.ui:ui-android:1.13.0")
    implementation("androidx.compose.ui:ui-graphics-android:1.13.0")
    implementation("androidx.compose.ui:ui-text-android:1.13.0")
    implementation("androidx.compose.ui:ui-unit-android:1.13.0")
    implementation("androidx.compose.ui:ui-geometry-android:1.13.0")
    implementation("androidx.compose.ui:ui-util-android:1.13.0")
    implementation("androidx.compose.foundation:foundation-android:1.13.0")
    implementation("androidx.compose.foundation:foundation-layout-android:1.13.0")
    implementation("androidx.compose.animation:animation-android:1.13.0")
    implementation("androidx.compose.animation:animation-core-android:1.13.0")
    implementation("androidx.compose.runtime:runtime:1.13.0")
    implementation("androidx.compose.runtime:runtime-saveable:1.13.0")
    implementation("androidx.compose.ui:ui:1.13.0")
    implementation("androidx.compose.ui:ui-graphics:1.13.0")
    implementation("androidx.compose.ui:ui-text:1.13.0")
    implementation("androidx.compose.ui:ui-unit:1.13.0")
    implementation("androidx.compose.ui:ui-geometry:1.13.0")
    implementation("androidx.compose.ui:ui-util:1.13.0")
    implementation("androidx.compose.foundation:foundation:1.13.0")
    implementation("androidx.compose.foundation:foundation-layout:1.13.0")
    implementation("androidx.compose.animation:animation:1.13.0")
    implementation("androidx.compose.animation:animation-core:1.13.0")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("io.github.kyant0:shapes:1.2.1")
}

// 把 runtimeClasspath 里的 aar/jar 统一导出成 jar，供手工 d8 使用
val dumpJars by tasks.registering {
    doLast {
        val cfg = configurations.getByName("releaseRuntimeClasspath")
        val outDir = File(rootDir, "raw-artifacts").apply { mkdirs() }
        cfg.files.forEach { f ->
            if (f.name.endsWith(".aar") || f.name.endsWith(".jar")) {
                f.copyTo(File(outDir, f.name), overwrite = true)
            }
        }
        println("artifacts: " + outDir.listFiles()?.size)
    }
}
