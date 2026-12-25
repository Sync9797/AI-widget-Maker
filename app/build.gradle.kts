import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.sidequest.widgetmaker"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.sidequest.widgetmaker"
        minSdk = 26
        targetSdk = 35
        versionCode = 128
        versionName = "0.58.0"
        // Which commit this is (set by the GitHub build), so the app can tell when a newer build is out.
        buildConfigField("String", "GIT_SHA", "\"${System.getenv("GITHUB_SHA") ?: "dev"}\"")
    }

    signingConfigs {
        // A fixed debug key checked into the repo, so every CI build installs over the previous one.
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug { signingConfig = signingConfigs.getByName("debug") }
        release {
            signingConfig = signingConfigs.getByName("debug")
            // R8: optimizes the libraries (Compose above all), which is most of the app's speed; see proguard-rules.pro.
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    lint { checkReleaseBuilds = false }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests { isIncludeAndroidResources = true }
    }

    packaging {
        resources {
            // The Claude SDK's dependencies (OkHttp, Jackson) ship overlapping license files.
            excludes += setOf(
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE*",
                "META-INF/NOTICE*",
                "META-INF/INDEX.LIST",
                "META-INF/versions/9/previous-compilation-data.bin",
                "/META-INF/{AL2.0,LGPL2.1}",
            )
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")

    // The widgets themselves.
    implementation("androidx.glance:glance-appwidget:1.1.1")

    // Live data: background refresh and HTTP for weather, crypto, traffic, news and events.
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    // Exercise and health: Samsung Health, WHOOP, Google Fit and others share through Health Connect.
    implementation("androidx.health.connect:connect-client:1.1.0-alpha10")

    // Claude, which designs the widgets.
    implementation("com.anthropic:anthropic-java:3.8.0")

    testImplementation("junit:junit:4.13.2")
    // Renders previews on the JVM, to look at designs without a phone.
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

// The Android system jars Robolectric runs the tests on: SDK 34 (most tests) and 35 (the target SDK). Fetched by
// Gradle, so they're cached between builds, instead of downloaded by Robolectric at test time (from Maven
// Central, where a rate-limited download fails every test that draws).
// One configuration each, or Gradle would keep only the newer of the two versions.
val robolectricSdk34: Configuration by configurations.creating
val robolectricSdk35: Configuration by configurations.creating
dependencies {
    robolectricSdk34("org.robolectric:android-all-instrumented:14-robolectric-10818077-i7")
    robolectricSdk35("org.robolectric:android-all-instrumented:15-robolectric-12650502-i7")
}
val robolectricDeps = tasks.register<Sync>("robolectricDeps") {
    from(robolectricSdk34, robolectricSdk35)
    into(layout.buildDirectory.dir("robolectric-deps"))
}

// -PshotsOnly="Title,Title" draws just those starters in StarterShots.
tasks.withType<Test>().configureEach {
    // Robolectric reads its system jars from there and never goes online.
    dependsOn(robolectricDeps)
    systemProperty("robolectric.offline", "true")
    systemProperty("robolectric.dependency.dir", robolectricDeps.get().destinationDir.absolutePath)
    (project.findProperty("shotsOnly") as String?)?.let { systemProperty("shots.only", it) }
    (project.findProperty("shotsSizes") as String?)?.let { systemProperty("shots.sizes", it) }
    (project.findProperty("shotsTheme") as String?)?.let { systemProperty("shots.theme", it) }
    (project.findProperty("shotsDrop") as String?)?.let { systemProperty("shots.drop", it) }
    (project.findProperty("shotsFont") as String?)?.let { systemProperty("shots.font", it) }
    (project.findProperty("shotsShape") as String?)?.let { systemProperty("shots.shape", it) }
    // -PshotsSet="music.title=Song;music.playing=yes" adds or replaces sample values.
    (project.findProperty("shotsSet") as String?)?.let { systemProperty("shots.set", it) }
    // -PshotsHome draws starters through RemoteViews, as the home screen does (HomeShots), into build/homeshots.
    if (project.hasProperty("shotsHome")) systemProperty("shots.home", "1")
    if (project.hasProperty("shotsNight")) systemProperty("shots.night", "1")
    if (project.hasProperty("shotsDump")) systemProperty("shots.dump", "1")
    // -PshotsThemes="expressive,material" draws just those themes.
    (project.findProperty("shotsThemes") as String?)?.let { systemProperty("shots.themes", it) }
    // -PshotsApp draws each section of the app (AppShots).
    if (project.hasProperty("shotsApp")) systemProperty("shots.app", "1")
}
