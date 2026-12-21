plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// CI passes -PbuildNumber=<run number>; the in-app update check compares it with the latest release.
val buildNumber = (project.findProperty("buildNumber") as String?)?.toIntOrNull() ?: 1
// Optional stable signing key (app/kec.jks + KEC_KEYSTORE_PASS), restored by CI from repository secrets.
val kecKeystore = file("kec.jks")
val kecKeystorePass: String? = System.getenv("KEC_KEYSTORE_PASS")

android {
    namespace = "com.iamhk10.kec"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.iamhk10.kec"
        minSdk = 26
        targetSdk = 35
        versionCode = buildNumber
        versionName = "2.3"
        buildConfigField("int", "BUILD_NUMBER", "$buildNumber")
    }

    signingConfigs {
        if (kecKeystore.exists() && !kecKeystorePass.isNullOrEmpty()) {
            create("kec") {
                storeFile = kecKeystore
                storePassword = kecKeystorePass
                keyAlias = "kec"
                keyPassword = kecKeystorePass
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // A stable key (when configured) lets new builds install over old ones; otherwise the debug key is used.
            signingConfig = signingConfigs.findByName("kec") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    buildFeatures { compose = true; buildConfig = true }

    testOptions { unitTests.isReturnDefaultValues = true }

    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.animation:animation")

    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")

    implementation("androidx.glance:glance-appwidget:1.1.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
