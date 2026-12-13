plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}
android {
    namespace = "com.fixora.app"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.fixora.app" // PROVISIONAL; owner confirmation before first release
        minSdk = 26
        targetSdk = 36
        versionCode = 3
        versionName = "0.3.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildTypes {
        debug { applicationIdSuffix = ".debug"; versionNameSuffix = "-debug" }
        release { isMinifyEnabled = false } // unsigned; no production signing configured
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    buildFeatures { compose = true; buildConfig = true }
    sourceSets.getByName("androidTest").assets.srcDir("$projectDir/schemas")
    lint { abortOnError = true; checkReleaseBuilds = true }
}
kotlin { jvmToolchain(17) }
ksp { arg("room.schemaLocation", "$projectDir/schemas") }
dependencies {
    implementation(libs.core.ktx)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.viewmodel.ktx)
    implementation(libs.navigation.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.preview)
    implementation(libs.compose.material)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.datastore)
    implementation(libs.coroutines)
    // Pinned, official AndroidX; preview only, no image/video capture.
    implementation("androidx.camera:camera-camera2:1.5.3")
    implementation("androidx.camera:camera-lifecycle:1.5.3")
    implementation("androidx.camera:camera-view:1.5.3")
    implementation("androidx.biometric:biometric:1.1.0")
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.runner)
    debugImplementation(libs.compose.tooling)
    // FoundationTest launches MainActivity directly; no test-only activity in the APK.
}

// Limit the Guava override to the Room/KSP host processor classpaths.
configurations.configureEach {
    if (name.startsWith("ksp", ignoreCase = true) && name.endsWith("ProcessorClasspath", ignoreCase = true)) {
        resolutionStrategy.eachDependency {
            if (requested.group == "com.google.guava" && requested.name == "guava") {
                useVersion("33.7.2-jre")
                because("GHSA-xxph-c9ww-hj94")
            }
        }
    }
}

// CI only: export the actual selected versions, not the version catalog's requests.
// Resolve explicitly named classpaths; never report success on a missing/unresolved one.
tasks.register("exportDependencyInventory") {
    val report = rootProject.layout.projectDirectory.file("dependency-inventory.tsv").asFile
    outputs.file(report)
    outputs.upToDateWhen { false }
    doLast {
        val names = listOf("debugCompileClasspath", "releaseCompileClasspath", "debugRuntimeClasspath", "releaseRuntimeClasspath", "debugUnitTestRuntimeClasspath", "debugAndroidTestRuntimeClasspath")
        val rows = sortedSetOf<String>()
        fun collect(label: String, configuration: org.gradle.api.artifacts.Configuration, required: Boolean) {
            check(configuration.isCanBeResolved) { "Cannot resolve $label" }
            val result = configuration.incoming.resolutionResult
            check(result.allDependencies.none { it is org.gradle.api.artifacts.result.UnresolvedDependencyResult }) { "Unresolved dependencies: $label" }
            val components = result.allComponents.mapNotNull { it.id as? org.gradle.api.artifacts.component.ModuleComponentIdentifier }
            check(!required || components.isNotEmpty()) { "Empty dependency classpath: $label" }
            components.forEach { rows.add(listOf(label, it.group, it.module, it.version).joinToString("\t")) }
        }
        names.forEach { collect(it, project.configurations.getByName(it), true) }
        collect("rootBuildscript", rootProject.buildscript.configurations.getByName("classpath"), false)
        collect("appBuildscript", project.buildscript.configurations.getByName("classpath"), false)
        val processorConfigurations = project.configurations.filter { it.isCanBeResolved && it.name.startsWith("ksp", ignoreCase = true) && it.name.endsWith("ProcessorClasspath", ignoreCase = true) }
        processorConfigurations.forEach { collect(it.name, it, false) }
        report.writeText(rows.joinToString("\n", postfix = "\n"))
    }
}

// Both variants export to the same Room schema directory. Never let release KSP
// read a JSON file while debug KSP is writing it (Run #22).
tasks.matching { it.name == "kspReleaseKotlin" }.configureEach {
    mustRunAfter("kspDebugKotlin")
}
