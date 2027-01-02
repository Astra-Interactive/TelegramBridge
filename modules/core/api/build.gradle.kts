plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.serialization")
    alias(libs.plugins.klibs.rules.gradle.linter)
    id("ru.astrainteractive.gradleplugin.java.version")
    id("java-test-fixtures")
}

linter {
    unit(ru.astrainteractive.klibs.rules.core.unit.model.UnitRole.CoreApi())
    rootPackage.set("ru.astrainteractive.messagebridge.core.api")
}

dependencies {
    compileOnly(libs.minecraft.brigadier)

    implementation(libs.klibs.kstorage)
    implementation(libs.klibs.mikro.core)
    implementation(libs.kotlin.coroutines.core)
    implementation(libs.kotlin.json.serialization)
    implementation(libs.kotlin.kaml.serialization)
    implementation(libs.minecraft.astralibs.core)
    implementation(libs.minecraft.astralibs.command)

    testFixturesCompileOnly(libs.minecraft.brigadier)
    testFixturesImplementation(libs.kotlin.coroutines.core)
    testFixturesImplementation(libs.minecraft.astralibs.command)

    testImplementation(libs.minecraft.astralibs.test.fixtures)
    testImplementation(libs.minecraft.brigadier)
    testImplementation(libs.minecraft.kyori.legacy)
    testImplementation(libs.minecraft.kyori.minimessage)
    testImplementation(libs.minecraft.kyori.plain)
    testImplementation(libs.tests.kotlin.test)
}
