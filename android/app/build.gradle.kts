import java.net.URI

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jlleitschuh.gradle.ktlint")
}

val ktlintChangedFiles = providers.gradleProperty("ktlintChangedFiles")
    .orNull
    ?.split(',')
    ?.map(String::trim)
    ?.filter(String::isNotEmpty)
    ?.toSet()
val repositoryRootPath = rootProject.projectDir.parentFile.absolutePath.replace('\\', '/')
val ktlintChangedAbsolutePaths = ktlintChangedFiles?.map { "$repositoryRootPath/$it" }?.toSet()

ktlint {
    version.set("1.5.0")
    baseline.set(file("ktlint-baseline.xml"))
    additionalEditorconfig.set(
        mapOf(
            "ktlint_code_style" to "android_studio",
            "ktlint_function_naming_ignore_when_annotated_with" to "Composable",
            "max_line_length" to "140",
            "ij_kotlin_allow_trailing_comma" to "true",
            "ij_kotlin_allow_trailing_comma_on_call_site" to "true",
            "ktlint_standard_property-naming" to "disabled",
        ),
    )
    if (ktlintChangedAbsolutePaths != null) {
        filter {
            exclude { element ->
                val absolutePath = element.file.absolutePath.replace('\\', '/')
                !element.isDirectory && absolutePath !in ktlintChangedAbsolutePaths
            }
        }
    }
}

val releaseRelayUrl = providers.gradleProperty("nextSetTelegramRelayUrl").orElse("").get().trim()
val releaseBotUrl = providers.gradleProperty("nextSetTelegramBotUrl").orElse("").get().trim()
require(releaseRelayUrl.isBlank() == releaseBotUrl.isBlank()) { "Set both Next Set Telegram URLs together." }
if (releaseRelayUrl.isNotBlank()) {
    val relay = URI(releaseRelayUrl)
    require(relay.scheme == "https" && !relay.host.isNullOrBlank() && relay.rawAuthority == relay.host &&
        relay.rawPath.isEmpty() && relay.rawQuery == null && relay.rawFragment == null &&
        !relay.host.equals("reptrack-telegram-relay-staging.iaprotiv3.workers.dev", ignoreCase = true)
    ) { "Set an approved HTTPS relay origin without a trailing slash." }
    require(Regex("https://t[.]me/[A-Za-z0-9_]+").matches(releaseBotUrl) &&
        !releaseBotUrl.equals("https://t.me/RepTrackStagingBot", ignoreCase = true)
    ) { "Set the approved Telegram bot URL." }
}

android {
    namespace = "app.nextset"
    compileSdk = 36
    buildToolsVersion = "36.0.0"
    defaultConfig {
        applicationId = "app.nextset"
        minSdk = 26
        targetSdk = 35
        versionCode = 14
        versionName = "1.0.4"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildTypes {
        debug {
            buildConfigField("String", "TELEGRAM_RELAY_URL", "\"https://reptrack-telegram-relay-staging.iaprotiv3.workers.dev\"")
            buildConfigField("String", "TELEGRAM_BOT_URL", "\"https://t.me/RepTrackStagingBot\"")
        }
        release {
            buildConfigField("String", "TELEGRAM_RELAY_URL", "\"$releaseRelayUrl\"")
            buildConfigField("String", "TELEGRAM_BOT_URL", "\"$releaseBotUrl\"")
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.05.00"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core:1.15.0")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.9.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation(platform("androidx.compose:compose-bom:2025.05.00"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
