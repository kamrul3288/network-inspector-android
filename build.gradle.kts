import java.io.ByteArrayOutputStream
import javax.inject.Inject

plugins {
    base
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    // Pins the Kotlin Gradle plugin that AGP's built-in Kotlin uses.
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.maven.publish) apply false
}

// ---------------------------------------------------------------------------------------------------------
// Public API guard. The public API lives only in the root package io.github.kamrul3288.networkinspector
// (everything else is in sub-packages and `internal`). `apiDump` writes it, as javap sees it, to
// <module>/api/<module>.api; `apiCheck` (part of `check`) fails when the compiled API differs from that file,
// or when network-inspector and network-inspector-no-op stop exposing exactly the same API.
// (Kotlin's own ABI validation does not see AGP's built-in Kotlin compilation yet.)
// ---------------------------------------------------------------------------------------------------------

abstract class ApiDumpTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val classesDir: DirectoryProperty

    @get:OutputFile
    abstract val outputFile: RegularFileProperty

    @get:Inject
    abstract val exec: ExecOperations

    @TaskAction
    fun dump() {
        val root = classesDir.get().asFile
        val packageDir = root.resolve("io/github/kamrul3288/networkinspector")
        val classes = packageDir.listFiles { f -> f.isFile && f.name.endsWith(".class") }.orEmpty()
            .map { "io.github.kamrul3288.networkinspector." + it.name.removeSuffix(".class") }
            .sorted()
        val out = ByteArrayOutputStream()
        exec.exec {
            executable = File(System.getProperty("java.home"), "bin/javap").path
            args(listOf("-public", "-cp", root.path) + classes)
            standardOutput = out
        }
        val api = out.toString(Charsets.UTF_8)
            .lineSequence()
            .filterNot { it.startsWith("Compiled from") }
            // `internal` members compile to public JVM members with a module-mangled name; synthetic accessors.
            .filterNot { Regex("""\s[A-Za-z_][A-Za-z0-9_]*\$(?!default\()[A-Za-z0-9_]+\(""").containsMatchIn(it) }
            .filterNot { it.contains("access$") }
            .joinToString("\n")
            .trim() + "\n"
        outputFile.get().asFile.apply { parentFile.mkdirs() }.writeText(api)
    }
}

abstract class ApiCheckTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val generated: ConfigurableFileCollection

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val committed: ConfigurableFileCollection

    @TaskAction
    fun check() {
        val generatedFiles = generated.files.sortedBy { it.name }
        val committedFiles = committed.files.sortedBy { it.name }
        generatedFiles.zip(committedFiles).forEach { (actual, expected) ->
            if (!expected.exists()) throw GradleException("Missing ${expected.path}. Run ./gradlew apiDump and commit it.")
            if (actual.readText() != expected.readText()) {
                throw GradleException(
                    "The public API of ${expected.nameWithoutExtension} changed. If that is intended, run " +
                        "./gradlew apiDump, commit ${expected.name} and note it in CHANGELOG.md.",
                )
            }
        }
        val apis = generatedFiles.map { it.readText() }.distinct()
        if (apis.size > 1) {
            throw GradleException("network-inspector and network-inspector-no-op must expose the same public API.")
        }
    }
}

val apiModules = listOf("network-inspector", "network-inspector-no-op")

val generatedApis = apiModules.map { name ->
    tasks.register<ApiDumpTask>("generateApi-$name") {
        dependsOn(":$name:compileReleaseKotlin")
        classesDir.set(
            project(":$name").layout.buildDirectory.dir("intermediates/built_in_kotlinc/release/compileReleaseKotlin/classes"),
        )
        outputFile.set(layout.buildDirectory.file("api/$name.api"))
    }
}

tasks.register("apiDump") {
    group = "verification"
    description = "Writes the public API of the published modules to <module>/api/<module>.api."
    dependsOn(generatedApis)
    val pairs = apiModules.zip(generatedApis).map { (name, task) ->
        task.flatMap { it.outputFile } to project(":$name").layout.projectDirectory.file("api/$name.api")
    }
    doLast {
        pairs.forEach { (from, to) -> from.get().asFile.copyTo(to.asFile, overwrite = true) }
    }
}

val apiCheck = tasks.register<ApiCheckTask>("apiCheck") {
    group = "verification"
    description = "Fails if the public API changed without apiDump, or if real and no-op APIs differ."
    generated.from(generatedApis.map { task -> task.flatMap { it.outputFile } })
    committed.from(apiModules.map { project(":$it").layout.projectDirectory.file("api/$it.api") })
}

tasks.named("check") { dependsOn(apiCheck) }
