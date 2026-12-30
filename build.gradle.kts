@file:Suppress("UnstableApiUsage")

import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

plugins {
	kotlin("jvm") version libs.versions.kotlin apply false
}


group = "com.lhwdev.minecraft.railx"

subprojects {
	afterEvaluate {
		extensions.apply {
			val javaVersion = 21
			
			configureIf<JavaPluginExtension>("java") {
				toolchain.languageVersion = JavaLanguageVersion.of(javaVersion)
			}
			configureIf<KotlinJvmProjectExtension>("kotlin") {
				jvmToolchain(javaVersion)
				coreLibrariesVersion = libs.versions.kotlinStdlib.get()
				compilerOptions {
					optIn.add("kotlin.time.ExperimentalTime")
					// TailCallAsyncStackTraceEntryKt was added in Kotlin 2.3+
					freeCompilerArgs.add("-XXLanguage:-WrapContinuationForTailCallFunctions")
				}
			}
		}
	}
}

inline fun <reified T> ExtensionContainer.configureIf(name: String, crossinline block: T.() -> Unit) {
	val extension = findByName(name)
	if(extension is T) block(extension)
}
