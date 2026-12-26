plugins {
    id("com.android.application") version "9.5.2" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.4.21" apply false
}

// The Kotlin compiler cannot read jars whose path contains "!" (such as a folder named "Sing!"),
// so in that case the build output goes to the user's cache folder instead of build/.
if ("!" in rootDir.path) {
    val out = File(System.getProperty("user.home"), "Library/Caches/sing-android/${rootDir.name}")
    allprojects { layout.buildDirectory.set(out.resolve(if (this == rootProject) "root" else name)) }
}
