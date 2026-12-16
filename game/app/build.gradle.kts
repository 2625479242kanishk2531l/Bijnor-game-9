import java.io.FileInputStream
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// ---------------------------------------------------------------------------------------------
// Release signing.
// The key comes from  keystore.properties  (in the project root, NEVER commit it)  or from the
// BIJNOR_* environment variables that the GitHub Actions workflow sets.
// Without a key the release APK/AAB is still built, but UNSIGNED - Play Console rejects that.
// ---------------------------------------------------------------------------------------------
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) FileInputStream(f).use { load(it) }
}

fun signingValue(prop: String, env: String): String? =
    (keystoreProps.getProperty(prop) ?: System.getenv(env))?.trim()?.takeIf { it.isNotEmpty() }

val releaseStoreFile: String? = signingValue("storeFile", "BIJNOR_KEYSTORE_FILE")
val releaseStorePassword: String? = signingValue("storePassword", "BIJNOR_KEYSTORE_PASSWORD")
val releaseKeyAlias: String? = signingValue("keyAlias", "BIJNOR_KEY_ALIAS")
val releaseKeyPassword: String? = signingValue("keyPassword", "BIJNOR_KEY_PASSWORD") ?: releaseStorePassword

val hasReleaseSigning: Boolean =
    releaseStorePassword != null && releaseKeyAlias != null &&
        releaseStoreFile?.let { rootProject.file(it).exists() } == true

if (!hasReleaseSigning) {
    logger.warn(
        "WARNING: no release keystore configured (keystore.properties / BIJNOR_KEYSTORE_* env). " +
            "assembleRelease / bundleRelease will be UNSIGNED. See PLAY_STORE/BUILD_AND_UPLOAD.md."
    )
}

android {
    namespace = "com.sigmex.game"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.sigmex.bijnorbattleroyale"   // same as namespace style: Kotlin package = com.sigmex.game
        minSdk = 24
        targetSdk = 36          // Google Play: new apps and updates must target API 36 (Android 16) since 2026-08-31
        versionCode = 69        // +1 for every upload to Play Console
        versionName = "1.0.42"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false   // plain-Kotlin game, no reflection - kept off so nothing can be stripped by mistake
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // v111 SIZE: only already-compressed formats (jpg / png / mp3) stay uncompressed. bin / json / txt / gun are now
    // deflated inside the APK (houses.bin 18 MB -> ~3 MB, store.json 12 MB -> ~4 MB). assets.open() reads them the same way.
    androidResources {
        noCompress += listOf("jpg", "png", "mp3", "ogg")   // ogg: already compressed, and openFd() (music) needs it stored
    }

    lint {
        abortOnError = false      // lint still runs and reports; a warning must not block the first release build
        checkReleaseBuilds = false // lintVital on assembleRelease / bundleRelease can run out of memory on this big project and fail the build for no real reason
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.gms:play-services-ads:23.6.0")   // v155: AdMob (rewarded video + full-screen ad)
}
