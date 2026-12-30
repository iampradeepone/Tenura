plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.tenura.app"
    compileSdk = 35

    defaultConfig {
        // The hosted "tap to pay" page for WhatsApp reminders (see paylink/README.md). Blank = no link in messages.
        val payLinkBase = (project.findProperty("tenura.payLinkBase") as String?).orEmpty().trim()
        buildConfigField("String", "PAY_LINK_BASE", "\"" + payLinkBase.replace("\"", "") + "\"")
        applicationId = "com.tenura.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 56
        versionName = "4.4.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    val releaseKeystore = providers.environmentVariable("TENURA_RELEASE_KEYSTORE").orNull
    val releasePasswordFile = providers.environmentVariable("TENURA_RELEASE_PASSWORD_FILE").orNull
    // Defaults to "tenura-release"; set TENURA_RELEASE_KEY_ALIAS to sign with an existing key under another alias.
    val releaseKeyAlias = providers.environmentVariable("TENURA_RELEASE_KEY_ALIAS").orNull ?: "tenura-release"
    check((releaseKeystore == null) == (releasePasswordFile == null)) {
        "Set TENURA_RELEASE_KEYSTORE and TENURA_RELEASE_PASSWORD_FILE together."
    }
    val releaseSigning = releaseKeystore?.let { keystore ->
        signingConfigs.create("production") {
            storeFile = file(keystore)
            storeType = "PKCS12"
            storePassword = file(requireNotNull(releasePasswordFile)).readText().trim()
            keyAlias = releaseKeyAlias
            keyPassword = storePassword
        }
    }

    buildTypes {
        release {
            signingConfig = releaseSigning
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
        buildConfig = true
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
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
    implementation(libs.androidx.material.icons.core)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.kotlinx.coroutines.android)
    // QR codes for UPI payment requests (pure Java, no Google Play services needed)
    implementation(libs.zxing.core)
    // Reads camera photo orientation so ID proofs and agreements are stored upright
    implementation(libs.androidx.exifinterface)
    // Google sign-in consent for the Drive "app data" folder, so backups can be uploaded, verified and restored.
    // Drive itself is called over plain HTTPS (no large Google API client library).
    implementation(libs.play.services.auth)
    // Installs the baseline profile (src/main/baseline-prof.txt) even when the APK isn't from the Play Store,
    // so release builds start faster and the first scroll / transition doesn't stutter.
    implementation(libs.androidx.profileinstaller)

    testImplementation(libs.junit)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}
