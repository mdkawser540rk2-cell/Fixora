// Security pins apply to build tooling only, not the packaged Android runtime.
buildscript {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
    configurations.configureEach {
        resolutionStrategy.eachDependency {
            val version = when {
                requested.group == "com.google.guava" && requested.name == "guava" -> "33.7.2-jre"
                requested.group == "io.netty" && requested.version?.startsWith("4.1.") == true -> "4.1.142.Final"
                requested.group == "org.bouncycastle" && requested.name in setOf("bcprov-jdk18on", "bcpkix-jdk18on", "bcutil-jdk18on") -> "1.87"
                requested.group == "org.apache.commons" && requested.name == "commons-compress" -> "1.28.0"
                requested.group == "org.bitbucket.b_c" && requested.name == "jose4j" -> "0.9.7"
                requested.group == "org.jdom" && requested.name == "jdom2" -> "2.0.6.1"
                else -> null
            }
            if (version != null) {
                useVersion(version)
                because("Batch 01 OSV build-tool remediation")
            }
        }
    }
    // Also include the D8/R8 override in the audited root buildscript graph.
    dependencies { classpath("com.android.tools:r8:9.1.29") }
}
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}
