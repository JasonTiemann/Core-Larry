import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Pure Kotlin/JVM module. No Android imports allowed here.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    api(project(":core:model"))
    implementation(libs.hipparchus.stat)

    testImplementation(libs.junit5.api)
    testRuntimeOnly(libs.junit5.engine)
    testImplementation(libs.kotest.assertions)
}

tasks.test {
    useJUnitPlatform()
}
