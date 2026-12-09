pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
        maven {
            url = uri("https://maven.pkg.github.com/felipeolimadev/NOUS-DesignSystem")
            content { includeGroup("com.felipeserver.nous") }
            credentials {
                username = providers.gradleProperty("gpr.user")
                    .orElse(providers.environmentVariable("GITHUB_ACTOR")).orNull
                password = providers.gradleProperty("gpr.key")
                    .orElse(providers.environmentVariable("GITHUB_TOKEN")).orNull
            }
        }
    }
}

if (file("../NOUS-DesignSystem").isDirectory && providers.gradleProperty("nousLocal").orNull == "true") {
    includeBuild("../NOUS-DesignSystem") {
        dependencySubstitution {
            substitute(module("com.felipeserver.nous:designsystem")).using(project(":designsystem"))
        }
    }
}

rootProject.name = "NOUS - Read It Later"
include(":app")
