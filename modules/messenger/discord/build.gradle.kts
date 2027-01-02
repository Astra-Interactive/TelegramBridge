plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.serialization")
    alias(libs.plugins.klibs.rules.gradle.linter)
    id("ru.astrainteractive.gradleplugin.java.version")
    id("java-test-fixtures")
}

linter {
    unit(ru.astrainteractive.klibs.rules.core.unit.model.UnitRole.Platform())
    rootPackage.set("ru.astrainteractive.messagebridge.messenger.discord")
}

dependencies {
    implementation(libs.discord.webhook)
    implementation(libs.jda)
    implementation(libs.klibs.kstorage)
    implementation(libs.klibs.mikro.core)
    implementation(libs.kotlin.coroutines.core)
    implementation(libs.kotlin.datetime)
    implementation(libs.minecraft.astralibs.core)
    implementation(libs.okhttp)

    implementation(projects.modules.core.api)
    implementation(projects.modules.messenger.api)

    testFixturesImplementation(libs.jda)

    testImplementation(libs.kotlin.coroutines.test)
    testImplementation(libs.minecraft.astralibs.test.fixtures)
    testImplementation(libs.minecraft.kyori.api)
    testImplementation(libs.minecraft.kyori.legacy)
    testImplementation(libs.minecraft.kyori.minimessage)
    testImplementation(libs.minecraft.kyori.plain)
    testImplementation(libs.tests.kotlin.test)
    testImplementation(testFixtures(projects.modules.messenger.api))
}
