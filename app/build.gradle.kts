plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

android {
    namespace = "app.yal.fit"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.yal.fit"
        minSdk = 31
        targetSdk = 35
        versionCode = 2
        versionName = "1.1.0"
    }

    // A release keystore comes from the environment when it exists (CI secrets);
    // otherwise the APK is signed with the debug key so it still installs.
    val releaseKeystore = System.getenv("YAL_KEYSTORE")?.let { file(it) }

    signingConfigs {
        if (releaseKeystore != null && releaseKeystore.exists()) {
            create("release") {
                storeFile = releaseKeystore
                storePassword = System.getenv("YAL_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("YAL_KEY_ALIAS") ?: "yal"
                keyPassword = System.getenv("YAL_KEY_PASSWORD") ?: System.getenv("YAL_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
                ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        // Version shown in-app (Profile/Method) and sent in the food-search
        // user-agent comes from the generated BuildConfig, never hard-coded.
        buildConfig = true
    }

    // Room schema export (files are checked into the repo under schemas/).
    room {
        schemaDirectory("$projectDir/schemas")
    }

    // The 3D assets (289 MB of clips, rigs and equipment) deflate about 3x, so
    // they are packed into the zip like everything else instead of being stored
    // raw. The player reads them with AssetManager.open(...).readBytes(), which
    // inflates fine; the cost is a few milliseconds when a clip is loaded.

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        // Robolectric tests (Room persistence) run against the real
        // Android framework; they need the merged resources/manifest.
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation(project(":player"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.health.connect)
    implementation(libs.camera.core)
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.view)
    implementation(libs.mlkit.barcode)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}
