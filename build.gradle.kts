plugins {
    // AGP 9 has built-in Kotlin support, so the separate kotlin-android plugin is no longer applied.
    id("com.android.application") version "9.5.3" apply false
    // Must match the Kotlin version AGP 9.5 works with (2.4.20); Kotlin 2.3+ is needed for JVM 25 bytecode.
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.20" apply false
}
