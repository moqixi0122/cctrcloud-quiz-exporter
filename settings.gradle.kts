pluginManagement {
    repositories {
        // 国内镜像（gradlePluginPortal / mavenCentral / google 的代理）
        maven("https://maven.aliyun.com/repository/gradle-plugin")
        maven("https://maven.aliyun.com/repository/public")
        maven("https://maven.aliyun.com/repository/google")
        mavenCentral()
        google()
        gradlePluginPortal()
    }

    plugins {
        kotlin("jvm").version(extra["kotlin.version"] as String)
        id("org.jetbrains.compose").version(extra["compose.version"] as String)
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "0.5.0"
}

rootProject.name = "cctr-quiz"
include("modules:cctr-api")
include("modules:web-driver-api")
findProject("modules:web-driver-api")?.name = "web-driver-api"
include("modules:util")
findProject("modules:util")?.name = "util"
