plugins {
    // 로컬에 JDK 25가 없으면 자동으로 내려받기 위한 툴체인 리졸버
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "fh-mc"
