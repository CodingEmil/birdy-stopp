plugins {
    id("com.android.application") version "8.13.2"
}

// CI signs with the release key from GitHub secrets; local builds without it fall back to the debug key.
val releaseKeystore: String? = System.getenv("STOPP_KEYSTORE")

// "v1.0" tag builds become "1.0", "v1.1-beta.1" becomes "1.1-beta.1"; branch and local builds are "dev".
val appVersion: String = System.getenv("GITHUB_REF_NAME")
    ?.takeIf { System.getenv("GITHUB_REF_TYPE") == "tag" }?.removePrefix("v") ?: "dev"

android {
    namespace = "dev.birdy.stopp"
    compileSdk = 36

    defaultConfig {
        applicationId = "birdy.stopp" // cannot change any more once the app is in the Play Console
        minSdk = 26
        targetSdk = 36
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toInt() ?: 1 // grows with every CI build, so updates install
        versionName = appVersion
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    signingConfigs {
        if (releaseKeystore != null) create("release") {
            storeFile = file(releaseKeystore)
            storePassword = System.getenv("STOPP_KEYSTORE_PASSWORD")
            keyAlias = "stopp"
            keyPassword = storePassword // PKCS12 keystores use one password for both
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    // English by default, German as a translation; both can be picked per app in Android's settings (13 and newer).
    androidResources.generateLocaleConfig = true

    // Checked by the CI (lintRelease), missing translations included.
    lint {
        warningsAsErrors = true
        disable += setOf("SetTextI18n", "UnusedAttribute", "RtlEnabled", "ViewConstructor",
                "AndroidGradlePluginVersion", "GradleDependency", "NewerVersionAvailable", "OldTargetApi") // updates are not a build error
    }

    // Robolectric runs the app on the JVM and needs the merged resources for that.
    testOptions.unitTests.isIncludeAndroidResources = true
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.16.1") // tests only, nothing of it ships in the APK
}

tasks.withType<Test>().configureEach {
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
