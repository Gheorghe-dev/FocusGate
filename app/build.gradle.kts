import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// ---------------------------------------------------------------------------
// Production signing key
//
// The key lives outside of version control. Its credentials are read from
// `keystore.properties` in the project root, which `tools/setup-release-signing.ps1`
// creates together with the key itself.
// ---------------------------------------------------------------------------

val keystoreProperties = Properties()
val keystorePropertiesFile = rootProject.file("keystore.properties")
if (keystorePropertiesFile.exists()) {
    keystorePropertiesFile.inputStream().use { keystoreProperties.load(it) }
}

fun secret(name: String, property: String): String? =
    keystoreProperties.getProperty(name)?.takeIf { it.isNotBlank() }
        ?: (project.findProperty(property) as String?)?.takeIf { it.isNotBlank() }
        ?: System.getenv(property)?.takeIf { it.isNotBlank() }

val releaseStoreFilePath = secret("storeFile", "FOCUSGATE_STORE_FILE") ?: "focusgate-release.jks"
val releaseStoreFile = rootProject.file(releaseStoreFilePath)
val releaseStorePassword = secret("storePassword", "FOCUSGATE_STORE_PASSWORD")
val releaseKeyPassword = secret("keyPassword", "FOCUSGATE_KEY_PASSWORD")
val releaseKeyAlias = secret("keyAlias", "FOCUSGATE_KEY_ALIAS") ?: "focusgate"
val hasProductionKey =
    releaseStoreFile.exists() && releaseStorePassword != null && releaseKeyPassword != null

android {
    namespace = "com.focusgate"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.focusgate"
        minSdk = 26
        // Android 16. The Play Store requires new apps and updates to target the
        // current API level, so this is the level a production release has to use.
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "com.focusgate.FocusGateTestRunner"
        vectorDrawables.useSupportLibrary = true

        // Room schema export for migration review
        ksp {
            arg("room.schemaLocation", "$projectDir/schemas")
            arg("room.incremental", "true")
        }
    }

    signingConfigs {
        if (hasProductionKey) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                // v2 is understood by every device that can install this application
                // (minSdk 26), v3 adds the proof of rotation that a published key
                // needs when the key has to be replaced one day.
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // Only reached when there is no production keystore. The guard below makes
            // sure that this never happens without an explicit opt-in.
            signingConfig = signingConfigs.findByName("release")
                ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = false
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
            freeCompilerArgs.add("-opt-in=kotlin.RequiresOptIn")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // The exported Room schemas are shipped inside the instrumentation APK so that
    // `MigrationTestHelper` can create a real version 1 database and migrate it.
    sourceSets {
        getByName("androidTest") {
            assets.srcDir("$projectDir/schemas")
        }
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/DEPENDENCIES",
                "/META-INF/LICENSE*",
            )
        }
    }

    // Omit encrypted dependency metadata blocks from release artifacts for cleaner,
    // more reproducible APK/AAB builds (especially for open-source distribution).
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
        checkTestSources = false
    }
}

// A release artifact must never be signed with the Android debug key by accident: the
// Play Store rejects such an upload, and a published debug key would let anybody sign
// an update that installs over the user's app. The release build therefore fails loudly
// instead of quietly producing a debug-signed artifact.
tasks.configureEach {
    if (name == "packageRelease" || name == "signReleaseBundle") {
        doFirst {
            if (!hasProductionKey && project.findProperty("allowDebugSigning") != "true") {
                throw GradleException(
                    "No production signing key is configured, so the release artifact would " +
                        "have to be signed with the Android debug key. Run " +
                        "'pwsh -File tools/setup-release-signing.ps1' to create one, or pass " +
                        "-PallowDebugSigning=true to build a local-only, debug-signed artifact.",
                )
            }
        }
    }

    // Lint analyses the release variant and the release unit test variant. Both tasks
    // migrate the same custom lint jars into the lint cache, and when they run at the
    // same time one of them fails with "the file is being used by another process".
    // Ordering them removes that race without changing what is analysed.
    if (name == "lintAnalyzeReleaseUnitTest") {
        mustRunAfter("lintAnalyzeRelease")
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.service)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.hilt.work)

    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.datastore.preferences)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.junit)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.core.testing)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.room.testing)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.test.uiautomator)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.androidx.work.testing)
    androidTestImplementation(libs.hilt.android.testing)
    kspAndroidTest(libs.hilt.compiler)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
