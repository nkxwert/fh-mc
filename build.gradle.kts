plugins {
    java
}

val pluginName = providers.gradleProperty("pluginName").get()
val pluginVersion = providers.gradleProperty("pluginVersion").get()
val paperApiVersion = providers.gradleProperty("paperApiVersion").get()

version = pluginVersion

repositories {
    // PaperMC 저장소는 Maven Central도 함께 미러링하므로 먼저 둡니다.
    maven("https://repo.papermc.io/repository/maven-public/")
    mavenCentral()
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:$paperApiVersion")

    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.mockbukkit.mockbukkit:mockbukkit-v26.3:4.134.1")
    testImplementation("org.mockito:mockito-core:5.21.0")
    testImplementation("org.junit.jupiter:junit-jupiter")
    // 서버(Paper)에는 SQLite 드라이버가 들어 있으므로 테스트에서만 추가합니다.
    testImplementation("org.xerial:sqlite-jdbc:3.49.1.0")
    // 프리셋 테스트에서 YAML(Bukkit 설정 API)을 씁니다.
    testImplementation("io.papermc.paper:paper-api:$paperApiVersion")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    // Paper 26.3은 Java 25 이상이 필요합니다.
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(25)
    // 지원 중단(deprecated) API 사용을 빌드 때 바로 보이게 합니다.
    options.compilerArgs.add("-Xlint:deprecation")
}

tasks.processResources {
    val props = mapOf("name" to pluginName, "version" to pluginVersion)
    inputs.properties(props)
    filteringCharset = "UTF-8"
    filesMatching("plugin.yml") { expand(props) }
}

tasks.jar {
    archiveBaseName.set(pluginName)
}

tasks.test {
    useJUnitPlatform()
}
