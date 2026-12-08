import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.detekt)
}

android {
    namespace = "app.pfm.finance"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "app.pfm.finance"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    val debugStorePath = providers.gradleProperty("pfmDebugStore").orNull
    if (debugStorePath != null) {
        signingConfigs.getByName("debug") {
            storeFile = file(debugStorePath)
            storePassword = providers.gradleProperty("pfmDebugStorePassword").get()
            keyAlias = providers.gradleProperty("pfmDebugKeyAlias").get()
            keyPassword = providers.gradleProperty("pfmDebugKeyPassword").get()
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += setOf(
                "META-INF/INDEX.LIST",
                "META-INF/io.netty.versions.properties",
            )
        }
    }

    testOptions {
        unitTests.all {
            it.useTestNG()
        }
    }
}

dependencies {
    implementation(project(":core:util"))
    implementation(libs.core.ktx)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.navigation.compose)
    implementation(libs.coroutines.android)
    implementation(libs.serialization.json)
    implementation(libs.hilt.android)
    implementation(libs.hilt.navigation.compose)
    implementation(libs.hilt.work)
    implementation(libs.work.runtime.ktx)
    ksp(libs.hilt.compiler)
    ksp(libs.androidx.hilt.compiler)
    ksp(libs.kotlin.metadata.jvm)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.vico.compose.m3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.datastore.preferences)
    implementation(libs.kotlinx.datetime)
    implementation(libs.okhttp)
    debugImplementation(libs.ktor.server.core)
    debugImplementation(libs.ktor.server.cio)

    testImplementation(libs.kotlin.test)
    testImplementation(libs.testng)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.room.testing)
    testImplementation(libs.okhttp.mockwebserver)
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(files("$rootDir/config/detekt/detekt.yml"))
}

fun resolveMainVersionName(repoRoot: File): String? {
    val versionRegex = Regex("""versionName\s*=\s*"([^"]+)"""")
    for (ref in listOf("main", "origin/main")) {
        try {
            val process = ProcessBuilder("git", "show", "$ref:app/build.gradle.kts")
                .directory(repoRoot)
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().use { it.readText() }
            if (process.waitFor() == 0) {
                val match = versionRegex.find(output)
                if (match != null) return match.groupValues[1]
            }
        } catch (_: Exception) {
            // Fallback seguro si git no está disponible o el ref no existe.
        }
    }
    return null
}

fun buildPfmApkName(currentVersionName: String, repoRoot: File): String {
    val mainVersionName = resolveMainVersionName(repoRoot)
    val versionChanged = mainVersionName != null && mainVersionName != currentVersionName
    return if (versionChanged) {
        "pfm_ver$currentVersionName.apk"
    } else {
        val dateStamp = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
        "pfm_ver${currentVersionName}_$dateStamp.apk"
    }
}

val currentVersionName = android.defaultConfig.versionName ?: "0.1.0"
val repoRootDir = rootDir

tasks.matching { it.name == "assembleDebug" || it.name == "assembleRelease" }.configureEach {
    val variantName = name.removePrefix("assemble").replaceFirstChar { it.lowercase() }
    val apkOutputDir = layout.buildDirectory.dir("outputs/apk/$variantName")
    val targetApkName = buildPfmApkName(currentVersionName, repoRootDir)
    doLast {
        val dir = apkOutputDir.get().asFile
        if (!dir.exists()) return@doLast
        val apkFiles = dir.listFiles { file ->
            file.isFile && file.extension.equals("apk", ignoreCase = true)
        }?.toList().orEmpty()
        if (apkFiles.isEmpty()) return@doLast

        val preferredNames = listOf("app-$variantName.apk", "app-$variantName-unsigned.apk")
        val sourceApk = preferredNames
            .firstNotNullOfOrNull { preferred -> apkFiles.firstOrNull { it.name == preferred } }
            ?: apkFiles.maxByOrNull { it.lastModified() }
            ?: return@doLast

        val targetApk = File(dir, targetApkName)
        if (sourceApk.canonicalFile != targetApk.canonicalFile) {
            sourceApk.copyTo(targetApk, overwrite = true)
        }
        apkFiles
            .filter { it.canonicalFile != targetApk.canonicalFile }
            .forEach { it.delete() }
        logger.lifecycle("PFM APK generado: ${targetApk.absolutePath}")
    }
}
