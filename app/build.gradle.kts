plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
}

android {
  namespace = "com.sunami.supersearch"
  compileSdk = 36

  defaultConfig {
    applicationId = "com.sunami.supersearch"
    minSdk = 28
    targetSdk = 36
    versionCode = 5
    versionName = "1.4.0"
  }

  flavorDimensions += "mlkit"
  productFlavors {
    create("bundled") {
      dimension = "mlkit"
      isDefault = true
    }
    create("gms") {
      dimension = "mlkit"
    }
  }

  val releaseStoreFile = System.getenv("SSS_KEYSTORE_PATH")
    ?.takeIf { it.isNotBlank() }
    ?.let(::file)
    ?.takeIf { it.isFile }
  val releaseStorePassword = System.getenv("SSS_KEYSTORE_PASSWORD")?.takeIf { it.isNotBlank() }
  val releaseKeyAlias = System.getenv("SSS_KEY_ALIAS")?.takeIf { it.isNotBlank() }
  val releaseKeyPassword = System.getenv("SSS_KEY_PASSWORD")?.takeIf { it.isNotBlank() }

  val releaseSigningConfig = if (
    releaseStoreFile != null &&
    releaseStorePassword != null &&
    releaseKeyAlias != null &&
    releaseKeyPassword != null
  ) {
    signingConfigs.create("release") {
      storeFile = releaseStoreFile
      storePassword = releaseStorePassword
      keyAlias = releaseKeyAlias
      keyPassword = releaseKeyPassword
      enableV1Signing = true
      enableV2Signing = true
      enableV3Signing = true
    }
  } else {
    null
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      signingConfig = releaseSigningConfig ?: signingConfigs.getByName("debug")
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }

  splits {
    abi {
      isEnable = true
      reset()
      include("arm64-v8a", "x86_64")
      isUniversalApk = false
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  buildFeatures {
    compose = true
    aidl = false
    buildConfig = true
    shaders = false
  }

  androidResources {
    localeFilters += listOf("zh", "zh-rCN", "zh-rHK", "zh-rTW", "en", "ja", "ko", "ru")
  }

  packaging {
    dex {
      useLegacyPackaging = true
    }
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
      excludes += "/META-INF/**/LICENSE*"
      excludes += "/META-INF/*.version"
      excludes += "/kotlin/**"
      excludes += "/DebugProbesKt.bin"
      excludes += "/pinyindb/pinyin_gwoyeu_mapping.xml"
      excludes += "/pinyindb/pinyin_mapping.xml"
    }
  }
}

kotlin {
  jvmToolchain(17)
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.browser)
  implementation(libs.androidx.profileinstaller)

  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  debugImplementation(libs.androidx.compose.ui.tooling)
  debugImplementation(libs.androidx.compose.ui.test.manifest)

  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.serialization.json)

  implementation(libs.pinyin4j)
  implementation(libs.exp4j)

  "bundledImplementation"(libs.mlkit.text.recognition.chinese.bundled)
  "bundledImplementation"(libs.mlkit.barcode.scanning.bundled)
  "gmsImplementation"(libs.mlkit.text.recognition.chinese.gms)
  "gmsImplementation"(libs.mlkit.barcode.scanning.gms)

  implementation(libs.androidx.camera.core)
  implementation(libs.androidx.camera.camera2)
  implementation(libs.androidx.camera.lifecycle)
  implementation(libs.androidx.camera.view)

  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
