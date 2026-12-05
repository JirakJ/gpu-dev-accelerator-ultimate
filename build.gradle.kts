import java.util.Properties

plugins {
    id("java")
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.intellij.platform)
    alias(libs.plugins.detekt)
}

group = providers.gradleProperty("pluginGroup").get()
version = providers.gradleProperty("pluginVersion").get()

kotlin {
    jvmToolchain(providers.gradleProperty("javaVersion").get().toInt())
    compilerOptions {
        // The IDE supplies the Kotlin stdlib at runtime; 2025.3 (pluginSinceBuild) bundles Kotlin 2.2.
        // A newer compiler is still needed to read the metadata of newer IDEs (e.g. a local 2026.x).
        apiVersion.set(org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_2_2)
        languageVersion.set(org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_2_2)
    }
}

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

// Optional local IDE for development (local.properties is git-ignored), e.g.
//   platformLocalPath=/home/me/Application/pycharm
// CI and release builds leave it unset and compile against platformVersion — the minimum supported
// IDE — so APIs newer than pluginSinceBuild are caught at compile time.
val platformLocalPath: String? = providers.gradleProperty("platformLocalPath").orNull
    ?: file("local.properties").takeIf { it.exists() }?.let { f ->
        Properties().apply { f.inputStream().use { load(it) } }.getProperty("platformLocalPath")
    }

dependencies {
    intellijPlatform {
        if (platformLocalPath != null) {
            local(platformLocalPath)
        } else {
            create(
                providers.gradleProperty("platformType"),
                providers.gradleProperty("platformVersion"),
            )
        }
        pluginVerifier()
        zipSigner()
    }

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.api)
    testRuntimeOnly(libs.junit.engine)
    testRuntimeOnly(libs.junit.launcher) // Gradle 9 no longer provides it
    testImplementation(libs.mockk)
}

// Exclude IDE-provided libraries from plugin distribution
configurations {
    runtimeClasspath {
        exclude(group = "org.jetbrains.kotlin")
        exclude(group = "org.jetbrains", module = "annotations")
    }
}

intellijPlatform {
    buildSearchableOptions = false

    pluginConfiguration {
        // id and name come from plugin.xml (com.jakubjirak.gpudev.ultimate) — never derive them from pluginGroup.
        version = providers.gradleProperty("pluginVersion")

        ideaVersion {
            sinceBuild = providers.gradleProperty("pluginSinceBuild")
            untilBuild = provider { null }
        }
    }

    pluginVerification {
        ides {
            create("IU", "2025.3")
            create("PY", "2025.3")
            create("IU", "2026.3")
        }
    }

    signing {
        // Configure via environment variables:
        // ORG_GRADLE_PROJECT_signCertificateChain
        // ORG_GRADLE_PROJECT_signPrivateKey
        // ORG_GRADLE_PROJECT_signPassword
    }

    publishing {
        token = providers.environmentVariable("PLUGIN_TOKEN")
    }
}

tasks {
    test {
        useJUnitPlatform()
    }

    wrapper {
        gradleVersion = "9.7.0"
    }
}

detekt {
    config.setFrom(files("detekt.yml"))
    buildUponDefaultConfig = true
    // Only the hand-written CLikeLexer state machine is baselined (complexity of its scanning
    // functions); splitting it is a risky refactor of a heavily tested lexer.
    baseline = file("detekt-baseline.xml")
}
