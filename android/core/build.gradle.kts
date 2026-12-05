// Pure Kotlin: everything about fetching and understanding the data (weather, propagation,
// news). No Android code, so it can be unit-tested on any computer.
plugins {
    id("org.jetbrains.kotlin.jvm")
}

// Target Java 17 (what Android uses) with whatever JDK runs the build.
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    // Android has org.json built in; tests on a computer need a copy.
    compileOnly("org.json:json:20240303")
    testImplementation("org.json:json:20240303")
    testImplementation(kotlin("test"))
}

tasks.test { useJUnitPlatform() }
