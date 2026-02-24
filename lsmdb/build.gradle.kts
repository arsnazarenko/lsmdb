plugins {
    `java-library`
    id("net.ltgt.errorprone") version "5.0.0"
    id("net.ltgt.nullaway") version "3.0.0"
    id("com.diffplug.spotless") version "8.2.1"
}

import net.ltgt.gradle.errorprone.errorprone

repositories {
    mavenCentral()
}


repositories {
    mavenCentral()
}


dependencies {
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")


    compileOnly("org.jspecify:jspecify:1.0.0")
    errorprone("com.google.errorprone:error_prone_core:2.47.0")
    errorprone("com.uber.nullaway:nullaway:0.13.1")
}

nullaway {
    annotatedPackages = listOf("org.itmo.lsmdb")
    jspecifyMode = true
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}


spotless {
    java {
        importOrder()
        removeUnusedImports()
        trimTrailingWhitespace()
        formatAnnotations()
        endWithNewline()
    }
}

tasks.named<Test>("test") {
    useJUnitPlatform()
}

tasks.withType<JavaCompile>().configureEach {
    options.errorprone {
        disableWarningsInGeneratedCode = true
        error("NullAway")
    }
}

tasks.named<JavaCompile>("compileTestJava").configure {
    options.errorprone.enabled.set(false)
}

