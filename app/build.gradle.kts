import java.security.MessageDigest
import java.util.Properties
import org.gradle.testing.jacoco.tasks.JacocoReport

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    jacoco
}

jacoco {
    toolVersion = "0.8.13"
}

android {
    namespace = "dev.dashcast.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "dev.dashcast.app"
        minSdk = 33
        targetSdk = 37
        versionCode = 2
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    packaging {
        jniLibs {
            useLegacyPackaging = false
        }
    }

    val keystoreProps = Properties().apply {
        val file = rootProject.file("keystore.properties")
        if (file.isFile) {
            file.inputStream().use(::load)
        }
    }
    val releaseStorePath = System.getenv("DASHCAST_KEYSTORE_PATH")
        ?: keystoreProps.getProperty("storeFile")
    val releaseStorePassword = System.getenv("DASHCAST_KEYSTORE_PASSWORD")
        ?: keystoreProps.getProperty("storePassword")
    val releaseKeyAlias = System.getenv("DASHCAST_KEY_ALIAS")
        ?: keystoreProps.getProperty("keyAlias")
    val releaseKeyPassword = System.getenv("DASHCAST_KEY_PASSWORD")
        ?: keystoreProps.getProperty("keyPassword")
    val hasReleaseSigning = !releaseStorePath.isNullOrBlank() &&
        !releaseStorePassword.isNullOrBlank() &&
        !releaseKeyAlias.isNullOrBlank() &&
        !releaseKeyPassword.isNullOrBlank()

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(releaseStorePath!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            enableUnitTestCoverage = true
            enableAndroidTestCoverage = true
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
    }
}

tasks.withType<Test>().configureEach {
    configure<JacocoTaskExtension> {
        isIncludeNoLocationClasses = true
        excludes = listOf("jdk.internal.*")
    }
}

tasks.register<JacocoReport>("jacocoMergedReport") {
    group = "verification"
    description = "Generates merged JaCoCo HTML and XML coverage reports from unit and instrumented tests."
    dependsOn("compileDebugKotlin", "testDebugUnitTest")
    mustRunAfter("connectedDebugAndroidTest")

    reports {
        xml.required.set(true)
        html.required.set(true)
    }

    val excludes = listOf(
        "**/R.class",
        "**/R$*.class",
        "**/BuildConfig.*",
        "**/Manifest*.*",
        "**/*Test*.*",
        "**/ComposableSingletons*.*"
    )

    val classesDir = fileTree(layout.buildDirectory.dir("intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes")) {
        exclude(excludes)
    }
    val legacyKotlinClassesDir = fileTree(layout.buildDirectory.dir("tmp/kotlin-classes/debug")) {
        exclude(excludes)
    }

    sourceDirectories.setFrom(files("src/main/java"))
    classDirectories.setFrom(files(classesDir, legacyKotlinClassesDir))
    executionData.setFrom(
        fileTree(layout.buildDirectory) {
            include(
                "outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec",
                "outputs/code_coverage/debugAndroidTest/connected/**/*.ec",
                "jacoco/testDebugUnitTest.exec"
            )
        }
    )
}

tasks.register("generateReleaseChecksums") {
    group = "distribution"
    description = "Packages a versioned universal release APK and generates SHA256SUMS.txt."
    dependsOn("assembleRelease")
    doLast {
        val apkDir = layout.buildDirectory.dir("outputs/apk/release").get().asFile
        val sourceApk = apkDir.resolve("app-release.apk").takeIf { it.isFile }
            ?: apkDir.resolve("app-release-unsigned.apk").takeIf { it.isFile }
            ?: error("No release APK found in $apkDir")
        val versionName = android.defaultConfig.versionName ?: "0.0.0"
        val releaseName = if (sourceApk.name.contains("unsigned")) {
            "dashcast-$versionName-universal-unsigned.apk"
        } else {
            "dashcast-$versionName-universal.apk"
        }
        val versionedApk = apkDir.resolve(releaseName)
        sourceApk.copyTo(versionedApk, overwrite = true)

        val digest = MessageDigest.getInstance("SHA-256")
        versionedApk.inputStream().use { input ->
            val buffer = ByteArray(8192)
            var read = input.read(buffer)
            while (read > 0) {
                digest.update(buffer, 0, read)
                read = input.read(buffer)
            }
        }
        val hex = digest.digest().joinToString("") { "%02x".format(it) }
        apkDir.resolve("SHA256SUMS.txt").writeText("$hex  ${versionedApk.name}\n")
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    implementation(libs.androidx.car.app)
    implementation(libs.androidx.car.app.projected)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.webkit)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core.ktx)
    testImplementation(libs.androidx.test.ext.junit.ktx)
    testImplementation(libs.androidx.car.app.testing)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)

    androidTestImplementation(libs.androidx.test.ext.junit.ktx)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
