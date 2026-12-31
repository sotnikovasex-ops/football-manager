plugins {
    kotlin("jvm") version "2.2.21"
}
group = "com.sotnikovasex.footballmanager"
version = "0.1.0"

repositories {
    mavenCentral()
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

tasks.register<JavaExec>("engineSmokeTest") {
    group = "verification"
    description = "Runs deterministic match-engine invariants without external test libraries."
    dependsOn(tasks.testClasses)
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("com.sotnikovasex.footballmanager.engine.EngineSmokeTestKt")
}
