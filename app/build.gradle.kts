plugins {
    id("com.android.application")
}

// The release workflow passes the version from the tag, such as 1.2.0, and the signing key.
val releaseVersion: String? = System.getenv("RELEASE_VERSION")
val keystorePath: String? = System.getenv("SIGNING_KEYSTORE")

/** 1.2.3 becomes 10203, so Android sees every newer version as an update. */
fun versionCodeOf(version: String): Int {
    val parts = version.split('.').map { it.toInt() }
    require(parts.size == 3 && parts.drop(1).all { it in 0..99 }) { "Expected a version like 1.2.3, got $version" }
    return parts[0] * 10_000 + parts[1] * 100 + parts[2]
}

android {
    namespace = "app.sangbro"
    compileSdk = 36
    buildToolsVersion = "36.1.0"

    defaultConfig {
        applicationId = "app.sangbro"
        minSdk = 26
        targetSdk = 36
        versionCode = releaseVersion?.let(::versionCodeOf) ?: 2
        versionName = releaseVersion ?: "dev"
    }
    if (keystorePath != null) {
        val release = signingConfigs.create("release") {
            storeFile = file(keystorePath)
            storePassword = System.getenv("SIGNING_PASSWORD")
            keyAlias = "sangbro"
            keyPassword = System.getenv("SIGNING_PASSWORD")
        }
        buildTypes.getByName("release").signingConfig = release
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    // android.jar only contains stubs of org.json for local unit tests.
    testImplementation("org.json:json:20240303")
}
