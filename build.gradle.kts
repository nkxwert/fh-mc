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

    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    // Paper 26.3은 Java 25 이상이 필요합니다.
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(25)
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
