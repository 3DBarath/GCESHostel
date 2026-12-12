plugins {
    kotlin("jvm")
    kotlin("plugin.spring") version "2.2.0"
    id("org.springframework.boot") version "3.5.1"
    id("io.spring.dependency-management") version "1.1.7"
    kotlin("plugin.jpa") version "2.2.0"
    kotlin("plugin.serialization") version "2.2.0"
}

group = "com.barath"
version = project.property("appVersion") as String
description = "Spring Boot hostel server"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

configurations.all {
    resolutionStrategy {
        eachDependency {
            if (requested.group == "org.jetbrains.kotlinx" && requested.name.startsWith("kotlinx-serialization")) {
                useVersion("1.7.3")
            }
        }
    }
}

dependencies {
    implementation(project(":common"))
    implementation(libs.kotlinx.coroutines.core)

    // Force kotlinx-serialization version to match Kotlin 2.2.0 compiler plugin
    // This prevents Spring Boot's dependency management from overriding with an incompatible version
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    implementation(libs.spring.boot.starter.data.jpa)
    implementation(libs.spring.boot.starter.web)
    implementation("org.springframework.boot:spring-boot-starter-mail")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation(libs.flyway.core)
    implementation(libs.flyway.database.postgresql)
    // implementation(libs.spring.boot.devtools)
    implementation(libs.spring.boot.starter.security)
    implementation(libs.kotlin.reflect)
    implementation(libs.jackson.module.kotlin)
    implementation("io.jsonwebtoken:jjwt-api:0.11.5")

    implementation("org.apache.commons:commons-compress:1.25.0")
    implementation("com.google.firebase:firebase-admin:9.2.0")

    implementation("com.bucket4j:bucket4j-core:8.10.1")

    // Actuator — production-ready monitoring & metrics
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    // Micrometer Prometheus registry for Prometheus scraping
    implementation("io.micrometer:micrometer-registry-prometheus")

    // Spring AOP — performance monitoring aspect
    implementation("org.springframework.boot:spring-boot-starter-aop")

    // ShedLock — distributed scheduler lock via the existing JDBC DataSource
    implementation("net.javacrumbs.shedlock:shedlock-spring:6.3.0")
    implementation("net.javacrumbs.shedlock:shedlock-provider-jdbc-template:6.3.0")
    implementation("com.github.ben-manes.caffeine:caffeine:3.1.8")
    implementation("org.apache.poi:poi-ooxml:5.3.0")
    // Official monthly mess bill PDF
    implementation("org.apache.pdfbox:pdfbox:3.0.3")
    implementation("io.hypersistence:hypersistence-utils-hibernate-63:3.7.3")
    testImplementation("com.diffblue.cover:cover-annotations:1.9.0")
    compileOnly("com.diffblue.cover:cover-annotations:1.9.0")

    runtimeOnly("io.jsonwebtoken:jjwt-impl:0.11.5")
    runtimeOnly("io.jsonwebtoken:jjwt-jackson:0.11.5")
    runtimeOnly(libs.postgresql)
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.testcontainers:junit-jupiter")
    testImplementation("org.testcontainers:postgresql")

    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testRuntimeOnly("com.h2database:h2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")

}


kotlin {
    compilerOptions {
        freeCompilerArgs.addAll("-Xjsr305=strict", "-Xannotation-default-target=param-property")
    }
}

allOpen {
    annotation("jakarta.persistence.Entity")
    annotation("jakarta.persistence.MappedSuperclass")
    annotation("jakarta.persistence.Embeddable")
}

tasks.withType<Test> {
    useJUnitPlatform()
    testLogging {
        showStandardStreams = true
        events("passed", "skipped", "failed")
    }
}

tasks.withType<org.springframework.boot.gradle.tasks.run.BootRun> {
    args("--spring.profiles.active=dev")
}

tasks.processResources {
    val tokens = mapOf("projectVersion" to project.version.toString())
    inputs.properties(tokens)
    filesMatching("application.properties") {
        filter(org.apache.tools.ant.filters.ReplaceTokens::class, "tokens" to tokens)
    }
}

tasks.withType<JavaExec> { // Replace JavaExec with the specific formatter task type if different
    jvmArgs(
        "--add-exports=jdk.compiler/com.sun.tools.javac.api=ALL-UNNAMED",
        "--add-exports=jdk.compiler/com.sun.tools.javac.code=ALL-UNNAMED",
        "--add-exports=jdk.compiler/com.sun.tools.javac.file=ALL-UNNAMED",
        "--add-exports=jdk.compiler/com.sun.tools.javac.parser=ALL-UNNAMED",
        "--add-exports=jdk.compiler/com.sun.tools.javac.tree=ALL-UNNAMED",
        "--add-exports=jdk.compiler/com.sun.tools.javac.util=ALL-UNNAMED"
    )
}