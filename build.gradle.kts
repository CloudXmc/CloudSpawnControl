plugins { java }
group = "com.cloudxmc"
version = providers.gradleProperty("pluginVersion").get()
java { toolchain.languageVersion.set(JavaLanguageVersion.of(25)) }
dependencies { compileOnly(fileTree("lib") { include("**/*.jar") }) }
tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    // 使用 Java 25 读取目标核心，但注入字节码采用引导服务明确支持的 Java 21 等级。
    options.release.set(21)
    options.compilerArgs.add("-proc:none")
}
tasks.processResources {
    inputs.property("pluginVersion", project.version)
    filesMatching(listOf("plugin.yml", "leaves-plugin.json")) { expand("version" to project.version) }
}
tasks.jar {
    archiveBaseName.set("CloudSpawnControl")
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
    manifest.attributes["paperweight-mappings-namespace"] = "mojang"
}
tasks.register<JavaExec>("policyTest") {
    dependsOn(tasks.testClasses)
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("com.cloudxmc.spawncontrol.PolicyTest")
}
tasks.check { dependsOn("policyTest") }
// 不引入 JUnit；纯数据并发检查通过 policyTest 显式运行。
tasks.test { enabled = false }

