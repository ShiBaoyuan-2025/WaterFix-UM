buildscript {
    repositories {
        mavenCentral()
    }
    dependencies {
        // Override AGP 9.4's bundled KGP (2.2.x) to read Kotlin 2.4.0 metadata
        // in firebase-bom:35.3.0 (firebase-auth 25.0.0, play-services-measurement 24.0.0).
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.0")
    }
}

plugins {
    id("com.android.application") version "9.4.0" apply false
    id("com.google.gms.google-services") version "4.6.0" apply false
}
