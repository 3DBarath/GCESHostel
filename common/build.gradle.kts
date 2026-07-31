plugins {
    kotlin("jvm")
    `java-library`
    kotlin("plugin.serialization") version "2.2.0"
}

group = "com.barath"
java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

dependencies {
    api(libs.kotlinx.serialization.json)
    compileOnly("com.fasterxml.jackson.core:jackson-annotations:2.18.2")
    // Jakarta Validation annotations (used by server's spring-boot-starter-validation at runtime)
    compileOnly("jakarta.validation:jakarta.validation-api:3.1.1")
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll("-Xjsr305=strict", "-Xannotation-default-target=param-property")
    }
}


