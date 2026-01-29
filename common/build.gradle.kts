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
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll("-Xjsr305=strict", "-Xannotation-default-target=param-property")
    }
}


