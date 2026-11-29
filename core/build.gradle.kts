plugins { kotlin("jvm"); kotlin("plugin.serialization") }
kotlin { jvmToolchain(17) }
dependencies { implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1"); testImplementation(kotlin("test")); testImplementation("junit:junit:4.13.2") }

tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
 testLogging {
  events("failed")
  exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
 }
}
