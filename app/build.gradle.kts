import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val appVersionCode = 4
val appVersionName = "0.4.0"

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}
val releaseSigningReady = keystorePropertiesFile.exists()
if (releaseSigningReady) {
    val missingKeys = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
        .filter { keystoreProperties.getProperty(it).isNullOrBlank() }
    require(missingKeys.isEmpty()) {
        "keystore.properties is missing required values: ${missingKeys.joinToString(", ")}"
    }
}

val bundledLanguageAssetsDir = layout.buildDirectory.dir("generated/languageAssets").get().asFile
val syncBundledLanguageAssets = tasks.register<Sync>("syncBundledLanguageAssets") {
    description = "Copies only bundled language packs and templates into generated assets."
    into(bundledLanguageAssetsDir)
    for (locale in listOf("en", "ko")) {
        from(rootProject.file("language-pack/$locale")) {
            into("language-pack/$locale")
        }
    }
}

val bundledContentAssetsDir = layout.buildDirectory.dir("generated/contentAssets").get().asFile
val syncBundledContentAssets = tasks.register<Sync>("syncBundledContentAssets") {
    description = "Copies the bundled content catalogue into generated assets."
    into(bundledContentAssetsDir)
    from(rootProject.file("content/catalog.json")) {
        into("content")
    }
}

android {
    namespace = "com.studioeaglestone.freelift"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.studioeaglestone.freelift"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
    }

    sourceSets {
        getByName("main") {
            // Bundle only the default English and Korean packs with their templates.
            assets.srcDir(bundledLanguageAssetsDir)
            assets.srcDir(bundledContentAssetsDir)
        }
    }

    signingConfigs {
        if (releaseSigningReady) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = false
            if (releaseSigningReady) {
                signingConfig = signingConfigs.getByName("release")
            }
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
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

tasks.named("preBuild").configure { dependsOn(syncBundledLanguageAssets, syncBundledContentAssets) }

tasks.withType<Test>().configureEach {
    systemProperty("languagePackDir", rootProject.file("language-pack").absolutePath)
    systemProperty("contentDir", rootProject.file("content").absolutePath)
    systemProperty("releaseNotesDir", rootProject.file(".change-log").absolutePath)
    systemProperty("appVersionName", appVersionName)
    systemProperty("cucumber.publish.quiet", "true")
}

tasks.register("printVersion") {
    group = "help"
    description = "Prints versionName and versionCode for release automation."
    doLast {
        println("versionName=$appVersionName")
        println("versionCode=$appVersionCode")
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.11.01"))
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    testImplementation("io.cucumber:cucumber-java:7.18.0")
    testImplementation("io.cucumber:cucumber-junit:7.18.0")
    androidTestImplementation(platform("androidx.compose:compose-bom:2025.11.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
}
