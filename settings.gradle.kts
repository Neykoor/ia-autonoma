pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositories { google(); mavenCentral() } }
rootProject.name = "ia-autonoma"
include(":app", ":core", ":memory", ":brain", ":local", ":research", ":control", ":sandbox")
