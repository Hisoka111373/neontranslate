import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// La firma se lee de keystore.properties (ignorado por Git) o de variables de
// entorno. Nunca se guardan contraseñas ni la keystore dentro del repositorio.
val keystoreProperties = Properties()
val keystorePropertiesFile = rootProject.file("keystore.properties")
if (keystorePropertiesFile.exists()) {
    keystorePropertiesFile.inputStream().use(keystoreProperties::load)
}

fun signingValue(property: String, environment: String): String? =
    providers.environmentVariable(environment).orNull?.takeIf { it.isNotBlank() }
        ?: keystoreProperties.getProperty(property)?.takeIf { it.isNotBlank() }

val storeFilePath = signingValue("storeFile", "NEON_KEYSTORE_FILE")
val storePasswordValue = signingValue("storePassword", "NEON_STORE_PASSWORD")
val keyAliasValue = signingValue("keyAlias", "NEON_KEY_ALIAS")
val keyPasswordValue = signingValue("keyPassword", "NEON_KEY_PASSWORD")
val hasReleaseSigning = storeFilePath != null &&
    storePasswordValue != null &&
    keyAliasValue != null &&
    keyPasswordValue != null &&
    rootProject.file(storeFilePath).isFile

fun String.asBuildConfigString(): String =
    "\"" + replace("\\", "\\\\").replace("\"", "\\\"") + "\""

val libreTranslateUrl = providers.gradleProperty("neonLibreTranslateUrl").orNull.orEmpty()
val libreTranslateApiKey = providers.gradleProperty("neonLibreTranslateApiKey").orNull.orEmpty()

android {
    namespace = "com.apkscode.neontranslate"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.apkscode.neontranslate"
        minSdk = 28
        targetSdk = 36
        versionCode = 11
        versionName = "1.9.0"

        ndk {
            abiFilters += listOf("arm64-v8a")
        }

        // Servicio opcional de traducción autoalojado (LibreTranslate).
        // Se puede configurar con -PneonLibreTranslateUrl=https://...
        // o con la variable de repositorio LIBRE_TRANSLATE_URL en CI.
        buildConfigField("String", "LIBRE_TRANSLATE_URL", libreTranslateUrl.asBuildConfigString())
        buildConfigField("String", "LIBRE_TRANSLATE_API_KEY", libreTranslateApiKey.asBuildConfigString())
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(storeFilePath!!)
                storePassword = storePasswordValue
                keyAlias = keyAliasValue
                keyPassword = keyPasswordValue
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = if (hasReleaseSigning) signingConfigs.getByName("release") else null
        }
        debug {
            // La clave de release no se usa nunca para debug.
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        jvmToolchain(21)
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    androidResources {
        noCompress += listOf("litertlm")
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/DEPENDENCIES"
            excludes += "/META-INF/INDEX.LIST"
        }
        jniLibs {
            useLegacyPackaging = true
        }
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
        checkReleaseBuilds = true
        disable += setOf("GradleDependency", "NewerVersionAvailable")
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.18.0")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")

    val composeBom = platform("androidx.compose:compose-bom:2025.06.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    implementation("com.google.ai.edge.litertlm:litertlm-android:0.16.1")
    implementation("com.google.mediapipe:tasks-audio:1.3.0")
    implementation("com.google.mlkit:translate:17.0.3")
    implementation("com.google.mlkit:language-id:17.0.6")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("com.google.mlkit:text-recognition-chinese:16.0.1")
    implementation("com.google.mlkit:text-recognition-japanese:16.0.1")
    implementation("com.google.mlkit:text-recognition-korean:16.0.1")
    implementation("com.google.mlkit:text-recognition-devanagari:16.0.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
