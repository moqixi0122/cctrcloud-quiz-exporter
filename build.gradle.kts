import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm")
    id("org.jetbrains.compose")
    kotlin("plugin.serialization") version "1.9.22"
    id("com.github.johnrengelman.shadow") version "7.0.0"
}
val ktorVersion = extra["ktor.version"] as String
val exposedVersion = extra["exposed.version"] as String

group = "top.kagg886.cctr"
version = "1.1.2"

repositories {
    maven("https://maven.aliyun.com/repository/public")
    maven("https://maven.aliyun.com/repository/google")
    maven("https://maven.aliyun.com/repository/gradle-plugin")
    mavenCentral()
    maven("https://maven.pkg.jetbrains.space/public/p/compose/dev")
    google()
}
dependencies {
    implementation(compose.desktop.currentOs)
    implementation("ch.qos.logback:logback-classic:1.4.14")

    testImplementation(kotlin("test"))
    implementation("com.itextpdf:itext7-core:8.0.4")

    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")
    implementation("moe.tlaster:precompose:1.6.0")
    implementation("moe.tlaster:precompose-viewmodel:1.6.0")

    implementation(project("modules:cctr-api"))
    implementation(project("modules:web-driver-api"))
    implementation(project("modules:util"))

    implementation("io.ktor:ktor-client-core:$ktorVersion")

    implementation("org.xerial:sqlite-jdbc:3.45.3.0")
    implementation("org.jetbrains.exposed:exposed-core:$exposedVersion")
    implementation("org.jetbrains.exposed:exposed-jdbc:$exposedVersion")
    implementation("org.jetbrains.exposed:exposed-java-time:$exposedVersion")
}

kotlin {
    jvmToolchain(11)
}

// 将 web/ 前端资源打包进 classpath:/web，供内嵌 HTTP 服务直接对外提供
tasks.processResources {
    from("web") {
        into("web")
    }
}

tasks.jar {
    manifest {
        attributes(
            "Main-Class" to "top.kagg886.cctr.desktop.MainKt"
        )
    }
}

compose.desktop {
    application {
        mainClass = "top.kagg886.cctr.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.AppImage)
            packageName = "CCTRQuiz"
            packageVersion = "1.1.2"
            description = "CCTR quiz bank exporter and local web quiz server"
            vendor = "CCTR Quiz"
            includeAllModules = true
            buildTypes {
                release {
                    proguard {
                        isEnabled = false
                    }
                }
            }
        }
    }
}
