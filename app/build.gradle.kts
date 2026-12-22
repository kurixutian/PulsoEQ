import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val pulsoSigningPropsFile = listOfNotNull(
    System.getenv("PULSO_SIGNING_PROPS")?.let(::file),
    rootProject.file("pulso-signing.properties"),
    rootProject.file("keystore.properties")
).firstOrNull { it.isFile }
val pulsoSigningProps = Properties().apply {
    pulsoSigningPropsFile?.inputStream()?.use(::load)
}
val hasPulsoSigning = pulsoSigningPropsFile != null &&
    pulsoSigningProps.getProperty("storeFile")?.let { file(it).isFile } == true

android {
    namespace = "com.kurixutian.pulso"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.kurixutian.pulso"
        minSdk = 28
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (hasPulsoSigning) {
            create("pulso") {
                storeFile = file(pulsoSigningProps.getProperty("storeFile"))
                storePassword = pulsoSigningProps.getProperty("storePassword")
                keyAlias = pulsoSigningProps.getProperty("keyAlias")
                keyPassword = pulsoSigningProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            if (hasPulsoSigning) signingConfig = signingConfigs.getByName("pulso")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (hasPulsoSigning) signingConfig = signingConfigs.getByName("pulso")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests {
            isReturnDefaultValues = true
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("io.github.kyant0:backdrop:2.0.1")
    implementation("io.github.kyant0:shapes:1.2.1")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.2")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    testImplementation("junit:junit:4.13.2")
}
