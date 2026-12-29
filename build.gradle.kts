import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Properties
import java.util.concurrent.TimeUnit

val versionProps = Properties().apply {
    val file = rootProject.file("version.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

val previaVersionName: String = (versionProps.getProperty("VERSION_NAME") ?: "0.1.0").trim()
val previaVersionCode: Int = (versionProps.getProperty("VERSION_CODE") ?: "1").trim().toIntOrNull() ?: 1
val previaPreReleaseSuffix: String = (versionProps.getProperty("PRE_RELEASE_SUFFIX") ?: "").trim()

val previaGitSha: String = try {
    val proc = ProcessBuilder("git", "rev-parse", "--short", "HEAD")
        .directory(rootProject.projectDir)
        .redirectErrorStream(true)
        .start()
    proc.waitFor(2, TimeUnit.SECONDS)
    proc.inputStream.bufferedReader().readText().trim()
        .takeIf { it.isNotEmpty() && !it.contains(" ") } ?: "nogit"
} catch (_: Exception) {
    "nogit"
}

val previaBuildTimestamp: String = SimpleDateFormat("yyMMddHHmmss", Locale.US).format(Date())
val customBuildId: String? = (
    providers.gradleProperty("previa.buildId").orNull
        ?: System.getenv("PREVIA_BUILD_ID")
    )?.trim()?.takeIf { it.isNotEmpty() }

val previaBuildId: String = customBuildId ?: "b$previaVersionCode-$previaGitSha-$previaBuildTimestamp"

extra["previaVersionName"] = previaVersionName
extra["previaVersionCode"] = previaVersionCode
extra["previaBuildId"] = previaBuildId
extra["previaPreReleaseSuffix"] = previaPreReleaseSuffix

val keystoreFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystoreFile.exists()) {
        keystoreFile.inputStream().use { load(it) }
    }
}
val rawStoreFileFromLines: String? = if (keystoreFile.exists()) {
    keystoreFile.readLines(Charsets.UTF_8)
        .firstOrNull { line ->
            val t = line.trimStart()
            !t.startsWith("#") && !t.startsWith("!") && t.substringBefore('=', "").trim() == "storeFile"
        }
        ?.substringAfter('=', "")
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
} else {
    null
}
val previaKeystoreFile: String? = listOfNotNull(
    System.getenv("ANDROID_KEYSTORE_PATH")?.trim()?.takeIf { it.isNotEmpty() },
    System.getenv("PREVIA_KEYSTORE_PATH")?.trim()?.takeIf { it.isNotEmpty() },
    keystoreProps.getProperty("storeFile")?.trim()?.takeIf { it.isNotEmpty() },
    rawStoreFileFromLines?.replace('\\', '/')?.takeIf { it.isNotEmpty() },
    rawStoreFileFromLines
).firstOrNull { rootProject.file(it).exists() }
val previaKeystorePassword: String? = (
    System.getenv("ANDROID_KEYSTORE_PASSWORD")
        ?: System.getenv("PREVIA_KEYSTORE_PASSWORD")
        ?: keystoreProps.getProperty("storePassword")
    )?.takeIf { it.isNotEmpty() }
val previaKeyAlias: String? = (
    System.getenv("ANDROID_KEY_ALIAS")
        ?: System.getenv("PREVIA_KEY_ALIAS")
        ?: keystoreProps.getProperty("keyAlias")
    )?.trim()?.takeIf { it.isNotEmpty() }
val previaKeyPassword: String? = (
    System.getenv("ANDROID_KEY_PASSWORD")
        ?: System.getenv("PREVIA_KEY_PASSWORD")
        ?: keystoreProps.getProperty("keyPassword")
    )?.takeIf { it.isNotEmpty() }

val previaHasReleaseSigningComputed =
    previaKeystoreFile != null && previaKeystorePassword != null && previaKeyAlias != null && previaKeyPassword != null
if (keystoreFile.exists() && !previaHasReleaseSigningComputed) {
    logger.warn("[PreviaApp] keystore.properties existe pero falta storeFile válido, alias o contraseñas; usando respaldo temporal si aplica.")
}

extra["previaHasReleaseSigning"] = previaHasReleaseSigningComputed
extra["previaKeystoreFile"] = previaKeystoreFile ?: ""
extra["previaKeystorePassword"] = previaKeystorePassword ?: ""
extra["previaKeyAlias"] = previaKeyAlias ?: ""
extra["previaKeyPassword"] = previaKeyPassword ?: ""

extra["formatPreviaApkFileName"] = { appSlug: String, appVersion: String, abi: String?, buildTypeName: String ->
    val suffix = if (buildTypeName == "release") "" else "-$buildTypeName"
    if (abi.isNullOrBlank()) {
        "$appSlug-$appVersion$suffix.apk"
    } else {
        "$appSlug-$appVersion-$abi$suffix.apk"
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.compose.compiler) apply false
}
