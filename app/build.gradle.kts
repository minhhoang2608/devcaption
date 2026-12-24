import com.android.build.api.artifact.SingleArtifact

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.android)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.ksp)
  alias(libs.plugins.androidx.room)
}

room { schemaDirectory("$projectDir/schemas") }

android {
  namespace = "io.github.minhhoang2608.devcaption"
  compileSdk = 35

  // Short commit of the build, shown in Cài đặt. Empty when git is not available.
  val gitSha =
    runCatching {
        providers
          .exec {
            commandLine("git", "rev-parse", "--short=7", "HEAD")
            isIgnoreExitValue = true
          }
          .standardOutput
          .asText
          .get()
          .trim()
      }
      .getOrDefault("")
      .takeIf { it.matches(Regex("[0-9a-f]{7}")) }
      ?: System.getenv("GITHUB_SHA")?.take(7)?.takeIf { it.matches(Regex("[0-9a-f]{7}")) }
      ?: ""

  defaultConfig {
    applicationId = "io.github.minhhoang2608.devcaption"
    minSdk = 26
    targetSdk = 35
    versionCode = 8
    versionName = "1.0.0-rc.7"
    // E2E build: fake engines, no network. Never put keys here.
    buildConfigField("boolean", "E2E", (findProperty("e2e") == "true").toString())
    buildConfigField("String", "GIT_SHA", "\"$gitSha\"")
  }

  // Fixed, public debug key, so APKs from different CI runs install over each other. It signs the
  // debug build and, until the owner adds a real keystore, the release build too (#341). An APK
  // signed with it is not an official release signature. Real release signing stays out of git.
  signingConfigs {
    getByName("debug") {
      storeFile = file("debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    debug { signingConfig = signingConfigs.getByName("debug") }
    release {
      // Not debuggable, so Compose runs at release speed. R8 stays off until the release APK has
      // had an E2E run (#341).
      signingConfig = signingConfigs.getByName("debug")
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  testOptions { unitTests.isIncludeAndroidResources = true }

  buildFeatures {
    compose = true
    buildConfig = true
  }

  testOptions { unitTests.isIncludeAndroidResources = true }

  // Room schema JSON as debug assets (Robolectric merges them) so MigrationTestHelper finds it.
  sourceSets["debug"].assets.srcDir("$projectDir/schemas")
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.core.splashscreen)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.okhttp)

  implementation(libs.androidx.room.runtime)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.mlkit.translate)
  implementation(libs.mlkit.text.recognition)
  implementation(libs.androidx.exifinterface)
  ksp(libs.androidx.room.compiler)

  testImplementation(libs.junit.jupiter)
  testImplementation(libs.okhttp.mockwebserver)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.turbine)
  testImplementation(libs.junit4)
  testImplementation(libs.robolectric)
  testImplementation(libs.androidx.room.testing)
  testImplementation(libs.androidx.test.core)
  testRuntimeOnly(libs.junit.vintage.engine)
  testRuntimeOnly(libs.junit.platform.launcher)
}

// Robolectric's Android runtimes come through Gradle, which retries and caches them. Robolectric's
// own download from Maven Central fails often on CI runners, so tests run with robolectric.offline.
// SDK 34 is the @Config sdk of most tests, 35 the targetSdk default. Add a jar for another SDK.
// One configuration per SDK: in a single one Gradle would keep only the newest version.
val robolectricSdk34 by configurations.creating { isTransitive = false }
val robolectricSdk35 by configurations.creating { isTransitive = false }

dependencies {
  robolectricSdk34(libs.robolectric.android.all34)
  robolectricSdk35(libs.robolectric.android.all35)
}

val robolectricDepsDir = layout.buildDirectory.dir("robolectric-deps")
val copyRobolectricDeps =
  tasks.register<Sync>("copyRobolectricDeps") {
    from(robolectricSdk34, robolectricSdk35)
    into(robolectricDepsDir)
  }

tasks.withType<Test>().configureEach {
  useJUnitPlatform { excludeTags("golden") }
  dependsOn(copyRobolectricDeps)
  systemProperty("robolectric.offline", "true")
  systemProperty("robolectric.dependency.dir", robolectricDepsDir.get().asFile.absolutePath)
  systemProperty("repo.root", rootProject.projectDir.absolutePath)
  systemProperty("e2e", (findProperty("e2e") == "true").toString())
  systemProperty("debug.keystore", file("debug.keystore").absolutePath)
}

// Golden fixtures (tests/golden, read-only). The JUnit 5 runner is GoldenTest (tag `golden`): one
// dynamic test per JSON file, skipped until the domain handler is registered in GoldenHandlers.
val goldenTest =
  tasks.register<Test>("goldenTest") {
    group = "verification"
    description = "Runs the golden fixtures in tests/golden."
    val unitTest = tasks.named<Test>("testDebugUnitTest")
    dependsOn(unitTest)
    testClassesDirs = files(unitTest.map { it.testClassesDirs })
    classpath = files(unitTest.map { it.classpath })
    useJUnitPlatform {
      excludeTags.clear()
      includeTags("golden")
    }
    systemProperty("golden.dir", rootProject.file("tests/golden").absolutePath)
    filter { isFailOnNoMatchingTests = false }
  }

// AC3: the merged manifest declares exactly the allowed permissions and no
// analytics / Firebase / ads dependency is on the runtime classpath.
val expectedPermissions =
  setOf(
    "android.permission.RECORD_AUDIO",
    "android.permission.INTERNET",
    "android.permission.ACCESS_NETWORK_STATE",
    "android.permission.FOREGROUND_SERVICE",
    "android.permission.FOREGROUND_SERVICE_MICROPHONE",
    "android.permission.POST_NOTIFICATIONS",
    "android.permission.WAKE_LOCK",
  )
// ML Kit Translate pulls these four Firebase infrastructure artifacts (JSON encoders, component
// registry, annotations). They contain no analytics or network code; everything else stays banned.
val allowedTransitiveDependencies =
  setOf(
    "com.google.firebase:firebase-encoders",
    "com.google.firebase:firebase-encoders-json",
    "com.google.firebase:firebase-components",
    "com.google.firebase:firebase-annotations",
  )
val bannedDependencies =
  listOf(
    Regex("com\\.google\\.firebase:.*"),
    Regex("com\\.google\\.android\\.gms:play-services-(ads|analytics|measurement).*"),
    Regex("com\\.google\\.android\\.gms\\.ads:.*"),
    Regex(".*(crashlytics|analytics).*"),
  )

androidComponents {
  onVariants(selector().withName("debug")) { variant ->
    val runtimeModules =
      variant.runtimeConfiguration.incoming.resolutionResult.rootComponent.map { root ->
        val seen = mutableSetOf<String>()
        fun walk(component: org.gradle.api.artifacts.result.ResolvedComponentResult) {
          val id = component.moduleVersion?.let { "${it.group}:${it.name}" }
          if (id != null && seen.add(id)) {
            component.dependencies
              .filterIsInstance<org.gradle.api.artifacts.result.ResolvedDependencyResult>()
              .forEach { walk(it.selected) }
          }
        }
        walk(root)
        seen.toList()
      }
    val verify =
      tasks.register("verifyManifestPermissions") {
        group = "verification"
        description = "Fails if the merged manifest permissions or dependencies are not allowed."
        val manifest = variant.artifacts.get(SingleArtifact.MERGED_MANIFEST)
        inputs.file(manifest)
        inputs.property("modules", runtimeModules)
        doLast {
          val text = manifest.get().asFile.readText()
          val found =
            Regex("<uses-permission[^>]*android:name=\"([^\"]+)\"")
              .findAll(text)
              .map { it.groupValues[1] }
              .toSet()
          check(found == expectedPermissions) {
            "Merged manifest permissions differ. Missing: ${expectedPermissions - found}, unexpected: ${found - expectedPermissions}"
          }
          val banned =
            runtimeModules.get().filter { id ->
              id !in allowedTransitiveDependencies && bannedDependencies.any { it.matches(id) }
            }
          check(banned.isEmpty()) { "Banned analytics/Firebase/ads dependencies: $banned" }
        }
      }
    val verifySigning =
      tasks.register("verifyDebugSigning") {
        group = "verification"
        description =
          "Fails if the debug build is not signed with the committed app/debug.keystore."
        val expected = file("debug.keystore")
        val configured = android.buildTypes.getByName("debug").signingConfig?.storeFile
        doLast {
          check(configured?.canonicalFile == expected.canonicalFile) {
            "Debug signing must use the committed ${expected.path}, found: $configured"
          }
        }
      }
    tasks
      .matching { it.name == "testDebugUnitTest" || it.name == "lintDebug" }
      .configureEach { dependsOn(verify, verifySigning) }
  }
}
