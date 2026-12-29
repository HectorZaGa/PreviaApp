plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose.compiler)
}

val previaVersionCode = rootProject.extra["previaVersionCode"] as Int
val previaVersionName = rootProject.extra["previaVersionName"] as String
val previaPreReleaseSuffix = rootProject.extra["previaPreReleaseSuffix"] as String
val previaBuildId = rootProject.extra["previaBuildId"] as String

val workerUrlFile = rootProject.file("worker/worker-url.json")
val relayWsUrlFromWorkerFile: String? = if (workerUrlFile.exists()) {
    Regex(""""wsUrl"\s*:\s*"([^"]+)"""")
        .find(workerUrlFile.readText(Charsets.UTF_8))
        ?.groupValues
        ?.getOrNull(1)
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
} else {
    null
}
val previaRelayWsUrl = (System.getenv("PREVIA_RELAY_WS_URL")?.trim()?.takeIf { it.isNotEmpty() })
    ?: relayWsUrlFromWorkerFile
    ?: "wss://previa-app.hectorzaga96-aef.workers.dev"

android {
    namespace = "com.previa.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.previa.app"
        minSdk = 26
        targetSdk = 35
        versionCode = previaVersionCode
        versionName = previaVersionName

        buildConfigField("String", "BUILD_ID", "\"$previaBuildId\"")
        buildConfigField("String", "BASE_VERSION_NAME", "\"$previaVersionName\"")
        buildConfigField("String", "RELAY_WS_URL", "\"$previaRelayWsUrl\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = true
        }
    }

    val hasReleaseSigning = rootProject.extra["previaHasReleaseSigning"] as Boolean
    val isCiProduction = System.getenv("CI") == "true" && previaPreReleaseSuffix.isEmpty()
    if (hasReleaseSigning) {
        signingConfigs {
            create("release") {
                storeFile = rootProject.file(rootProject.extra["previaKeystoreFile"] as String)
                storePassword = rootProject.extra["previaKeystorePassword"] as String
                keyAlias = rootProject.extra["previaKeyAlias"] as String
                keyPassword = rootProject.extra["previaKeyPassword"] as String
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            } else if (!isCiProduction) {
                // Local/dev release builds sin keystore oficial usan debug.keystore para poder instalarlos
                signingConfig = signingConfigs.getByName("debug")
            }
            if (previaPreReleaseSuffix.isNotEmpty()) versionNameSuffix = "-$previaPreReleaseSuffix"
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = if (previaPreReleaseSuffix.isNotEmpty()) {
                "-$previaPreReleaseSuffix+$previaBuildId"
            } else {
                "+$previaBuildId"
            }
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
}

// Configuración de versión única y nombre de APK (<app>-<version>-<abi>) para cada split ABI
val abiCodes = mapOf("armeabi-v7a" to 1, "arm64-v8a" to 2, "x86_64" to 3)
@Suppress("UNCHECKED_CAST")
val formatPreviaApkFileName = rootProject.extra["formatPreviaApkFileName"] as (String, String, String?, String) -> String
android.applicationVariants.all {
    val variantBuildType = buildType.name
    outputs.map { it as com.android.build.gradle.internal.api.ApkVariantOutputImpl }.forEach { output ->
        val abi = output.getFilter(com.android.build.OutputFile.ABI)
        val abiMultiplier = abiCodes[abi] ?: 0
        output.versionCodeOverride = (android.defaultConfig.versionCode ?: 1) * 10 + abiMultiplier
        output.outputFileName = formatPreviaApkFileName("previa-app", previaVersionName, abi, variantBuildType)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.zxing.core)
    implementation(libs.play.services.code.scanner)
    implementation(libs.play.services.nearby)
    implementation(libs.okhttp)

    debugImplementation(libs.androidx.compose.ui.tooling)
}
