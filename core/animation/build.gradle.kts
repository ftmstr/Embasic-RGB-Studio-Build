plugins { kotlin("jvm") }
kotlin { jvmToolchain(17) }
dependencies { implementation(project(":core:hardware")) }
tasks.register<JavaExec>("engineTest") {
    dependsOn(tasks.testClasses)
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("com.embasic.rgbstudio.animation.EngineTestKt")
}
tasks.register<JavaExec>("signalTest") {
    dependsOn(tasks.testClasses)
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("com.embasic.rgbstudio.animation.SignalTestKt")
}
tasks.register<JavaExec>("catalogTest") {
    dependsOn(tasks.testClasses)
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("com.embasic.rgbstudio.animation.CatalogTestKt")
}
tasks.register<JavaExec>("studioUiTest") {
    dependsOn(tasks.testClasses)
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("com.embasic.rgbstudio.animation.StudioUiTestKt")
}
tasks.register<JavaExec>("timelineTest") {
    dependsOn(tasks.testClasses)
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("com.embasic.rgbstudio.animation.TimelineTestKt")
}
tasks.register<JavaExec>("automationTest") {
    dependsOn(tasks.testClasses)
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("com.embasic.rgbstudio.animation.AutomationTestKt")
}
tasks.register<JavaExec>("auditTest") {
    dependsOn(tasks.testClasses)
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("com.embasic.rgbstudio.animation.AuditTestKt")
}
